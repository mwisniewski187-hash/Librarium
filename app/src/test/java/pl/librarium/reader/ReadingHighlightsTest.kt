package pl.librarium.reader

import pl.librarium.data.ReaderNote
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReadingHighlightsTest {
    @Test fun onlyCurrentChapterNotesAndColorsBecomeJsonEscapedJs() {
        val script = ReadingHighlights.script(listOf(
            ReaderNote(1,"b",2,.5f,"He said: \"Hello\"","",1,"mint"),
            ReaderNote(2,"b",3,.2f,"NEXT CHAPTER","",2,"rose")
        ),2)
        assertTrue(script.contains("#9dd8bd"))
        assertTrue(script.contains("Hello"))
        assertTrue(script.contains("\\\"Hello\\\""))
        assertFalse(script.contains("NEXT CHAPTER"))
        assertFalse(script.contains("#f3aebc"))
        assertTrue(script.contains("data-librarium-highlight"))
    }
}
