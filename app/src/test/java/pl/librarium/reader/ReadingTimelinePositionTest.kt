package pl.librarium.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingTimelinePositionTest {
    @Test fun weightedProgressAndSeekingUseChapterLengths() {
        val lengths = listOf(100, 300, 600)
        assertEquals(.25f, ReadingTimelinePosition.progress(1, .5f, lengths), .00001f)
        val target = ReadingTimelinePosition.seek(.25f, lengths)
        assertEquals(1, target.chapter)
        assertEquals(.5f, target.fraction, .00001f)
        assertEquals(2, ReadingTimelinePosition.seek(.95f, lengths).chapter)
    }

    @Test fun boundariesAndBrokenMetadataAreSafe() {
        assertEquals(0f, ReadingTimelinePosition.progress(9, Float.NaN, emptyList()), 0f)
        assertEquals(0, ReadingTimelinePosition.seek(Float.NaN, listOf(0, -40)).chapter)
        assertEquals(0f, ReadingTimelinePosition.seek(-5f, listOf(0, -40)).fraction, 0f)
        assertEquals(1, ReadingTimelinePosition.seek(1f, listOf(0, -40)).chapter)
        assertEquals(1f, ReadingTimelinePosition.seek(1f, listOf(0, -40)).fraction, 0f)
        assertEquals(1f, ReadingTimelinePosition.progress(99, 10f, listOf(1, 10)), 0f)
    }

    @Test fun navigationSurvivesRoundTrip() {
        val chapters = listOf(500, 100, 1200, 15, 1400, 30)
        chapters.indices.forEach { chapter ->
            listOf(0f, .15f, .5f, .88f).forEach { fraction ->
                val progress = ReadingTimelinePosition.progress(chapter, fraction, chapters)
                val restored = ReadingTimelinePosition.seek(progress, chapters)
                assertEquals(chapter, restored.chapter)
                assertEquals(fraction, restored.fraction, .0002f)
            }
        }
    }
}
