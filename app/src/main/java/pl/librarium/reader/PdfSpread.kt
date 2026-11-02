package pl.librarium.reader

/** Book-like LTR PDF spreads: cover 1 alone on the right, then 2–3, 4–5, etc. */
object PdfSpread {
    fun start(page: Int, totalPages: Int, twoUp: Boolean): Int {
        if (totalPages <= 0) return 0
        val clamped = page.coerceIn(0, totalPages - 1)
        return if (!twoUp || clamped == 0) clamped else 1 + (clamped - 1) / 2 * 2
    }

    /** Pair of page indices (null means the left page beside the cover is empty). */
    fun pages(page: Int, totalPages: Int, twoUp: Boolean): Pair<Int?, Int?> {
        if (totalPages <= 0) return null to null
        val first = start(page, totalPages, twoUp)
        if (!twoUp) return first to null
        if (first == 0) return null to 0
        return first to (first + 1).takeIf { it < totalPages }
    }

    fun next(page: Int, totalPages: Int, twoUp: Boolean): Int {
        val first = start(page, totalPages, twoUp)
        return start((first + if (!twoUp || first == 0) 1 else 2), totalPages, twoUp)
    }

    fun previous(page: Int, totalPages: Int, twoUp: Boolean): Int {
        val first = start(page, totalPages, twoUp)
        return start((first - if (!twoUp || first == 1) 1 else 2).coerceAtLeast(0), totalPages, twoUp)
    }
}
