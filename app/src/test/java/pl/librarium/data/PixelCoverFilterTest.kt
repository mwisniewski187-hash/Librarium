package pl.librarium.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.core.graphics.set
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PixelCoverFilterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("library_view", Context.MODE_PRIVATE)
            .edit(commit = true) { clear() }
        File(context.cacheDir, "librarium-cover-cache").deleteRecursively()
    }

    @Test
    fun pixelize16BitPreservesAspectRatioWithinTargetBounds() {
        val portrait = createBitmap(400, 600)
        val landscape = createBitmap(600, 400)
        val exact = createBitmap(288, 408)
        val square = createBitmap(500, 500)

        val outPortrait = PixelCoverFilter.pixelize16Bit(portrait)
        val outLandscape = PixelCoverFilter.pixelize16Bit(landscape)
        val outExact = PixelCoverFilter.pixelize16Bit(exact)
        val outSquare = PixelCoverFilter.pixelize16Bit(square)

        try {
            assertEquals(272, outPortrait.width)
            assertEquals(408, outPortrait.height)
            assertEquals(288, outLandscape.width)
            assertEquals(192, outLandscape.height)
            assertEquals(288, outExact.width)
            assertEquals(408, outExact.height)
            assertEquals(288, outSquare.width)
            assertEquals(288, outSquare.height)

            assertFalse(portrait.isRecycled)
            assertFalse(landscape.isRecycled)
            assertFalse(exact.isRecycled)
            assertFalse(square.isRecycled)
            assertNotSame(exact, outExact)
        } finally {
            portrait.recycle()
            landscape.recycle()
            exact.recycle()
            square.recycle()
            outPortrait.recycle()
            outLandscape.recycle()
            outExact.recycle()
            outSquare.recycle()
        }
    }

    @Test
    fun pixelize16BitQuantizesColorsIntoCrispPixelBlocks() {
        val source = createBitmap(288, 408)
        for (y in 0 until source.height) {
            for (x in 0 until source.width) {
                val r = (x * 255) / (source.width - 1)
                val g = (y * 255) / (source.height - 1)
                val b = ((x + y) * 255) / (source.width + source.height - 2)
                source[x, y] = Color.rgb(r, g, b)
            }
        }

        val result = PixelCoverFilter.pixelize16Bit(
            source = source,
            targetWidth = 288,
            targetHeight = 408,
            gridWidth = 48
        )
        try {
            val blockSize = 6 // 288 / 48
            val allowedChannelLevels = setOf(0, 36, 73, 109, 146, 182, 219, 255)
            val observedColors = HashSet<Int>()

            // Inspect interior blocks away from left spine crease and corner rivets.
            for (gy in 5 until 63) {
                for (gx in 5 until 43) {
                    val baseX = gx * blockSize
                    val baseY = gy * blockSize
                    val expectedColor = result[baseX, baseY]
                    observedColors.add(expectedColor)

                    assertTrue(
                        "Red channel ${Color.red(expectedColor)} must be quantized",
                        Color.red(expectedColor) in allowedChannelLevels
                    )
                    assertTrue(
                        "Green channel ${Color.green(expectedColor)} must be quantized",
                        Color.green(expectedColor) in allowedChannelLevels
                    )
                    assertTrue(
                        "Blue channel ${Color.blue(expectedColor)} must be quantized",
                        Color.blue(expectedColor) in allowedChannelLevels
                    )

                    for (dy in 0 until blockSize) {
                        for (dx in 0 until blockSize) {
                            assertEquals(
                                "Pixel ($baseX+$dx, $baseY+$dy) must match nearest-neighbor block",
                                expectedColor,
                                result[baseX + dx, baseY + dy]
                            )
                        }
                    }
                }
            }

            assertTrue("Quantized gradient should retain multiple distinct palette colors", observedColors.size > 16)
        } finally {
            source.recycle()
            result.recycle()
        }
    }

    @Test
    fun pixelize16BitDrawsThreeBandSpineCreaseAndCornerRivets() {
        val source = createBitmap(288, 408)
        val parchment = Color.rgb(219, 182, 146)
        source.eraseColor(parchment)

        val result = PixelCoverFilter.pixelize16Bit(source)
        try {
            val midY = 204
            val outerShadow = result[1, midY]
            val creaseHighlight = result[4, midY]
            val innerShadow = result[7, midY]
            val interior = result[120, midY]

            assertEquals(parchment, interior)
            assertTrue(
                "Outer spine band must be darker than interior",
                luminance(outerShadow) < luminance(interior)
            )
            assertTrue(
                "Crease highlight band must be brighter than outer shadow",
                luminance(creaseHighlight) > luminance(outerShadow)
            )
            assertTrue(
                "Crease highlight band must be brighter than inner shadow",
                luminance(creaseHighlight) > luminance(innerShadow)
            )
            assertTrue(
                "Inner spine band must be darker than interior",
                luminance(innerShadow) < luminance(interior)
            )

            // Verify discreet gold/dark rivets near top-left and top-right corners.
            val topLeftRivetGlint = result[11, 3]
            val topLeftRivetBevel = result[15, 7]
            val topRightRivetGlint = result[279, 3]
            val topRightRivetBevel = result[283, 7]

            assertNotEquals(interior, topLeftRivetGlint)
            assertNotEquals(interior, topLeftRivetBevel)
            assertEquals(topLeftRivetGlint, topRightRivetGlint)
            assertEquals(topLeftRivetBevel, topRightRivetBevel)
            assertTrue(luminance(topLeftRivetGlint) > luminance(topLeftRivetBevel))
        } finally {
            source.recycle()
            result.recycle()
        }
    }

    @Test
    fun pixelCoversPreferenceDefaultsToTrueAndPersistsToggle() {
        assertEquals("pixel_covers_16bit", LocalCoverThumbnails.PREF_PIXEL_COVERS)
        assertTrue(LocalCoverThumbnails.isPixelCoversEnabled(context))

        LocalCoverThumbnails.setPixelCoversEnabled(context, false)
        assertFalse(LocalCoverThumbnails.isPixelCoversEnabled(context))
        val storedFalse = context.getSharedPreferences("library_view", Context.MODE_PRIVATE)
            .getBoolean(LocalCoverThumbnails.PREF_PIXEL_COVERS, true)
        assertFalse(storedFalse)

        LocalCoverThumbnails.setPixelCoversEnabled(context, true)
        assertTrue(LocalCoverThumbnails.isPixelCoversEnabled(context))
    }

    @Test
    fun localCoverThumbnailsCachesLosslessPngForPixelizedAndJpgForRaw() = runBlocking {
        val coverBmp = createBitmap(200, 300)
        coverBmp.eraseColor(Color.rgb(73, 146, 219))
        val pngBytes = ByteArrayOutputStream().use { baos ->
            assertTrue(coverBmp.compress(Bitmap.CompressFormat.PNG, 100, baos))
            baos.toByteArray()
        }
        coverBmp.recycle()

        val cbzFile = tempFolder.newFile("sample_cover.cbz")
        ZipOutputStream(cbzFile.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("001.png"))
            zip.write(pngBytes)
            zip.closeEntry()
        }

        val book = LocalBook(
            id = "book-px-1",
            title = "Test Cover",
            author = "Autor",
            filePath = cbzFile.absolutePath,
            format = "cbz"
        )

        val rawThumb = LocalCoverThumbnails.get(context, book, pixelized = false)
        assertNotNull(rawThumb)
        assertTrue(rawThumb!!.name.endsWith(".jpg"))
        assertTrue(rawThumb.exists())

        val pixelThumb = LocalCoverThumbnails.get(context, book, pixelized = true)
        assertNotNull(pixelThumb)
        assertTrue(pixelThumb!!.name.endsWith("_px16.png"))
        assertTrue(pixelThumb.exists())
        assertNotEquals(rawThumb.name, pixelThumb.name)

        val header = pixelThumb.readBytes()
        assertEquals(0x89.toByte(), header[0])
        assertEquals(0x50.toByte(), header[1])
        assertEquals(0x4E.toByte(), header[2])
        assertEquals(0x47.toByte(), header[3])

        val decoded = BitmapFactory.decodeFile(pixelThumb.absolutePath)
        assertNotNull(decoded)
        assertEquals(272, decoded!!.width)
        assertEquals(408, decoded.height)
        decoded.recycle()
    }

    private fun luminance(argb: Int): Double =
        0.299 * Color.red(argb) + 0.587 * Color.green(argb) + 0.114 * Color.blue(argb)
}
