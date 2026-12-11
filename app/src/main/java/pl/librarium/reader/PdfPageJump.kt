package pl.librarium.reader

/** User-facing PDF page numbers are 1-based; renderer indices are 0-based. */
internal object PdfPageJump {
    /**
     * Reject invalid/non-digit input instead of silently jumping to an unrelated
     * page; handles very large input without integer overflow.
     */
    fun parsePageNumber(raw: String, totalPages: Int): Int? {
        if (totalPages <= 0) return null
        val clean = raw.trim()
        if (clean.isEmpty() || clean.length > 9 || !clean.all { it in '0'..'9' }) return null
        val number = clean.toIntOrNull() ?: return null
        return number.takeIf { it in 1..totalPages }
    }

    fun pageIndex(raw: String, totalPages: Int): Int? =
        parsePageNumber(raw, totalPages)?.minus(1)
}
