package pl.librarium.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubFootnoteExtractorTest {

    @Test
    fun extractsEpub3AsideAndDocFootnoteElements() {
        val html = """
            <html><body>
              <p>Tekst główny<a epub:type="noteref" href="#fn1">1</a>.</p>
              <aside epub:type="footnote" id="fn1">
                <p>Pierwszy <em>ważny</em> przypis.</p>
              </aside>
              <div role="doc-footnote" id="fn-2">
                <p>Drugi przypis z dwoma akapitami.</p>
                <p>Ciąg dalszy uwagi.</p>
              </div>
            </body></html>
        """.trimIndent()

        val notes = EpubFootnoteExtractor.extractFootnotes(html)
        assertEquals(2, notes.size)
        assertEquals("fn1", notes[0].id)
        assertEquals("1", notes[0].label)
        assertEquals("Pierwszy ważny przypis.", notes[0].text)

        assertEquals("fn-2", notes[1].id)
        assertEquals("2", notes[1].label)
        assertEquals("Drugi przypis z dwoma akapitami. Ciąg dalszy uwagi.", notes[1].text)
    }

    @Test
    fun extractsFootnotesFromSectionListDivClassAndParagraph() {
        val html = """
            <html><body>
              <section epub:type="footnotes">
                <ol>
                  <li id="fn1">Uwaga pierwsza <a href="#ref1">↩</a></li>
                  <li id="fn2">Uwaga druga <a href="#ref2">↑</a></li>
                </ol>
              </section>
              <div class="note footnote" id="div-fn3">Notka w bloku div.</div>
              <p id="fn-4">Akapit przypisu czwartego.</p>
            </body></html>
        """.trimIndent()

        val notes = EpubFootnoteExtractor.extractFootnotes(html)
        assertEquals(4, notes.size)
        assertEquals("Uwaga pierwsza", notes[0].text)
        assertEquals("Uwaga druga", notes[1].text)
        assertEquals("div-fn3", notes[2].id)
        assertEquals("Notka w bloku div.", notes[2].text)
        assertEquals("fn-4", notes[3].id)
        assertEquals("4", notes[3].label)
        assertEquals("Akapit przypisu czwartego.", notes[3].text)
    }

    @Test
    fun decodesCommonEntitiesWithoutDoubleDecoding() {
        val html = """
            <aside id="fn1" epub:type="footnote">
              &bdquo;Cytat&rdquo; &mdash; A &amp; B &lt;tag&gt; &amp;lt;literal&amp;gt; &#x2026; &#8211; &oacute;&lstrok;
            </aside>
        """.trimIndent()

        val notes = EpubFootnoteExtractor.extractFootnotes(html)
        assertEquals(1, notes.size)
        assertEquals("„Cytat” — A & B <tag> &lt;literal&gt; … – ół", notes[0].text)
    }

    @Test
    fun findFootnoteByHrefResolvesFragmentsPathsAndFallbackIds() {
        val html = """
            <html><body>
              <aside id="fn1"><p>Treść pierwszego przypisu.</p></aside>
              <div class="footnote" id="fn-2"><p>Drugi przypis rozdziału.</p></div>
              <span id="custom-note">Niestandardowy przypis po id.</span>
            </body></html>
        """.trimIndent()

        val direct = EpubFootnoteExtractor.findFootnoteByHref(html, "#fn1")
        assertNotNull(direct)
        assertEquals("Treść pierwszego przypisu.", direct?.text)

        val chapterHref = EpubFootnoteExtractor.findFootnoteByHref(html, "chapter03.xhtml#fn-2")
        assertNotNull(chapterHref)
        assertEquals("fn-2", chapterHref?.id)
        assertEquals("Drugi przypis rozdziału.", chapterHref?.text)

        val customId = EpubFootnoteExtractor.findFootnoteByHref(html, "#custom-note")
        assertNotNull(customId)
        assertEquals("Niestandardowy przypis po id.", customId?.text)

        assertNull(EpubFootnoteExtractor.findFootnoteByHref(html, "https://example.org/doc.xhtml#fn1"))
        assertNull(EpubFootnoteExtractor.findFootnoteByHref(html, "#nie-istnieje"))
    }

    @Test
    fun ignoresScriptsStylesAndEmptyHtml() {
        val html = """
            <html>
              <head><style>aside { color: red; }</style></head>
              <body>
                <script>var s = '<aside id="evil">Not a footnote</aside>';</script>
                <p>Zwykły tekst bez przypisów.</p>
              </body>
            </html>
        """.trimIndent()

        assertTrue(EpubFootnoteExtractor.extractFootnotes(html).isEmpty())
        assertTrue(EpubFootnoteExtractor.extractFootnotes("   ").isEmpty())
    }
}
