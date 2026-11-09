package pl.librarium.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ZLibrarySession(val host: String, val userId: String, val userKey: String)

/** Credentials and session objects are intentionally ephemeral and never persisted. */
class ShadowCatalogClient {
    private fun connect(url: String, session: ZLibrarySession? = null): HttpURLConnection {
        SafeSourceUrl.https(url)
        if (session != null && !url.startsWith("https://" + session.host + "/eapi/"))
            throw IOException("Sesja może być używana tylko na właściwym serwerze")
        return (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 12000
            readTimeout = 25000
            useCaches = false
            setRequestProperty("User-Agent", "Librarium/0.23 Android")
            setRequestProperty("Accept", "application/json")
            if (session != null) {
                setRequestProperty("remix-userid", session.userId)
                setRequestProperty("remix-userkey", session.userKey)
                setRequestProperty("Cookie", "remix_userid=" + session.userId +
                    "; remix_userkey=" + session.userKey)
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
            })
        val result = conn.inputStream.bufferedReader().use { input ->
            buildString {
                val buffer = CharArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (length + n > 3_000_000) throw IOException("Odpowiedź API jest zbyt duża")
                    append(buffer, 0, n)
                }
            }
        }
        val obj = try { JSONObject(result) } catch (_: Exception) {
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
        try { return json(c) } finally { c.disconnect() }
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
        } finally { c.disconnect() }
    }

    fun session(domain: String, userId: String, userKey: String): ZLibrarySession {
        val host = SafeSourceUrl.configuredDomain(domain)
        if (!userId.matches(Regex("[0-9]{1,32}")) ||
            !userKey.matches(Regex("[A-Za-z0-9_-]{8,512}")))
            throw IOException("Wprowadź poprawne remix_userid i remix_userkey")
        return ZLibrarySession(host, userId, userKey)
    }

    fun parseLogin(domain: String, response: JSONObject): ZLibrarySession {
        val user = response.optJSONObject("user") ?: throw IOException("Brak profilu sesji")
        return session(domain,
            user.optString("id").ifBlank { user.optString("remix_userid") },
            user.optString("remix_userkey"))
    }

    suspend fun login(domain: String, email: String, password: String): ZLibrarySession =
        withContext(Dispatchers.IO) {
            val host = SafeSourceUrl.configuredDomain(domain)
            if (!email.contains("@") || email.length > 254 || password.isBlank())
                throw IOException("Wpisz adres e-mail i hasło")
            parseLogin(host, post("https://" + host + "/eapi/user/login",
                mapOf("email" to email.trim(), "password" to password)))
        }

    suspend fun diagnostics(domain: String): String = withContext(Dispatchers.IO) {
        val host = SafeSourceUrl.configuredDomain(domain)
        val info = get("https://" + host + "/eapi/info/domains")
        if (info.length() == 0) throw IOException("Pusta odpowiedź EAPI")
        "EAPI: prawidłowy JSON serwera " + host
    }

    suspend fun verifySession(domain: String, session: ZLibrarySession): Boolean =
        withContext(Dispatchers.IO) {
            val host = SafeSourceUrl.configuredDomain(domain)
            if (session.host != host) throw IOException("Sesja z innego serwera")
            val profile = get("https://" + host + "/eapi/user/profile", session)
            if (profile.optJSONObject("user") == null &&
                profile.optJSONObject("profile") == null)
                throw IOException("Brak profilu użytkownika w odpowiedzi EAPI")
            true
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
                val ext = item.optString("extension", item.optString("format", "")).lowercase()
                if (!id.matches(Regex("[0-9]{1,20}")) ||
                    !hash.matches(Regex("[a-zA-Z0-9]{5,64}")) ||
                    ext !in listOf("epub", "pdf")) continue
                val cover = item.optString("cover").takeIf { url ->
                    runCatching { SafeSourceUrl.https(url) }.isSuccess
                }
                val details = item.optString("href").takeIf { url ->
                    runCatching {
                        SafeSourceUrl.https(url)
                        java.net.URI(url).host.equals(domain, ignoreCase = true)
                    }.getOrDefault(false)
                }
                add(CatalogBook(
                    id + ":" + hash, item.optString("title", "Bez tytułu").take(300),
                    item.optString("author", "Nieznany autor").take(250),
                    ext, item.optString("language", "?"), cover, null, "Z-Library",
                    detailsUrl = details,
                    description = "Pobieranie dostępne dla aktywnej sesji z odpowiednimi uprawnieniami."
                ))
            }
        }
    }

    suspend fun search(domain: String, query: String, session: ZLibrarySession?): List<CatalogBook> =
        withContext(Dispatchers.IO) {
            val host = SafeSourceUrl.configuredDomain(domain)
            if (session != null && session.host != host)
                throw IOException("Sesja przypisana do innej domeny")
            parseSearch(post("https://" + host + "/eapi/book/search",
                mapOf("message" to query.trim().take(160), "page" to "1", "limit" to "30"), session),
                host)
        }

    fun parseFile(response: JSONObject): String {
        val link = response.optJSONObject("file")?.optString("downloadLink")
            ?.takeIf { it.isNotBlank() } ?: response.optString("downloadLink")
        if (link.isBlank()) throw IOException("API nie podało linku pobrania. Sprawdź limit konta.")
        SafeSourceUrl.https(link)
        return link
    }

    suspend fun resolveZLibraryFile(
        domain: String, reference: String, session: ZLibrarySession
    ): String = withContext(Dispatchers.IO) {
        val host = SafeSourceUrl.configuredDomain(domain)
        if (session.host != host) throw IOException("Sesja przypisana do innej domeny")
        val parts = reference.split(':')
        if (parts.size != 2 || !parts[0].matches(Regex("[0-9]{1,20}")) ||
            !parts[1].matches(Regex("[a-zA-Z0-9]{5,64}")))
            throw IOException("Nieprawidłowy identyfikator id:hash")
        parseFile(get("https://" + host + "/eapi/book/" +
            parts[0] + "/" + parts[1] + "/file", session))
    }

    fun parseAnnaFastResponse(response: JSONObject): String {
        val err = response.optString("error")
        if (err.isNotBlank()) {
            val code = err.lowercase()
            val safe = when {
                "quota" in code || "limit" in code -> "Przekroczony limit pobrań konta"
                "key" in code || "membership" in code || "auth" in code ->
                    "Błędny klucz lub brak uprawnień członkowskich"
                "md5" in code || "not_available" in code -> "Plik jest niedostępny"
                else -> "API odmówiło dostępu"
            }
            throw IOException("Anna’s Archive: " + safe)
        }
        val link = response.optString("download_url")
        if (link.isBlank()) throw IOException("API nie zwróciło linku pobrania")
        SafeSourceUrl.https(link)
        return link
    }

    /** Official member fast-download API: requires key and an exact 32-character MD5. */
    suspend fun resolveAnnaFastDownload(
        domain: String, md5: String, memberKey: String
    ): String = withContext(Dispatchers.IO) {
        val host = SafeSourceUrl.configuredDomain(domain)
        if (!md5.matches(Regex("(?i)[0-9a-f]{32}")))
            throw IOException("MD5 powinno zawierać dokładnie 32 znaki")
        if (memberKey.isBlank() || memberKey.length > 1024)
            throw IOException("Podaj prawidłowy klucz członkowski")
        val url = "https://" + host + "/dyn/api/fast_download.json?md5=" +
            md5.lowercase() + "&key=" + URLEncoder.encode(memberKey, "UTF-8")
        val payload = try { get(url) } catch (e: IOException) {
            // Never surface a raw URL/exception: the API requires a secret key in its query.
            val code = Regex("HTTP [0-9]{3}").find(e.message.orEmpty())?.value
            throw IOException("Anna’s Archive: " + (code ?: "Błąd połączenia z API"))
        }
        parseAnnaFastResponse(payload)
    }
}
