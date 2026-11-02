package pl.librarium

/** Pure presentation logic shared by the tablet shelf and its offline JVM tests. */
object LibraryShelf {
    fun <T> arrange(
        items: List<T>, query: String, category: String, sorting: String,
        title: (T) -> String, author: (T) -> String, format: (T) -> String,
        lastReadAt: (T) -> Long, addedAt: (T) -> Long
    ): List<T> {
        val q = query.trim()
        val visible = items.filter { item ->
            (q.isEmpty() || title(item).contains(q, ignoreCase = true) ||
                author(item).contains(q, ignoreCase = true)) &&
            when (category) {
                "EPUB" -> format(item).equals("epub", ignoreCase = true)
                "PDF" -> format(item).equals("pdf", ignoreCase = true)
                "Czytane" -> lastReadAt(item) > 0L
                else -> true
            }
        }
        return when (sorting) {
            "Tytuł A–Z" -> visible.sortedBy { title(it).lowercase() }
            "Autor A–Z" -> visible.sortedBy { author(it).lowercase() }
            "Ostatnio czytane" -> visible.sortedWith(compareByDescending<T> { lastReadAt(it) }.thenBy { title(it) })
            else -> visible.sortedByDescending { addedAt(it) }
        }
    }
}
