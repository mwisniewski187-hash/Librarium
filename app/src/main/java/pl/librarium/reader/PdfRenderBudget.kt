package pl.librarium.reader

import kotlin.math.sqrt

/**
 * Bounds PDF raster allocations for tiny previews, OCR and full-size rendering.
 * Limits output pixel count as well as each dimension; avoids out-of-memory
 * failures on poster-sized and unusually elongated PDFs.
 */
internal object PdfRenderBudget {
    const val MAX_EDGE = 4096
    const val MAX_PIXELS = 8_000_000

    fun dimensions(
        pageWidth: Int,
        pageHeight: Int,
        requestedWidth: Int = 1800
    ): Pair<Int, Int> {
        require(pageWidth > 0 && pageHeight > 0) { "Nieprawidłowy rozmiar PDF" }
        val ratio = minOf(
            3.0,
            requestedWidth.coerceIn(1, MAX_EDGE).toDouble() / pageWidth,
            MAX_EDGE.toDouble() / pageHeight,
            sqrt(MAX_PIXELS.toDouble() / (pageWidth.toDouble() * pageHeight))
        )
        val width = (pageWidth * ratio).toInt().coerceIn(1, MAX_EDGE)
        val height = (pageHeight * ratio).toInt().coerceIn(1, MAX_EDGE)
        return width to height
    }
}
