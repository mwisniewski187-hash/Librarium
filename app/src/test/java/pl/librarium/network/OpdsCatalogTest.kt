package pl.librarium.network

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OpdsCatalogTest {
    @Test fun acceptsPublicEpubAndPdfAndResolvesRelativeUrls() {
        val xml = """
        <feed xmlns="http://www.w3.org/2005/Atom">
          <title>Biblioteka</title>
          <entry>
            <id>urn:book:7</id><title>Lalka</title>
            <author><name>Bolesław Prus</name></author>
            <link rel="http://opds-spec.org/acquisition/open-access"
                  href="/files/lalka.epub" type="application/epub+zip"/>
            <link rel="http://opds-spec.org/image/thumbnail"
                  href="https://public.example.org/lalka.jpg" type="image/jpeg"/>
          </entry>
          <entry>
            <id>urn:book:8</id><title>Wiersze</title>
            <link rel="http://opds-spec.org/acquisition"
                  href="https://books.example.org/poems.pdf" type="application/pdf"/>
          </entry>
        </feed>
        """.trimIndent()
        val books = OpdsCatalog().parse(xml, "https://books.example.org/opds/search?q=test")
        assertEquals(2, books.size)
        assertEquals("Lalka", books[0].title)
        assertEquals("Bolesław Prus", books[0].author)
        assertEquals("https://books.example.org/files/lalka.epub", books[0].downloadUrl)
        assertEquals("https://public.example.org/lalka.jpg", books[0].coverUrl)
        assertEquals("pdf", books[1].format)
    }

    @Test fun supportsOpds2JsonPublications() {
        val data = """
            {
              "metadata": {"title":"Sample catalog"},
              "publications": [
                {
                  "metadata":{"identifier":"book-1","title":"The Book","author":[{"name":"Author"}],"language":"en"},
                  "links":[{"rel":"http://opds-spec.org/acquisition/open-access",
                            "type":"application/epub+zip", "href":"../book.epub"}]
                },
                {"metadata":{"title":"Private"}, "links":[
                    {"rel":"http://opds-spec.org/acquisition", "type":"application/epub+zip",
                     "href":"http://127.0.0.1/private.epub"}]}
              ]
            }
        """.trimIndent()
        val found = OpdsCatalog().parseJson(data, "https://catalog.example.org/feeds/search.json")
        assertEquals(1, found.size)
        assertEquals("The Book", found[0].title)
        assertEquals("Author", found[0].author)
        assertEquals("https://catalog.example.org/book.epub", found[0].downloadUrl)
    }

    @Test fun excludesNonAcquisitionAndUnsafeEndpoints() {
        val xml = """
        <feed xmlns="http://www.w3.org/2005/Atom">
          <entry><title>No file</title><link rel="alternate" href="https://books.example.org/info"/></entry>
          <entry><title>Unsafe</title><link rel="http://opds-spec.org/acquisition"
             href="http://localhost/private.epub" type="application/epub+zip"/></entry>
          <entry><title>Valid</title><link rel="http://opds-spec.org/acquisition"
             href="https://books.example.org/valid.epub" type="application/epub+zip"/></entry>
        </feed>
        """.trimIndent()
        val books = OpdsCatalog().parse(xml, "https://books.example.org/search")
        assertEquals(1, books.size)
        assertEquals("Valid", books.single().title)
    }
}
