package pl.librarium.network

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.json.JSONObject
import org.json.JSONArray
import java.io.IOException
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder

/**
 * Read-only public OPDS 1.2 acquisition feeds. User supplies the catalog's
 * OpenSearch URL template containing {searchTerms}; no credentials or scraping.
 */
class OpdsCatalog {
    suspend fun search(template: String, query: String,
                       username: String = "", password: String = ""): List<CatalogBook> =
        withContext(Dispatchers.IO) {
        if (username.contains(':') || username.contains('\n') || username.contains('\r') ||
            username.length > 200 || password.length > 1024)
            throw IOException("Błędne dane uwierzytelniające OPDS")
        val raw = template.trim()
        if (!(raw.contains("{searchTerms}") || raw.contains("{?query}")) || raw.length > 1600)
            throw IOException("Podaj szablon wyszukiwania OPDS {searchTerms} lub {?query}")
        if (raw.count { it == '{' } != 1 || raw.count { it == '}' } != 1)
            throw IOException("Nieobsługiwany szablon wyszukiwania")
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = raw.replace("{searchTerms}", encoded).replace("{?query}", "?query=" + encoded)
        SafeSourceUrl.https(url)
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 12_000
        connection.readTimeout = 22_000
        connection.setRequestProperty("Accept", "application/opds+json, application/atom+xml")
        if (username.isNotBlank()) {
            val bytes = (username + ":" + password).toByteArray(Charsets.UTF_8)
            val basic = java.util.Base64.getEncoder().encodeToString(bytes)
            bytes.fill(0)
            connection.setRequestProperty("Authorization", "Basic " + basic)
        }
        try {
            if (connection.responseCode !in 200..299)
                throw IOException("Katalog OPDS: HTTP " + connection.responseCode)
            val xml = StringBuilder()
            connection.inputStream.bufferedReader().use { reader ->
                val buffer = CharArray(8192)
                while (true) {
                    val read = reader.read(buffer)
                    if (read < 0) break
                    if (xml.length + read > 2_500_000) throw IOException("Katalog OPDS jest za duży")
                    xml.append(buffer, 0, read)
                }
            }
            if (xml.trimStart().startsWith("{")) parseJson(xml.toString(), url)
            else parse(xml.toString(), url)
        } finally { connection.disconnect() }
    }

    /** OPDS 2.0 public acquisition publications, following the JSON catalog shape. */
    fun parseJson(body: String, baseUrl: String): List<CatalogBook> {
        SafeSourceUrl.https(baseUrl)
        val root = JSONObject(body)
        val publications = root.optJSONArray("publications") ?: return emptyList()
        return buildList {
            for (i in 0 until minOf(60, publications.length())) {
                val book = publications.optJSONObject(i) ?: continue
                val metadata = book.optJSONObject("metadata") ?: continue
                val title = metadata.optString("title").take(300)
                if (title.isBlank()) continue
                val authors = metadata.optJSONArray("author")
                val author = authors?.optJSONObject(0)?.optString("name")
                    ?: authors?.optString(0)
                    ?: metadata.optString("author")
                val links = book.optJSONArray("links") ?: JSONArray()
                var epub: String? = null
                var pdf: String? = null
                for (j in 0 until links.length()) {
                    val link = links.optJSONObject(j) ?: continue
                    val rel = link.optString("rel")
                    if (!rel.contains("acquisition")) continue
                    val resolved = runCatching {
                        val url = URI(baseUrl).resolve(link.optString("href")).toString()
                        SafeSourceUrl.https(url)
                        url
                    }.getOrNull() ?: continue
                    when (link.optString("type").substringBefore(';').trim().lowercase()) {
                        "application/epub+zip" -> epub = resolved
                        "application/pdf" -> pdf = resolved
                    }
                }
                if (epub == null && pdf == null) continue
                val images = book.optJSONArray("images")
                val image = images?.optJSONObject(0)?.optString("href")?.let { link ->
                    runCatching {
                        val url = URI(baseUrl).resolve(link).toString()
                        SafeSourceUrl.https(url)
                        url
                    }.getOrNull()
                }
                add(CatalogBook(
                    metadata.optString("identifier").ifBlank { title + "-" + i },
                    title, author?.takeIf { it.isNotBlank() } ?: "Nieznany autor",
                    if (epub != null) "epub" else "pdf",
                    metadata.optString("language", "?"), image, epub ?: pdf, "OPDS 2.0",
                    description = metadata.optString("description").take(500)
                ))
            }
        }
    }

    fun parse(xml: String, baseUrl: String): List<CatalogBook> {
        SafeSourceUrl.https(baseUrl)
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        val results = mutableListOf<CatalogBook>()
        var inEntry = false
        var inAuthor = false
        var title = ""
        var author = ""
        var id = ""
        var description = ""
        var cover: String? = null
        var epub: String? = null
        var pdf: String? = null

        fun external(href: String?): String? = runCatching {
            val url = URI(baseUrl).resolve(href.orEmpty()).toString()
            SafeSourceUrl.https(url)
            url
        }.getOrNull()

        while (parser.eventType != XmlPullParser.END_DOCUMENT && results.size < 60) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "entry" -> {
                        inEntry = true
                        title = ""; author = ""; id = ""; description = ""
                        cover = null; epub = null; pdf = null
                    }
                    "author" -> if (inEntry) inAuthor = true
                    "name" -> if (inEntry && inAuthor) author = parser.nextText().take(220)
                    "title" -> if (inEntry) title = parser.nextText().take(300)
                    "id" -> if (inEntry) id = parser.nextText().take(500)
                    "summary" -> if (inEntry) description = parser.nextText().take(500)
                    "link" -> if (inEntry) {
                        val rel = parser.getAttributeValue(null, "rel").orEmpty()
                        val type = parser.getAttributeValue(null, "type").orEmpty().lowercase()
                        val url = external(parser.getAttributeValue(null, "href"))
                        if (url != null) {
                            if (rel.contains("image", ignoreCase = true) && cover == null) cover = url
                            if (rel.startsWith("http://opds-spec.org/acquisition")) {
                                if (type.startsWith("application/epub+zip")) epub = url
                                if (type.startsWith("application/pdf")) pdf = url
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "author" -> inAuthor = false
                    "entry" -> {
                        if (inEntry && title.isNotBlank() && (epub != null || pdf != null)) {
                            results += CatalogBook(
                                id.ifBlank { title + "-" + results.size },
                                title, author.ifBlank { "Nieznany autor" },
                                if (epub != null) "epub" else "pdf",
                                "?", cover, epub ?: pdf, "OPDS", description = description
                            )
                        }
                        inEntry = false
                        inAuthor = false
                    }
                }
            }
            parser.next()
        }
        return results
    }
}
