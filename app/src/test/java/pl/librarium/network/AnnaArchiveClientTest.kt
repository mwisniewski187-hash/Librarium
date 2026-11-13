package pl.librarium.network

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AnnaArchiveClientTest {
    private val client = AnnaArchiveClient()

    @Test
    fun parsesStandardAndCommentedLazyAnnaHtmlCards() {
        val html = """
            <html><body>
              <div class="h-[110px] flex flex-col justify-center">
                <a href="/md5/0123456789abcdef0123456789abcdef" class="custom-a flex items-center">
                  <div><img src="https://covers.example.org/solaris.jpg" /></div>
                  <div>
                    <div class="text-xs text-gray-500">lgli · Polish [pl] · epub · 1.4MB · 2022</div>
                    <h3 class="text-xl font-bold">Solaris</h3>
                    <div class="max-lg:text-xs">Stanisław Lem</div>
                  </div>
                </a>
              </div>
              <!--
              <div class="flex pt-3 pb-3 border-b">
                <a href="/md5/fedcba9876543210fedcba9876543210"><img src="/covers/lalka.png" /></a>
                <div>
                  <a href="/md5/fedcba9876543210fedcba9876543210" class="js-vim-focus font-bold text-lg">Lalka</a>
                  <div class="text-sm italic">Bolesław Prus</div>
                  <div class="text-xs text-gray-500">Polish [pl], .fb2, 2.3MB, zlib</div>
                </div>
              </div>
              -->
              <!--
              <div class="flex pt-3 pb-3 border-b">
                <a href="/md5/11112222333344445555666677778888">
                  <div class="text-xs text-gray-500">English [en] · azw3 · 950KB · ia</div>
                  <h3 class="font-bold">Dune &amp; Messiah</h3>
                  <div class="italic">Frank Herbert</div>
                </a>
              </div>
              -->
            </body></html>
        """.trimIndent()

        val results = client.parseSearchHtml(html, "annas-archive.org")
        assertEquals(3, results.size)

        val first = results[0]
        assertEquals("0123456789abcdef0123456789abcdef", first.id)
        assertEquals("Solaris", first.title)
        assertEquals("Stanisław Lem", first.author)
        assertEquals("epub", first.format)
        assertEquals("pl", first.language)
        assertEquals("1.4MB", first.fileSize)
        assertEquals("https://covers.example.org/solaris.jpg", first.coverUrl)
        assertEquals("https://annas-archive.org/md5/0123456789abcdef0123456789abcdef", first.detailsUrl)
        assertEquals("Anna’s Archive", first.provider)

        val second = results[1]
        assertEquals("fedcba9876543210fedcba9876543210", second.id)
        assertEquals("Lalka", second.title)
        assertEquals("Bolesław Prus", second.author)
        assertEquals("fb2", second.format)
        assertEquals("pl", second.language)
        assertEquals("https://annas-archive.org/covers/lalka.png", second.coverUrl)

        val third = results[2]
        assertEquals("11112222333344445555666677778888", third.id)
        assertEquals("Dune & Messiah", third.title)
        assertEquals("Frank Herbert", third.author)
        assertEquals("azw3", third.format)
        assertEquals("en", third.language)
    }

    @Test
    fun filtersAnnaCardsByFormatAndSkipsUnsupportedFormats() {
        val html = """
            <a href="/md5/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa">
              <div class="text-xs text-gray-500">English [en] · epub · 1.1MB</div>
              <h3>EPUB Edition</h3>
            </a>
            <a href="/md5/bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb">
              <div class="text-xs text-gray-500">English [en] · pdf · 4.5MB</div>
              <h3>PDF Edition</h3>
            </a>
            <a href="/md5/cccccccccccccccccccccccccccccccc">
              <div class="text-xs text-gray-500">English [en] · djvu · 12.0MB</div>
              <h3>Legacy DjVu</h3>
            </a>
        """.trimIndent()

        val allSupported = client.parseSearchHtml(html, "annas-archive.li")
        assertEquals(2, allSupported.size)
        assertTrue(allSupported.none { it.title == "Legacy DjVu" })

        val onlyEpub = client.parseSearchHtml(html, "annas-archive.li", formatFilter = "epub")
        assertEquals(1, onlyEpub.size)
        assertEquals("EPUB Edition", onlyEpub.first().title)

        val onlyPdf = client.parseSearchHtml(html, "annas-archive.li", formatFilter = "pdf")
        assertEquals(1, onlyPdf.size)
        assertEquals("PDF Edition", onlyPdf.first().title)
    }

    @Test
    fun rejectsUnsafeCoverAndDownloadLinksInAnnaHtml() {
        val searchHtml = """
            <a href="/md5/dddddddddddddddddddddddddddddddd">
              <img src="http://localhost:8080/evil.jpg" />
              <div class="text-xs text-gray-500">Polish [pl] · epub · 500KB</div>
              <h3>Safe Book</h3>
            </a>
        """.trimIndent()
        val parsed = client.parseSearchHtml(searchHtml, "annas-archive.org")
        assertEquals(1, parsed.size)
        assertNull(parsed.first().coverUrl)

        val detailsHtml = """
            <a href="http://127.0.0.1/book.epub">Insecure Local</a>
            <a href="https://localhost/book.epub">Localhost</a>
            <a href="javascript:alert(1)">XSS</a>
            <a href="https://cdn.example.org/files/book.epub">Valid HTTPS Mirror</a>
        """.trimIndent()
        val links = client.extractDownloadLinks(detailsHtml, "annas-archive.org")
        assertEquals(listOf("https://cdn.example.org/files/book.epub"), links)
    }

    @Test
    fun detectsCloudflareAndTurnstileChallengePages() {
        assertTrue(client.isChallengePage("""<div class="cf-turnstile" data-sitekey="abc"></div>"""))
        assertTrue(client.isChallengePage("""<title>Just a moment...</title>"""))
        assertFalse(client.isChallengePage("""<html><body><a href="/md5/0123456789abcdef0123456789abcdef">Book</a></body></html>"""))
    }

    @Test(expected = IOException::class)
    fun parseSearchHtmlRejectsInvalidDomain() {
        client.parseSearchHtml("<a href='/md5/0123456789abcdef0123456789abcdef'><h3>X</h3></a>", "127.0.0.1")
    }

    @Test
    fun credentialsStorePersistsAndDeduplicatesMirrors() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val store = CatalogCredentialsStore(context)

        store.saveAnnaDomain("annas-archive.li")
        store.saveAnnaMemberKey("member-key-123")
        assertEquals("annas-archive.li", store.loadAnnaDomain())
        assertEquals("member-key-123", store.loadAnnaMemberKey())
        assertEquals(
            listOf("annas-archive.li", "annas-archive.org", "annas-archive.se"),
            store.annaMirrorCandidates()
        )

        val session = ZLibrarySession(
            host = "z-lib.gs",
            userId = "998877",
            userKey = "secretKeyValue12",
            cookieHeader = "remix_userid=998877; remix_userkey=secretKeyValue12; selectedSiteMode=books"
        )
        store.saveZLibrarySession(session)
        val restored = store.loadZLibrarySession()
        assertEquals("z-lib.gs", restored?.host)
        assertEquals("998877", restored?.userId)
        assertEquals("secretKeyValue12", restored?.userKey)
        assertTrue(restored?.cookieHeader?.contains("selectedSiteMode=books") == true)

        store.clearZLibrarySession()
        assertNull(store.loadZLibrarySession())
        store.clearAnnaMemberKey()
        assertEquals("", store.loadAnnaMemberKey())
    }
}
