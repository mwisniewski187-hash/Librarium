package pl.librarium.reader

import org.junit.Assert.*
import org.junit.Test

class PageTurnScriptTest {
    @Test fun smoothPageTurnUsesRafAndCubicEasingNotBrowserSmoothScrolling() {
        val script = PageTurnScript.build(5, 1, 370, 1)
        assertTrue(script.contains("requestAnimationFrame"))
        assertTrue(script.contains("cancelAnimationFrame"))
        assertTrue(script.contains("Math.pow(-2 * t + 2, 3)"))
        assertTrue(script.contains("var target = 5 * window.innerWidth"))
        assertTrue(script.contains("var duration = 370"))
        assertFalse(script.contains("behavior:'smooth'"))
        assertFalse(script.contains("document.body.classList.add('librarium-leaf')"))
    }

    @Test fun animatedPageCurlIsDirectionalAndDoesNotRotateBookText() {
        val script = PageTurnScript.build(3, 2, 420, -1)
        assertTrue(script.contains("var sign = -1"))
        assertTrue(script.contains("rotateY("))
        assertTrue(script.contains("librarium-page-turn-effect"))
        assertFalse(script.contains("document.body.style.transform"))
    }

    @Test fun motionSettingsAreClampedAndCancelRemovesOverlay() {
        val script = PageTurnScript.build(-50, 99, 8000, -9)
        assertTrue(script.contains("var target = 0 * window.innerWidth"))
        assertTrue(script.contains("var mode = 2"))
        assertTrue(script.contains("var duration = 850"))
        assertTrue(PageTurnScript.cancel().contains("cancelAnimationFrame"))
        assertTrue(PageTurnScript.cancel().contains("e.remove()"))
    }
}
