package pl.librarium.network

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ShadowCatalogClientTest {
    private val client = ShadowCatalogClient()

    @Test
    fun parsesZLibrarySearchOnlyForImportableBooksAndCorrectIdHash() {
        val body = JSONObject(
            """{"success":1,"books":[
            {"id":12345,"hash":"abcd1234","title":"Public Domain Novel",
             "author":"An Author","extension":"epub","language":"en","filesizeString":"1.2 MB"},
            {"id":12346,"hash":"abcd5678","title":"Another Work",
             "author":"Author Two","extension":"pdf","language":"pl"},
            {"id":12347,"title":"Missing hash","extension":"epub"},
            {"id":12348,"hash":"abcdef12","title":"Mobi Edition","extension":"mobi"},
            {"id":12349,"hash":"abcdef34","title":"FB2 Edition","extension":"fb2"},
            {"id":12350,"hash":"abcdef56","title":"Unsupported Archive","extension":"rar"}
        ]}"""
        )
        val books = client.parseSearch(body, "z-library.ec")
        assertEquals(4, books.size)
        assertEquals("12345:abcd1234", books[0].id)
        assertEquals("epub", books[0].format)
        assertEquals("1.2 MB", books[0].fileSize)
        assertNull(books[0].downloadUrl)
        assertEquals("pdf", books[1].format)
        assertEquals("mobi", books[2].format)
        assertEquals("fb2", books[3].format)
    }

    @Test
    fun parsesLoginCookieSessionsAndValidatesTokenPairs() {
        val login = JSONObject("""{"success":1,"user":{"id":123,"remix_userkey":"abcdef1234567890"}}""")
        val auth = client.parseLogin("z-library.ec", login)
        assertEquals("123", auth.userId)
        assertEquals("abcdef1234567890", auth.userKey)
        assertEquals("z-library.ec", auth.host)
        assertTrue(auth.effectiveCookieHeader().contains("remix_userid=123"))
        assertTrue(auth.effectiveCookieHeader().contains("remix_userkey=abcdef1234567890"))

        val fromCookies = client.sessionFromCookies(
            "z-lib.gs",
            "selectedSiteMode=books; remix_userid=456789; remix_userkey=tokEn_12345678"
        )
        assertEquals("z-lib.gs", fromCookies.host)
        assertEquals("456789", fromCookies.userId)
        assertEquals("tokEn_12345678", fromCookies.userKey)
        assertTrue(fromCookies.hasTokens())
        assertTrue(fromCookies.hasAuth())

        assertFails { client.session("z-library.ec", "not-a-number", "abcdef1234567890") }
        assertFails { client.session("z-library.ec", "123", "invalid key with spaces") }
        assertFails { client.sessionFromCookies("z-lib.gs", "   ") }
    }

    @Test
    fun parsesSeparateZLibraryFileEndpointAndRejectsUnsafeLinks() {
        assertEquals(
            "https://files.example.org/book.epub",
            client.parseFile(JSONObject("""{"success":1,"file":{"downloadLink":"https://files.example.org/book.epub"}}"""))
        )
        assertFails { client.parseFile(JSONObject("""{"file":{"downloadLink":"http://localhost/private"}}""")) }
        assertFails { client.parseFile(JSONObject("""{"success":1,"file":{}}""")) }

        val bookPageHtml = """
            <html><body>
              <a class="btn dlButton" href="/dl/12345/abcd1234">Download EPUB</a>
            </body></html>
        """.trimIndent()
        assertEquals(
            "https://z-lib.gs/dl/12345/abcd1234",
            client.extractDownloadUrlFromBookPage(bookPageHtml, "z-lib.gs")
        )
    }

    @Test
    fun parsesZLibraryHtmlSearchFallbackForBookCardsAndClassicLinks() {
        val bookCardHtml = """
            <html><body>
              <z-bookcard id="778899" href="/book/778899/hash9988/solaris.html"
                  title="Solaris &amp; Bajki robotów" author="Stanisław Lem"
                  language="polish" extension="epub" filesize="2.4 MB"
                  cover="https://covers.example.org/solaris.jpg"
                  download="/dl/778899/hash9988">
              </z-bookcard>
              <z-bookcard id="778900" href="/book/778900/hash1122/comic.html"
                  title="Thorgal" author="Grzegorz Rosiński"
                  language="pl" extension="cbz" filesize="18.0 MB"
                  cover="http://localhost/bad-cover.jpg">
              </z-bookcard>
            </body></html>
        """.trimIndent()

        val cards = client.parseHtmlSearch(bookCardHtml, "z-lib.gs")
        assertEquals(2, cards.size)
        assertEquals("778899:hash9988", cards[0].id)
        assertEquals("Solaris & Bajki robotów", cards[0].title)
        assertEquals("Stanisław Lem", cards[0].author)
        assertEquals("pl", cards[0].language)
        assertEquals("epub", cards[0].format)
        assertEquals("2.4 MB", cards[0].fileSize)
        assertEquals("https://covers.example.org/solaris.jpg", cards[0].coverUrl)
        assertEquals("https://z-lib.gs/dl/778899/hash9988", cards[0].downloadUrl)
        assertEquals("https://z-lib.gs/book/778899/hash9988/solaris.html", cards[0].detailsUrl)

        assertEquals("cbz", cards[1].format)
        assertNull(cards[1].coverUrl)

        val classicHtml = """
            <div class="resItemBox">
              <h3><a href="/book/554433/abcde55">Quo Vadis</a></h3>
              <div class="authors"><a href="/author/sienkiewicz">Henryk Sienkiewicz</a></div>
              <div class="property_value">azw3</div>
              <span>1.8 MB</span>
            </div>
        """.trimIndent()
        val classic = client.parseHtmlSearch(classicHtml, "z-library.sk")
        assertEquals(1, classic.size)
        assertEquals("554433:abcde55", classic[0].id)
        assertEquals("Quo Vadis", classic[0].title)
        assertEquals("Henryk Sienkiewicz", classic[0].author)
        assertEquals("azw3", classic[0].format)
        assertEquals("1.8 MB", classic[0].fileSize)
    }

    @Test
    fun parsesAnnaMemberApiAndRejectsErrorAndNonHttps() {
        assertEquals(
            "https://cdn.example.org/file.epub",
            client.parseAnnaFastResponse(JSONObject("""{"download_url":"https://cdn.example.org/file.epub"}"""))
        )
        assertFails { client.parseAnnaFastResponse(JSONObject("""{"error":"quota_exceeded","download_url":null}""")) }
        assertFails { client.parseAnnaFastResponse(JSONObject("""{"download_url":"http://127.0.0.1/file.epub"}""")) }
        assertFails { client.parseAnnaFastResponse(JSONObject("""{"download_url":null}""")) }
    }

    @Test
    fun resolvesDownloadExtensionsAndWebViewHelpers() {
        assertEquals(
            "fb2.zip",
            RemoteCatalog.resolveExtension(
                "https://cdn.example.org/download?id=1",
                "attachment; filename=\"lalka.fb2.zip\"",
                "application/octet-stream",
                "epub"
            )
        )
        assertEquals(
            "azw3",
            RemoteCatalog.resolveExtension(
                "https://cdn.example.org/files/book.azw3?token=xyz",
                null,
                null,
                "epub"
            )
        )
        assertTrue(InAppCatalogHelpers.isDownloadableEbookUrl("https://cdn.example.org/book.fb2.zip?t=1"))
        assertTrue(
            InAppCatalogHelpers.isDownloadableEbookRequest(
                "https://cdn.example.org/dl/123",
                "attachment; filename=\"test.mobi\"",
                "application/octet-stream"
            )
        )
        assertFalse(InAppCatalogHelpers.isDownloadableEbookUrl("https://annas-archive.org/md5/0123456789abcdef0123456789abcdef"))

        val captured = InAppCatalogHelpers.parseZLibrarySessionFromCookies(
            "remix_userid=112233; remix_userkey=keyValue9999",
            "https://z-lib.gs/users/downloads"
        )
        assertNotNull(captured)
        assertEquals("z-lib.gs", captured?.host)
    }

    @Test
    fun unifiedBookSearchPrioritizesDownloadableEpubAndPreservesProviders() {
        val books = listOf(
            CatalogBook("1", "Diuna", "Frank Herbert", "epub", "pl", null, null, "Open Library"),
            CatalogBook("2", "Diuna", "Frank Herbert", "pdf", "pl", null, "https://cdn.example.org/diuna.pdf", "Gutenberg"),
            CatalogBook("3", "Diuna", "Frank Herbert", "epub", "pl", null, "https://cdn.example.org/diuna.epub", "Wolne Lektury"),
            CatalogBook("abcdef0123456789abcdef0123456789", "Diuna", "Frank Herbert", "epub", "pl", null, null, "Anna’s Archive"),
            CatalogBook("99", "Diuna: Kroniki", "Frank Herbert", "epub", "pl", null, "https://cdn.example.org/kroniki.epub", "OPDS")
        )

        val ranked = UnifiedBookSearch.rank(books, "diuna")
        assertEquals(5, ranked.size)
        assertEquals("Wolne Lektury", ranked[0].provider)
        assertEquals("epub", ranked[0].format)
        assertEquals("OPDS", ranked[1].provider)
        assertEquals("epub", ranked[1].format)
        assertEquals("Gutenberg", ranked[2].provider)
        assertEquals("pdf", ranked[2].format)
        assertEquals("Anna’s Archive", ranked[3].provider)
        assertEquals("Open Library", ranked[4].provider)
    }

    private fun assertFails(action: () -> Unit) {
        try {
            action()
            fail("Expected IOException for invalid response or input")
        } catch (_: IOException) {
        }
    }
}
