package pl.librarium.reader

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MultiFormatConverterTest {

    // Minimal valid 1x1 PNG bytes
    private val samplePngBytes = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
    )

    @Test
    fun fb2ConvertsWithMetadataChaptersNotesAndCoverImage() {
        val coverB64 = Base64.getEncoder().encodeToString(samplePngBytes)
        val fb2Xml = """<?xml version="1.0" encoding="UTF-8"?>
<FictionBook xmlns="http://www.gribuser.ru/xml/fictionbook/2.0" xmlns:l="http://www.w3.org/1999/xlink">
  <description>
    <title-info>
      <book-title>Tajemniczy Ogród</book-title>
      <author><first-name>Frances</first-name><middle-name>Hodgson</middle-name><last-name>Burnett</last-name></author>
      <lang>pl</lang>
      <coverpage><image l:href="#cover.png"/></coverpage>
    </title-info>
  </description>
  <body>
    <section>
      <title><p>Rozdział Pierwszy</p></title>
      <epigraph><p>Klucz do furtki.</p></epigraph>
      <p>Mary znalazła <emphasis>stary</emphasis> <strong>klucz</strong><a l:href="#note1" type="note">[1]</a>.</p>
      <poem><stanza><v>Wiersz pierwszy</v></stanza></poem>
    </section>
    <section>
      <title><p>Rozdział Drugi</p></title>
      <p>Zażółć gęślą jaźń w ogrodzie.</p>
    </section>
  </body>
  <body name="notes">
    <section id="note1">
      <title><p>Przypis 1</p></title>
      <p>Mosiężny klucz z XIX wieku.</p>
    </section>
  </body>
  <binary id="cover.png" content-type="image/png">$coverB64</binary>
</FictionBook>"""
        val src = File.createTempFile("sample", ".fb2")
        val epubOut = File.createTempFile("out-fb2", ".epub")
        try {
            src.writeText(fb2Xml, StandardCharsets.UTF_8)
            assertEquals("fb2", MultiFormatConverter.detectFormat(src))
            val res = MultiFormatConverter.convertToEpub(src, "fb2", epubOut)
            assertEquals("Tajemniczy Ogród", res.title)
            assertEquals("Frances Hodgson Burnett", res.author)

            EpubArchive(epubOut).use { epub ->
                assertEquals("Tajemniczy Ogród" to "Frances Hodgson Burnett", epub.metadata())
                assertEquals(3, epub.chapters.size)
                assertArrayEquals(samplePngBytes, epub.coverBytes())
                assertTrue(epub.rawChapter(0).contains("<em>stary</em>"))
                assertTrue(epub.rawChapter(0).contains("<strong>klucz</strong>"))
                assertEquals(1, epub.searchText("gęślą").size)
                assertEquals("Przypis 1 Mosiężny klucz z XIX wieku.", epub.footnoteText(0, "ch003.xhtml#note1"))
                assertTrue(epub.tableOfContents().any { it.title.contains("Rozdział Pierwszy") })
            }
        } finally {
            src.delete()
            epubOut.delete()
        }
    }

    @Test
    fun fb2ZipConvertsAndRejectsTraversal() {
        val fb2Xml = """<?xml version="1.0" encoding="UTF-8"?>
<FictionBook xmlns="http://www.gribuser.ru/xml/fictionbook/2.0">
  <description><title-info><book-title>Z Archiwum</book-title><author><first-name>Jan</first-name><last-name>Kowalski</last-name></author></title-info></description>
  <body><section><title><p>Start</p></title><p>Tekst w FB2.ZIP.</p></section></body>
</FictionBook>"""
        val goodZip = File.createTempFile("book", ".fb2.zip")
        val badZip = File.createTempFile("evil", ".fb2.zip")
        val epubOut = File.createTempFile("out-fb2zip", ".epub")
        try {
            ZipOutputStream(goodZip.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("novel.fb2"))
                zip.write(fb2Xml.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }
            assertEquals("fb2.zip", MultiFormatConverter.detectFormat(goodZip))
            MultiFormatConverter.convertToEpub(goodZip, "fb2.zip", epubOut)
            EpubArchive(epubOut).use { epub ->
                assertEquals("Z Archiwum" to "Jan Kowalski", epub.metadata())
                assertTrue(epub.rawChapter(0).contains("Tekst w FB2.ZIP."))
            }

            ZipOutputStream(badZip.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("../../evil.fb2"))
                zip.write(fb2Xml.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }
            assertThrows(IOException::class.java) {
                MultiFormatConverter.convertToEpub(badZip, "fb2.zip", epubOut)
            }
        } finally {
            goodZip.delete()
            badZip.delete()
            epubOut.delete()
        }
    }

    @Test
    fun txtConvertsUtf8AndWindows1250WithChapterSplitting() {
        val srcUtf8 = File.createTempFile("novel-utf8", ".txt")
        val srcCp1250 = File.createTempFile("novel-1250", ".txt")
        val outUtf8 = File.createTempFile("out-txt1", ".epub")
        val outCp1250 = File.createTempFile("out-txt2", ".epub")
        try {
            srcUtf8.writeText(
                "Rozdział I\n\nPierwszy akapit z polskimi znakami: zażółć gęślą jaźń.\n\nRozdział II\n\nDrugi rozdział powieści.",
                StandardCharsets.UTF_8
            )
            MultiFormatConverter.convertToEpub(srcUtf8, "txt", outUtf8, fallbackTitle = "Powieść", fallbackAuthor = "Autor Testowy")
            EpubArchive(outUtf8).use { epub ->
                assertEquals("Powieść" to "Autor Testowy", epub.metadata())
                assertEquals(2, epub.chapters.size)
                assertEquals(1, epub.searchText("gęślą").size)
                assertTrue(epub.tableOfContents().first().title.contains("Rozdział I"))
            }

            val cp1250 = Charset.forName("windows-1250")
            srcCp1250.writeBytes("Łódź i żółć w starym kodowaniu.".toByteArray(cp1250))
            MultiFormatConverter.convertToEpub(srcCp1250, "txt", outCp1250, fallbackTitle = "Stary TXT")
            EpubArchive(outCp1250).use { epub ->
                assertTrue(epub.rawChapter(0).contains("Łódź i żółć"))
            }
        } finally {
            srcUtf8.delete()
            srcCp1250.delete()
            outUtf8.delete()
            outCp1250.delete()
        }
    }

    @Test
    fun markdownConvertsHeadingsListsQuotesCodeAndInlineFormatting() {
        val src = File.createTempFile("notes", ".md")
        val out = File.createTempFile("out-md", ".epub")
        try {
            src.writeText(
                """
                # Tytuł Główny

                To jest **ważny** i *kursywny* tekst z `kodem` oraz [linkiem](https://example.org).

                > Cytat z klasyki.

                - Punkt A
                - Punkt B

                ## Rozdział Drugi

                1. Krok pierwszy
                2. Krok drugi

                ```kotlin
                fun hello() = println("Librarium")
                ```
                """.trimIndent(),
                StandardCharsets.UTF_8
            )
            MultiFormatConverter.convertToEpub(src, "md", out)
            EpubArchive(out).use { epub ->
                assertEquals("Tytuł Główny" to "Nieznany autor", epub.metadata())
                assertEquals(2, epub.chapters.size)
                val ch0 = epub.rawChapter(0)
                assertTrue(ch0.contains("<strong>ważny</strong>"))
                assertTrue(ch0.contains("<em>kursywny</em>"))
                assertTrue(ch0.contains("<code>kodem</code>"))
                assertTrue(ch0.contains("<blockquote>"))
                assertTrue(ch0.contains("<ul>"))
                val ch1 = epub.rawChapter(1)
                assertTrue(ch1.contains("<ol>"))
                assertTrue(ch1.contains("<pre><code>"))
            }
        } finally {
            src.delete()
            out.delete()
        }
    }

    @Test
    fun htmlConvertsAndStripsUnsafeScripts() {
        val src = File.createTempFile("article", ".html")
        val out = File.createTempFile("out-html", ".epub")
        try {
            src.writeText(
                """<!DOCTYPE html>
<html>
<head><meta charset="UTF-8"><title>Dokument HTML</title><script>alert("xss")</script></head>
<body>
<h1>Wstęp</h1>
<p onclick="evil()">Treść &amp; znaki<br>Druga linia</p>
<script>console.log("bad")</script>
<h2>Rozdział 2</h2>
<p>Kolejny akapit.</p>
</body>
</html>""",
                StandardCharsets.UTF_8
            )
            assertEquals("html", MultiFormatConverter.detectFormat(src))
            MultiFormatConverter.convertToEpub(src, "html", out)
            EpubArchive(out).use { epub ->
                assertEquals("Dokument HTML" to "Nieznany autor", epub.metadata())
                assertEquals(2, epub.chapters.size)
                val ch0 = epub.rawChapter(0)
                assertFalse(ch0.contains("<script"))
                assertFalse(ch0.contains("onclick"))
                assertTrue(ch0.contains("Treść &amp; znaki"))
            }
        } finally {
            src.delete()
            out.delete()
        }
    }

    @Test
    fun mobiUncompressedAndLz77WithExthMetadataAndCoverConvertCleanly() {
        val uncompressedMobi = File.createTempFile("plain", ".mobi")
        val lz77Mobi = File.createTempFile("compressed", ".mobi")
        val drmMobi = File.createTempFile("drm", ".mobi")
        val out1 = File.createTempFile("out-mobi1", ".epub")
        val out2 = File.createTempFile("out-mobi2", ".epub")
        try {
            val htmlPayload = "<html><body><h1>Część 1</h1><p>Tekst MOBI.<img recindex=\"00001\"/></p><mbp:pagebreak/><h1>Część 2</h1><p>Druga strona.</p></body></html>"
                .toByteArray(StandardCharsets.UTF_8)
            uncompressedMobi.writeBytes(
                buildSyntheticMobi(
                    textRecords = listOf(htmlPayload),
                    totalTextLength = htmlPayload.size,
                    compression = 1,
                    encryption = 0,
                    title = "Książka MOBI",
                    author = "Anna Nowak",
                    imageRecord = samplePngBytes
                )
            )
            assertEquals("mobi", MultiFormatConverter.detectFormat(uncompressedMobi))
            MultiFormatConverter.convertToEpub(uncompressedMobi, "mobi", out1)
            EpubArchive(out1).use { epub ->
                assertEquals("Książka MOBI" to "Anna Nowak", epub.metadata())
                assertEquals(2, epub.chapters.size)
                assertArrayEquals(samplePngBytes, epub.coverBytes())
                assertTrue(epub.rawChapter(0).contains("images/mobi_0001.png"))
            }

            // PalmDOC LZ77 length is a 3-bit field (3..10 bytes per token), so encode the
            // 15-byte repeat "ello Librarium!" at distance 17 as two tokens (10 + 5 bytes):
            // 1) distance=17, length=10 -> 0x8000 | (17 shl 3) | (10 - 3) = 0x808F
            // 2) distance=17, length=5  -> 0x8000 | (17 shl 3) | (5 - 3)  = 0x808A
            val expectedText = "<p>Hello Librarium! Hello Librarium!</p>"
            val compressedBytes = ByteArrayOutputStream().apply {
                write("<p>Hello Librarium!".toByteArray(StandardCharsets.US_ASCII))
                write(0xC8) // space + 'H'
                write(0x80)
                write(0x8F) // distance 17, length 10 -> "ello Libra"
                write(0x80)
                write(0x8A) // distance 17, length 5  -> "rium!"
                write("</p>".toByteArray(StandardCharsets.US_ASCII))
            }.toByteArray()
            lz77Mobi.writeBytes(
                buildSyntheticMobi(
                    textRecords = listOf(compressedBytes),
                    totalTextLength = expectedText.length,
                    compression = 2,
                    encryption = 0,
                    title = "LZ77 MOBI",
                    author = "Kompresor"
                )
            )
            MultiFormatConverter.convertToEpub(lz77Mobi, "mobi", out2)
            EpubArchive(out2).use { epub ->
                assertEquals("LZ77 MOBI" to "Kompresor", epub.metadata())
                assertTrue(epub.rawChapter(0).contains("Hello Librarium! Hello Librarium!"))
            }

            drmMobi.writeBytes(
                buildSyntheticMobi(
                    textRecords = listOf(htmlPayload),
                    totalTextLength = htmlPayload.size,
                    compression = 1,
                    encryption = 2,
                    title = "Locked",
                    author = "DRM"
                )
            )
            assertThrows(IOException::class.java) {
                MultiFormatConverter.convertToEpub(drmMobi, "mobi", out1)
            }
        } finally {
            uncompressedMobi.delete()
            lz77Mobi.delete()
            drmMobi.delete()
            out1.delete()
            out2.delete()
        }
    }

    @Test
    fun cbzArchiveSortsNaturallyReadsMetadataAndRejectsTraversal() {
        val cbz = File.createTempFile("comic", ".cbz")
        val badCbz = File.createTempFile("bad-comic", ".cbz")
        val emptyCbz = File.createTempFile("empty-comic", ".cbz")
        try {
            val page1Bytes = samplePngBytes + byteArrayOf(1)
            val page2Bytes = samplePngBytes + byteArrayOf(2)
            val page10Bytes = samplePngBytes + byteArrayOf(10)
            ZipOutputStream(cbz.outputStream()).use { zip ->
                fun put(name: String, bytes: ByteArray) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
                put("ch1/page_10.png", page10Bytes)
                put("ch1/page_2.png", page2Bytes)
                put("ch1/page_1.png", page1Bytes)
                put("__MACOSX/._page_1.png", byteArrayOf(0, 1, 2))
                put(
                    "ComicInfo.xml",
                    """<?xml version="1.0" encoding="UTF-8"?><ComicInfo><Title>Tytus, Romek i A'Tomek</Title><Writer>Papcio Chmiel</Writer></ComicInfo>"""
                        .toByteArray(StandardCharsets.UTF_8)
                )
            }
            assertEquals("cbz", MultiFormatConverter.detectFormat(cbz))
            CbzArchive(cbz).use { archive ->
                assertEquals(3, archive.pageCount)
                assertEquals(
                    listOf("ch1/page_1.png", "ch1/page_2.png", "ch1/page_10.png"),
                    archive.pages
                )
                assertEquals("Tytus, Romek i A'Tomek" to "Papcio Chmiel", archive.metadata())
                assertArrayEquals(page1Bytes, archive.coverBytes())
                assertArrayEquals(page2Bytes, archive.readPageBytes(1))
                assertArrayEquals(page10Bytes, archive.readPageBytes(2))
            }

            ZipOutputStream(badCbz.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("../outside.png"))
                zip.write(samplePngBytes)
                zip.closeEntry()
            }
            assertThrows(IOException::class.java) { CbzArchive(badCbz) }

            ZipOutputStream(emptyCbz.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("readme.txt"))
                zip.write("no images".toByteArray())
                zip.closeEntry()
            }
            assertThrows(IOException::class.java) { CbzArchive(emptyCbz) }
        } finally {
            cbz.delete()
            badCbz.delete()
            emptyCbz.delete()
        }
    }

    @Test
    fun detectFormatIdentifiesMagicBytesRegardlessOfExtension() {
        val pdfBin = File.createTempFile("unknown-pdf", ".bin")
        val fb2Bin = File.createTempFile("unknown-fb2", ".bin")
        val cbzBin = File.createTempFile("unknown-cbz", ".zip")
        try {
            pdfBin.writeBytes("%PDF-1.7\n1 0 obj\n".toByteArray(StandardCharsets.US_ASCII))
            assertEquals("pdf", MultiFormatConverter.detectFormat(pdfBin))

            fb2Bin.writeText("<FictionBook><body><section><p>Hi</p></section></body></FictionBook>")
            assertEquals("fb2", MultiFormatConverter.detectFormat(fb2Bin))

            ZipOutputStream(cbzBin.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("001.jpg"))
                zip.write(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()))
                zip.closeEntry()
            }
            assertEquals("cbz", MultiFormatConverter.detectFormat(cbzBin))
        } finally {
            pdfBin.delete()
            fb2Bin.delete()
            cbzBin.delete()
        }
    }

    private fun buildSyntheticMobi(
        textRecords: List<ByteArray>,
        totalTextLength: Int,
        compression: Int,
        encryption: Int,
        title: String,
        author: String,
        imageRecord: ByteArray? = null
    ): ByteArray {
        fun buildExthRecord(type: Int, payload: ByteArray): ByteArray {
            val buf = ByteBuffer.allocate(8 + payload.size).order(ByteOrder.BIG_ENDIAN)
            buf.putInt(type)
            buf.putInt(8 + payload.size)
            buf.put(payload)
            return buf.array()
        }

        val exthItems = listOf(
            buildExthRecord(100, author.toByteArray(StandardCharsets.UTF_8)),
            buildExthRecord(503, title.toByteArray(StandardCharsets.UTF_8)),
            buildExthRecord(201, ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(0).array())
        )
        val exthBodySize = exthItems.sumOf { it.size }
        val exthHeader = ByteBuffer.allocate(12 + exthBodySize).order(ByteOrder.BIG_ENDIAN).apply {
            put("EXTH".toByteArray(StandardCharsets.US_ASCII))
            putInt(12 + exthBodySize)
            putInt(exthItems.size)
            exthItems.forEach { put(it) }
        }.array()

        val mobiHeaderSize = 232
        val firstImageIndex = if (imageRecord != null) 1 + textRecords.size else 0xFFFFFFFF.toInt()
        val rec0 = ByteBuffer.allocate(16 + mobiHeaderSize + exthHeader.size).order(ByteOrder.BIG_ENDIAN).apply {
            // PalmDOC header (16 bytes)
            putShort(compression.toShort())
            putShort(0)
            putInt(totalTextLength)
            putShort(textRecords.size.toShort())
            putShort(4096)
            putShort(encryption.toShort())
            putShort(0)
            // MOBI header (starts at 16)
            put("MOBI".toByteArray(StandardCharsets.US_ASCII))
            putInt(mobiHeaderSize)
            putInt(2) // Mobipocket book
            putInt(65001) // UTF-8
            position(16 + 92)
            putInt(firstImageIndex) // offset 108 in rec0
            position(16 + 112)
            putInt(0x40) // exthFlags at offset 128 in rec0
            position(16 + mobiHeaderSize)
            put(exthHeader)
        }.array()

        val allRecords = buildList {
            add(rec0)
            addAll(textRecords)
            if (imageRecord != null) add(imageRecord)
        }
        val numRecords = allRecords.size
        val headerSize = 78 + numRecords * 8
        val out = ByteBuffer.allocate(headerSize + allRecords.sumOf { it.size }).order(ByteOrder.BIG_ENDIAN)
        val dbName = title.take(31).toByteArray(StandardCharsets.US_ASCII)
        out.put(dbName)
        out.position(60)
        out.put("BOOKMOBI".toByteArray(StandardCharsets.US_ASCII))
        out.position(76)
        out.putShort(numRecords.toShort())

        var offset = headerSize
        allRecords.forEachIndexed { idx, rec ->
            out.putInt(offset)
            out.putInt(idx)
            offset += rec.size
        }
        allRecords.forEach { out.put(it) }
        return out.array()
    }
}
