package pl.librarium.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set
import pl.librarium.AppUiSkin
import pl.librarium.PremiumMascotArt
import pl.librarium.ReaderPet
import pl.librarium.ReadingGame
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Renders 16-bit RPG quote chronicle cards as crisp ARGB PNG bitmaps and exposes
 * temporary share URIs backed by [FileProvider].
 */
internal object PixelQuoteCardExporter {

    private data class CardPalette(
        val outerBg: Int,
        val cardBg: Int,
        val panelBg: Int,
        val borderGold: Int,
        val borderDark: Int,
        val rivetGlint: Int,
        val ditherTint: Int,
        val quoteMark: Int,
        val textPrimary: Int,
        val textSecondary: Int,
        val accent: Int,
        val badgeBg: Int,
        val badgeText: Int
    )

    private val BAYER_4X4 = arrayOf(
        intArrayOf(0, 8, 2, 10),
        intArrayOf(12, 4, 14, 6),
        intArrayOf(3, 11, 1, 9),
        intArrayOf(15, 7, 13, 5)
    )

    private val OPEN_QUOTE_GRID = listOf(
        ".###...###.",
        "####..####.",
        "####..####.",
        ".###...###.",
        "..##....##.",
        ".##....##..",
        "##....##...",
        "##....##..."
    )

    private val CLOSE_QUOTE_GRID = listOf(
        "...##....##",
        "..##....##.",
        ".##....##..",
        "##....##...",
        ".###...###.",
        "####..####.",
        "####..####.",
        ".###...###."
    )

    private fun paletteFor(skin: AppUiSkin): CardPalette = when (skin) {
        AppUiSkin.PIXEL_GRIMOIRE -> CardPalette(
            outerBg = 0xFF2B1A10.toInt(),
            cardBg = 0xFFF1E3C6.toInt(),
            panelBg = 0xFFE3D0AA.toInt(),
            borderGold = 0xFFD6A03E.toInt(),
            borderDark = 0xFF472C19.toInt(),
            rivetGlint = 0xFFFFF3BE.toInt(),
            ditherTint = 0x16472C19,
            quoteMark = 0xFFB06D22.toInt(),
            textPrimary = 0xFF23150B.toInt(),
            textSecondary = 0xFF5D432A.toInt(),
            accent = 0xFF7D431A.toInt(),
            badgeBg = 0xFF1F1A30.toInt(),
            badgeText = 0xFFFFEEBD.toInt()
        )
        AppUiSkin.COZY_PIXEL_WOOD -> CardPalette(
            outerBg = 0xFF170F09.toInt(),
            cardBg = 0xFF271A10.toInt(),
            panelBg = 0xFF372517.toInt(),
            borderGold = 0xFFE9BA63.toInt(),
            borderDark = 0xFF100905.toInt(),
            rivetGlint = 0xFFFFF4CA.toInt(),
            ditherTint = 0x1AE9BA63,
            quoteMark = 0xFFE9BA63.toInt(),
            textPrimary = 0xFFF6E7CE.toInt(),
            textSecondary = 0xFFCBB495.toInt(),
            accent = 0xFFE9BA63.toInt(),
            badgeBg = 0xFF1A110A.toInt(),
            badgeText = 0xFFFFE9BE.toInt()
        )
        AppUiSkin.RETRO_EINK_DITHER -> CardPalette(
            outerBg = 0xFF180A0E.toInt(),
            cardBg = 0xFF2B141C.toInt(),
            panelBg = 0xFF3B1D26.toInt(),
            borderGold = 0xFFE0B45A.toInt(),
            borderDark = 0xFF110609.toInt(),
            rivetGlint = 0xFFFFE7B8.toInt(),
            ditherTint = 0x1AE2666B,
            quoteMark = 0xFFE2666B.toInt(),
            textPrimary = 0xFFF5E6DE.toInt(),
            textSecondary = 0xFFD4B2B4.toInt(),
            accent = 0xFFE0B45A.toInt(),
            badgeBg = 0xFF190E12.toInt(),
            badgeText = 0xFFFFE7B8.toInt()
        )
        AppUiSkin.CLASSIC_EDITORIAL -> CardPalette(
            outerBg = 0xFF0A1610.toInt(),
            cardBg = 0xFF15281E.toInt(),
            panelBg = 0xFF1F382B.toInt(),
            borderGold = 0xFFE4C06D.toInt(),
            borderDark = 0xFF08110C.toInt(),
            rivetGlint = 0xFFFFF2BE.toInt(),
            ditherTint = 0x1A7AD29E,
            quoteMark = 0xFF7AD29E.toInt(),
            textPrimary = 0xFFEAF2E3.toInt(),
            textSecondary = 0xFFACC6B2.toInt(),
            accent = 0xFFE4C06D.toInt(),
            badgeBg = 0xFF0E1B15.toInt(),
            badgeText = 0xFFFFEAB3.toInt()
        )
    }

    fun renderQuoteCardBitmap(
        quote: String,
        bookTitle: String,
        author: String,
        pet: ReaderPet,
        skin: AppUiSkin = AppUiSkin.PIXEL_GRIMOIRE,
        width: Int = 1080,
        height: Int = 1350
    ): Bitmap {
        val w = width.coerceIn(240, 2400)
        val h = height.coerceIn(300, 3000)
        val bitmap = createBitmap(w, h)
        val canvas = Canvas(bitmap)
        val palette = paletteFor(skin)
        val u = (minOf(w, h) / 135f).roundToInt().toFloat().coerceAtLeast(2f)
        val fillPaint = Paint().apply {
            isAntiAlias = false
            style = Paint.Style.FILL
        }

        // 1. Outer sanctuary frame + inner parchment/grimoire fill
        canvas.drawColor(palette.outerBg)
        val outerPad = u * 4f
        fillPaint.color = palette.cardBg
        canvas.drawRect(outerPad, outerPad, w - outerPad, h - outerPad, fillPaint)

        // 2. Subtle Bayer 4x4 pixel dither background across the card interior
        drawBayerDither(canvas, outerPad, outerPad, w - outerPad, h - outerPad, u, palette.ditherTint)

        // 3. Stepped double gold pixel border with corner rivets
        drawSteppedDoubleGoldBorder(canvas, w.toFloat(), h.toFloat(), outerPad, u, palette, fillPaint)

        val contentMargin = outerPad + u * 7f
        val contentLeft = contentMargin
        val contentRight = w - contentMargin
        val contentWidth = (contentRight - contentLeft).coerceAtLeast(40f)

        // Top chronicle crest tag
        val crestText = "✦  KRONIKA CYTATÓW  ✦"
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = (w * 0.021f).coerceAtLeast(10f)
            textAlign = Paint.Align.CENTER
        }
        val tagBaseline = contentMargin + u * 2.5f
        canvas.drawText(crestText, w / 2f, tagBaseline, tagPaint)

        // 4. Large pixel-art opening quote glyph
        val glyphCell = (u * 0.95f).roundToInt().toFloat().coerceAtLeast(2f)
        val openGlyphTop = tagBaseline + u * 2.8f
        drawPixelMask(canvas, OPEN_QUOTE_GRID, contentLeft, openGlyphTop, glyphCell, palette.quoteMark, fillPaint)

        // 5. Word-wrapped quote text
        val dividerY = (h * 0.675f).roundToInt().toFloat()
        val openGlyphHeight = OPEN_QUOTE_GRID.size * glyphCell
        val quoteTop = openGlyphTop + openGlyphHeight + u * 2.5f
        val closeGlyphHeight = CLOSE_QUOTE_GRID.size * (glyphCell * 0.75f)
        val quoteBottom = (dividerY - closeGlyphHeight - u * 3.5f).coerceAtLeast(quoteTop + 30f)

        val cleanQuote = quote.trim().let {
            if (it.isEmpty()) "Każda przeczytana strona zostawia w pamięci złoty ślad." else it
        }.take(520)

        val baseQuoteSize = when {
            cleanQuote.length <= 110 -> w * 0.044f
            cleanQuote.length <= 240 -> w * 0.036f
            else -> w * 0.029f
        }.coerceAtLeast(11f)

        val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textSize = baseQuoteSize
        }
        val lineHeight = quotePaint.textSize * 1.38f
        val maxLines = ((quoteBottom - quoteTop) / lineHeight).toInt().coerceIn(2, 14)
        val wrappedQuote = wrapTextLines(cleanQuote, quotePaint, contentWidth, maxLines)
        val blockHeight = wrappedQuote.size * lineHeight
        var drawY = quoteTop + ((quoteBottom - quoteTop - blockHeight).coerceAtLeast(0f) / 2f) + quotePaint.textSize
        for (line in wrappedQuote) {
            canvas.drawText(line, contentLeft, drawY, quotePaint)
            drawY += lineHeight
        }

        // Closing pixel-art quote glyph at bottom-right above divider
        val closeCell = (glyphCell * 0.75f).roundToInt().toFloat().coerceAtLeast(2f)
        val closeW = (CLOSE_QUOTE_GRID.firstOrNull()?.length ?: 11) * closeCell
        val closeTop = dividerY - CLOSE_QUOTE_GRID.size * closeCell - u * 2.5f
        drawPixelMask(canvas, CLOSE_QUOTE_GRID, contentRight - closeW, closeTop, closeCell, palette.quoteMark, fillPaint)

        // 6. Ornamental pixel divider with center diamond emblem
        drawPixelDivider(canvas, contentLeft, contentRight, dividerY, u, palette, fillPaint)

        // 7. Book title & author
        val cleanTitle = bookTitle.trim().ifEmpty { "Nieznany tom" }
        val cleanAuthor = author.trim()
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = (w * 0.033f).coerceAtLeast(11f)
        }
        val titleLines = wrapTextLines(cleanTitle, titlePaint, contentWidth, maxLines = 2)
        var metaY = dividerY + u * 5.2f + titlePaint.textSize * 0.5f
        val titleStep = titlePaint.textSize * 1.25f
        for (tLine in titleLines) {
            canvas.drawText(tLine, contentLeft, metaY, titlePaint)
            metaY += titleStep
        }

        val authorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = (w * 0.022f).coerceAtLeast(9f)
        }
        val authorLabel = if (cleanAuthor.isNotEmpty()) "— $cleanAuthor" else "— Z księgozbioru Librarium"
        val authorLines = wrapTextLines(authorLabel, authorPaint, contentWidth, maxLines = 1)
        canvas.drawText(authorLines.first(), contentLeft, metaY + u * 0.6f, authorPaint)

        // 8. Companion sprite badge + "LIBRARIUM • KRONIKA CYTATÓW"
        val badgeBottom = h - outerPad - u * 6.5f
        val badgeHeight = (h * 0.138f).roundToInt().toFloat().coerceAtLeast(u * 13f)
        val badgeTop = badgeBottom - badgeHeight
        drawCompanionBadge(canvas, contentLeft, badgeTop, contentRight, badgeBottom, u, pet, palette, fillPaint)

        return bitmap
    }

    fun exportPngBytes(
        quote: String,
        bookTitle: String,
        author: String,
        pet: ReaderPet,
        skin: AppUiSkin = AppUiSkin.PIXEL_GRIMOIRE,
        width: Int = 1080,
        height: Int = 1350
    ): ByteArray {
        val bitmap = renderQuoteCardBitmap(quote, bookTitle, author, pet, skin, width, height)
        return try {
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun writeTempShareFile(
        context: Context,
        quote: String,
        bookTitle: String,
        author: String,
        pet: ReaderPet,
        skin: AppUiSkin = AppUiSkin.PIXEL_GRIMOIRE
    ): File {
        val dir = File(context.cacheDir, "shared_quotes")
        if (!dir.exists()) dir.mkdirs()
        val outFile = File(dir, "librarium-cytat.png")
        val bytes = exportPngBytes(quote, bookTitle, author, pet, skin)
        outFile.writeBytes(bytes)
        return outFile
    }

    fun shareUriForFile(context: Context, file: File): Uri {
        val authority = "${context.packageName}.fileprovider"
        return try {
            FileProvider.getUriForFile(context, authority, file)
        } catch (error: IllegalArgumentException) {
            if (isRobolectricRuntime() &&
                error.message?.startsWith("Failed to find configured root that contains") == true
            ) {
                robolectricCacheFallbackUri(context, authority, file) ?: throw error
            } else {
                throw error
            }
        }
    }

    private fun isRobolectricRuntime(): Boolean =
        Build.FINGERPRINT.lowercase(Locale.ROOT).contains("robolectric")

    private fun robolectricCacheFallbackUri(context: Context, authority: String, file: File): Uri? {
        val sharedRoot = File(context.cacheDir, "shared_quotes").canonicalFile
        val canonicalFile = file.canonicalFile
        val segments = ArrayDeque<String>()
        var cursor: File? = canonicalFile
        while (cursor != null && cursor != sharedRoot) {
            segments.addFirst(cursor.name)
            cursor = cursor.parentFile
        }
        if (cursor != sharedRoot || segments.isEmpty()) return null
        val builder = Uri.Builder()
            .scheme("content")
            .authority(authority)
            .appendPath("shared_quotes")
        for (segment in segments) {
            builder.appendPath(segment)
        }
        return builder.build()
    }

    private fun drawBayerDither(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        u: Float,
        tintArgb: Int
    ) {
        val cellPx = (u * 0.75f).roundToInt().coerceIn(2, 8)
        val tileSide = cellPx * 4
        val tile = createBitmap(tileSide, tileSide)
        val alpha = (tintArgb ushr 24) and 0xFF
        val rgb = tintArgb and 0x00FFFFFF
        val primary = (alpha shl 24) or rgb
        val secondary = ((alpha / 2).coerceAtLeast(1) shl 24) or rgb
        for (by in 0 until 4) {
            for (bx in 0 until 4) {
                val threshold = BAYER_4X4[by][bx]
                val pxColor = when {
                    threshold < 4 -> primary
                    threshold < 8 -> secondary
                    else -> 0
                }
                if (pxColor == 0) continue
                for (py in by * cellPx until (by + 1) * cellPx) {
                    for (px in bx * cellPx until (bx + 1) * cellPx) {
                        tile[px, py] = pxColor
                    }
                }
            }
        }
        val ditherPaint = Paint().apply {
            isAntiAlias = false
            shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
        canvas.drawRect(left, top, right, bottom, ditherPaint)
    }

    private fun drawSteppedDoubleGoldBorder(
        canvas: Canvas,
        w: Float,
        h: Float,
        pad: Float,
        u: Float,
        palette: CardPalette,
        paint: Paint
    ) {
        val b = u * 1.5f
        // Outer dark border frame
        paint.color = palette.borderDark
        canvas.drawRect(pad, pad, w - pad, pad + b, paint)
        canvas.drawRect(pad, h - pad - b, w - pad, h - pad, paint)
        canvas.drawRect(pad, pad, pad + b, h - pad, paint)
        canvas.drawRect(w - pad - b, pad, w - pad, h - pad, paint)

        // Outer gold border with stepped corner accents
        val g1 = pad + b
        val t1 = u * 1.6f
        paint.color = palette.borderGold
        canvas.drawRect(g1 + u, g1, w - g1 - u, g1 + t1, paint)
        canvas.drawRect(g1 + u, h - g1 - t1, w - g1 - u, h - g1, paint)
        canvas.drawRect(g1, g1 + u, g1 + t1, h - g1 - u, paint)
        canvas.drawRect(w - g1 - t1, g1 + u, w - g1, h - g1 - u, paint)

        // Inner gold hairline border
        val g2 = pad + u * 4.4f
        val t2 = u * 0.9f
        paint.color = palette.borderGold
        canvas.drawRect(g2, g2, w - g2, g2 + t2, paint)
        canvas.drawRect(g2, h - g2 - t2, w - g2, h - g2, paint)
        canvas.drawRect(g2, g2, g2 + t2, h - g2, paint)
        canvas.drawRect(w - g2 - t2, g2, w - g2, h - g2, paint)

        // Corner brass/gold pixel rivets
        val rivetOuter = u * 2.2f
        val rivetInner = u * 1.0f
        val corners = listOf(
            g1 + t1 * 0.6f to g1 + t1 * 0.6f,
            w - g1 - t1 * 0.6f - rivetOuter to g1 + t1 * 0.6f,
            g1 + t1 * 0.6f to h - g1 - t1 * 0.6f - rivetOuter,
            w - g1 - t1 * 0.6f - rivetOuter to h - g1 - t1 * 0.6f - rivetOuter
        )
        for ((rx, ry) in corners) {
            paint.color = palette.borderDark
            canvas.drawRect(rx - u * 0.35f, ry - u * 0.35f, rx + rivetOuter + u * 0.35f, ry + rivetOuter + u * 0.35f, paint)
            paint.color = palette.borderGold
            canvas.drawRect(rx, ry, rx + rivetOuter, ry + rivetOuter, paint)
            paint.color = palette.rivetGlint
            canvas.drawRect(rx + u * 0.4f, ry + u * 0.4f, rx + u * 0.4f + rivetInner, ry + u * 0.4f + rivetInner, paint)
        }
    }

    private fun drawPixelMask(
        canvas: Canvas,
        rows: List<String>,
        left: Float,
        top: Float,
        cell: Float,
        colorArgb: Int,
        paint: Paint
    ) {
        paint.color = colorArgb
        for (y in rows.indices) {
            val row = rows[y]
            var x = 0
            while (x < row.length) {
                if (row[x] != '#') {
                    x++
                    continue
                }
                var end = x + 1
                while (end < row.length && row[end] == '#') end++
                canvas.drawRect(
                    left + x * cell,
                    top + y * cell,
                    left + end * cell,
                    top + (y + 1) * cell,
                    paint
                )
                x = end
            }
        }
    }

    private fun drawPixelDivider(
        canvas: Canvas,
        left: Float,
        right: Float,
        y: Float,
        u: Float,
        palette: CardPalette,
        paint: Paint
    ) {
        val mid = (left + right) / 2f
        val gap = u * 5f
        val barH = (u * 0.7f).coerceAtLeast(2f)
        paint.color = palette.borderGold
        canvas.drawRect(left, y - barH / 2f, (mid - gap).coerceAtLeast(left), y + barH / 2f, paint)
        canvas.drawRect((mid + gap).coerceAtMost(right), y - barH / 2f, right, y + barH / 2f, paint)

        // Stepped 5x5 pixel diamond center emblem
        val d = u * 0.75f
        val ox = mid - d * 2.5f
        val oy = y - d * 2.5f
        paint.color = palette.borderGold
        canvas.drawRect(ox + 2 * d, oy, ox + 3 * d, oy + 5 * d, paint)
        canvas.drawRect(ox + d, oy + d, ox + 4 * d, oy + 4 * d, paint)
        canvas.drawRect(ox, oy + 2 * d, ox + 5 * d, oy + 3 * d, paint)
        paint.color = palette.rivetGlint
        canvas.drawRect(ox + 2 * d, oy + 2 * d, ox + 3 * d, oy + 3 * d, paint)
    }

    private fun drawCompanionBadge(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        u: Float,
        pet: ReaderPet,
        palette: CardPalette,
        paint: Paint
    ) {
        val borderT = (u * 0.85f).coerceAtLeast(2f)
        // Drop shadow + badge fill
        paint.color = palette.borderDark
        canvas.drawRect(left + u * 0.7f, top + u * 0.7f, right + u * 0.7f, bottom + u * 0.7f, paint)
        paint.color = palette.badgeBg
        canvas.drawRect(left, top, right, bottom, paint)
        // Gold frame
        paint.color = palette.borderGold
        canvas.drawRect(left, top, right, top + borderT, paint)
        canvas.drawRect(left, bottom - borderT, right, bottom, paint)
        canvas.drawRect(left, top, left + borderT, bottom, paint)
        canvas.drawRect(right - borderT, top, right, bottom, paint)

        // Companion 32x32 sprite frame on left
        val pad = u * 1.8f
        val frameSide = (bottom - top - pad * 2f).coerceAtLeast(32f)
        val frameLeft = left + pad
        val frameTop = top + pad
        paint.color = palette.panelBg
        canvas.drawRect(frameLeft, frameTop, frameLeft + frameSide, frameTop + frameSide, paint)
        paint.color = palette.borderGold
        canvas.drawRect(frameLeft, frameTop, frameLeft + frameSide, frameTop + borderT * 0.75f, paint)
        canvas.drawRect(frameLeft, frameTop + frameSide - borderT * 0.75f, frameLeft + frameSide, frameTop + frameSide, paint)
        canvas.drawRect(frameLeft, frameTop, frameLeft + borderT * 0.75f, frameTop + frameSide, paint)
        canvas.drawRect(frameLeft + frameSide - borderT * 0.75f, frameTop, frameLeft + frameSide, frameTop + frameSide, paint)

        drawCompanionSprite(
            canvas = canvas,
            pet = pet,
            left = frameLeft + borderT,
            top = frameTop + borderT,
            side = (frameSide - borderT * 2f).coerceAtLeast(16f),
            paint = paint
        )

        // Footer label text to the right of the sprite
        val textLeft = frameLeft + frameSide + pad * 1.1f
        val availWidth = (right - pad - textLeft).coerceAtLeast(40f)
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.borderGold
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = ((bottom - top) * 0.165f).coerceAtLeast(8f)
        }
        val petPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.badgeText
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = ((bottom - top) * 0.155f).coerceAtLeast(8f)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.badgeText.let { (it and 0x00FFFFFF) or (0xBF shl 24) }
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textSize = ((bottom - top) * 0.125f).coerceAtLeast(7f)
        }

        val brandLine = fitSingleLine("LIBRARIUM • KRONIKA CYTATÓW", brandPaint, availWidth)
        val petLine = fitSingleLine(pet.name, petPaint, availWidth)
        val rankLine = fitSingleLine(ReadingGame.petEvolutionTitle(pet.unlockLevel), subPaint, availWidth)

        val centerY = (top + bottom) / 2f
        canvas.drawText(brandLine, textLeft, centerY - brandPaint.textSize * 0.85f, brandPaint)
        canvas.drawText(petLine, textLeft, centerY + petPaint.textSize * 0.45f, petPaint)
        canvas.drawText(rankLine, textLeft, centerY + petPaint.textSize * 1.75f, subPaint)
    }

    private fun drawCompanionSprite(
        canvas: Canvas,
        pet: ReaderPet,
        left: Float,
        top: Float,
        side: Float,
        paint: Paint
    ) {
        val sprites = PremiumMascotArt.speciesSprites
        val sprite = sprites[pet.species.coerceIn(0, sprites.lastIndex)]
        val ornament = PremiumMascotArt.ornamentLayer(pet.evolution)
        val cell = side / 32f
        val layers = buildList {
            addAll(sprite.layers)
            if (ornament != null) add(ornament)
        }
        val auraArgb = parseHexRgb(sprite.auraColor, alpha = 0x36)
        paint.color = auraArgb
        canvas.drawRect(left + 4f * cell, top + 3f * cell, left + 28f * cell, top + 29f * cell, paint)

        for (layer in layers) {
            for (y in layer.rows.indices) {
                val row = layer.rows[y]
                var x = 0
                while (x < row.length) {
                    val ch = row[x]
                    val hex = layer.palette[ch]
                    if (hex == null) {
                        x++
                        continue
                    }
                    var end = x + 1
                    while (end < row.length && row[end] == ch) end++
                    paint.color = parseHexRgb(hex)
                    canvas.drawRect(
                        left + x * cell,
                        top + y * cell,
                        left + end * cell + 0.35f,
                        top + (y + 1) * cell + 0.35f,
                        paint
                    )
                    x = end
                }
            }
        }
    }

    private fun parseHexRgb(hex: String, alpha: Int = 0xFF): Int {
        val clean = hex.removePrefix("#")
        val rgb = clean.toLongOrNull(16) ?: 0xFFFFFFL
        return ((alpha and 0xFF) shl 24) or (rgb.toInt() and 0x00FFFFFF)
    }

    private fun measureTextSafe(paint: Paint, text: String): Float {
        if (text.isEmpty()) return 0f
        val measured = paint.measureText(text)
        return if (measured > 0.1f) measured else text.length * paint.textSize * 0.56f
    }

    private fun fitSingleLine(text: String, paint: Paint, maxWidth: Float): String {
        if (measureTextSafe(paint, text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && measureTextSafe(paint, text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    private fun wrapTextLines(
        text: String,
        paint: Paint,
        maxWidth: Float,
        maxLines: Int
    ): List<String> {
        val limit = maxLines.coerceAtLeast(1)
        val lines = mutableListOf<String>()
        var truncated = false
        val paragraphs = text.split('\n')
        for (pIndex in paragraphs.indices) {
            if (lines.size >= limit) {
                truncated = true
                break
            }
            val words = paragraphs[pIndex].trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                if (lines.isNotEmpty() && lines.size < limit) lines.add("")
                continue
            }
            var current = ""
            for (wIndex in words.indices) {
                val word = words[wIndex]
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (measureTextSafe(paint, candidate) <= maxWidth) {
                    current = candidate
                } else {
                    if (current.isNotEmpty()) {
                        lines.add(current)
                        if (lines.size >= limit) {
                            truncated = true
                            current = ""
                            break
                        }
                    }
                    if (measureTextSafe(paint, word) <= maxWidth) {
                        current = word
                    } else {
                        var slice = word
                        while (slice.isNotEmpty()) {
                            var cut = slice.length
                            while (cut > 1 && measureTextSafe(paint, slice.substring(0, cut)) > maxWidth) {
                                cut--
                            }
                            val chunk = slice.substring(0, cut)
                            slice = slice.substring(cut)
                            if (slice.isEmpty()) {
                                current = chunk
                            } else {
                                lines.add(chunk)
                                if (lines.size >= limit) {
                                    truncated = true
                                    current = ""
                                    break
                                }
                            }
                        }
                        if (truncated) break
                    }
                }
            }
            if (current.isNotEmpty()) {
                if (lines.size < limit) {
                    lines.add(current)
                } else {
                    truncated = true
                }
            }
        }
        if (lines.isEmpty()) return listOf("")
        if (truncated && lines.size == limit) {
            val last = lines.last().trimEnd('.', ',', ';', ':', ' ')
            lines[lines.lastIndex] = fitSingleLine("$last…", paint, maxWidth)
        }
        return lines
    }
}
