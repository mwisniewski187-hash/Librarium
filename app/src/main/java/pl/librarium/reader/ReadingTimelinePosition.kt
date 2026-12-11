package pl.librarium.reader

/**
 * A stable, word-weighted position in the entire book. Unlike page numbers it
 * survives rotation, text reflow and changes between one/two facing pages.
 * Empty chapters have a small nonzero weight to keep them navigable.
 */
data class ReadingLocation(val chapter: Int, val fraction: Float)

object ReadingTimelinePosition {
    private fun weight(words: Int): Long = words.coerceAtLeast(1).toLong()

    fun progress(chapter: Int, fraction: Float, chapterWords: List<Int>): Float {
        if (chapterWords.isEmpty()) return 0f
        val position = chapter.coerceIn(0, chapterWords.lastIndex)
        val fractionClamped = fraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        val total = chapterWords.sumOf { weight(it) }
        val before = chapterWords.take(position).sumOf { weight(it) }
        return ((before.toDouble() + weight(chapterWords[position]) * fractionClamped) / total)
            .toFloat().coerceIn(0f, 1f)
    }

    fun seek(progress: Float, chapterWords: List<Int>): ReadingLocation {
        if (chapterWords.isEmpty()) return ReadingLocation(0, 0f)
        val value = progress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        if (value == 1f) return ReadingLocation(chapterWords.lastIndex, 1f)
        val total = chapterWords.sumOf { weight(it) }
        val target = total * value.toDouble()
        var before = 0L
        for ((index, words) in chapterWords.withIndex()) {
            val current = weight(words)
            if (target < before + current || index == chapterWords.lastIndex) {
                val fraction = ((target - before) / current).toFloat().coerceIn(0f, 1f)
                return ReadingLocation(index, fraction)
            }
            before += current
        }
        return ReadingLocation(chapterWords.lastIndex, 1f)
    }
}
