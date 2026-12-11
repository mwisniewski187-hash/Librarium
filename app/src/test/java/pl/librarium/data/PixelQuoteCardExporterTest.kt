package pl.librarium.data

import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.xmlpull.v1.XmlPullParser
import pl.librarium.AppUiSkin
import pl.librarium.ReadingRewards
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PixelQuoteCardExporterTest {

    private fun assertValidPng(bytes: ByteArray, expectedWidth: Int, expectedHeight: Int) {
        assertTrue("PNG payload must not be empty", bytes.size > 64)
        assertEquals(0x89.toByte(), bytes[0])
        assertEquals(0x50.toByte(), bytes[1]) // 'P'
        assertEquals(0x4E.toByte(), bytes[2]) // 'N'
        assertEquals(0x47.toByte(), bytes[3]) // 'G'
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertNotNull("Decoded bitmap must not be null", decoded)
        assertEquals(expectedWidth, decoded!!.width)
        assertEquals(expectedHeight, decoded.height)
        decoded.recycle()
    }

    @Test
    fun exportPngBytesProducesValidDistinctPngAcrossAllSkins() {
        val pet = ReadingRewards.petForLevel(3)
        val payloads = AppUiSkin.entries.map { skin ->
            val bytes = PixelQuoteCardExporter.exportPngBytes(
                quote = "„Kto czyta książki, żyje podwójnie — w świecie słowa i wyobraźni.”",
                bookTitle = "Imię Róży",
                author = "Umberto Eco",
                pet = pet,
                skin = skin
            )
            assertValidPng(bytes, 1080, 1350)
            bytes.contentHashCode()
        }
        assertEquals(AppUiSkin.entries.size, payloads.distinct().size)
    }

    @Test
    fun renderAndExportHandlesEmptyLongAndPolishQuotes() {
        val evolvedPet = ReadingRewards.petForLevel(18)

        val emptyPng = PixelQuoteCardExporter.exportPngBytes(
            quote = "   ",
            bookTitle = "",
            author = "",
            pet = evolvedPet,
            skin = AppUiSkin.RETRO_EINK_DITHER,
            width = 540,
            height = 675
        )
        assertValidPng(emptyPng, 540, 675)

        val longPolishQuote = buildString {
            repeat(12) { idx ->
                append("Rozdział ${idx + 1}: Zażółć gęślą jaźń wśród starych pergaminów, ")
                append("gdzie złote iskry pamięci prowadzą skrybę przez nocne sanktuarium.\n")
            }
        }
        val longPng = PixelQuoteCardExporter.exportPngBytes(
            quote = longPolishQuote,
            bookTitle = "Wielka Kronika Gwiazd i Ksiąg Bardzo Długiego Tytułu Tom Pierwszy",
            author = "Stanisław Lem",
            pet = evolvedPet,
            skin = AppUiSkin.CLASSIC_EDITORIAL
        )
        assertValidPng(longPng, 1080, 1350)
    }

    @Test
    fun writeTempShareFileAndShareUriForFileCreateReadableCachePng() {
        val context = RuntimeEnvironment.getApplication()
        val pet = ReadingRewards.petForLevel(1)
        val file = PixelQuoteCardExporter.writeTempShareFile(
            context = context,
            quote = "Najlepsze księgi pozostają z nami na zawsze.",
            bookTitle = "Lalka",
            author = "Bolesław Prus",
            pet = pet,
            skin = AppUiSkin.COZY_PIXEL_WOOD
        )

        assertTrue(file.exists())
        assertTrue(file.isFile)
        assertEquals("shared_quotes", file.parentFile?.name)
        assertEquals("librarium-cytat.png", file.name)

        val bytes = file.readBytes()
        assertValidPng(bytes, 1080, 1350)

        val authority = "${context.packageName}.fileprovider"
        val providerInfo = context.packageManager.resolveContentProvider(authority, PackageManager.GET_META_DATA)
        assertNotNull("FileProvider must be declared in AndroidManifest.xml", providerInfo)
        assertFalse(providerInfo!!.exported)
        assertTrue(providerInfo.grantUriPermissions)
        var foundSharedQuotesRoot = false
        val xml = providerInfo.loadXmlMetaData(context.packageManager, "android.support.FILE_PROVIDER_PATHS")
        assertNotNull("Provider metadata android.support.FILE_PROVIDER_PATHS must load", xml)
        try {
            while (xml!!.next() != XmlPullParser.END_DOCUMENT) {
                if (xml.eventType == XmlPullParser.START_TAG && xml.name == "cache-path") {
                    if (xml.getAttributeValue(null, "name") == "shared_quotes" &&
                        xml.getAttributeValue(null, "path") == "shared_quotes/"
                    ) {
                        foundSharedQuotesRoot = true
                    }
                }
            }
        } finally {
            xml?.close()
        }
        assertTrue("file_paths.xml must expose cache-path shared_quotes/", foundSharedQuotesRoot)

        val uri = PixelQuoteCardExporter.shareUriForFile(context, file)
        assertEquals("content", uri.scheme)
        assertEquals(authority, uri.authority)
        assertEquals("/shared_quotes/librarium-cytat.png", uri.path)

        val outsideFile = File(context.filesDir, "outside-share.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        var rejectedOutside = false
        try {
            PixelQuoteCardExporter.shareUriForFile(context, outsideFile)
        } catch (_: IllegalArgumentException) {
            rejectedOutside = true
        }
        assertTrue("Files outside cache/shared_quotes must be rejected", rejectedOutside)
    }
}
