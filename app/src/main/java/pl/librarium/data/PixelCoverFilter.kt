package pl.librarium.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.core.graphics.scale
import androidx.core.graphics.set
import kotlin.math.roundToInt

/**
 * Pure Android Graphics pipeline that converts book cover bitmaps into crisp
 * 16-bit SNES/GBA pixel art with subtle 2x2 Bayer dithering, a 3-band book
 * spine crease along the left edge, and discreet dark-gold corner rivets.
 */
object PixelCoverFilter {

    private const val CHANNEL_LEVELS = 8
    private const val MAX_LEVEL_INDEX = CHANNEL_LEVELS - 1
    private const val DITHER_SPREAD = 0.72f

    private val BAYER_2X2 = arrayOf(
        intArrayOf(0, 2),
        intArrayOf(3, 1)
    )

    private const val SPINE_OUTER_SHADOW = 0xFF1A100A.toInt()
    private const val SPINE_CREASE_HIGHLIGHT = 0xFFFFE6B0.toInt()
    private const val SPINE_INNER_SHADOW = 0xFF23140C.toInt()

    private const val RIVET_DARK = 0xFF3B2610.toInt()
    private const val RIVET_GOLD = 0xFFC79238.toInt()
    private const val RIVET_GLINT = 0xFFF3D57C.toInt()

    /**
     * Transforms [source] into a 16-bit pixel-art cover bounded by [targetWidth] x [targetHeight]
     * while preserving the cover's aspect ratio.
     */
    fun pixelize16Bit(
        source: Bitmap,
        targetWidth: Int = 288,
        targetHeight: Int = 408,
        gridWidth: Int = 48
    ): Bitmap {
        val safeTargetW = targetWidth.coerceAtLeast(1)
        val safeTargetH = targetHeight.coerceAtLeast(1)
        val safeGridW = gridWidth.coerceAtLeast(1)

        if (source.width <= 0 || source.height <= 0) {
            return createBitmap(safeTargetW, safeTargetH)
        }

        val aspect = source.width.toFloat() / source.height.toFloat()
        val outWidth: Int
        val outHeight: Int
        if (safeTargetW / aspect <= safeTargetH) {
            outWidth = safeTargetW
            outHeight = (safeTargetW / aspect).roundToInt().coerceIn(1, safeTargetH)
        } else {
            outHeight = safeTargetH
            outWidth = (safeTargetH * aspect).roundToInt().coerceIn(1, safeTargetW)
        }

        val effectiveGridW = safeGridW.coerceAtMost(outWidth).coerceAtLeast(1)
        val gridHeight = (effectiveGridW / aspect).roundToInt().coerceAtLeast(1)

        val downscaled = source.scale(effectiveGridW, gridHeight, filter = true)
        val readable = if (downscaled.config == Bitmap.Config.HARDWARE) {
            downscaled.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            downscaled
        }
        if (readable !== downscaled && downscaled !== source) {
            downscaled.recycle()
        }

        val pixels = IntArray(effectiveGridW * gridHeight)
        try {
            readable.getPixels(pixels, 0, effectiveGridW, 0, 0, effectiveGridW, gridHeight)
        } finally {
            if (readable !== source) {
                readable.recycle()
            }
        }

        quantizeWithBayer(pixels, effectiveGridW, gridHeight)

        val quantized = createBitmap(effectiveGridW, gridHeight)
        quantized.setPixels(pixels, 0, effectiveGridW, 0, 0, effectiveGridW, gridHeight)

        val output = createBitmap(outWidth, outHeight)
        try {
            val canvas = Canvas(output)
            val nearestPaint = Paint().apply {
                isFilterBitmap = false
                isAntiAlias = false
            }
            canvas.drawBitmap(quantized, null, Rect(0, 0, outWidth, outHeight), nearestPaint)
        } finally {
            if (quantized !== source && quantized !== output) {
                quantized.recycle()
            }
        }

        val pixelScale = maxOf(1, (outWidth.toFloat() / effectiveGridW).roundToInt())
        drawBookSpineAndRivets(output, outWidth, outHeight, pixelScale)
        return output
    }

    private fun quantizeWithBayer(pixels: IntArray, width: Int, height: Int) {
        for (y in 0 until height) {
            val bayerRow = BAYER_2X2[y and 1]
            val rowOffset = y * width
            for (x in 0 until width) {
                val idx = rowOffset + x
                val argb = pixels[idx]
                val a = Color.alpha(argb)
                if (a == 0) continue

                val offset = ((bayerRow[x and 1] - 1.5f) / 4f) * DITHER_SPREAD
                val r = quantizeChannel(Color.red(argb), offset)
                val g = quantizeChannel(Color.green(argb), offset)
                val b = quantizeChannel(Color.blue(argb), offset)
                pixels[idx] = Color.argb(a, r, g, b)
            }
        }
    }

    private fun quantizeChannel(value: Int, ditherOffset: Float): Int {
        val levelFloat = (value * MAX_LEVEL_INDEX / 255f) + ditherOffset
        val level = levelFloat.roundToInt().coerceIn(0, MAX_LEVEL_INDEX)
        return (level * 255f / MAX_LEVEL_INDEX).roundToInt().coerceIn(0, 255)
    }

    private fun drawBookSpineAndRivets(
        bitmap: Bitmap,
        width: Int,
        height: Int,
        pixelScale: Int
    ) {
        if (width < 12 || height < 12) return

        val bandWidth = maxOf(1, pixelScale / 2)
        val spineTotalWidth = bandWidth * 3
        if (spineTotalWidth >= width) return

        for (y in 0 until height) {
            for (x in 0 until bandWidth) {
                bitmap[x, y] = blendPixel(bitmap[x, y], SPINE_OUTER_SHADOW, 0.52f)
            }
            for (x in bandWidth until bandWidth * 2) {
                bitmap[x, y] = blendPixel(bitmap[x, y], SPINE_CREASE_HIGHLIGHT, 0.30f)
            }
            for (x in bandWidth * 2 until spineTotalWidth) {
                bitmap[x, y] = blendPixel(bitmap[x, y], SPINE_INNER_SHADOW, 0.36f)
            }
        }

        val rivetCell = maxOf(1, pixelScale / 3)
        val rivetSize = rivetCell * 3
        val inset = maxOf(2, pixelScale / 2)
        val leftX = spineTotalWidth + maxOf(2, rivetCell)
        val rightX = width - inset - rivetSize
        val topY = inset
        val bottomY = height - inset - rivetSize

        if (rightX <= leftX + rivetSize || bottomY <= topY + rivetSize) return

        drawRivet(bitmap, leftX, topY, rivetCell)
        drawRivet(bitmap, rightX, topY, rivetCell)
        drawRivet(bitmap, leftX, bottomY, rivetCell)
        drawRivet(bitmap, rightX, bottomY, rivetCell)
    }

    private fun drawRivet(bitmap: Bitmap, startX: Int, startY: Int, cell: Int) {
        for (row in 0 until 3) {
            for (col in 0 until 3) {
                val color = when {
                    row == 0 && col == 0 -> RIVET_GLINT
                    row <= 1 && col <= 1 -> RIVET_GOLD
                    else -> RIVET_DARK
                }
                val pyStart = startY + row * cell
                val pxStart = startX + col * cell
                for (dy in 0 until cell) {
                    val py = pyStart + dy
                    if (py !in 0 until bitmap.height) continue
                    for (dx in 0 until cell) {
                        val px = pxStart + dx
                        if (px in 0 until bitmap.width) {
                            bitmap[px, py] = color
                        }
                    }
                }
            }
        }
    }

    private fun blendPixel(base: Int, overlay: Int, weight: Float): Int {
        val inv = 1f - weight
        val a = Color.alpha(base)
        val r = (Color.red(base) * inv + Color.red(overlay) * weight).roundToInt().coerceIn(0, 255)
        val g = (Color.green(base) * inv + Color.green(overlay) * weight).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(base) * inv + Color.blue(overlay) * weight).roundToInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }
}
