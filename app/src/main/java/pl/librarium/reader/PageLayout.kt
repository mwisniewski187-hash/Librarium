package pl.librarium.reader

/** Pure layout decisions kept separate from Android UI so they can be unit-tested. */
object PageLayout {
    /** Based on available width (dp), not the advertised tablet diagonal. */
    fun spreadColumns(availableWidthDp: Int, requestedTwoUp: Boolean): Int =
        if (requestedTwoUp && availableWidthDp >= 840) 2 else 1

    fun clampPage(requested: Int, pageCount: Int): Int =
        requested.coerceIn(0, (pageCount - 1).coerceAtLeast(0))

    fun nextChapter(current: Int, change: Int, count: Int): Int =
        (current + change).coerceIn(0, (count - 1).coerceAtLeast(0))
}
