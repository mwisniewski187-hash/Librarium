package pl.librarium.reader

import org.junit.Assert.*
import org.junit.Test

class PdfRenderBudgetTest {
    @Test fun ordinaryPdfRendersAtRequestedWidth() {
        val (w, h) = PdfRenderBudget.dimensions(600, 900, 1800)
        assertEquals(1800, w)
        assertEquals(2700, h)
    }

    @Test fun thumbnailNeverAllocatesWideBitmapForOversizedPage() {
        val (w, h) = PdfRenderBudget.dimensions(35_000, 49_000, 230)
        assertTrue(w <= 230)
        assertTrue(h <= PdfRenderBudget.MAX_EDGE)
        assertTrue(w.toLong() * h <= PdfRenderBudget.MAX_PIXELS)
        assertTrue(w > 0 && h > 0)
    }

    @Test fun extremeAspectRatiosAndLargePageStayMemorySafe() {
        val sizes = listOf(
            1 to 100_000, 100_000 to 1, 90_000 to 90_000,
            50_000 to 1_000, 600 to 900
        )
        for ((pw, ph) in sizes) {
            val (w, h) = PdfRenderBudget.dimensions(pw, ph, 1800)
            assertTrue("$pw x $ph -> $w x $h", w in 1..PdfRenderBudget.MAX_EDGE)
            assertTrue("$pw x $ph -> $w x $h", h in 1..PdfRenderBudget.MAX_EDGE)
            assertTrue(w.toLong() * h <= PdfRenderBudget.MAX_PIXELS)
        }
    }

    @Test fun invalidPdfDimensionsCannotReachBitmapAllocation() {
        assertThrows(IllegalArgumentException::class.java) {
            PdfRenderBudget.dimensions(0, 100)
        }
        assertThrows(IllegalArgumentException::class.java) {
            PdfRenderBudget.dimensions(100, -1)
        }
    }
}
