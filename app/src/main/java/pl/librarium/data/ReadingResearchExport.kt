package pl.librarium.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Export research data without network activity.
 * Markdown is human-readable; JSON is versioned and preserves anchored highlights.
 */
object ReadingResearchExport {
    private val date = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private fun stamp(ms: Long): String =
        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(date)

    fun markdown(notes: List<ReaderNote>, highlights: List<ReadingHighlight>,
                 books: List<LocalBook>): String {
        val lookup = books.associateBy { it.id }
        data class Entry(val bookId: String, val createdAt: Long, val body: String)
        val entries = buildList {
            for (note in notes) add(Entry(note.bookId, note.createdAt, buildString {
                appendLine("**Notatka — rozdział ${note.chapter + 1}**")
                if (note.quote.isNotBlank()) appendLine("> ${note.quote.replace("\n", "\n> ")}")
                if (note.comment.isNotBlank()) appendLine(note.comment)
            }))
            for (highlight in highlights) add(Entry(highlight.bookId, highlight.createdAt, buildString {
                appendLine("**Podkreślenie [${HighlightColors.normalize(highlight.color)}] — rozdział ${highlight.chapter + 1}**")
                appendLine("> ${highlight.quote.replace("\n", "\n> ")}")
                if (highlight.comment.isNotBlank()) appendLine(highlight.comment)
            }))
        }.sortedWith(compareBy<Entry> { lookup[it.bookId]?.title.orEmpty() }
            .thenBy { it.createdAt })
        return buildString {
            appendLine("# Librarium — dziennik czytelnika")
            appendLine()
            appendLine("Notatki: ${notes.size} · Podkreślenia: ${highlights.size}")
            var lastBook: String? = null
            for (entry in entries) {
                if (lastBook != entry.bookId) {
                    val b = lookup[entry.bookId]
                    appendLine()
                    appendLine("## ${b?.title ?: "Nieznana książka"}")
                    if (!b?.author.isNullOrBlank()) appendLine("*${b!!.author}*")
                    appendLine()
                    lastBook = entry.bookId
                }
                appendLine("### ${stamp(entry.createdAt)}")
                appendLine(entry.body)
            }
        }
    }

    fun json(notes: List<ReaderNote>, highlights: List<ReadingHighlight>,
             books: List<LocalBook>): String {
        val bookIds = (notes.map { it.bookId } + highlights.map { it.bookId }).toSet()
        val titles = JSONArray()
        books.filter { it.id in bookIds }.forEach { book ->
            titles.put(JSONObject().put("id", book.id)
                .put("title", book.title).put("author", book.author))
        }
        val noteArray = JSONArray()
        notes.forEach { n ->
            noteArray.put(JSONObject().put("bookId", n.bookId)
                .put("chapter", n.chapter).put("fraction", n.fraction.toDouble())
                .put("quote", n.quote).put("comment", n.comment)
                .put("createdAt", n.createdAt))
        }
        val markArray = JSONArray()
        highlights.forEach { h ->
            markArray.put(JSONObject().put("bookId", h.bookId)
                .put("chapter", h.chapter).put("quote", h.quote)
                .put("anchor", h.anchor).put("color", HighlightColors.normalize(h.color))
                .put("comment", h.comment).put("createdAt", h.createdAt))
        }
        return JSONObject().put("product", "Librarium")
            .put("type", "reading-research")
            .put("schemaVersion", 1)
            .put("books", titles)
            .put("notes", noteArray)
            .put("highlights", markArray)
            .toString(2)
    }
}
