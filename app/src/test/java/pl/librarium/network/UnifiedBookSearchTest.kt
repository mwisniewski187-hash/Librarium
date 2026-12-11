package pl.librarium.network

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedBookSearchTest {
    private fun book(
        id: String,
        provider: String,
        title: String,
        format: String = "epub",
        language: String = "pl",
        url: String? = null
    ) = CatalogBook(id, title, "Autor", format, language, null, url, provider)

    @Test
    fun filtersExactDuplicatesButPreservesAlternateProviders() {
        val results = UnifiedBookSearch.rank(
            listOf(
                book("42", "Wolne Lektury", "Lalka", url = "https://books.example.org/lalka.epub"),
                book("42", "Wolne Lektury", "Lalka", url = "https://books.example.org/lalka.epub"),
                book("42", "Open Library", "Lalka"),
                book("91", "Gutenberg", "Lalka — tom 2", url = "https://gutenberg.org/test.epub")
            ),
            "lalka"
        )
        assertEquals(3, results.size)
        assertEquals("Wolne Lektury", results.first().provider)
        assertTrue(results.any { it.provider == "Open Library" })
    }

    @Test
    fun filterResultsByLanguageAndFormat() {
        val catalog = listOf(
            book("1", "WL", "Lalka", format = "epub", language = "pl"),
            book("2", "Anna", "Dune", format = "azw3", language = "english"),
            book("3", "Anna", "Solaris", format = "mobi", language = "Polish"),
            book("4", "ZLib", "Akira", format = "cbz", language = "en"),
            book("5", "ZLib", "Algebra", format = "pdf", language = "pl-PL")
        )

        assertEquals(5, UnifiedBookSearch.filterResults(catalog, "ALL", "ALL").size)

        val polishOnly = UnifiedBookSearch.filterResults(catalog, "PL", "ALL")
        assertEquals(listOf("1", "3", "5"), polishOnly.map { it.id })

        val englishOnly = UnifiedBookSearch.filterResults(catalog, CatalogLanguageFilter.EN, CatalogFormatFilter.ALL)
        assertEquals(listOf("2", "4"), englishOnly.map { it.id })

        val mobiFamily = UnifiedBookSearch.filterResults(catalog, "ALL", "MOBI/AZW3")
        assertEquals(listOf("2", "3"), mobiFamily.map { it.id })

        val polishPdf = UnifiedBookSearch.filterResults(catalog, CatalogLanguageFilter.PL, CatalogFormatFilter.PDF)
        assertEquals(listOf("5"), polishPdf.map { it.id })

        val cbzOnly = UnifiedBookSearch.filterResults(catalog, "EN", "CBZ")
        assertEquals(listOf("4"), cbzOnly.map { it.id })
    }

    @Test
    fun mirrorHealthRanksReachableByLowestLatencyAndProbesFastest() = runBlocking {
        val anna = AnnaArchiveClient()
        val fakeLatencies = mapOf(
            "annas-archive.org" to MirrorHealth("https://annas-archive.org", reachable = true, latencyMs = 310L),
            "annas-archive.li" to MirrorHealth("https://annas-archive.li", reachable = true, latencyMs = 65L),
            "annas-archive.se" to MirrorHealth("https://annas-archive.se", reachable = false, latencyMs = -1L)
        )
        val health = anna.checkMirrorsHealth(
            mirrors = listOf("annas-archive.org", "annas-archive.li", "annas-archive.se"),
            probe = { domain -> fakeLatencies.getValue(domain) }
        )
        assertEquals(3, health.size)
        assertEquals("https://annas-archive.li", health[0].mirrorUrl)
        assertEquals("https://annas-archive.org", health[1].mirrorUrl)
        assertEquals("https://annas-archive.se", health[2].mirrorUrl)
        assertEquals(
            "https://annas-archive.li",
            anna.probeFastestMirror(
                mirrors = listOf("annas-archive.org", "annas-archive.li", "annas-archive.se"),
                probe = { domain -> fakeLatencies.getValue(domain) }
            )
        )

        val shadow = ShadowCatalogClient()
        val offlineFastest = shadow.probeFastestMirror(
            mirrors = listOf("z-lib.gs", "z-library.sk"),
            probe = { domain -> MirrorHealth("https://$domain", reachable = false, latencyMs = -1L) }
        )
        assertNull(offlineFastest)
    }
}
