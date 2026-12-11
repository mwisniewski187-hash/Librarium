package pl.librarium.reader

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CbzArchiveTest {
    private fun fillRect(bmp: Bitmap, left: Int, top: Int, rightExclusive: Int, bottomExclusive: Int, color: Int) {
        for (y in top until bottomExclusive) {
            for (x in left until rightExclusive) {
                bmp.setPixel(x, y, color)
            }
        }
    }

    @Test
    fun autoCropMarginsTrimsUniformWhiteBorders() {
        val bmp = Bitmap.createBitmap(100, 120, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        // Content spans x=[20..79] (width 60), y=[15..94] (height 80)
        fillRect(bmp, 20, 15, 80, 95, Color.BLACK)

        val cropped = CbzArchive.autoCropMargins(bmp)
        assertEquals(60, cropped.width)
        assertEquals(80, cropped.height)
        assertEquals(Color.BLACK, cropped.getPixel(0, 0))
        assertEquals(Color.BLACK, cropped.getPixel(59, 79))
    }

    @Test
    fun autoCropMarginsHandlesNearWhiteScannerBorderWithThreshold() {
        val bmp = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(246, 246, 244))
        fillRect(bmp, 10, 10, 90, 90, Color.rgb(30, 30, 30))

        val cropped = autoCropMargins(bmp, whiteThreshold = 242)
        assertEquals(80, cropped.width)
        assertEquals(80, cropped.height)
    }

    @Test
    fun autoCropMarginsReturnsOriginalWhenBlankOrTooSmallOrNoBorders() {
        val blank = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        blank.eraseColor(Color.WHITE)
        assertSame(blank, CbzArchive.autoCropMargins(blank))

        val tiny = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888)
        assertSame(tiny, CbzArchive.autoCropMargins(tiny))

        // Tiny speck (< 20% width/height) must not trigger destructive crop
        val speck = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        speck.eraseColor(Color.WHITE)
        speck.setPixel(50, 50, Color.BLACK)
        speck.setPixel(51, 51, Color.BLACK)
        assertSame(speck, CbzArchive.autoCropMargins(speck))

        // Full-bleed dark page has no margins to trim
        val full = Bitmap.createBitmap(60, 60, Bitmap.Config.ARGB_8888)
        full.eraseColor(Color.DKGRAY)
        assertSame(full, CbzArchive.autoCropMargins(full))
    }

    @Test
    fun naturalCompareOrdersMangaPagesCorrectly() {
        val input = listOf("page_10.jpg", "page_2.jpg", "page_1.jpg")
        val sorted = input.sortedWith { a, b -> CbzArchive.naturalCompare(a, b) }
        assertEquals(listOf("page_1.jpg", "page_2.jpg", "page_10.jpg"), sorted)
        assertTrue(CbzArchive.isSupportedImagePath("001.WEBP"))
    }
}
