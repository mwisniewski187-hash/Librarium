package pl.librarium.reader

import org.junit.Assert.*
import org.junit.Test

class PdfPageJumpTest {
    @Test fun coverAndLastPageUseOneBasedNumbers() {
        assertEquals(0, PdfPageJump.pageIndex("1", 468))
        assertEquals(467, PdfPageJump.pageIndex("468", 468))
        assertEquals(38, PdfPageJump.pageIndex(" 039 ", 468))
    }

    @Test fun invalidInputsAreRejectedWithoutJumping() {
        for (value in listOf("", "0", "-1", "469", "1.2", "1e3", "12a", "2147483648", "9999999999999")) {
            assertNull(value, PdfPageJump.pageIndex(value, 468))
        }
        assertNull(PdfPageJump.pageIndex("1", 0))
        assertNull(PdfPageJump.pageIndex("12", -5))
    }

    @Test fun validLargeDocumentPageIsPrecise() {
        assertEquals(19875, PdfPageJump.pageIndex("19876", 20000))
        assertEquals(19999, PdfPageJump.pageIndex("20000", 20000))
    }
}
