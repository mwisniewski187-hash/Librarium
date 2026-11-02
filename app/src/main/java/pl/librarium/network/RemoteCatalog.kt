package pl.librarium.network

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

/** Online data is untrusted; all URLs are required to use HTTPS. */
data class CatalogBook(
    val id: String,
    val title: String,
    val author: String,
    val format: String,
    val language: String,
    val coverUrl: String?,
    val downloadUrl: String?,
    val provider: String
)

class RemoteCatalog(private val context: Context) {
    private fun connection(url: String): HttpURLConnection {
        SafeSourceUrl.https(url)
        val parsed = URL(url)
        return (parsed.openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 22_000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "Librarium/0.6 Android")
            setRequestProperty("Accept", "application/json")
        }
    }

    private fun getJson(url: String): JSONObject {
        val c = connection(url)
        try {
            if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
            return JSONObject(readLimitedText(c, 3_000_000))
        } finally { c.disconnect() }
    }

    private fun readLimitedText(c: HttpURLConnection, maxChars: Int): String {
        c.inputStream.bufferedReader().use { reader ->
            val buffer = CharArray(8192)
            val output = StringBuilder()
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                if (output.length + count > maxChars) throw IOException("Odpowiedź katalogu jest zbyt duża")
                output.append(buffer, 0, count)
            }
            return output.toString()
        }
    }

    suspend fun searchGutenberg(query: String): List<CatalogBook> = withContext(Dispatchers.IO) {
        val url = "https://gutendex.com/books/?search=" + URLEncoder.encode(query.trim(), "UTF-8")
        val json = getJson(url)
        val results = json.optJSONArray("results") ?: JSONArray()
        buildList {
            for (i in 0 until results.length()) {
                val b = results.optJSONObject(i) ?: continue
                val formats = b.optJSONObject("formats") ?: continue
                val keys = formats.keys().asSequence().toList()
                val epubKey = keys.firstOrNull { it.startsWith("application/epub+zip") }
                val pdfKey = keys.firstOrNull { it.startsWith("application/pdf") }
                val key = epubKey ?: pdfKey ?: continue
                val link = formats.optString(key)
                val author = b.optJSONArray("authors")?.optJSONObject(0)?.optString("name") ?: "Nieznany autor"
                add(CatalogBook(
                    b.optString("id"), b.optString("title", "Bez tytułu"), author,
                    if (epubKey != null) "epub" else "pdf",
                    b.optJSONArray("languages")?.optString(0) ?: "?",
                    formats.optString("image/jpeg").takeIf { it.startsWith("https://") },
                    link.takeIf { it.startsWith("https://") }, "Project Gutenberg"
                ))
            }
        }
    }

    /**
     * Experimental adapter only. Z-Library EAPI is unofficial and may stop working at any time.
     * A domain must be entered by the user. No credentials or scraping/circumvention involved.
     * Download links are displayed only if the server explicitly exposes an HTTPS link.
     */
    suspend fun searchZLibrary(domain: String, query: String): List<CatalogBook> = withContext(Dispatchers.IO) {
        val host = SafeSourceUrl.configuredDomain(domain)
        val conn = connection("https://$host/eapi/book/search")
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            val form = "message=${URLEncoder.encode(query.trim(), "UTF-8")}&page=1&limit=30"
            conn.outputStream.use { it.write(form.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) throw IOException("Z-Library: HTTP ${conn.responseCode}")
            val response = JSONObject(readLimitedText(conn, 3_000_000))
            if (response.optBoolean("error")) throw IOException(response.optString("message", "Błąd dostawcy"))
            val books = response.optJSONArray("books")
                ?: response.optJSONObject("data")?.optJSONArray("books")
                ?: response.optJSONObject("response")?.optJSONArray("books")
                ?: response.optJSONArray("data") ?: JSONArray()
            buildList {
                for (i in 0 until books.length()) {
                    val b = books.optJSONObject(i) ?: continue
                    val author = b.optString("author", b.optString("authors", "Nieznany autor"))
                    val ext = b.optString("extension", b.optString("format", "epub")).lowercase()
                    val direct = listOf("downloadUrl", "download_url", "downloadLink").asSequence()
                        .mapNotNull { b.optString(it).takeIf { s -> s.startsWith("https://") } }.firstOrNull()
                    add(CatalogBook(
                        b.optString("id", i.toString()),
                        b.optString("title", "Bez tytułu"), author, ext,
                        b.optString("language", "?"), b.optString("cover").takeIf { it.startsWith("https://") },
                        direct, "Z-Library (eksperymentalnie)"
                    ))
                }
            }
        } finally { conn.disconnect() }
    }

    suspend fun download(book: CatalogBook, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val link = book.downloadUrl ?: throw IOException("Dostawca nie udostępnia bezpośredniego linku")
        if (book.format !in listOf("epub", "pdf")) throw IOException("Format ${book.format} nie jest obsługiwany")
        var currentUrl = link
        var active = connection(currentUrl)
        val temporary = File(context.cacheDir, "download-${UUID.randomUUID()}.${book.format}")
        try {
            for (step in 0..4) {
                val code = active.responseCode
                if (code !in listOf(301, 302, 303, 307, 308)) break
                if (step == 4) throw IOException("Zbyt wiele przekierowań")
                val location = active.getHeaderField("Location") ?: throw IOException("Przekierowanie bez adresu")
                currentUrl = URL(URL(currentUrl), location).toString()
                active.disconnect()
                active = connection(currentUrl)
            }
            if (active.responseCode !in 200..299) throw IOException("Pobieranie: HTTP ${active.responseCode}")
            val length = active.contentLengthLong
            if (length > 150L * 1024L * 1024L) throw IOException("Plik przekracza 150 MB")
            active.inputStream.use { input ->
                temporary.outputStream().use { out ->
                    val buffer = ByteArray(16 * 1024)
                    var copied = 0L
                    while (true) {
                        val bytes = input.read(buffer)
                        if (bytes == -1) break
                        copied += bytes
                        if (copied > 150L * 1024L * 1024L) throw IOException("Plik przekracza 150 MB")
                        out.write(buffer, 0, bytes)
                        if (length > 0) onProgress((copied.toFloat() / length).coerceIn(0f, 1f))
                    }
                }
            }
            onProgress(1f)
            temporary
        } catch (e: Exception) {
            temporary.delete()
            throw e
        } finally { active.disconnect() }
    }
}
