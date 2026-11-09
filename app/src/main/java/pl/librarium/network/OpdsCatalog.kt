package pl.librarium.network

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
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
    suspend fun search(template: String, query: String): List<CatalogBook> = withContext(Dispatchers.IO) {
        val raw = template.trim()
        if (!raw.contains("{searchTerms}") || raw.length > 1600)
            throw IOException("Podaj adres wyszukiwania OPDS zawierający {searchTerms}")
        if (raw.count { it == '{' } != 1 || raw.count { it == '}' } != 1)
            throw IOException("Nieobsługiwany szablon wyszukiwania")
        val url = raw.replace("{searchTerms}", URLEncoder.encode(query.trim(), "UTF-8"))
        SafeSourceUrl.https(url)
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 12_000
        connection.readTimeout = 22_000
        connection.setRequestProperty("Accept", "application/atom+xml")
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
            parse(xml.toString(), url)
        } finally { connection.disconnect() }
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
