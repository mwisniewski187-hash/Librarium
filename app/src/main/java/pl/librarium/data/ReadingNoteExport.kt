package pl.librarium.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Portable UTF-8 share text. No external storage or network permission required. */
object ReadingNoteExport {
    private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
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
                if (!book?.author.isNullOrBlank()) appendLine("Autor: ${book!!.author}")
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
