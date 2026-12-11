package pl.librarium.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class ZLibrarySession(
    val host: String,
    val userId: String = "",
    val userKey: String = "",
    val cookieHeader: String = ""
) {
    fun hasTokens(): Boolean =
        userId.matches(Regex("[0-9]{1,32}")) && userKey.matches(Regex("[A-Za-z0-9_-]{8,512}"))

    fun hasAuth(): Boolean = hasTokens() || cookieHeader.isNotBlank()

    fun effectiveCookieHeader(): String {
        val parts = mutableListOf<String>()
        val cleanCookie = cookieHeader.replace("\r", "").replace("\n", "").trim()
        if (cleanCookie.isNotBlank()) parts += cleanCookie
        if (hasTokens()) {
            if (!cleanCookie.contains("remix_userid=")) parts += "remix_userid=$userId"
            if (!cleanCookie.contains("remix_userkey=")) parts += "remix_userkey=$userKey"
        }
        return parts.joinToString("; ")
    }
}

/**
 * Client for Z-Library EAPI and HTML catalog fallback, supporting token and
 * WebView-captured cookie sessions as well as multi-format discovery.
 */
class ShadowCatalogClient {
    companion object {
        val SUPPORTED_FORMATS = setOf(
            "epub", "pdf", "fb2", "mobi", "azw", "azw3", "txt", "cbz"
        )
        private const val BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 14; Tablet) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }

    private fun connect(
        url: String,
        session: ZLibrarySession? = null,
        accept: String = "application/json",
        userAgent: String = "Librarium/0.43 Android"
    ): HttpURLConnection {
        SafeSourceUrl.https(url)
        if (session != null && !SafeSourceUrl.isSameOrSubdomain(url, session.host)) {
            throw IOException("Sesja może być używana tylko na właściwym serwerze")
        }
        return (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 12_000
            readTimeout = 25_000
            useCaches = false
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", accept)
            if (session != null) {
                if (session.userId.isNotBlank()) setRequestProperty("remix-userid", session.userId)
                if (session.userKey.isNotBlank()) setRequestProperty("remix-userkey", session.userKey)
                val cookie = session.effectiveCookieHeader()
                if (cookie.isNotBlank()) setRequestProperty("Cookie", cookie)
            }
        }
    }

    private fun readText(conn: HttpURLConnection, maxChars: Int = 3_000_000): String =
        conn.inputStream.bufferedReader().use { input ->
            buildString {
                val buffer = CharArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (length + n > maxChars) throw IOException("Odpowiedź serwisu jest zbyt duża")
                    append(buffer, 0, n)
                }
            }
        }

    private fun json(conn: HttpURLConnection): JSONObject {
        val code = conn.responseCode
        if (code !in 200..299) throw IOException(
            "HTTP " + code + when (code) {
                307, 308 -> ": ochrona serwisu lub przekierowanie"
                401, 403 -> ": sesja nieaktywna lub brak dostępu"
                429 -> ": ograniczenie częstotliwości"
                else -> ""
            }
        )
        val result = readText(conn, 3_000_000)
        val obj = try {
            JSONObject(result)
        } catch (_: Exception) {
            throw IOException("Zamiast JSON serwer zwrócił stronę lub mechanizm ochronny")
        }
        if (obj.optInt("success", 1) == 0 || obj.optBoolean("error", false)) {
            val detail = obj.optString("error").ifBlank { obj.optString("message") }
            throw IOException(detail.take(180).ifBlank { "Serwis odrzucił żądanie" })
        }
        return obj
    }

    private fun get(url: String, session: ZLibrarySession? = null): JSONObject {
        val c = connect(url, session)
        try {
            return json(c)
        } finally {
            c.disconnect()
        }
    }

    private fun getHtml(url: String, session: ZLibrarySession? = null): Pair<String, String> {
        var currentUrl = url
        for (step in 0..3) {
            val activeSession = session?.takeIf { SafeSourceUrl.isSameOrSubdomain(currentUrl, it.host) }
            val c = connect(
                url = currentUrl,
                session = activeSession,
                accept = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                userAgent = BROWSER_UA
            )
            try {
                val code = c.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    if (step == 3) throw IOException("Zbyt wiele przekierowań")
                    val location = c.getHeaderField("Location") ?: throw IOException("Przekierowanie bez adresu")
                    val nextUrl = URL(URL(currentUrl), location).toString()
                    SafeSourceUrl.https(nextUrl)
                    currentUrl = nextUrl
                    continue
                }
                if (code !in 200..299) throw IOException("HTTP $code")
                return currentUrl to readText(c, 4_000_000)
            } finally {
                c.disconnect()
            }
        }
        throw IOException("Nie udało się pobrać strony katalogu")
    }

    private fun post(url: String, fields: Map<String, String>, session: ZLibrarySession? = null): JSONObject {
        val c = connect(url, session)
        try {
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            val encoded = fields.entries.joinToString("&") {
                URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
            }
            c.outputStream.use { it.write(encoded.toByteArray(Charsets.UTF_8)) }
            return json(c)
        } finally {
            c.disconnect()
        }
    }

    fun session(
        domain: String,
        userId: String,
        userKey: String,
        cookieHeader: String = ""
    ): ZLibrarySession {
        val host = SafeSourceUrl.configuredDomain(domain)
        if (!userId.matches(Regex("[0-9]{1,32}")) ||
            !userKey.matches(Regex("[A-Za-z0-9_-]{8,512}"))
        ) {
            throw IOException("Wprowadź poprawne remix_userid i remix_userkey")
        }
        val cleanCookie = cookieHeader.replace("\r", "").replace("\n", "").trim()
        return ZLibrarySession(host, userId, userKey, cleanCookie)
    }

    fun sessionFromCookies(domain: String, rawCookieHeader: String): ZLibrarySession {
        val host = SafeSourceUrl.configuredDomain(domain)
        val cleanCookie = rawCookieHeader.replace("\r", "").replace("\n", "").trim()
        if (cleanCookie.isBlank()) throw IOException("Brak plików cookie sesji")
        val pairs = cleanCookie.split(';')
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null
                else part.substring(0, idx).trim() to part.substring(idx + 1).trim()
            }.toMap()
        val userId = pairs["remix_userid"].orEmpty()
        val userKey = pairs["remix_userkey"].orEmpty()
        val validId = if (userId.matches(Regex("[0-9]{1,32}"))) userId else ""
        val validKey = if (userKey.matches(Regex("[A-Za-z0-9_-]{8,512}"))) userKey else ""
        return ZLibrarySession(
            host = host,
            userId = validId,
            userKey = validKey,
            cookieHeader = cleanCookie
        )
    }

    fun sessionHeaders(session: ZLibrarySession?): Map<String, String> {
        if (session == null || !session.hasAuth()) return emptyMap()
        return buildMap {
            val cookie = session.effectiveCookieHeader()
            if (cookie.isNotBlank()) put("Cookie", cookie)
            if (session.userId.isNotBlank()) put("remix-userid", session.userId)
            if (session.userKey.isNotBlank()) put("remix-userkey", session.userKey)
            put("Referer", "https://${session.host}/")
        }
    }

    fun parseLogin(domain: String, response: JSONObject): ZLibrarySession {
        val user = response.optJSONObject("user") ?: throw IOException("Brak profilu sesji")
        return session(
            domain,
            user.optString("id").ifBlank { user.optString("remix_userid") },
            user.optString("remix_userkey")
        )
    }

    suspend fun login(domain: String, email: String, password: String): ZLibrarySession =
        withContext(Dispatchers.IO) {
            val host = SafeSourceUrl.configuredDomain(domain)
            if (!email.contains("@") || email.length > 254 || password.isBlank()) {
                throw IOException("Wpisz adres e-mail i hasło")
            }
            parseLogin(
                host,
                post(
                    "https://$host/eapi/user/login",
                    mapOf("email" to email.trim(), "password" to password)
                )
            )
        }

    suspend fun diagnostics(domain: String): String = withContext(Dispatchers.IO) {
        val host = SafeSourceUrl.configuredDomain(domain)
        val info = get("https://$host/eapi/info/domains")
        if (info.length() == 0) throw IOException("Pusta odpowiedź EAPI")
        "EAPI: prawidłowy JSON serwera $host"
    }

    suspend fun checkMirrorsHealth(
        mirrors: List<String> = CatalogCredentialsStore.KNOWN_ZLIBRARY_HOSTS,
        probe: suspend (String) -> MirrorHealth = { MirrorHealthProbe.probeHttps(it) }
    ): List<MirrorHealth> = MirrorHealthProbe.checkAll(mirrors, probe)

    suspend fun probeFastestMirror(
        mirrors: List<String> = CatalogCredentialsStore.KNOWN_ZLIBRARY_HOSTS,
        probe: suspend (String) -> MirrorHealth = { MirrorHealthProbe.probeHttps(it) }
    ): String? = checkMirrorsHealth(mirrors, probe).firstOrNull { it.reachable }?.mirrorUrl

    fun rankMirrors(results: List<MirrorHealth>): List<MirrorHealth> =
        MirrorHealthProbe.rank(results)

    suspend fun discoverWorkingDomain(
        preferredDomain: String = "",
        candidates: List<String> = CatalogCredentialsStore.KNOWN_ZLIBRARY_HOSTS
    ): String? = withContext(Dispatchers.IO) {
        val ordered = buildList {
            SafeSourceUrl.normalizeDomainOrNull(preferredDomain)?.let { add(it) }
            candidates.mapNotNull { SafeSourceUrl.normalizeDomainOrNull(it) }.forEach { add(it) }
        }.distinct()

        for (candidate in ordered) {
            val eapiOk = runCatching {
                val info = get("https://$candidate/eapi/info/domains")
                val domainsArr = info.optJSONArray("domains")
                if (domainsArr != null && domainsArr.length() > 0) {
                    for (i in 0 until domainsArr.length()) {
                        val entry = domainsArr.optJSONObject(i)?.optString("domain")
                            ?: domainsArr.optString(i)
                        val normalized = SafeSourceUrl.normalizeDomainOrNull(entry)
                        if (normalized != null) return@runCatching normalized
                    }
                }
                candidate
            }.getOrNull()
            if (eapiOk != null) return@withContext eapiOk

            val htmlOk = runCatching {
                val (finalUrl, html) = getHtml("https://$candidate/")
                val finalHost = URI(finalUrl).host.lowercase(Locale.ROOT)
                if (html.isNotBlank() && !html.contains("Just a moment", ignoreCase = true)) finalHost else null
            }.getOrNull()
            if (htmlOk != null) return@withContext htmlOk
        }
        null
    }

    suspend fun verifySession(domain: String, session: ZLibrarySession): Boolean =
        withContext(Dispatchers.IO) {
            val host = SafeSourceUrl.configuredDomain(domain)
            if (session.host != host) throw IOException("Sesja z innego serwera")
            if (session.hasTokens()) {
                val eapiVerified = runCatching {
                    val profile = get("https://$host/eapi/user/profile", session)
                    profile.optJSONObject("user") != null || profile.optJSONObject("profile") != null
                }.getOrNull()
                if (eapiVerified == true) return@withContext true
            }
            if (session.cookieHeader.isNotBlank()) {
                val (finalUrl, html) = getHtml("https://$host/users/downloads", session)
                val redirectedToLogin = finalUrl.contains("/login", ignoreCase = true) ||
                    html.contains("name=\"password\"", ignoreCase = true)
                if (!redirectedToLogin) return@withContext true
            }
            throw IOException("Brak aktywnej sesji użytkownika")
        }

    fun parseSearch(response: JSONObject, domain: String): List<CatalogBook> {
        SafeSourceUrl.configuredDomain(domain)
        val books = response.optJSONArray("books")
            ?: response.optJSONObject("data")?.optJSONArray("books")
            ?: response.optJSONObject("response")?.optJSONArray("books")
            ?: JSONArray()
        return buildList {
            for (i in 0 until minOf(60, books.length())) {
                val item = books.optJSONObject(i) ?: continue
                val id = item.optString("id")
                val hash = item.optString("hash")
                val ext = item.optString("extension", item.optString("format", ""))
                    .trim().lowercase(Locale.ROOT)
                if (!id.matches(Regex("[0-9]{1,20}")) ||
                    !hash.matches(Regex("[a-zA-Z0-9]{5,64}")) ||
                    ext !in SUPPORTED_FORMATS
                ) continue
                val cover = item.optString("cover").takeIf { url ->
                    SafeSourceUrl.isSafeHttps(url)
                }
                val details = item.optString("href").takeIf { url ->
                    runCatching {
                        SafeSourceUrl.https(url)
                        URI(url).host.equals(domain, ignoreCase = true)
                    }.getOrDefault(false)
                } ?: "https://$domain/book/$id/$hash"
                val fileSize = item.optString("filesizeString").ifBlank {
                    val bytes = item.optLong("filesize", 0L)
                    if (bytes > 0L) formatFileSize(bytes) else ""
                }
                add(
                    CatalogBook(
                        id = "$id:$hash",
                        title = item.optString("title", "Bez tytułu").take(300),
                        author = item.optString("author", "Nieznany autor").take(250),
                        format = ext,
                        language = item.optString("language", "?").ifBlank { "?" },
                        coverUrl = cover,
                        downloadUrl = null,
                        provider = "Z-Library",
                        detailsUrl = details,
                        description = buildZLibraryDescription(fileSize, "Pobieranie dostępne w sesji konta."),
                        fileSize = fileSize
                    )
                )
            }
        }
    }

    /**
     * Parses Z-Library HTML search pages (`/s/<query>`) supporting both `<z-bookcard>`
     * custom elements and classic `<a href="/book/<id>/<hash>">` result cards.
     */
    fun parseHtmlSearch(html: String, domain: String): List<CatalogBook> {
        val host = SafeSourceUrl.configuredDomain(domain)
        val results = mutableListOf<CatalogBook>()
        val seenIds = mutableSetOf<String>()

        // Layout A: <z-bookcard id="12345" ... href="/book/12345/abcde123/..." download="/dl/...">...</z-bookcard>
        val cardRegex = Regex("<z-bookcard\\b([^>]*)>([\\s\\S]*?)</z-bookcard>", RegexOption.IGNORE_CASE)
        for (match in cardRegex.findAll(html)) {
            if (results.size >= 60) break
            val attrs = match.groupValues[1]
            val body = match.groupValues[2]
            val href = extractAttr(attrs, "href")
            val idHash = extractIdAndHash(href) ?: run {
                val idAttr = extractAttr(attrs, "id")
                val hashAttr = extractAttr(attrs, "hash")
                if (idAttr != null && hashAttr != null) idAttr to hashAttr else null
            } ?: continue

            val (id, hash) = idHash
            val combinedId = "$id:$hash"
            if (!seenIds.add(combinedId)) continue

            val ext = (extractAttr(attrs, "extension") ?: extractAttr(attrs, "format") ?: "")
                .trim().lowercase(Locale.ROOT)
            if (ext !in SUPPORTED_FORMATS) continue

            val title = unescapeHtml(
                extractAttr(attrs, "title")
                    ?: extractInnerTagText(body, "div", "title")
                    ?: "Bez tytułu"
            ).take(300)
            val author = unescapeHtml(
                extractAttr(attrs, "author")
                    ?: extractInnerTagText(body, "div", "author")
                    ?: "Nieznany autor"
            ).ifBlank { "Nieznany autor" }.take(250)
            val language = normalizeLanguage(extractAttr(attrs, "language") ?: "?")
            val fileSize = unescapeHtml(extractAttr(attrs, "filesize").orEmpty())
            val cover = resolveHttpsAgainstDomain(
                extractAttr(attrs, "cover") ?: extractImageSrc(body),
                host
            )
            val detailsUrl = resolveHttpsAgainstDomain(href, host) ?: "https://$host/book/$id/$hash"
            val dlAttr = extractAttr(attrs, "download")
            val downloadUrl = if (!dlAttr.isNullOrBlank() && dlAttr.contains("/dl/")) {
                resolveHttpsAgainstDomain(dlAttr, host)
            } else null

            results += CatalogBook(
                id = combinedId,
                title = title,
                author = author,
                format = ext,
                language = language,
                coverUrl = cover,
                downloadUrl = downloadUrl,
                provider = "Z-Library",
                detailsUrl = detailsUrl,
                description = buildZLibraryDescription(fileSize, "Katalog Z-Library (HTML)"),
                fileSize = fileSize
            )
        }

        // Layout B: Classic <a href="/book/<id>/<hash>..."> blocks
        if (results.isEmpty()) {
            val linkRegex = Regex(
                """href=["'](https?://[^"']+)?(/book/([0-9]{1,20})/([a-zA-Z0-9]{5,64})(?:/[^"']*)?)["']""",
                RegexOption.IGNORE_CASE
            )
            val matches = linkRegex.findAll(html).toList()
            matches.forEachIndexed { index, m ->
                if (results.size >= 60) return@forEachIndexed
                val id = m.groupValues[3]
                val hash = m.groupValues[4]
                val combinedId = "$id:$hash"
                if (!seenIds.add(combinedId)) return@forEachIndexed

                val start = maxOf(0, m.range.first - 250)
                val end = minOf(
                    html.length,
                    matches.getOrNull(index + 1)?.range?.first ?: (m.range.last + 1800)
                )
                val chunk = html.substring(start, end)
                val propertyExt = Regex(
                    """class=["'][^"']*property_value[^"']*["'][^>]*>\s*(epub|pdf|fb2|mobi|azw3|azw|txt|cbz)\b""",
                    RegexOption.IGNORE_CASE
                ).find(chunk)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
                val fallbackExt = Regex(
                    """\b(epub|pdf|fb2|mobi|azw3|azw|txt|cbz)\b""",
                    RegexOption.IGNORE_CASE
                ).find(stripTags(chunk))?.groupValues?.get(1)?.lowercase(Locale.ROOT)
                val ext = propertyExt ?: fallbackExt ?: return@forEachIndexed
                if (ext !in SUPPORTED_FORMATS) return@forEachIndexed

                val title = unescapeHtml(
                    Regex("""<h3[^>]*>([\s\S]*?)</h3>""", RegexOption.IGNORE_CASE).find(chunk)
                        ?.groupValues?.get(1)?.let(::stripTags)
                        ?: Regex("""<a[^>]*href=["'][^"']*/book/$id/$hash[^"']*["'][^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
                            .findAll(chunk).map { stripTags(it.groupValues[1]) }.firstOrNull { it.isNotBlank() }
                        ?: "Bez tytułu"
                ).take(300)
                val author = unescapeHtml(
                    Regex("""class=["'][^"']*authors?[^"']*["'][^>]*>([\s\S]*?)</(?:div|a|span)>""", RegexOption.IGNORE_CASE)
                        .find(chunk)?.groupValues?.get(1)?.let(::stripTags)
                        ?: "Nieznany autor"
                ).ifBlank { "Nieznany autor" }.take(250)
                val fileSize = Regex("""\b(\d+(?:[.,]\d+)?\s?(?:KB|MB|GB|B))\b""", RegexOption.IGNORE_CASE)
                    .find(stripTags(chunk))?.groupValues?.get(1).orEmpty()
                val cover = resolveHttpsAgainstDomain(extractImageSrc(chunk), host)
                val detailsUrl = "https://$host${m.groupValues[2]}"
                val dlHref = Regex("""href=["']([^"']*/dl/[^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(chunk)?.groupValues?.get(1)
                val downloadUrl = resolveHttpsAgainstDomain(dlHref, host)

                results += CatalogBook(
                    id = combinedId,
                    title = title,
                    author = author,
                    format = ext,
                    language = "?",
                    coverUrl = cover,
                    downloadUrl = downloadUrl,
                    provider = "Z-Library",
                    detailsUrl = detailsUrl,
                    description = buildZLibraryDescription(fileSize, "Katalog Z-Library (HTML)"),
                    fileSize = fileSize
                )
            }
        }

        return results
    }

    suspend fun search(domain: String, query: String, session: ZLibrarySession?): List<CatalogBook> =
        withContext(Dispatchers.IO) {
            val host = SafeSourceUrl.configuredDomain(domain)
            if (session != null && session.host != host) {
                throw IOException("Sesja przypisana do innej domeny")
            }
            val cleanQuery = query.trim().take(160)
            if (cleanQuery.isBlank()) return@withContext emptyList()

            val eapiResults = runCatching {
                parseSearch(
                    post(
                        "https://$host/eapi/book/search",
                        mapOf("message" to cleanQuery, "page" to "1", "limit" to "30"),
                        session
                    ),
                    host
                )
            }.getOrNull()
            if (!eapiResults.isNullOrEmpty()) return@withContext eapiResults

            val (_, html) = getHtml(
                "https://$host/s/${URLEncoder.encode(cleanQuery, "UTF-8").replace("+", "%20")}",
                session
            )
            parseHtmlSearch(html, host)
        }

    suspend fun searchWithFailover(
        domains: List<String>,
        query: String,
        session: ZLibrarySession? = null
    ): List<CatalogBook> = withContext(Dispatchers.IO) {
        if (session != null) {
            return@withContext search(session.host, query, session)
        }
        val candidates = domains.mapNotNull { SafeSourceUrl.normalizeDomainOrNull(it) }.distinct()
        var lastError: Exception? = null
        for (host in candidates) {
            try {
                val items = search(host, query, null)
                if (items.isNotEmpty()) return@withContext items
            } catch (e: Exception) {
                lastError = e
            }
        }
        if (lastError != null) throw lastError
        emptyList()
    }

    fun parseFile(response: JSONObject): String {
        val link = response.optJSONObject("file")?.optString("downloadLink")
            ?.takeIf { it.isNotBlank() } ?: response.optString("downloadLink")
        if (link.isBlank()) throw IOException("API nie podało linku pobrania. Sprawdź limit konta.")
        SafeSourceUrl.https(link)
        return link
    }

    fun extractDownloadUrlFromBookPage(html: String, domain: String): String? {
        val host = SafeSourceUrl.configuredDomain(domain)
        val match = Regex("""href=["']([^"']*/dl/[^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
            ?: return null
        return resolveHttpsAgainstDomain(match.groupValues[1], host)
    }

    suspend fun resolveZLibraryFile(
        domain: String,
        reference: String,
        session: ZLibrarySession
    ): String = withContext(Dispatchers.IO) {
        val host = SafeSourceUrl.configuredDomain(domain)
        if (session.host != host) throw IOException("Sesja przypisana do innej domeny")
        val parts = reference.split(':')
        if (parts.size != 2 || !parts[0].matches(Regex("[0-9]{1,20}")) ||
            !parts[1].matches(Regex("[a-zA-Z0-9]{5,64}"))
        ) {
            throw IOException("Nieprawidłowy identyfikator id:hash")
        }
        if (session.hasTokens()) {
            val eapiLink = runCatching {
                parseFile(get("https://$host/eapi/book/${parts[0]}/${parts[1]}/file", session))
            }.getOrNull()
            if (eapiLink != null) return@withContext eapiLink
        }
        if (session.cookieHeader.isNotBlank()) {
            val (_, html) = getHtml("https://$host/book/${parts[0]}/${parts[1]}", session)
            val htmlLink = extractDownloadUrlFromBookPage(html, host)
            if (htmlLink != null) return@withContext htmlLink
        }
        throw IOException("Nie udało się pobrać linku z konta Z-Library. Otwórz kartę książki w widoku aplikacji.")
    }

    fun parseAnnaFastResponse(response: JSONObject): String {
        val err = response.optString("error")
        if (err.isNotBlank()) {
            val code = err.lowercase(Locale.ROOT)
            val safe = when {
                "quota" in code || "limit" in code -> "Przekroczony limit pobrań konta"
                "key" in code || "membership" in code || "auth" in code ->
                    "Błędny klucz lub brak uprawnień członkowskich"
                "md5" in code || "not_available" in code -> "Plik jest niedostępny"
                else -> "API odmówiło dostępu"
            }
            throw IOException("Anna’s Archive: $safe")
        }
        val link = response.optString("download_url")
        if (link.isBlank()) throw IOException("API nie zwróciło linku pobrania")
        SafeSourceUrl.https(link)
        return link
    }

    /** Official member fast-download API: requires key and an exact 32-character MD5. */
    suspend fun resolveAnnaFastDownload(
        domain: String,
        md5: String,
        memberKey: String
    ): String = withContext(Dispatchers.IO) {
        val host = SafeSourceUrl.configuredDomain(domain)
        if (!md5.matches(Regex("(?i)[0-9a-f]{32}"))) {
            throw IOException("MD5 powinno zawierać dokładnie 32 znaki")
        }
        if (memberKey.isBlank() || memberKey.length > 1024) {
            throw IOException("Podaj prawidłowy klucz członkowski")
        }
        val url = "https://$host/dyn/api/fast_download.json?md5=" +
            md5.lowercase(Locale.ROOT) + "&key=" + URLEncoder.encode(memberKey, "UTF-8")
        val payload = try {
            get(url)
        } catch (e: IOException) {
            // Never surface a raw URL/exception: the API requires a secret key in its query.
            val code = Regex("HTTP [0-9]{3}").find(e.message.orEmpty())?.value
            throw IOException("Anna’s Archive: " + (code ?: "Błąd połączenia z API"))
        }
        parseAnnaFastResponse(payload)
    }

    private fun extractAttr(attrs: String, name: String): String? {
        val regex = Regex("""\b${Regex.escape(name)}\s*=\s*(?:"([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE)
        val match = regex.find(attrs) ?: return null
        return match.groupValues[1].ifEmpty { match.groupValues[2] }.takeIf { it.isNotBlank() }
    }

    private fun extractInnerTagText(html: String, tag: String, classHint: String): String? {
        val regex = Regex(
            """<$tag\b[^>]*class=["'][^"']*${Regex.escape(classHint)}[^"']*["'][^>]*>([\s\S]*?)</$tag>""",
            RegexOption.IGNORE_CASE
        )
        return regex.find(html)?.groupValues?.get(1)?.let(::stripTags)?.takeIf { it.isNotBlank() }
    }

    private fun extractImageSrc(html: String): String? =
        Regex("""<img\b[^>]+(?:data-src|src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)

    private fun extractIdAndHash(href: String?): Pair<String, String>? {
        if (href.isNullOrBlank()) return null
        val m = Regex("""/book/([0-9]{1,20})/([a-zA-Z0-9]{5,64})""").find(href) ?: return null
        return m.groupValues[1] to m.groupValues[2]
    }

    private fun resolveHttpsAgainstDomain(raw: String?, domain: String): String? {
        if (raw.isNullOrBlank()) return null
        val resolved = runCatching {
            URI("https://$domain/").resolve(raw.trim()).toString()
        }.getOrNull() ?: return null
        return resolved.takeIf { SafeSourceUrl.isSafeHttps(it) }
    }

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

    private fun normalizeLanguage(raw: String): String {
        val clean = raw.trim().lowercase(Locale.ROOT)
        return when {
            clean == "polish" || clean == "polski" -> "pl"
            clean == "english" || clean == "angielski" -> "en"
            clean == "german" || clean == "deutsch" -> "de"
            clean == "french" || clean == "français" -> "fr"
            clean == "spanish" || clean == "español" -> "es"
            clean.length in 2..3 && clean.all { it.isLetter() } -> clean
            else -> "?"
        }
    }

    private fun formatFileSize(bytes: Long): String = when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> "${bytes / 1024L} KB"
        else -> "$bytes B"
    }

    private fun buildZLibraryDescription(fileSize: String, fallback: String): String =
        if (fileSize.isNotBlank()) "$fileSize · $fallback" else fallback
}
