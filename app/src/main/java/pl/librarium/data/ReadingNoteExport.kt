package pl.librarium.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Portable UTF-8 share text. No external storage or network permission required. */
object ReadingNoteExport {
    private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    /** Portable Markdown with preserved quote/highlight colors. */
    fun markdown(notes: List<ReaderNote>, books: List<LocalBook>): String {
        val names = books.associateBy { it.id }
        val body = buildString {
            appendLine("# Librarium — notatki z lektur")
            appendLine()
            notes.sortedByDescending { it.createdAt }.take(1000).forEach { n ->
                val book = names[n.bookId]
                appendLine("## " + (book?.title ?: "Nieznana książka").replace("\n", " "))
                appendLine("Rozdział " + (n.chapter + 1) + " · " +
                    Instant.ofEpochMilli(n.createdAt).atZone(ZoneId.systemDefault()).format(dateFormat))
                appendLine()
                if (n.quote.isNotBlank()) {
                    for (line in n.quote.take(2000).lines()) appendLine("> " + line)
                    appendLine()
                }
                if (n.comment.isNotBlank()) appendLine(n.comment.take(4000).replace("\r", "") + "\n")
                appendLine("*Kolor zaznaczenia: " + n.highlightColor + "*")
                appendLine()
                appendLine("---")
                appendLine()
            }
        }
        return body.take(250_000)
    }

    /** Structured, portable JSON for other note-taking software; no hidden account data. */
    fun json(notes: List<ReaderNote>, books: List<LocalBook>): String {
        val index = books.associateBy { it.id }
        val data = org.json.JSONArray()
        notes.sortedBy { it.createdAt }.take(1000).forEach { note ->
            val book = index[note.bookId]
            data.put(org.json.JSONObject().apply {
                put("book_id", note.bookId)
                put("title", book?.title.orEmpty())
                put("author", book?.author.orEmpty())
                put("chapter", note.chapter)
                put("fraction", note.fraction.toDouble())
                put("quote", note.quote.take(2000))
                put("comment", note.comment.take(4000))
                put("highlight_color", note.highlightColor)
                put("created_at", note.createdAt)
            })
        }
        return org.json.JSONObject().apply {
            put("format", "LibrariumAnnotations")
            put("version", 1)
            put("notes", data)
        }.toString(2)
    }

    fun format(notes: List<ReaderNote>, books: List<LocalBook>): String {
        val names = books.associateBy { it.id }
        val body = buildString {
            appendLine("LIBRARIUM — DZIENNIK CZYTELNIKA")
            appendLine("Notatek: ${notes.size}")
            appendLine("—".repeat(40))
            notes.sortedByDescending { it.createdAt }.forEach { note ->
                val book = names[note.bookId]
                appendLine()
                appendLine(book?.title ?: "Nieznana książka")
                book?.author?.takeIf { it.isNotBlank() }?.let { appendLine("Autor: $it") }
                appendLine("Rozdział ${note.chapter + 1} · ${Instant.ofEpochMilli(note.createdAt).atZone(ZoneId.systemDefault()).format(dateFormat)}")
                if (note.quote.isNotBlank()) appendLine("Cytat: ${note.quote}")
                if (note.comment.isNotBlank()) appendLine("Notatka: ${note.comment}")
                appendLine("—".repeat(40))
            }
        }
        return if (body.length > 180_000) body.take(179_900) +
            "\n[EKSPORT SKRÓCONY: za dużo tekstu do udostępnienia w jednej wiadomości]" else body
    }
}
