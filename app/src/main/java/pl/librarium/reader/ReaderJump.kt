package pl.librarium.reader

import pl.librarium.data.Bookmark

/**
 * A cross-chapter destination which takes precedence over the previously saved
 * DOM anchor. Processing is postponed until WebView has measured the NEW chapter.
 * Scroll offset is retained for old bookmarks without a fractional locator.
 */
internal data class ReaderJump(
    val chapter: Int,
    val fraction: Float?,
    val scrollY: Int? = null,
    val highlightQuery: String? = null
) {
    init {
        require(chapter >= 0) { "Chapter index cannot be negative" }
        require(fraction == null || (fraction.isFinite() && fraction in 0f..1f))
        require(scrollY == null || scrollY >= 0)
    }

    companion object {
        fun search(chapter: Int, fraction: Float, query: String): ReaderJump =
            ReaderJump(
                chapter.coerceAtLeast(0),
                fraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f,
                highlightQuery = query.trim().take(160).takeIf { it.isNotBlank() }
            )

        fun bookmark(bookmark: Bookmark): ReaderJump {
            val fraction = bookmark.fraction?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
            return ReaderJump(
                bookmark.chapter.coerceAtLeast(0),
                fraction,
                scrollY = bookmark.scrollY.takeIf { it >= 0 && fraction == null }
            )
        }
    }

    fun pageIndex(pageCount: Int): Int =
        ReadingPosition.page(fraction ?: 0f, pageCount)

    /** True when the jump must ignore an older, book-wide EPUB DOM anchor. */
    fun overridesSavedAnchor(targetChapter: Int): Boolean = targetChapter == chapter
}
