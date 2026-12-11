package pl.librarium.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingPositionTest {
    @Test fun pageFractionsClampAtBounds() {
        assertEquals(0f, ReadingPosition.fraction(-10, 10), 0.0001f)
        assertEquals(1f, ReadingPosition.fraction(100, 10), 0.0001f)
        assertEquals(0, ReadingPosition.page(Float.NaN, 10))
        assertEquals(0, ReadingPosition.page(Float.NEGATIVE_INFINITY, 10))
        assertEquals(9, ReadingPosition.page(1f, 10))
        assertEquals(0, ReadingPosition.page(0.5f, 1))
    }

    @Test fun scrollRestoresRelativePositionAfterReflow() {
        val original = ReadingPosition.scrollFraction(450, 1000, 100)
        assertEquals(0.5f, original, 0.0001f)
        assertEquals(900, ReadingPosition.scrollOffset(original, 2000, 200))
        assertEquals(0, ReadingPosition.scrollOffset(Float.NaN, 100, 200))
        assertEquals(0f, ReadingPosition.scrollFraction(50, 100, 200), 0.0001f)
    }

    @Test fun chapterProgressRemainsFiniteAndBounded() {
        assertEquals(0f, ReadingPosition.bookProgress(0, 0, Float.NaN), 0.0001f)
        assertEquals(0.5f, ReadingPosition.bookProgress(1, 4, 1f), 0.0001f)
        assertEquals(1f, ReadingPosition.bookProgress(10, 4, 1f), 0.0001f)
    }
}
