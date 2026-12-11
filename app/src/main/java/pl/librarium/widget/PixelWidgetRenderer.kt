package pl.librarium.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set
import pl.librarium.AppUiSkin
import pl.librarium.CompanionEvolution
import pl.librarium.PremiumMascotArt
import pl.librarium.ReaderPet
import pl.librarium.ReadingGame
import pl.librarium.ReadingRewards
import pl.librarium.UiSkinStore
import pl.librarium.data.LibraryDb
import pl.librarium.data.LocalBook
import pl.librarium.data.ReadingInsights
import pl.librarium.data.ReadingStatus
import java.util.Locale
import kotlin.math.roundToInt

/** Snapshot of companion, reading progress, streak, and active RPG skin for home-screen widgets. */
internal data class WidgetSnapshot(
    val pet: ReaderPet,
    val evolutionStage: Int,
    val accessoryId: String,
    val bookId: String?,
    val bookTitle: String,
    val progressPercent: Int,
    val streakDays: Int,
    val todayMinutes: Int,
    val dailyGoalMinutes: Int,
    val skin: AppUiSkin
)

/** Loads widget state and renders crisp, non-antialiased 16-bit bitmaps for home-screen widgets. */
internal object PixelWidgetRenderer {

    private data class WidgetSkinPalette(
        val outerBorder: Int,
        val goldBorder: Int,
        val innerBorder: Int,
        val rivetGlint: Int,
        val background: Int,
        val ditherTint: Int,
        val trackBg: Int,
        val trackSegment: Int,
        val progressFill: Int,
        val progressHighlight: Int,
        val progressShadow: Int
    )

    private val BAYER_4X4 = arrayOf(
        intArrayOf(0, 8, 2, 10),
        intArrayOf(12, 4, 14, 6),
        intArrayOf(3, 11, 1, 9),
        intArrayOf(15, 7, 13, 5)
    )

    private fun paletteFor(skin: AppUiSkin): WidgetSkinPalette = when (skin) {
        AppUiSkin.PIXEL_GRIMOIRE -> WidgetSkinPalette(
            outerBorder = 0xFF100B08.toInt(),
            goldBorder = 0xFFE0AF52.toInt(),
            innerBorder = 0xFF6B4823.toInt(),
            rivetGlint = 0xFFFFF2B8.toInt(),
            background = 0xFF1E1712.toInt(),
            ditherTint = 0x1EE0AF52,
            trackBg = 0xFF140F0B.toInt(),
            trackSegment = 0xFF33251B.toInt(),
            progressFill = 0xFFE0AF52.toInt(),
            progressHighlight = 0xFFFFF0BE.toInt(),
            progressShadow = 0xFF9C6D24.toInt()
        )
        AppUiSkin.COZY_PIXEL_WOOD -> WidgetSkinPalette(
            outerBorder = 0xFF0E0804.toInt(),
            goldBorder = 0xFFE9BA63.toInt(),
            innerBorder = 0xFF7B461B.toInt(),
            rivetGlint = 0xFFFFF4CA.toInt(),
            background = 0xFF1A110A.toInt(),
            ditherTint = 0x20E9BA63,
            trackBg = 0xFF120B06.toInt(),
            trackSegment = 0xFF372517.toInt(),
            progressFill = 0xFFE9BA63.toInt(),
            progressHighlight = 0xFFFFF3C6.toInt(),
            progressShadow = 0xFFA67227.toInt()
        )
        AppUiSkin.RETRO_EINK_DITHER -> WidgetSkinPalette(
            outerBorder = 0xFF100609.toInt(),
            goldBorder = 0xFFE0B45A.toInt(),
            innerBorder = 0xFFC95A61.toInt(),
            rivetGlint = 0xFFFFE7B8.toInt(),
            background = 0xFF1B1015.toInt(),
            ditherTint = 0x20E2666B,
            trackBg = 0xFF130A0E.toInt(),
            trackSegment = 0xFF382029.toInt(),
            progressFill = 0xFFE2666B.toInt(),
            progressHighlight = 0xFFFFBFC0.toInt(),
            progressShadow = 0xFF912E37.toInt()
        )
        AppUiSkin.CLASSIC_EDITORIAL -> WidgetSkinPalette(
            outerBorder = 0xFF07100B.toInt(),
            goldBorder = 0xFFE4C06D.toInt(),
            innerBorder = 0xFF76B88D.toInt(),
            rivetGlint = 0xFFFFF2BE.toInt(),
            background = 0xFF0E1B15.toInt(),
            ditherTint = 0x207AD29E,
            trackBg = 0xFF09130E.toInt(),
            trackSegment = 0xFF1F382B.toInt(),
            progressFill = 0xFF7AD29E.toInt(),
            progressHighlight = 0xFFD5FBE4.toInt(),
            progressShadow = 0xFF3A8259.toInt()
        )
    }

    fun loadSnapshot(context: Context): WidgetSnapshot {
        val skin = runCatching { UiSkinStore.load(context) }.getOrDefault(AppUiSkin.PIXEL_GRIMOIRE)
        val dailyGoalMinutes = runCatching {
            context.getSharedPreferences("reading_goals", Context.MODE_PRIVATE)
                .getInt("daily_minutes", 30)
                .coerceAtLeast(1)
        }.getOrDefault(30)

        var db: LibraryDb? = null
        return try {
            val database = LibraryDb(context).also { db = it }
            val books = database.allBooks()
            val statuses = database.readingStatuses()
            val dailySeries = database.dailyReadingSeconds(30)
            val totalDbSeconds = database.readingTimeSeconds()

            val effectiveSeconds = ReadingRewards.totalEffectiveSeconds(context) { totalDbSeconds }
            val level = ReadingRewards.progress(effectiveSeconds).level
            val selectedPetLevel = ReadingRewards.selectedPet(context, level)
            val pet = ReadingRewards.petForLevel(selectedPetLevel)
            val evolutionStage = CompanionEvolution.activeDisplayStage(context, pet.unlockLevel)
            val accessoryId = ReadingGame.equippedAccessory(context)

            val todayMinutes = ((dailySeries.lastOrNull() ?: 0L) / 60L).toInt().coerceAtLeast(0)
            val streakDays = ReadingInsights.from(dailySeries, dailyGoalMinutes).currentStreakDays

            val currentBook = books.filter { it.lastReadAt > 0L }.maxByOrNull { it.lastReadAt }
                ?: books.firstOrNull()
            val bookId = currentBook?.id
            val bookTitle = currentBook?.title?.trim()?.ifBlank { "Nieznany tom" }
                ?: "Wybierz pierwszy tom"
            val progressPercent = if (currentBook == null) {
                0
            } else {
                estimateBookProgressPercent(
                    book = currentBook,
                    status = statuses[currentBook.id] ?: ReadingStatus.PLANNED
                )
            }

            WidgetSnapshot(
                pet = pet,
                evolutionStage = evolutionStage,
                accessoryId = accessoryId,
                bookId = bookId,
                bookTitle = bookTitle,
                progressPercent = progressPercent,
                streakDays = streakDays,
                todayMinutes = todayMinutes,
                dailyGoalMinutes = dailyGoalMinutes,
                skin = skin
            )
        } catch (_: Throwable) {
            WidgetSnapshot(
                pet = ReadingRewards.petForLevel(1),
                evolutionStage = 1,
                accessoryId = "",
                bookId = null,
                bookTitle = "Wybierz pierwszy tom",
                progressPercent = 0,
                streakDays = 0,
                todayMinutes = 0,
                dailyGoalMinutes = dailyGoalMinutes,
                skin = skin
            )
        } finally {
            runCatching { db?.close() }
        }
    }

    fun renderCompanionBitmap(
        pet: ReaderPet,
        evolutionStage: Int,
        accessoryId: String,
        skin: AppUiSkin,
        sizePx: Int = 192
    ): Bitmap {
        val safeSize = sizePx.coerceIn(64, 512)
        val palette = paletteFor(skin)
        val output = createBitmap(safeSize, safeSize)
        val canvas = Canvas(output)
        val paint = Paint().apply {
            isAntiAlias = false
            isFilterBitmap = false
            style = Paint.Style.FILL
        }

        val u = (safeSize / 48).coerceIn(2, 6)
        // Outer dark border -> gold frame -> dark gap -> inner accent frame -> world backdrop
        canvas.drawColor(palette.outerBorder)
        drawSolidRect(canvas, u, u, safeSize - u, safeSize - u, palette.goldBorder, paint)
        drawSolidRect(canvas, u * 2, u * 2, safeSize - u * 2, safeSize - u * 2, palette.outerBorder, paint)
        drawSolidRect(canvas, u * 3, u * 3, safeSize - u * 3, safeSize - u * 3, palette.innerBorder, paint)
        val innerLeft = u * 4
        val innerTop = u * 4
        val innerRight = safeSize - u * 4
        val innerBottom = safeSize - u * 4
        drawSolidRect(canvas, innerLeft, innerTop, innerRight, innerBottom, palette.background, paint)

        // Corner brass/gold pixel rivets
        val rivet = u
        val corners = listOf(
            u to u,
            safeSize - u - rivet to u,
            u to safeSize - u - rivet,
            safeSize - u - rivet to safeSize - u - rivet
        )
        for ((rx, ry) in corners) {
            drawSolidRect(canvas, rx, ry, rx + rivet, ry + rivet, palette.rivetGlint, paint)
        }

        // Subtle 4x4 Bayer pixel dither inside the portrait frame
        drawBayerPattern(
            canvas = canvas,
            left = innerLeft,
            top = innerTop,
            right = innerRight,
            bottom = innerBottom,
            cellPx = u.coerceAtLeast(2),
            colorArgb = palette.ditherTint,
            paint = paint
        )

        val sprites = PremiumMascotArt.speciesSprites
        val sprite = sprites[pet.species.coerceIn(0, sprites.lastIndex)]

        // Crisp species aura pedestal behind the mascot
        val innerSide = (innerRight - innerLeft).coerceAtLeast(32)
        val spritePad = (innerSide / 16).coerceAtLeast(2)
        val spriteLeft = innerLeft + spritePad
        val spriteTop = innerTop + spritePad
        val spriteSide = (innerSide - spritePad * 2).coerceAtLeast(32)
        val auraPadding = (spriteSide / 6)
        paint.color = parseHexColor(sprite.auraColor, alpha = 0x2E)
        drawSolidRect(
            canvas = canvas,
            left = spriteLeft + auraPadding,
            top = spriteTop + auraPadding,
            right = spriteLeft + spriteSide - auraPadding,
            bottom = spriteTop + spriteSide - auraPadding,
            color = paint.color,
            paint = paint
        )

        val spriteBitmap = createBitmap(32, 32)
        try {
            for (layer in sprite.layers) {
                rasterizeLayer(spriteBitmap, layer)
            }
            if (pet.evolution > 0) {
                PremiumMascotArt.ornamentLayer(pet.evolution)?.let { ornament ->
                    rasterizeLayer(spriteBitmap, ornament)
                }
            }
            PremiumMascotArt.evolutionStageLayer(evolutionStage)?.let { stageLayer ->
                rasterizeLayer(spriteBitmap, stageLayer)
            }
            if (accessoryId.isNotBlank()) {
                PremiumMascotArt.gearLayer(accessoryId)?.let { gear ->
                    rasterizeLayer(spriteBitmap, gear)
                }
            }

            val srcRect = Rect(0, 0, 32, 32)
            val dstRect = Rect(spriteLeft, spriteTop, spriteLeft + spriteSide, spriteTop + spriteSide)
            canvas.drawBitmap(spriteBitmap, srcRect, dstRect, paint)
        } finally {
            spriteBitmap.recycle()
        }

        return output
    }

    fun renderProgressBarBitmap(
        fraction: Float,
        skin: AppUiSkin,
        widthPx: Int = 360,
        heightPx: Int = 24
    ): Bitmap {
        val w = widthPx.coerceIn(48, 1200)
        val h = heightPx.coerceIn(8, 120)
        val palette = paletteFor(skin)
        val bitmap = createBitmap(w, h)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply {
            isAntiAlias = false
            isFilterBitmap = false
            style = Paint.Style.FILL
        }

        val outerBorder = (h / 10).coerceIn(1, 3)
        val goldBorder = (h / 10).coerceIn(1, 3)
        val inset = outerBorder + goldBorder

        canvas.drawColor(palette.outerBorder)
        drawSolidRect(canvas, outerBorder, outerBorder, w - outerBorder, h - outerBorder, palette.goldBorder, paint)
        drawSolidRect(canvas, inset, inset, w - inset, h - inset, palette.trackBg, paint)

        val innerLeft = inset + 2
        val innerTop = inset + 2
        val innerRight = (w - inset - 2).coerceAtLeast(innerLeft + 1)
        val innerBottom = (h - inset - 2).coerceAtLeast(innerTop + 1)
        val innerWidth = innerRight - innerLeft
        val innerHeight = innerBottom - innerTop

        val segments = 12
        val clamped = fraction.coerceIn(0f, 1f)
        val filledCount = if (clamped <= 0f) {
            0
        } else {
            (clamped * segments).roundToInt().coerceIn(1, segments)
        }

        val gap = (h / 8).coerceIn(2, 4)
        val totalGaps = gap * (segments - 1)
        val segArea = (innerWidth - totalGaps).coerceAtLeast(segments)
        val step = segArea.toFloat() / segments.toFloat()
        val highlightHeight = (innerHeight / 4).coerceAtLeast(1)
        val shadowHeight = (innerHeight / 5).coerceAtLeast(1)

        for (index in 0 until segments) {
            val segLeft = (innerLeft + index * (step + gap)).roundToInt()
            val segRight = if (index == segments - 1) {
                innerRight
            } else {
                (innerLeft + index * (step + gap) + step).roundToInt()
            }.coerceAtLeast(segLeft + 1)

            if (index < filledCount) {
                drawSolidRect(canvas, segLeft, innerTop, segRight, innerBottom, palette.progressFill, paint)
                drawSolidRect(
                    canvas,
                    segLeft,
                    innerTop,
                    segRight,
                    (innerTop + highlightHeight).coerceAtMost(innerBottom),
                    palette.progressHighlight,
                    paint
                )
                drawSolidRect(
                    canvas,
                    segLeft,
                    (innerBottom - shadowHeight).coerceAtLeast(innerTop),
                    segRight,
                    innerBottom,
                    palette.progressShadow,
                    paint
                )
            } else {
                drawSolidRect(canvas, segLeft, innerTop, segRight, innerBottom, palette.trackSegment, paint)
            }
        }

        return bitmap
    }

    private fun estimateBookProgressPercent(book: LocalBook, status: ReadingStatus): Int {
        if (status == ReadingStatus.FINISHED) return 100
        val fraction = when (book.format.lowercase(Locale.ROOT)) {
            "pdf", "cbz" -> when {
                book.pdfPage > 0 -> ((book.pdfPage + 1) / 40f).coerceIn(0.10f, 0.94f)
                book.lastReadAt > 0L -> 0.08f
                else -> 0f
            }
            else -> when {
                book.chapter > 0 -> ((book.chapter + 1) / 16f).coerceIn(0.12f, 0.94f)
                book.lastReadAt > 0L || book.scrollY > 0 -> 0.08f
                else -> 0f
            }
        }
        return (fraction * 100f).roundToInt().coerceIn(0, 100)
    }

    private fun rasterizeLayer(target: Bitmap, layer: PremiumMascotArt.PixelLayer) {
        val rowCount = minOf(32, layer.rows.size)
        for (y in 0 until rowCount) {
            val row = layer.rows[y]
            val colCount = minOf(32, row.length)
            for (x in 0 until colCount) {
                val hex = layer.palette[row[x]] ?: continue
                target[x, y] = parseHexColor(hex)
            }
        }
    }

    private fun drawBayerPattern(
        canvas: Canvas,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        cellPx: Int,
        colorArgb: Int,
        paint: Paint
    ) {
        val alpha = (colorArgb ushr 24) and 0xFF
        val rgb = colorArgb and 0x00FFFFFF
        val primary = (alpha shl 24) or rgb
        val secondary = ((alpha / 2).coerceAtLeast(1) shl 24) or rgb
        var y = top
        var rowIdx = 0
        while (y < bottom) {
            val bayerRow = BAYER_4X4[rowIdx and 3]
            val yEnd = (y + cellPx).coerceAtMost(bottom)
            var x = left
            var colIdx = 0
            while (x < right) {
                val threshold = bayerRow[colIdx and 3]
                val pxColor = when {
                    threshold < 3 -> primary
                    threshold < 6 -> secondary
                    else -> 0
                }
                if (pxColor != 0) {
                    val xEnd = (x + cellPx).coerceAtMost(right)
                    drawSolidRect(canvas, x, y, xEnd, yEnd, pxColor, paint)
                }
                x += cellPx
                colIdx++
            }
            y += cellPx
            rowIdx++
        }
    }

    private fun drawSolidRect(
        canvas: Canvas,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        color: Int,
        paint: Paint
    ) {
        if (right <= left || bottom <= top) return
        paint.color = color
        canvas.drawRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), paint)
    }

    private fun parseHexColor(hex: String, alpha: Int = 0xFF): Int {
        val clean = hex.removePrefix("#")
        val rgb = clean.toLongOrNull(16) ?: 0xFFFFFFL
        return ((alpha and 0xFF) shl 24) or (rgb.toInt() and 0x00FFFFFF)
    }
}
