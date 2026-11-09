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
    val provider: String,
    val detailsUrl: String? = null,
    val description: String = ""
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


    // Wolne Lektury do not offer a server-side keyword filter for /api/books/.
    // Cache the bounded public index for this app session and filter titles/authors locally.
    @Volatile private var wolneIndex: JSONArray? = null

    private fun getArray(url: String, limit: Int = 8_000_000): JSONArray {
        val connection = connection(url)
        return try {
            if (connection.responseCode !in 200..299) throw IOException("HTTP " + connection.responseCode)
            JSONArray(readLimitedText(connection, limit))
        } finally { connection.disconnect() }
    }

    suspend fun searchWolneLektury(query: String): List<CatalogBook> = withContext(Dispatchers.IO) {
        val index = wolneIndex ?: getArray("https://wolnelektury.pl/api/books/?format=json").also {
            wolneIndex = it
        }
        val needle = query.trim().lowercase(java.util.Locale.forLanguageTag("pl"))
        if (needle.length < 2) return@withContext emptyList()
        val candidates = buildList {
            for (i in 0 until index.length()) {
                val entry = index.optJSONObject(i) ?: continue
                val text = entry.optString("title") + " " + entry.optString("author")
                if (text.lowercase(java.util.Locale.forLanguageTag("pl")).contains(needle)) {
                    add(entry)
                    if (size >= 16) break
                }
            }
        }
        candidates.mapNotNull { entry ->
            val slug = entry.optString("slug")
            if (!slug.matches(Regex("[a-zA-Z0-9-]{1,160}"))) return@mapNotNull null
            val details = runCatching {
                getJson("https://wolnelektury.pl/api/books/" + slug + "/?format=json")
            }.getOrNull()
            val epub = details?.optString("epub")?.takeIf { it.startsWith("https://") }
            val pdf = details?.optString("pdf")?.takeIf { it.startsWith("https://") }
            CatalogBook(
                slug, entry.optString("title", "Bez tytułu"), entry.optString("author", "Nieznany autor"),
                if (epub != null) "epub" else "pdf", "pl",
                entry.optString("simple_thumb").takeIf { it.startsWith("https://") },
                epub ?: pdf, "Wolne Lektury",
                entry.optString("url").takeIf { it.startsWith("https://") }
            )
        }
    }

    /** Open Library is a metadata catalog: a listing does NOT imply a freely downloadable EPUB. */
    suspend fun searchOpenLibrary(query: String): List<CatalogBook> = withContext(Dispatchers.IO) {
        val url = "https://openlibrary.org/search.json?q=" +
            URLEncoder.encode(query.trim(), "UTF-8") +
            "&limit=30&fields=key,title,author_name,cover_i,language,ebook_access"
        val docs = getJson(url).optJSONArray("docs") ?: JSONArray()
        buildList {
            for (i in 0 until docs.length()) {
                val book = docs.optJSONObject(i) ?: continue
                val key = book.optString("key")
                if (!key.matches(Regex("/works/OL[0-9]+W"))) continue
                val coverId = book.optLong("cover_i", 0L)
                add(CatalogBook(
                    key, book.optString("title", "Bez tytułu"),
                    book.optJSONArray("author_name")?.optString(0) ?: "Nieznany autor",
                    "epub", book.optJSONArray("language")?.optString(0) ?: "?",
                    if (coverId > 0L) "https://covers.openlibrary.org/b/id/" + coverId + "-M.jpg" else null,
                    null, "Open Library",
                    "https://openlibrary.org" + key,
                    "Katalog metadanych. Pobieranie zależy od licencji i dostępności wydania."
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
