package pl.librarium.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomReadingPaletteTest {
    @Test fun whitePaperNeverShowsWhiteInk() {
        val c = ReadingPalettes.custom(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt())
        assertTrue("Text contrast must be strong", ReadingPalettes.contrast(c) >= 4.5)
        assertTrue("Link contrast must be readable",
            ReadingPalettes.contrast(c.copy(foreground = c.accent)) >= 4.5)
    }

    @Test fun blackPaperNeverShowsBlackInk() {
        val c = ReadingPalettes.custom(0xFF000000.toInt(), 0xFF000000.toInt(), 0xFF000000.toInt())
        assertTrue(ReadingPalettes.contrast(c) >= 4.5)
    }

    @Test fun respectsContrastfulCustomInk() {
        val c = ReadingPalettes.custom(0xFFFFFDF7.toInt(), 0xFF101820.toInt(), 0xFF205D43.toInt())
        assertEquals(0xFF101820L, c.foreground)
    }
}
