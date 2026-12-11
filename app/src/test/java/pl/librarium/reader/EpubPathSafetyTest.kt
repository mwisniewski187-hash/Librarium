package pl.librarium.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpubPathSafetyTest {
    @Test fun rejectsTraversalAndAbsolutePaths() {
        assertNull(EpubArchive.safeEntry("../outside.xhtml"))
        assertNull(EpubArchive.safeEntry("OPS/../../outside.xhtml"))
        assertNull(EpubArchive.safeEntry("/etc/passwd"))
        assertNull(EpubArchive.safeEntry("OPS\\\\chapter.xhtml"))
        assertNull(EpubArchive.safeEntry("OPS/evil\u0000.xhtml"))
    }

    @Test fun resolvesValidRelativePathsWithinArchive() {
        assertEquals("OPS/text/chapter.xhtml",
            EpubArchive.resolveRelative("OPS/package.opf", "text/chapter.xhtml#section"))
        assertEquals("OPS/styles/book.css",
            EpubArchive.resolveRelative("OPS/text/chapter.xhtml", "../styles/book.css"))
        assertEquals("OPS/text/chapter.xhtml",
            EpubArchive.safeEntry("OPS/./text/chapter.xhtml"))
    }
}
