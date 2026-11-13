package pl.librarium.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

sealed class AnnaDownloadResolution {
    data class DirectUrl(
        val url: String,
        val resolvedDomain: String,
        val sourceLabel: String = "direct"
    ) : AnnaDownloadResolution()

    data class RequiresBrowser(
        val detailsUrl: String,
        val resolvedDomain: String,
        val reason: String
    ) : AnnaDownloadResolution()
}

/**
 * Client for Anna's Archive HTML search and download link resolution.
 * Supports lazy HTML comment unwrapping, mirror failover, optional member
 * fast-download API, and clean handover to InAppCatalogSheet on browser/Turnstile gates.
 */
class AnnaArchiveClient(
    private val shadowClient: ShadowCatalogClient = ShadowCatalogClient()
) {
    companion object {
        val SUPPORTED_FORMATS = setOf(
            "epub", "pdf", "fb2", "fb2.zip", "mobi", "azw", "azw3", "cbz", "txt"
        )
        private const val BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 14; Tablet) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

        private val COMMENT_REGEX = Regex("<!--([\\s\\S]*?)-->")
        private val MD5_HREF_REGEX = Regex(
            """href=["'](?:https?://[^/"']+)?(/md5/([0-9a-fA-F]{32})(?:[?#][^"']*)?)["']""",
            RegexOption.IGNORE_CASE
        )
        private val FORMAT_REGEX = Regex(
            """(?:^|[\s.,·|/(\[])(fb2\.zip|epub|pdf|fb2|azw3|azw|mobi|cbz|txt)(?=$|[\s.,·|/)}\]])""",
            RegexOption.IGNORE_CASE
        )
        private val UNSUPPORTED_FORMAT_REGEX = Regex(
            """(?:^|[\s.,·|/(\[])(djvu|cbr|rar|7z|doc|docx|rtf|lit|exe)(?=$|[\s.,·|/)}\]])""",
            RegexOption.IGNORE_CASE
        )
        private val SIZE_REGEX = Regex("""\b(\d+(?:[.,]\d+)?\s?(?:KB|MB|GB|B))\b""", RegexOption.IGNORE_CASE)
        private val LANG_BRACKET_REGEX = Regex("""\[([a-zA-Z]{2,3})\]""")
        private val SOURCE_TAG_REGEX = Regex("""\b(lgli|zlib|ia|nexusstc|upload|scihub|duxiu|libgen)\b""", RegexOption.IGNORE_CASE)
    }

    suspend fun checkMirrorsHealth(
        mirrors: List<String> = CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS,
        probe: suspend (String) -> MirrorHealth = { MirrorHealthProbe.probeHttps(it) }
    ): List<MirrorHealth> = MirrorHealthProbe.checkAll(mirrors, probe)

    suspend fun probeFastestMirror(
        mirrors: List<String> = CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS,
        probe: suspend (String) -> MirrorHealth = { MirrorHealthProbe.probeHttps(it) }
    ): String? = checkMirrorsHealth(mirrors, probe).firstOrNull { it.reachable }?.mirrorUrl

    fun rankMirrors(results: List<MirrorHealth>): List<MirrorHealth> =
        MirrorHealthProbe.rank(results)

    suspend fun search(
        query: String,
        preferredDomain: String = CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS.first(),
        formatFilter: String? = null,
        domains: List<String> = CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS
    ): List<CatalogBook> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim().take(160)
        if (cleanQuery.length < 2) return@withContext emptyList()

        val candidates = buildMirrorList(preferredDomain, domains)
        val cleanFormat = formatFilter?.trim()?.lowercase(Locale.ROOT)
            ?.takeIf { it in SUPPORTED_FORMATS }
        val extQuery = if (cleanFormat != null) "&ext=${URLEncoder.encode(cleanFormat, "UTF-8")}" else ""
        val encodedQuery = URLEncoder.encode(cleanQuery, "UTF-8")

        var lastError: Exception? = null
        for (domain in candidates) {
            try {
                val url = "https://$domain/search?q=$encodedQuery$extQuery"
                val (finalUrl, html) = fetchHtml(url)
                val finalHost = SafeSourceUrl.normalizeDomainOrNull(URI(finalUrl).host.orEmpty()) ?: domain
                if (isChallengePage(html)) {
                    lastError = IOException("Anna’s Archive ($finalHost): wymagana weryfikacja w przeglądarce")
                    continue
                }
                val parsed = parseSearchHtml(html, finalHost, cleanFormat)
                if (parsed.isNotEmpty() || !html.contains("md5", ignoreCase = true)) {
                    return@withContext parsed
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        if (lastError != null) throw lastError
        emptyList()
    }

    suspend fun resolveDownload(
        domain: String,
        md5: String,
        memberKey: String = "",
        domains: List<String> = CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS
    ): AnnaDownloadResolution = withContext(Dispatchers.IO) {
        val cleanMd5 = md5.trim().lowercase(Locale.ROOT)
        if (!cleanMd5.matches(Regex("[0-9a-f]{32}"))) {
            throw IOException("Nieprawidłowy identyfikator MD5")
        }

        val candidates = buildMirrorList(domain, domains)
        val trimmedKey = memberKey.trim()
        if (trimmedKey.isNotBlank()) {
            for (mirror in candidates) {
                val fastUrl = runCatching {
                    shadowClient.resolveAnnaFastDownload(mirror, cleanMd5, trimmedKey)
                }.getOrNull()
                if (fastUrl != null) {
                    return@withContext AnnaDownloadResolution.DirectUrl(
                        url = fastUrl,
                        resolvedDomain = mirror,
                        sourceLabel = "fast_download"
                    )
                }
            }
        }

        val primaryDomain = candidates.first()
        for (mirror in candidates) {
            val detailsUrl = "https://$mirror/md5/$cleanMd5"
            try {
                val (finalUrl, html) = fetchHtml(detailsUrl)
                val finalHost = SafeSourceUrl.normalizeDomainOrNull(URI(finalUrl).host.orEmpty()) ?: mirror
                if (isChallengePage(html)) {
                    return@withContext AnnaDownloadResolution.RequiresBrowser(
                        detailsUrl = "https://$finalHost/md5/$cleanMd5",
                        resolvedDomain = finalHost,
                        reason = "Strona wymaga potwierdzenia w widoku przeglądarki"
                    )
                }
                val links = extractDownloadLinks(html, finalHost)
                val direct = links.firstOrNull { isLikelyDirectFileLink(it) }
                if (direct != null) {
                    return@withContext AnnaDownloadResolution.DirectUrl(
                        url = direct,
                        resolvedDomain = finalHost,
                        sourceLabel = "mirror"
                    )
                }
                return@withContext AnnaDownloadResolution.RequiresBrowser(
                    detailsUrl = "https://$finalHost/md5/$cleanMd5",
                    resolvedDomain = finalHost,
                    reason = "Wybierz serwer pobierania w widoku strony"
                )
            } catch (_: Exception) {
                // Try next mirror cleanly
            }
        }

        AnnaDownloadResolution.RequiresBrowser(
            detailsUrl = "https://$primaryDomain/md5/$cleanMd5",
            resolvedDomain = primaryDomain,
            reason = "Otwórz kartę książki w aplikacji, aby pobrać plik"
        )
    }

    fun unwrapLazyComments(html: String): String =
        COMMENT_REGEX.replace(html) { match ->
            val inner = match.groupValues[1]
            if (inner.contains("/md5/", ignoreCase = true)) inner else match.value
        }

    fun parseSearchHtml(
        html: String,
        domain: String,
        formatFilter: String? = null
    ): List<CatalogBook> {
        val host = SafeSourceUrl.configuredDomain(domain)
        val unwrapped = unwrapLazyComments(html)
        val allMatches = MD5_HREF_REGEX.findAll(unwrapped).toList()
        if (allMatches.isEmpty()) return emptyList()

        // Track the first link occurrence for each unique 32-char MD5 so multi-link cards
        // (e.g. separate cover <a> + title <a>) slice cleanly up to the next distinct book.
        val firstMatchByMd5 = linkedMapOf<String, MatchResult>()
        for (m in allMatches) {
            val md5 = m.groupValues[2].lowercase(Locale.ROOT)
            if (!firstMatchByMd5.containsKey(md5)) {
                firstMatchByMd5[md5] = m
            }
        }

        val orderedEntries = firstMatchByMd5.entries.toList()
        val filterNorm = formatFilter?.trim()?.lowercase(Locale.ROOT)
            ?.takeIf { it in SUPPORTED_FORMATS }

        return buildList {
            for (idx in orderedEntries.indices) {
                if (size >= 60) break
                val (md5, match) = orderedEntries[idx]
                val cardStart = unwrapped.lastIndexOf("<a", match.range.first, ignoreCase = true)
                    .takeIf { it >= 0 } ?: match.range.first
                val nextMatchStart = orderedEntries.getOrNull(idx + 1)?.value?.range?.first ?: unwrapped.length
                val cardEnd = minOf(unwrapped.length, nextMatchStart, cardStart + 4500)
                if (cardEnd <= cardStart) continue

                val card = unwrapped.substring(cardStart, cardEnd)
                val parsed = parseCard(card, md5, host) ?: continue
                if (filterNorm != null && !parsed.format.equals(filterNorm, ignoreCase = true)) {
                    continue
                }
                add(parsed)
            }
        }
    }

    fun isChallengePage(html: String): Boolean {
        val lower = html.lowercase(Locale.ROOT)
        return lower.contains("cf-turnstile") ||
            lower.contains("challenge-platform") ||
            lower.contains("just a moment...") ||
            lower.contains("ddos-guard") ||
            lower.contains("checking your browser")
    }

    fun extractDownloadLinks(html: String, domain: String): List<String> {
        val host = SafeSourceUrl.configuredDomain(domain)
        val hrefRegex = Regex("""href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val candidates = linkedSetOf<String>()
        for (match in hrefRegex.findAll(html)) {
            val raw = unescapeHtml(match.groupValues[1].trim())
            if (raw.isBlank() || raw.startsWith("#") || raw.startsWith("javascript:", true)) continue
            val resolved = runCatching { URI("https://$host/").resolve(raw).toString() }.getOrNull()
                ?: continue
            if (!SafeSourceUrl.isSafeHttps(resolved)) continue

            val lower = resolved.lowercase(Locale.ROOT)
            val isDirectFile = isLikelyDirectFileLink(lower)
            val isFastOrPartner = lower.contains("/dyn/api/fast_download") ||
                lower.contains("libgen") && lower.contains("get") ||
                lower.contains("ipfs.io/ipfs/") ||
                lower.contains("dweb.link/ipfs/") ||
                lower.contains("cloudflare-ipfs.com/ipfs/")
            if (isDirectFile || isFastOrPartner) {
                candidates += resolved
            }
        }
        return candidates.sortedByDescending { isLikelyDirectFileLink(it) }
    }

    private fun isLikelyDirectFileLink(url: String): Boolean {
        val path = runCatching { URI(url).path }.getOrNull()?.lowercase(Locale.ROOT).orEmpty()
        return SUPPORTED_FORMATS.any { ext -> path.endsWith(".$ext") }
    }

    private fun parseCard(cardHtml: String, md5: String, host: String): CatalogBook? {
        val metaCandidates = Regex(
            """<div\b[^>]*class=["'][^"']*(?:text-gray-500|text-xs|leading-\[1\.2\]|meta)[^"']*["'][^>]*>([\s\S]*?)</div>""",
            RegexOption.IGNORE_CASE
        ).findAll(cardHtml).map { unescapeHtml(stripTags(it.groupValues[1])) }
            .filter { it.isNotBlank() }
            .toList()

        val strippedCard = unescapeHtml(stripTags(cardHtml))
        val metaLine = metaCandidates.firstOrNull {
            FORMAT_REGEX.containsMatchIn(it) || SIZE_REGEX.containsMatchIn(it) || LANG_BRACKET_REGEX.containsMatchIn(it)
        } ?: metaCandidates.firstOrNull().orEmpty()

        val formatSource = metaLine.ifBlank { strippedCard }
        val detectedSupported = FORMAT_REGEX.find(formatSource)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
        val detectedUnsupported = UNSUPPORTED_FORMAT_REGEX.find(formatSource)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
        val format = when {
            detectedSupported != null -> detectedSupported
            detectedUnsupported != null -> return null
            else -> "epub"
        }

        val title = extractTitle(cardHtml, md5).takeIf { it.isNotBlank() } ?: return null
        val author = extractAuthor(cardHtml, title, metaLine).ifBlank { "Nieznany autor" }
        val language = extractLanguage(metaLine.ifBlank { strippedCard })
        val fileSize = SIZE_REGEX.find(metaLine)?.groupValues?.get(1)
            ?: SIZE_REGEX.find(strippedCard)?.groupValues?.get(1)
            ?: ""
        val sourceTag = SOURCE_TAG_REGEX.find(metaLine)?.groupValues?.get(1)?.lowercase(Locale.ROOT).orEmpty()
        val coverUrl = extractCoverUrl(cardHtml, host)
        val detailsUrl = "https://$host/md5/$md5"

        val descriptionParts = buildList {
            if (fileSize.isNotBlank()) add(fileSize)
            if (sourceTag.isNotBlank()) add("źródło: $sourceTag")
            if (metaLine.isNotBlank() && metaLine.length <= 120) add(metaLine)
        }
        val description = if (descriptionParts.isEmpty()) {
            "Anna’s Archive · $md5"
        } else {
            descriptionParts.distinct().take(2).joinToString(" · ")
        }

        return CatalogBook(
            id = md5,
            title = title.take(300),
            author = author.take(250),
            format = format,
            language = language,
            coverUrl = coverUrl,
            downloadUrl = null,
            provider = "Anna’s Archive",
            detailsUrl = detailsUrl,
            description = description,
            fileSize = fileSize
        )
    }

    private fun extractTitle(cardHtml: String, md5: String): String {
        val h3 = Regex("""<h3\b[^>]*>([\s\S]*?)</h3>""", RegexOption.IGNORE_CASE)
            .find(cardHtml)?.groupValues?.get(1)?.let(::stripTags)?.let(::unescapeHtml)
        if (!h3.isNullOrBlank()) return h3

        val styledAnchor = Regex(
            """<a\b[^>]*href=["'][^"']*/md5/$md5[^"']*["'][^>]*class=["'][^"']*(?:font-bold|text-lg|js-vim-focus|title)[^"']*["'][^>]*>([\s\S]*?)</a>""",
            RegexOption.IGNORE_CASE
        ).find(cardHtml)?.groupValues?.get(1)?.let(::stripTags)?.let(::unescapeHtml)
        if (!styledAnchor.isNullOrBlank()) return styledAnchor

        val boldDiv = Regex(
            """<div\b[^>]*class=["'][^"']*(?:font-bold|text-lg|text-md)[^"']*["'][^>]*>([\s\S]*?)</div>""",
            RegexOption.IGNORE_CASE
        ).find(cardHtml)?.groupValues?.get(1)?.let(::stripTags)?.let(::unescapeHtml)
        if (!boldDiv.isNullOrBlank()) return boldDiv

        val anchorTexts = Regex(
            """<a\b[^>]*href=["'][^"']*/md5/$md5[^"']*["'][^>]*>([\s\S]*?)</a>""",
            RegexOption.IGNORE_CASE
        ).findAll(cardHtml)
            .map { unescapeHtml(stripTags(it.groupValues[1])) }
            .filter { it.isNotBlank() }
            .toList()
        return anchorTexts.firstOrNull().orEmpty()
    }

    private fun extractAuthor(cardHtml: String, title: String, metaLine: String): String {
        val italicDiv = Regex(
            """<div\b[^>]*class=["'][^"']*(?:italic|author|max-lg:text-xs)[^"']*["'][^>]*>([\s\S]*?)</div>""",
            RegexOption.IGNORE_CASE
        ).findAll(cardHtml)
            .map { unescapeHtml(stripTags(it.groupValues[1])) }
            .firstOrNull { candidate ->
                candidate.isNotBlank() &&
                    candidate != title &&
                    candidate != metaLine &&
                    !SIZE_REGEX.containsMatchIn(candidate)
            }
        if (!italicDiv.isNullOrBlank()) return italicDiv

        val authorLink = Regex(
            """<a\b[^>]*href=["'][^"']*/search\?q=[^"']*["'][^>]*>([\s\S]*?)</a>""",
            RegexOption.IGNORE_CASE
        ).find(cardHtml)?.groupValues?.get(1)?.let(::stripTags)?.let(::unescapeHtml)
        if (!authorLink.isNullOrBlank() && authorLink != title) return authorLink

        return "Nieznany autor"
    }

    private fun extractLanguage(text: String): String {
        val bracket = LANG_BRACKET_REGEX.find(text)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
        if (!bracket.isNullOrBlank()) return bracket
        val lower = text.lowercase(Locale.ROOT)
        return when {
            "polish" in lower || "polski" in lower -> "pl"
            "english" in lower || "angielski" in lower -> "en"
            "german" in lower || "deutsch" in lower -> "de"
            "french" in lower || "français" in lower -> "fr"
            "spanish" in lower || "español" in lower -> "es"
            "russian" in lower || "русский" in lower -> "ru"
            "ukrainian" in lower -> "uk"
            "italian" in lower -> "it"
            else -> "?"
        }
    }

    private fun extractCoverUrl(cardHtml: String, host: String): String? {
        val imgRegex = Regex("""<img\b[^>]+(?:data-src|src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        for (m in imgRegex.findAll(cardHtml)) {
            val raw = unescapeHtml(m.groupValues[1].trim())
            if (raw.isBlank() || raw.startsWith("data:", ignoreCase = true)) continue
            if (raw.endsWith(".svg", ignoreCase = true)) continue
            val resolved = runCatching { URI("https://$host/").resolve(raw).toString() }.getOrNull() ?: continue
            if (SafeSourceUrl.isSafeHttps(resolved)) return resolved
        }
        return null
    }

    private fun fetchHtml(initialUrl: String): Pair<String, String> {
        var currentUrl = initialUrl
        for (step in 0..4) {
            SafeSourceUrl.https(currentUrl)
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 25_000
                instanceFollowRedirects = false
                useCaches = false
                setRequestProperty("User-Agent", BROWSER_UA)
                setRequestProperty(
                    "Accept",
                    "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
                )
                setRequestProperty("Accept-Language", "pl-PL,pl;q=0.9,en-US;q=0.8,en;q=0.7")
            }
            try {
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    if (step == 4) throw IOException("Zbyt wiele przekierowań")
                    val location = conn.getHeaderField("Location") ?: throw IOException("Przekierowanie bez adresu")
                    currentUrl = URL(URL(currentUrl), location).toString()
                    SafeSourceUrl.https(currentUrl)
                    continue
                }
                if (code == 403 || code == 429 || code == 503) {
                    val errorBody = runCatching {
                        conn.errorStream?.bufferedReader()?.readText()?.take(100_000)
                    }.getOrNull().orEmpty()
                    if (errorBody.isNotBlank() && isChallengePage(errorBody)) {
                        return currentUrl to errorBody
                    }
                    throw IOException("Anna’s Archive: HTTP $code")
                }
                if (code !in 200..299) throw IOException("Anna’s Archive: HTTP $code")
                val body = conn.inputStream.bufferedReader().use { reader ->
                    val buffer = CharArray(8192)
                    val out = StringBuilder()
                    while (true) {
                        val n = reader.read(buffer)
                        if (n < 0) break
                        if (out.length + n > 4_000_000) throw IOException("Odpowiedź katalogu jest zbyt duża")
                        out.append(buffer, 0, n)
                    }
                    out.toString()
                }
                return currentUrl to body
            } finally {
                conn.disconnect()
            }
        }
        throw IOException("Nie udało się połączyć z Anna’s Archive")
    }

    private fun buildMirrorList(preferredDomain: String, domains: List<String>): List<String> =
        buildList {
            SafeSourceUrl.normalizeDomainOrNull(preferredDomain)?.let { add(it) }
            domains.mapNotNull { SafeSourceUrl.normalizeDomainOrNull(it) }.forEach { add(it) }
            CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS.forEach { add(it) }
        }.distinct()

    private fun stripTags(raw: String): String =
        raw.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()

    private fun unescapeHtml(raw: String): String =
        raw.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("&#(\\d+);")) { m ->
                m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
            }
            .trim()
}
