package pl.librarium.network

import org.junit.Assert.*
import org.junit.Test

class UnifiedBookSearchTest {
    @Test fun filtersExactDuplicatesButPreservesAlternateProviders() {
        fun book(id:String, provider:String, title:String, url:String?=null) =
            CatalogBook(id,title,"Autor","epub","pl",null,url,provider)
        val results=UnifiedBookSearch.rank(listOf(
            book("42","Wolne Lektury","Lalka","https://books.example.org/lalka.epub"),
            book("42","Wolne Lektury","Lalka","https://books.example.org/lalka.epub"),
            book("42","Open Library","Lalka"),
            book("91","Gutenberg","Lalka — tom 2","https://gutenberg.org/test.epub")
        ), "lalka")
        assertEquals(3, results.size)
        assertEquals("Wolne Lektury", results.first().provider)
        assertTrue(results.any { it.provider=="Open Library" })
    }
}
