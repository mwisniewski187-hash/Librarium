package pl.librarium.reader

import kotlin.math.roundToInt

/** Stable positions independent of display orientation and EPUB text reflow. */
object ReadingPosition {
    fun fraction(page: Int, pageCount: Int): Float =
        if (pageCount <= 1) 0f else (page.coerceIn(0, pageCount - 1).toFloat() / (pageCount - 1))

    fun page(fraction: Float, pageCount: Int): Int =
        if (pageCount <= 1) 0 else (fraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
            ?: 0f).times(pageCount - 1).roundToInt().coerceIn(0, pageCount - 1)

    /** Fraction for continuous scrolling, measured against the maximum scroll offset. */
    fun scrollFraction(scrollOffset: Int, contentHeight: Int, viewportHeight: Int): Float {
        val travel = (contentHeight.toLong() - viewportHeight).coerceAtLeast(0L)
        return if (travel == 0L) 0f else (scrollOffset.toLong().coerceIn(0L, travel).toDouble() / travel).toFloat()
    }

    fun scrollOffset(fraction: Float, contentHeight: Int, viewportHeight: Int): Int {
        val travel = (contentHeight.toLong() - viewportHeight).coerceAtLeast(0L)
        val value = (fraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f).toDouble()
        return (travel * value).toLong().coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
    }

    fun bookProgress(chapter: Int, chapterCount: Int, chapterFraction: Float): Float =
        if (chapterCount <= 0) 0f else
            ((chapter.coerceIn(0, chapterCount - 1) +
                (chapterFraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f)) / chapterCount)
                .coerceIn(0f, 1f)
}
