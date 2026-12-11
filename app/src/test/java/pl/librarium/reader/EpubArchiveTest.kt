package pl.librarium.reader

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class EpubArchiveTest {
    @Test fun traversalPathsAreRejected() {
        assertNull(EpubArchive.safeEntry("../../etc/passwd"))
        assertNull(EpubArchive.safeEntry("/absolute/file"))
        assertEquals("OPS/images/cover.png", EpubArchive.resolveRelative("OPS/chapters/one.xhtml", "../images/cover.png"))
    }

    @Test fun metadataAndChaptersLoadFromSpine() {
        val file = File.createTempFile("book", ".epub")
        try {
            ZipOutputStream(file.outputStream()).use { zip ->
                fun put(name: String, data: String) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(data.toByteArray()); zip.closeEntry()
                }
                put("META-INF/container.xml", """<?xml version="1.0"?><container xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OPS/book.opf"/></rootfiles></container>""")
                put("OPS/book.opf", """<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>A test book</dc:title><dc:creator>John</dc:creator></metadata><manifest><item id="a" href="chapter.xhtml" media-type="application/xhtml+xml"/><item id="n" href="notes.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="a"/></spine></package>""")
                put("OPS/chapter.xhtml", "<html><head></head><body><p>HELLO</p><a href='notes.xhtml#n1'>1</a></body></html>")
                put("OPS/notes.xhtml", "<html><head></head><body><aside id='n1'>Treść przypisu między rozdziałami</aside></body></html>")
            }
            EpubArchive(file).use { epub ->
                assertEquals("A test book" to "John", epub.metadata())
                assertTrue(epub.rawChapter(0).contains("HELLO"))
                assertEquals(epub.rawChapter(0), epub.rawChapter(0))
                epub.prefetchNearby(0)
                assertThrows(IllegalArgumentException::class.java) { epub.rawChapter(99) }
                assertEquals(1, epub.chapters.size)
                assertEquals(1, epub.tableOfContents().size)
                assertTrue(epub.html(0, 110, false, false, paginated = true, spreadColumns = 2).contains("column-count:2"))
                assertTrue(epub.html(0, 110, false, false).contains("HELLO"))
                assertEquals(1, epub.searchText("hello").size)
                assertTrue(epub.searchText("hello", 0).isEmpty())
                assertEquals("Treść przypisu między rozdziałami",epub.footnoteText(0,"notes.xhtml#n1"))
                assertEquals("Treść przypisu między rozdziałami",epub.footnoteEntryText("OPS/notes.xhtml","n1"))
                assertNull(epub.footnoteText(0,"../../etc/passwd#x"))
                assertNull(epub.footnoteText(0,"https://outside.example.org/note#x"))
            }
        } finally { file.delete() }
    }
}
