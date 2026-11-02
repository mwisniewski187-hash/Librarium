package pl.librarium.reader

import kotlin.math.ceil

/** Word-based reading time estimation. No telemetry, no network or account required. */
object ReadingTime {
    fun words(text: String): Int = Regex("\\S+").findAll(text.trim()).count()

    fun remainingMinutes(chapterWords: List<Int>, chapter: Int, fraction: Float, wordsPerMinute: Int = 220): Int {
        if (chapterWords.isEmpty()) return 0
        val current = chapter.coerceIn(0, chapterWords.lastIndex)
        val progress = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        val remaining = chapterWords[current].coerceAtLeast(0) * (1f - progress) +
            chapterWords.drop(current + 1).sumOf { it.coerceAtLeast(0) }
        return ceil(remaining / wordsPerMinute.coerceIn(80, 800)).toInt().coerceAtLeast(0)
    }

    fun chapterMinutes(words: Int, fraction: Float, wordsPerMinute: Int = 220): Int =
        remainingMinutes(listOf(words), 0, fraction, wordsPerMinute)
}
