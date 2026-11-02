package pl.librarium.reader

/** EPUB color pairs with explicit contrast. All values are opaque ARGB and CSS colors. */
data class ReadingPalette(val name: String, val background: Long, val foreground: Long, val accent: Long) {
    fun backgroundCss(): String = "#%06X".format(background and 0xFFFFFFL)
    fun foregroundCss(): String = "#%06X".format(foreground and 0xFFFFFFL)
    fun accentCss(): String = "#%06X".format(accent and 0xFFFFFFL)
}

object ReadingPalettes {
    val choices = listOf(
        ReadingPalette("Papier",    0xFFFCFBF7, 0xFF242A26, 0xFF88693C),
        ReadingPalette("Noc",      0xFF1D2522, 0xFFF0EEE6, 0xFFDAC18C),
        ReadingPalette("Sepia",    0xFFF0E2CA, 0xFF493929, 0xFF86613C),
        ReadingPalette("AMOLED",   0xFF080B0A, 0xFFE3E7E2, 0xFFBBD0BE),
        ReadingPalette("Szałwia",  0xFFE3ECE4, 0xFF243C31, 0xFF577963),
        ReadingPalette("Łupek",    0xFF263640, 0xFFF2F5F5, 0xFFB7CED8)
    )
    fun byId(id: Int): ReadingPalette = choices.getOrElse(id) { choices[0] }

    /**
     * Opaque user palette. Invalid low-contrast ink or links are replaced with
     * high-contrast colors rather than producing unreadable white-on-white EPUB.
     */
    fun custom(background: Int, ink: Int, accent: Int): ReadingPalette {
        fun opaque(value: Int) = 0xFF000000L or (value.toLong() and 0xFFFFFFL)
        val bg = opaque(background)
        val requestedInk = opaque(ink)
        val safestInk = listOf(0xFF171E1BL, 0xFFFAF8F1L).maxByOrNull {
            contrast(ReadingPalette("check", bg, it, it))
        } ?: 0xFF171E1BL
        val fg = if (contrast(ReadingPalette("check", bg, requestedInk, requestedInk)) >= 7.0)
            requestedInk else safestInk
        val link = opaque(accent)
        val safeAccent = if (contrast(ReadingPalette("check", bg, link, link)) >= 4.5)
            link else fg
        return ReadingPalette("Mój papier", bg, fg, safeAccent)
    }
    /** WCAG contrast ratio between palette ink and paper. */
    fun contrast(palette: ReadingPalette): Double {
        fun luminance(argb: Long): Double {
            fun channel(shift: Int): Double {
                val c = ((argb shr shift) and 255L).toDouble() / 255.0
                return if (c <= .04045) c / 12.92 else Math.pow((c + .055) / 1.055, 2.4)
            }
            return .2126 * channel(16) + .7152 * channel(8) + .0722 * channel(0)
        }
        val a = luminance(palette.background); val b = luminance(palette.foreground)
        return (maxOf(a, b) + .05) / (minOf(a, b) + .05)
    }
}
