package pl.librarium.reader

/** All values are independent of Android: presets can be regression-tested on the JVM. */
data class ReadingPreset(
    val title: String,
    val fontPercent: Int,
    val textWidthDp: Int,
    val marginDp: Int,
    val lineHeightPercent: Int,
    val theme: Int,
    val fontFamily: Int
)

object ReadingPresets {
    val presets = listOf(
        ReadingPreset("Klasyczna książka", 110, 720, 28, 172, 0, 0),
        ReadingPreset("Komfort na tablecie", 122, 680, 38, 180, 2, 0),
        ReadingPreset("Czytanie nocne", 114, 660, 34, 178, 1, 0),
        ReadingPreset("Większy tekst", 155, 640, 26, 190, 0, 1)
    )
    fun find(title: String): ReadingPreset? = presets.firstOrNull { it.title == title }
}
