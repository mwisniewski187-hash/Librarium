package pl.librarium.reader

import pl.librarium.data.ReaderNote
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Exports a single book's highlights and marginalia to clean, portable Markdown (.md).
 */
object ReaderNotesExporter {
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun colorBadge(color: String): String = when (color.lowercase()) {
        "mint" -> "🟢 Miętowy"
        "rose" -> "🌸 Różowy"
        "blue" -> "🔵 Niebieski"
        else -> "🟡 Żółty"
    }

    fun exportToMarkdown(
        bookTitle: String,
        author: String,
        notes: List<ReaderNote>
    ): String {
        val cleanTitle = bookTitle.replace("\r", "").replace("\n", " ").trim().ifBlank { "Bez tytułu" }
        val cleanAuthor = author.replace("\r", "").replace("\n", " ").trim()
        val zone = ZoneId.systemDefault()

        val body = buildString {
            appendLine("# $cleanTitle")
            if (cleanAuthor.isNotBlank()) {
                appendLine("*Autor: $cleanAuthor*")
            }
            appendLine()
            if (notes.isEmpty()) {
                appendLine("_Brak zapisanych notatek._")
                return@buildString
            }
            appendLine("Liczba notatek: ${notes.size}")
            appendLine()
            val sorted = notes.sortedWith(
                compareBy<ReaderNote> { it.chapter }
                    .thenBy { it.fraction }
                    .thenBy { it.createdAt }
            )
            sorted.take(1000).forEachIndexed { index, note ->
                val formattedDate = Instant.ofEpochMilli(note.createdAt)
                    .atZone(zone)
                    .format(dateFormatter)
                val badge = colorBadge(note.highlightColor)
                appendLine("## Rozdział ${note.chapter + 1}")
                appendLine("**$badge** · $formattedDate")
                appendLine()
                if (note.quote.isNotBlank()) {
                    for (line in note.quote.take(2000).replace("\r", "").lines()) {
                        appendLine("> $line")
                    }
                    appendLine()
                }
                if (note.comment.isNotBlank()) {
                    appendLine(note.comment.take(4000).replace("\r", ""))
                    appendLine()
                }
                if (index < sorted.lastIndex) {
                    appendLine("---")
                    appendLine()
                }
            }
        }
        return body.take(250_000)
    }
}
