package pl.librarium.data

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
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

    @Test fun structuredJsonRetainsLocationAndEscapesQuotes() {
        val book = LocalBook("b1", "Tytuł \"cytatu\"", "Autor", "/nowhere.epub", "epub")
        val note = ReaderNote(17, "b1", 4, .42f, "Cytat \"ważny\"", "Komentarz", 1700000000000L)
        val data = org.json.JSONObject(ReadingNoteExport.json(listOf(note), listOf(book)))
        assertEquals("LibrariumAnnotations", data.getString("format"))
        assertEquals(1, data.getInt("version"))
        val item = data.getJSONArray("notes").getJSONObject(0)
        assertEquals("Tytuł \"cytatu\"", item.getString("title"))
        assertEquals("Cytat \"ważny\"", item.getString("quote"))
        assertEquals(4, item.getInt("chapter"))
        assertEquals(.42, item.getDouble("fraction"), .001)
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
