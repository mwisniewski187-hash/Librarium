package pl.librarium.reader

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EpubAnchorsTest {
    @Test fun roundTripAndChapterGuard() {
        val original = EpubTextAnchor(4, 34, "Nawet po zmianie rozmiaru tekstu")
        assertEquals(original, EpubAnchors.parse(original.encode(), 4))
        assertNull(EpubAnchors.parse(original.encode(), 5))
        assertNull(EpubAnchors.parse("corrupted", 4))
    }

    @Test fun javascriptResultParsesOnlyExpectedChapter() {
        val payload = JSONObject().put("version", 1).put("block", 5)
            .put("snippet", "Akapit z rozdziału EPUB").toString()
        val encodedJavascriptResult = JSONObject.quote(payload)
        val saved = EpubAnchors.parseJavascriptResult(encodedJavascriptResult, 3)
        assertEquals(3, saved?.chapter)
        assertEquals(5, saved?.blockIndex)
        assertEquals("Akapit z rozdziału EPUB", saved?.snippet)
    }

    @Test fun invalidPositionsAreRejected() {
        val long = EpubTextAnchor(1, 220000, "Długa nazwa akapitu")
        assertNull(EpubAnchors.parse(long.encode(), 1))
        val short = EpubTextAnchor(1, 3, "a")
        assertNull(EpubAnchors.parse(short.encode(), 1))
    }

    @Test fun restoreScriptQuotesUntrustedText() {
        val passage = "The paragraph includes \"quoted text\" and '${'$'}{}' characters."
        val script = EpubAnchors.restoreScript(EpubTextAnchor(0, 5, passage), paged = true)
        assertFalse(script.contains("JSON.parse"))
        assertTrue(script.contains("var wanted="))
        assertTrue(script.contains("return String(index)"))
        assertTrue(EpubAnchors.restoreScript(EpubTextAnchor(0, 5, passage), false).contains("return 'ok'"))
    }
}
