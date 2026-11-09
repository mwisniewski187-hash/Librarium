package pl.librarium.network

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ShadowCatalogClientTest {
    private val client = ShadowCatalogClient()

    @Test fun parsesZLibrarySearchOnlyForImportableBooksAndCorrectIdHash() {
        val body = JSONObject("""{"success":1,"books":[
            {"id":12345,"hash":"abcd1234","title":"Public Domain Novel",
             "author":"An Author","extension":"epub","language":"en"},
            {"id":12346,"hash":"abcd5678","title":"Another Work",
             "author":"Author Two","extension":"pdf","language":"pl"},
            {"id":12347,"title":"Missing hash","extension":"epub"},
            {"id":12348,"hash":"abcdef12","title":"Mobi Only","extension":"mobi"}
        ]}""")
        val books = client.parseSearch(body, "z-library.ec")
        assertEquals(2, books.size)
        assertEquals("12345:abcd1234", books[0].id)
        assertEquals("epub", books[0].format)
        assertNull(books[0].downloadUrl)
        assertEquals("pdf", books[1].format)
    }

    @Test fun parsesLoginAndValidatesTokenPairs() {
        val login = JSONObject("""{"success":1,"user":{"id":123,"remix_userkey":"abcdef1234567890"}}""")
        val auth = client.parseLogin("z-library.ec", login)
        assertEquals("123", auth.userId)
        assertEquals("abcdef1234567890", auth.userKey)
        assertEquals("z-library.ec", auth.host)
        assertFails { client.session("z-library.ec", "not-a-number", "abcdef1234567890") }
        assertFails { client.session("z-library.ec", "123", "invalid key with spaces") }
    }

    @Test fun parsesSeparateZLibraryFileEndpointAndRejectsUnsafeLinks() {
        assertEquals("https://files.example.org/book.epub",
            client.parseFile(JSONObject("""{"success":1,"file":{"downloadLink":"https://files.example.org/book.epub"}}""")))
        assertFails { client.parseFile(JSONObject("""{"file":{"downloadLink":"http://localhost/private"}}""")) }
        assertFails { client.parseFile(JSONObject("""{"success":1,"file":{}}""")) }
    }

    @Test fun parsesAnnaMemberApiAndRejectsErrorAndNonHttps() {
        assertEquals("https://cdn.example.org/file.epub",
            client.parseAnnaFastResponse(JSONObject("""{"download_url":"https://cdn.example.org/file.epub"}""")))
        assertFails { client.parseAnnaFastResponse(JSONObject("""{"error":"quota_exceeded","download_url":null}""")) }
        assertFails { client.parseAnnaFastResponse(JSONObject("""{"download_url":"http://127.0.0.1/file.epub"}""")) }
        assertFails { client.parseAnnaFastResponse(JSONObject("""{"download_url":null}""")) }
    }

    private fun assertFails(action: () -> Unit) {
        try {
            action()
            fail("Expected IOException for invalid response or input")
        } catch (_: IOException) { }
    }
}
