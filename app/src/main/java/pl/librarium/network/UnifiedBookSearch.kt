package pl.librarium.network

import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import java.util.Locale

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
}
