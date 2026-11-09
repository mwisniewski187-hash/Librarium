package pl.librarium.reader

import org.junit.Assert.*
import org.junit.Test
import pl.librarium.data.Bookmark

class ReaderJumpTest {
    @Test fun searchJumpIsClampedAndOverridesOldDomAnchor() {
        val jump = ReaderJump.search(3, 0.73f, "   Szukana fraza  ")
        assertEquals(3, jump.chapter)
        assertEquals(0.73f, jump.fraction!!, .0001f)
        assertEquals("Szukana fraza", jump.highlightQuery)
        assertTrue(jump.overridesSavedAnchor(3))
        assertFalse(jump.overridesSavedAnchor(2))
        assertEquals(7, jump.pageIndex(11))
    }

    @Test fun invalidSearchFractionFallsBackToChapterStart() {
        assertEquals(0f, ReaderJump.search(-10, Float.NaN, "").fraction!!, .0001f)
        assertEquals(0f, ReaderJump.search(0, Float.POSITIVE_INFINITY, "x").fraction!!, .0001f)
        assertNull(ReaderJump.search(0, .2f, " ").highlightQuery)
        assertEquals(1f, ReaderJump.search(0, 99f, "x").fraction!!, .0001f)
    }

    @Test fun oldScrollingBookmarkRetainsScrollOffset() {
        val jump = ReaderJump.bookmark(Bookmark(12, "b", 4, 1120, "Stary znacznik"))
        assertNull(jump.fraction)
        assertEquals(1120, jump.scrollY)
        assertEquals(0, jump.pageIndex(100))
    }

    @Test fun newBookmarkUsesReflowSafeFraction() {
        val jump = ReaderJump.bookmark(Bookmark(10, "b", 8, 9999, "Miejsce", .51f))
        assertEquals(.51f, jump.fraction!!, .0001f)
        assertNull(jump.scrollY)
        assertEquals(5, jump.pageIndex(11))
    }

    @Test fun invalidBookmarkFractionIsNotUsed() {
        val jump = ReaderJump.bookmark(Bookmark(10,"b",1,84,"x",Float.NaN))
        assertNull(jump.fraction)
        assertEquals(84,jump.scrollY)
    }
}
