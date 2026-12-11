package pl.librarium.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.librarium.data.ReaderNote

class ReaderNotesExporterTest {
    @Test
    fun exportToMarkdownFormatsChapterBadgeQuoteCommentAndTimestamp() {
        val notes = listOf(
            ReaderNote(
                id = 2L,
                bookId = "b1",
                chapter = 4,
                fraction = 0.7f,
                quote = "Drugi cytat\nz nową linią",
                comment = "Komentarz do rozdziału 5",
                createdAt = 1_700_000_000_000L,
                highlightColor = "mint"
            ),
            ReaderNote(
                id = 1L,
                bookId = "b1",
                chapter = 0,
                fraction = 0.25f,
                quote = "Pierwszy cytat",
                comment = "Ważna myśl",
                createdAt = 1_700_000_100_000L,
                highlightColor = "rose"
            )
        )

        val md = ReaderNotesExporter.exportToMarkdown("Solaris", "Stanisław Lem", notes)
        assertTrue(md.startsWith("# Solaris"))
        assertTrue(md.contains("*Autor: Stanisław Lem*"))
        assertTrue(md.contains("## Rozdział 1"))
        assertTrue(md.contains("## Rozdział 5"))
        assertTrue(md.contains("🌸 Różowy"))
        assertTrue(md.contains("🟢 Miętowy"))
        assertTrue(md.contains("> Pierwszy cytat"))
        assertTrue(md.contains("> Drugi cytat"))
        assertTrue(md.contains("> z nową linią"))
        assertTrue(md.contains("Ważna myśl"))
        assertTrue(md.contains("Komentarz do rozdziału 5"))
        assertTrue(Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}""").containsMatchIn(md))

        // Chapter 1 must appear before Chapter 5
        assertTrue(md.indexOf("## Rozdział 1") < md.indexOf("## Rozdział 5"))
    }

    @Test
    fun exportToMarkdownHandlesEmptyNotesAndBlankTitle() {
        val md = ReaderNotesExporter.exportToMarkdown("  \n ", "", emptyList())
        assertTrue(md.contains("# Bez tytułu"))
        assertTrue(md.contains("Brak zapisanych notatek"))
        assertFalse(md.contains("*Autor:"))
    }

    @Test
    fun colorBadgeMapsAllSupportedHighlightColors() {
        assertEquals("🟡 Żółty", ReaderNotesExporter.colorBadge("yellow"))
        assertEquals("🟢 Miętowy", ReaderNotesExporter.colorBadge("mint"))
        assertEquals("🌸 Różowy", ReaderNotesExporter.colorBadge("rose"))
        assertEquals("🔵 Niebieski", ReaderNotesExporter.colorBadge("blue"))
        assertEquals("🟡 Żółty", ReaderNotesExporter.colorBadge("unknown"))
    }
}
