package pl.librarium.data

import org.junit.Assert.*
import org.junit.Test

class ReadingNoteExportTest {
    @Test fun exportIncludesBookSourceQuoteAndPrivateComment() {
        val book = LocalBook("b1", "Szum morza", "Jan Autor", "/nowhere.epub", "epub")
        val note = ReaderNote(1, "b1", 2, .65f, "Cytat próbny", "Moja uwaga", 1700000000000L)
        val exported = ReadingNoteExport.format(listOf(note), listOf(book))
        assertTrue(exported.contains("Szum morza"))
        assertTrue(exported.contains("Jan Autor"))
        assertTrue(exported.contains("Rozdział 3"))
        assertTrue(exported.contains("Cytat próbny"))
        assertTrue(exported.contains("Moja uwaga"))
    }

    @Test fun emptyJournalDoesNotLeakOtherContent() {
        val exported = ReadingNoteExport.format(emptyList(), emptyList())
        assertTrue(exported.contains("Notatek: 0"))
        assertFalse(exported.contains("Cytat:"))
    }

    @Test fun sharePayloadIsBounded() {
        val note = ReaderNote(1, "a", 0, 0f, "x".repeat(190000), "", 1700000000000L)
        val data = ReadingNoteExport.format(listOf(note), emptyList())
        assertTrue(data.length <= 180100)
        assertTrue(data.contains("EKSPORT SKRÓCONY"))
    }
}
