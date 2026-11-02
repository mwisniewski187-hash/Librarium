package pl.librarium.reader

import org.junit.Assert.*
import org.junit.Test

/** Android Gradle unit tests for features that must remain stable on a 13-inch tablet. */
class TabletReadingTest {
    @Test fun firstPdfPageIsCoverOnRightAndThenFacingPairs() {
        assertEquals(null to 0, PdfSpread.pages(0, 8, true))
        assertEquals(1 to 2, PdfSpread.pages(1, 8, true))
        assertEquals(3 to 4, PdfSpread.pages(4, 8, true))
        assertEquals(7 to null, PdfSpread.pages(7, 8, true))
        assertEquals(0, PdfSpread.previous(1, 8, true))
        assertEquals(1, PdfSpread.next(0, 8, true))
        assertEquals(3, PdfSpread.next(1, 8, true))
        assertEquals(7, PdfSpread.next(7, 8, true))
    }

    @Test fun pdfNavigationWorksOnSinglePageAndMalformedBounds() {
        assertEquals(2 to null, PdfSpread.pages(2, 8, false))
        assertEquals(3, PdfSpread.next(2, 8, false))
        assertEquals(1, PdfSpread.previous(2, 8, false))
        assertEquals(null to null, PdfSpread.pages(0, 0, true))
        assertEquals(0, PdfSpread.start(50, 0, true))
        assertEquals(0, PdfSpread.next(0, 1, true))
    }

    @Test fun scrollPositionsSurviveScreenChangesAndBadInput() {
        val fraction = ReadingPosition.scrollFraction(300, 1000, 400)
        assertEquals(.5f, fraction, .001f)
        assertEquals(300, ReadingPosition.scrollOffset(fraction, 1000, 400))
        assertEquals(600, ReadingPosition.scrollOffset(1f, 1000, 400))
        assertEquals(0, ReadingPosition.scrollOffset(Float.NaN, 1000, 400))
        assertEquals(0f, ReadingPosition.scrollFraction(100, 100, 400), .001f)
        assertEquals(0f, ReadingPosition.bookProgress(0, 0, 1f), .001f)
    }

    @Test fun presetsHaveLegibleAndSafeLimits() {
        assertTrue(ReadingPresets.presets.size >= 4)
        assertEquals(2, ReadingPresets.find("Komfort na tablecie")?.theme)
        assertTrue(ReadingPresets.presets.all {
            it.fontPercent in 80..180 && it.textWidthDp in 480..1000 &&
                it.marginDp in 12..64 && it.lineHeightPercent in 130..210 &&
                it.theme in 0..2 && it.fontFamily in 0..2
        })
    }
}
