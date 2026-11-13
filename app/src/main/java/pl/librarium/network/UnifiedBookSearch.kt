package pl.librarium.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class MirrorHealth(
    val mirrorUrl: String,
    val reachable: Boolean,
    val latencyMs: Long
)

enum class CatalogLanguageFilter(val code: String, val label: String) {
    ALL("ALL", "Wszystkie"),
    PL("PL", "Polski"),
    EN("EN", "Angielski")
}

enum class CatalogFormatFilter(val code: String, val label: String) {
    ALL("ALL", "Wszystkie"),
    EPUB("EPUB", "EPUB"),
    MOBI_AZW3("MOBI/AZW3", "MOBI/AZW3"),
    PDF("PDF", "PDF"),
    CBZ("CBZ", "CBZ")
}

internal object MirrorHealthProbe {
    fun rank(results: List<MirrorHealth>): List<MirrorHealth> =
        results.withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<MirrorHealth>> { it.value.reachable }
                    .thenBy { if (it.value.reachable) it.value.latencyMs.coerceAtLeast(0L) else Long.MAX_VALUE }
                    .thenBy { it.index }
            )
            .map { it.value }

    suspend fun checkAll(
        mirrors: List<String>,
        probe: suspend (String) -> MirrorHealth
    ): List<MirrorHealth> = withContext(Dispatchers.IO) {
        val candidates = mirrors.mapNotNull { SafeSourceUrl.normalizeDomainOrNull(it) }.distinct()
        if (candidates.isEmpty()) return@withContext emptyList()
        val results = supervisorScope {
            candidates.map { domain ->
                async {
                    runCatching { probe(domain) }.getOrElse {
                        MirrorHealth(
                            mirrorUrl = "https://$domain",
                            reachable = false,
                            latencyMs = -1L
                        )
                    }
                }
            }.map { it.await() }
        }
        rank(results)
    }

    fun probeHttps(rawDomain: String): MirrorHealth {
        val domain = SafeSourceUrl.normalizeDomainOrNull(rawDomain)
            ?: return MirrorHealth(rawDomain, reachable = false, latencyMs = -1L)
        val mirrorUrl = "https://$domain"
        return runCatching {
            val startNs = System.nanoTime()
            var code = requestCode("$mirrorUrl/", "HEAD")
            if (code == 405) {
                code = requestCode("$mirrorUrl/", "GET")
            }
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val ok = code in 200..303
            MirrorHealth(
                mirrorUrl = mirrorUrl,
                reachable = ok,
                latencyMs = if (ok) elapsedMs else -1L
            )
        }.getOrElse {
            MirrorHealth(mirrorUrl = mirrorUrl, reachable = false, latencyMs = -1L)
        }
    }

    private fun requestCode(url: String, method: String): Int {
        SafeSourceUrl.https(url)
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            instanceFollowRedirects = false
            connectTimeout = 4_000
            readTimeout = 4_000
            useCaches = false
            setRequestProperty("User-Agent", "Librarium/0.44 Android")
        }
        return try {
            conn.responseCode
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * Federated catalog search. One failed provider must not erase successful
 * results from the other providers. Each edition stays separately selectable.
 */
object UnifiedBookSearch {
    suspend fun search(
        query: String,
        remote: RemoteCatalog,
        opdsTemplate: String,
        annaDomain: String = "",
        zDomain: String = "",
        zSession: ZLibrarySession? = null,
        annaClient: AnnaArchiveClient = AnnaArchiveClient(),
        shadowClient: ShadowCatalogClient = ShadowCatalogClient()
    ): List<CatalogBook> = supervisorScope {
        val clean = query.trim().take(150)
        if (clean.length < 2) return@supervisorScope emptyList()

        val effectiveZDomain = SafeSourceUrl.normalizeDomainOrNull(zDomain)
            ?: zSession?.host?.let { SafeSourceUrl.normalizeDomainOrNull(it) }
            ?: ""
        val effectiveAnnaDomain = SafeSourceUrl.normalizeDomainOrNull(annaDomain) ?: ""

        val tasks = buildList {
            add(async { runCatching { remote.searchGutenberg(clean) }.getOrDefault(emptyList()) })
            add(async { runCatching { remote.searchWolneLektury(clean) }.getOrDefault(emptyList()) })
            add(async { runCatching { remote.searchOpenLibrary(clean) }.getOrDefault(emptyList()) })
            if (opdsTemplate.isNotBlank()) {
                add(async { runCatching { OpdsCatalog().search(opdsTemplate, clean) }.getOrDefault(emptyList()) })
            }
            if (effectiveAnnaDomain.isNotBlank()) {
                add(async {
                    runCatching { annaClient.search(clean, preferredDomain = effectiveAnnaDomain) }
                        .getOrDefault(emptyList())
                })
            }
            if (effectiveZDomain.isNotBlank()) {
                add(async {
                    val activeSession = zSession?.takeIf { it.host.equals(effectiveZDomain, ignoreCase = true) }
                    runCatching { shadowClient.search(effectiveZDomain, clean, activeSession) }
                        .getOrDefault(emptyList())
                })
            }
        }
        rank(tasks.flatMap { it.await() }, clean)
    }

    fun rank(books: List<CatalogBook>, query: String): List<CatalogBook> {
        val key = query.trim().lowercase(Locale.ROOT)
        return books.distinctBy { it.provider to it.id }.sortedWith(
            compareByDescending<CatalogBook> {
                it.title.lowercase(Locale.ROOT).startsWith(key)
            }.thenByDescending {
                it.downloadUrl != null
            }.thenByDescending {
                it.format.equals("epub", ignoreCase = true)
            }.thenByDescending {
                it.provider != "Open Library"
            }.thenBy {
                it.title.lowercase(Locale.ROOT)
            }.thenBy { it.provider }
        ).take(100)
    }

    fun filterResults(
        books: List<CatalogBook>,
        languageFilter: CatalogLanguageFilter = CatalogLanguageFilter.ALL,
        formatFilter: CatalogFormatFilter = CatalogFormatFilter.ALL
    ): List<CatalogBook> = filterResults(books, languageFilter.code, formatFilter.code)

    fun filterResults(
        books: List<CatalogBook>,
        languageFilter: String = "ALL",
        formatFilter: String = "ALL"
    ): List<CatalogBook> {
        val langNorm = languageFilter.trim().uppercase(Locale.ROOT)
        val fmtNorm = formatFilter.trim().uppercase(Locale.ROOT)
        return books.filter { book ->
            matchesLanguage(book.language, langNorm) && matchesFormat(book.format, fmtNorm)
        }
    }

    fun rankMirrorHealth(results: List<MirrorHealth>): List<MirrorHealth> =
        MirrorHealthProbe.rank(results)

    private fun matchesLanguage(rawLang: String, filterUpper: String): Boolean {
        if (filterUpper.isBlank() || filterUpper == "ALL") return true
        val norm = normalizeLangCode(rawLang)
        return when (filterUpper) {
            "PL" -> norm == "pl"
            "EN" -> norm == "en"
            else -> norm == filterUpper.lowercase(Locale.ROOT)
        }
    }

    private fun matchesFormat(rawFormat: String, filterUpper: String): Boolean {
        if (filterUpper.isBlank() || filterUpper == "ALL") return true
        val fmt = rawFormat.trim().lowercase(Locale.ROOT).removePrefix(".")
        return when (filterUpper) {
            "EPUB" -> fmt == "epub"
            "MOBI/AZW3", "MOBI_AZW3" -> fmt == "mobi" || fmt == "azw" || fmt == "azw3"
            "PDF" -> fmt == "pdf"
            "CBZ" -> fmt == "cbz"
            else -> fmt == filterUpper.lowercase(Locale.ROOT)
        }
    }

    private fun normalizeLangCode(raw: String): String {
        val clean = raw.trim().lowercase(Locale.ROOT)
        return when {
            clean == "pl" || clean == "pol" || clean == "polish" || clean == "polski" -> "pl"
            clean == "en" || clean == "eng" || clean == "english" || clean == "angielski" -> "en"
            clean.length >= 2 && clean.contains('-') -> clean.substringBefore('-')
            else -> clean
        }
    }
}
