package pl.librarium.reader

import org.junit.Assert.*
import org.junit.Test

class ReadingExperienceTest {
    @Test fun tabletSpreadDependsOnWindowWidth() {
        assertEquals(1, PageLayout.spreadColumns(600, true))
        assertEquals(1, PageLayout.spreadColumns(839, true))
        assertEquals(2, PageLayout.spreadColumns(840, true))
        assertEquals(1, PageLayout.spreadColumns(1200, false))
    }

    @Test fun bookmarksNeverPointBeyondLastPage() {
        assertEquals(0, PageLayout.clampPage(-3, 12))
        assertEquals(11, PageLayout.clampPage(90, 12))
        assertEquals(0, PageLayout.clampPage(1, 0))
    }

    @Test fun progressSurvivesFontAndOrientationReflow() {
        assertEquals(0.5f, ReadingPosition.fraction(9, 19), 0.0001f)
        assertEquals(50, ReadingPosition.page(0.5f, 101))
        assertEquals(0, ReadingPosition.page(Float.NaN, 100))
        assertEquals(80, ReadingPosition.page(0.8f, 101))
        assertEquals(.45f, ReadingPosition.bookProgress(4, 10, .5f), 0.0001f)
    }

    @Test fun speechChunksDoNotDropText() {
        val input = "Lorem ipsum dolor sit amet. ".repeat(500)
        val chunks = SpeechChunks.fromText(input, 100)
        assertTrue(chunks.size > 10)
        assertTrue(chunks.all { it.length <= 100 })
        assertEquals(input.trim(), chunks.joinToString(" "))
    }
}
