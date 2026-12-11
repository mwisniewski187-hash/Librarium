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
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set
import org.json.JSONObject
import pl.librarium.AppUiSkin
import pl.librarium.CompanionEvolution
import pl.librarium.EvolutionStage
import pl.librarium.GameStats
import pl.librarium.HeroAttributes
import pl.librarium.PetAura
import pl.librarium.PremiumMascotArt
import pl.librarium.ReaderLevel
import pl.librarium.ReaderPet
import pl.librarium.ReadingGame
import pl.librarium.ReadingRewards
import pl.librarium.bossSpriteGrid
import pl.librarium.reader.ReadingExpeditionStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/** Snapshot of all reader progression fields rendered onto the 16-bit RPG Hero Card. */
internal data class HeroCardData(
    val nickname: String,
    val level: ReaderLevel,
    val milestoneTitle: String,
    val pet: ReaderPet,
    val evolutionStage: EvolutionStage,
    val accessoryId: String,
    val attributes: HeroAttributes,
    val totalMinutes: Long,
    val completedBooksCount: Int,
    val streakDays: Int,
    val expeditionsCompleted: Int,
    val bossDefeats: Map<String, Int>,
    val skin: AppUiSkin,
    val auraId: String = PetAura.NONE.id
)

/** Device-local storage and live data builder for the reader's RPG Hero Card profile. */
internal object HeroProfilePrefs {
    private const val PREFS_NAME = "hero_profile"
    private const val KEY_NICKNAME = "nickname"
    private const val JSON_VERSION = "version"
    const val MAX_NICKNAME_LENGTH = 28

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun nickname(context: Context): String =
        prefs(context).getString(KEY_NICKNAME, "")
            .orEmpty()
            .trim()
            .take(MAX_NICKNAME_LENGTH)

    @Synchronized
    fun setNickname(context: Context, nickname: String) {
        val clean = nickname.trim().take(MAX_NICKNAME_LENGTH)
        prefs(context).edit(commit = true) {
            putString(KEY_NICKNAME, clean)
        }
    }

    fun buildHeroCardData(
        context: Context,
        completedBooksCount: Int,
        totalReadingSeconds: Long,
        activeSkin: AppUiSkin,
        streakDays: Int = 0,
        totalBooksCount: Int = completedBooksCount,
        notesCount: Int = 0
    ): HeroCardData {
        val safeReadingSeconds = totalReadingSeconds.coerceAtLeast(0L)
        val effectiveSeconds = ReadingRewards.totalEffectiveSeconds(context, safeReadingSeconds)
        val level = ReadingRewards.progress(effectiveSeconds)
        val milestoneTitle = ReadingRewards.unlockedMilestones(level.level).lastOrNull()?.second
            ?: "Nowicjusz"
        val selectedPetLevel = ReadingRewards.selectedPet(context, level.level)
        val pet = ReadingRewards.petForLevel(selectedPetLevel)
        val evolutionStage = CompanionEvolution.stateFor(context, pet.unlockLevel).displayStage
        val accessoryId = ReadingGame.equippedAccessory(context)
        val auraId = ReadingGame.equippedAura(context).id

        val safeCompletedBooks = completedBooksCount.coerceAtLeast(0)
        val safeStreak = streakDays.coerceAtLeast(0)
        val dailySeries = if (safeStreak > 0) List(safeStreak) { 60L } else emptyList()
        val stats = GameStats(
            lifetimeMinutes = level.totalMinutes,
            dailySeconds = dailySeries,
            totalBooks = totalBooksCount.coerceAtLeast(safeCompletedBooks),
            finishedBooks = safeCompletedBooks,
            notes = notesCount.coerceAtLeast(0),
            level = level.level,
            chaptersCompleted = ReadingGame.chaptersCompletedTotal(context),
            todayChapters = ReadingGame.todayChaptersCount(context),
            dictionaryLookups = ReadingGame.dictionaryLookupsTotal(context),
            formatsCount = ReadingGame.formatsReadCount(context).coerceAtLeast(1)
        )
        val focusSessions = ReadingGame.focusSessionsTotal(context)
        val attributes = ReadingGame.computeHeroAttributes(stats, focusSessions)
        val expeditionsCompleted = ReadingExpeditionStore.completedCount(context)
        val bossDefeats = ReadingGame.bossDefeatCounts(context)

        return HeroCardData(
            nickname = nickname(context),
            level = level,
            milestoneTitle = milestoneTitle,
            pet = pet,
            evolutionStage = evolutionStage,
            accessoryId = accessoryId,
            attributes = attributes,
            totalMinutes = level.totalMinutes,
            completedBooksCount = safeCompletedBooks,
            streakDays = safeStreak,
            expeditionsCompleted = expeditionsCompleted,
            bossDefeats = bossDefeats,
            skin = activeSkin,
            auraId = auraId
        )
    }

    fun prefsSnapshotJson(context: Context): JSONObject =
        JSONObject()
            .put(JSON_VERSION, 1)
            .put(KEY_NICKNAME, nickname(context))

    @Synchronized
    fun restoreFromBackup(context: Context, json: JSONObject) {
        val localNick = nickname(context)
        val backupNick = readString(json, KEY_NICKNAME).trim().take(MAX_NICKNAME_LENGTH)
        val mergedNick = localNick.ifBlank { backupNick }
        if (mergedNick.isNotEmpty() || prefs(context).contains(KEY_NICKNAME)) {
            prefs(context).edit(commit = true) {
                putString(KEY_NICKNAME, mergedNick)
            }
        }
    }

    private fun readString(json: JSONObject, key: String): String {
        val wrapped = json.optJSONObject(key)
        if (wrapped != null && wrapped.has("value")) return wrapped.optString("value", "")
        return json.optString(key, "")
    }
}

/**
 * Renders 16-bit RPG Reader Hero Cards (`1080×1350`) as crisp ARGB PNG bitmaps and exposes
 * temporary share URIs backed by [FileProvider].
 */
internal object PixelHeroCardExporter {
    private const val SHARE_DIR_NAME = "shared_hero_cards"
    private const val SHARE_FILE_NAME = "librarium-karta-bohatera.png"

    private data class CardPalette(
        val outerBg: Int,
        val cardBg: Int,
        val panelBg: Int,
        val borderGold: Int,
        val borderDark: Int,
        val rivetGlint: Int,
        val ditherTint: Int,
        val textPrimary: Int,
        val textSecondary: Int,
        val accent: Int,
        val badgeBg: Int,
        val badgeText: Int,
        val barTrack: Int,
        val sealDimBg: Int,
        val sealDimBorder: Int,
        val sealDimText: Int
    )

    private data class BossSealMeta(
        val id: String,
        val shortName: String
    )

    private val BOSS_SEALS = listOf(
        BossSealMeta("distraction_golem", "GOLEM"),
        BossSealMeta("procrastination_dragon", "SMOK"),
        BossSealMeta("oblivion_archmage", "ARCYMAG"),
        BossSealMeta("insomnia_leviathan", "LEWIATAN")
    )

    private val BAYER_2X2 = arrayOf(
        intArrayOf(0, 2),
        intArrayOf(3, 1)
    )

    private fun paletteFor(skin: AppUiSkin): CardPalette = when (skin) {
        AppUiSkin.PIXEL_GRIMOIRE -> CardPalette(
            outerBg = 0xFF2B1A10.toInt(),
            cardBg = 0xFFF1E3C6.toInt(),
            panelBg = 0xFFE3D0AA.toInt(),
            borderGold = 0xFFD6A03E.toInt(),
            borderDark = 0xFF472C19.toInt(),
            rivetGlint = 0xFFFFF3BE.toInt(),
            ditherTint = 0x18472C19,
            textPrimary = 0xFF23150B.toInt(),
            textSecondary = 0xFF5D432A.toInt(),
            accent = 0xFF7D431A.toInt(),
            badgeBg = 0xFF1F1A30.toInt(),
            badgeText = 0xFFFFEEBD.toInt(),
            barTrack = 0xFFD1BC93.toInt(),
            sealDimBg = 0xFFD5C3A0.toInt(),
            sealDimBorder = 0xFF8C7554.toInt(),
            sealDimText = 0xFF6B563D.toInt()
        )
        AppUiSkin.COZY_PIXEL_WOOD -> CardPalette(
            outerBg = 0xFF170F09.toInt(),
            cardBg = 0xFF271A10.toInt(),
            panelBg = 0xFF372517.toInt(),
            borderGold = 0xFFE9BA63.toInt(),
            borderDark = 0xFF100905.toInt(),
            rivetGlint = 0xFFFFF4CA.toInt(),
            ditherTint = 0x1CE9BA63,
            textPrimary = 0xFFF6E7CE.toInt(),
            textSecondary = 0xFFCBB495.toInt(),
            accent = 0xFFE9BA63.toInt(),
            badgeBg = 0xFF1A110A.toInt(),
            badgeText = 0xFFFFE9BE.toInt(),
            barTrack = 0xFF1E130B.toInt(),
            sealDimBg = 0xFF241810.toInt(),
            sealDimBorder = 0xFF6B5036.toInt(),
            sealDimText = 0xFF8C755A.toInt()
        )
        AppUiSkin.RETRO_EINK_DITHER -> CardPalette(
            outerBg = 0xFF180A0E.toInt(),
            cardBg = 0xFF2B141C.toInt(),
            panelBg = 0xFF3B1D26.toInt(),
            borderGold = 0xFFE0B45A.toInt(),
            borderDark = 0xFF110609.toInt(),
            rivetGlint = 0xFFFFE7B8.toInt(),
            ditherTint = 0x1CE2666B,
            textPrimary = 0xFFF5E6DE.toInt(),
            textSecondary = 0xFFD4B2B4.toInt(),
            accent = 0xFFE0B45A.toInt(),
            badgeBg = 0xFF190E12.toInt(),
            badgeText = 0xFFFFE7B8.toInt(),
            barTrack = 0xFF1E0D13.toInt(),
            sealDimBg = 0xFF28141B.toInt(),
            sealDimBorder = 0xFF6C464D.toInt(),
            sealDimText = 0xFF9C7B80.toInt()
        )
        AppUiSkin.CLASSIC_EDITORIAL -> CardPalette(
            outerBg = 0xFF0A1610.toInt(),
            cardBg = 0xFF15281E.toInt(),
            panelBg = 0xFF1F382B.toInt(),
            borderGold = 0xFFE4C06D.toInt(),
            borderDark = 0xFF08110C.toInt(),
            rivetGlint = 0xFFFFF2BE.toInt(),
            ditherTint = 0x1C7AD29E,
            textPrimary = 0xFFEAF2E3.toInt(),
            textSecondary = 0xFFACC6B2.toInt(),
            accent = 0xFFE4C06D.toInt(),
            badgeBg = 0xFF0E1B15.toInt(),
            badgeText = 0xFFFFEAB3.toInt(),
            barTrack = 0xFF102018.toInt(),
            sealDimBg = 0xFF14241C.toInt(),
            sealDimBorder = 0xFF476956.toInt(),
            sealDimText = 0xFF7FA38D.toInt()
        )
    }

    fun renderHeroCardBitmap(
        data: HeroCardData,
        width: Int = 1080,
        height: Int = 1350
    ): Bitmap {
        val w = width.coerceIn(240, 2400)
        val h = height.coerceIn(300, 3000)
        val bitmap = createBitmap(w, h)
        val canvas = Canvas(bitmap)
        val palette = paletteFor(data.skin)
        val u = (minOf(w, h) / 135f).roundToInt().toFloat().coerceAtLeast(2f)
        val fillPaint = Paint().apply {
            isAntiAlias = false
            style = Paint.Style.FILL
        }

        // 1. Outer frame, card fill & 2x2 Bayer dither
        canvas.drawColor(palette.outerBg)
        val outerPad = u * 4f
        fillPaint.color = palette.cardBg
        canvas.drawRect(outerPad, outerPad, w - outerPad, h - outerPad, fillPaint)
        drawBayer2x2Dither(canvas, outerPad, outerPad, w - outerPad, h - outerPad, u, palette.ditherTint)

        // 2. Stepped double gold pixel border with corner rivets
        drawSteppedDoubleGoldBorder(canvas, w.toFloat(), h.toFloat(), outerPad, u, palette, fillPaint)

        val contentMargin = outerPad + u * 6.5f
        val contentLeft = contentMargin
        val contentRight = w - contentMargin
        val contentWidth = (contentRight - contentLeft).coerceAtLeast(40f)

        // 3. Header: KARTA BOHATERA • LIBRARIUM v0.50, nickname, LVL X badge & milestone rank
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = (w * 0.020f).coerceAtLeast(9f)
            textAlign = Paint.Align.CENTER
        }
        val tagBaseline = contentMargin + u * 2.4f
        canvas.drawText("✦  KARTA BOHATERA • LIBRARIUM v0.50  ✦", w / 2f, tagBaseline, tagPaint)

        val lvlBadgeText = "LVL ${data.level.level.coerceAtLeast(1)}"
        val lvlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.badgeText
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = (w * 0.025f).coerceAtLeast(10f)
            textAlign = Paint.Align.CENTER
        }
        val badgeW = (measureTextSafe(lvlPaint, lvlBadgeText) + u * 4.5f).coerceAtLeast(u * 14f)
        val badgeH = u * 5.6f
        val badgeRight = contentRight
        val badgeLeft = badgeRight - badgeW
        val badgeTop = tagBaseline + u * 2.2f
        val badgeBottom = badgeTop + badgeH
        drawFramedBox(
            canvas = canvas,
            left = badgeLeft,
            top = badgeTop,
            right = badgeRight,
            bottom = badgeBottom,
            u = u,
            fillColor = palette.badgeBg,
            borderColor = palette.borderGold,
            shadowColor = palette.borderDark,
            paint = fillPaint
        )
        canvas.drawText(
            lvlBadgeText,
            (badgeLeft + badgeRight) / 2f,
            (badgeTop + badgeBottom) / 2f + lvlPaint.textSize * 0.35f,
            lvlPaint
        )

        val cleanNick = data.nickname.trim().ifEmpty { "Skryba Librarium" }
            .take(HeroProfilePrefs.MAX_NICKNAME_LENGTH)
        val nickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = (w * 0.041f).coerceAtLeast(13f)
        }
        val nickMaxWidth = (badgeLeft - u * 2.5f - contentLeft).coerceAtLeast(40f)
        val fittedNick = fitSingleLine(cleanNick, nickPaint, nickMaxWidth)
        val nickBaseline = badgeTop + nickPaint.textSize * 0.92f
        canvas.drawText(fittedNick, contentLeft, nickBaseline, nickPaint)

        val rankLabel = "Ranga: ${data.milestoneTitle.trim().ifEmpty { "Nowicjusz" }}"
        val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = (w * 0.020f).coerceAtLeast(9f)
        }
        val sparkBonusText = "+${data.attributes.sparkBonusPercent}% ISKIER"
        val bonusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = (w * 0.019f).coerceAtLeast(8f)
            textAlign = Paint.Align.RIGHT
        }
        val bonusWidth = measureTextSafe(bonusPaint, sparkBonusText) + u * 2f
        val rankBaseline = badgeBottom + u * 3.0f
        canvas.drawText(
            fitSingleLine(rankLabel, rankPaint, (contentWidth - bonusWidth).coerceAtLeast(40f)),
            contentLeft,
            rankBaseline,
            rankPaint
        )
        canvas.drawText(sparkBonusText, contentRight, rankBaseline, bonusPaint)

        val headerDividerY = rankBaseline + u * 2.6f
        drawPixelDivider(canvas, contentLeft, contentRight, headerDividerY, u, palette, fillPaint)

        // 4. Large pixel-art companion portrait in gold frame + name & evolution stage plaque
        val portraitTop = headerDividerY + u * 2.4f
        val portraitSide = (w * 0.275f).roundToInt().toFloat().coerceAtLeast(96f)
        val portraitLeft = (w - portraitSide) / 2f
        val portraitRight = portraitLeft + portraitSide
        val portraitBottom = portraitTop + portraitSide

        drawFramedBox(
            canvas = canvas,
            left = portraitLeft,
            top = portraitTop,
            right = portraitRight,
            bottom = portraitBottom,
            u = u,
            fillColor = palette.badgeBg,
            borderColor = palette.borderGold,
            shadowColor = palette.borderDark,
            paint = fillPaint
        )
        // Inner sanctuary backdrop & gold corner glints inside portrait frame
        val frameInset = u * 1.6f
        val innerLeft = portraitLeft + frameInset
        val innerTop = portraitTop + frameInset
        val innerSide = (portraitSide - frameInset * 2f).coerceAtLeast(32f)
        fillPaint.color = palette.panelBg
        canvas.drawRect(innerLeft, innerTop, innerLeft + innerSide, innerTop + innerSide, fillPaint)
        drawPortraitChecker(canvas, innerLeft, innerTop, innerSide, palette.borderDark, fillPaint)
        drawCompanionPortrait(
            canvas = canvas,
            pet = data.pet,
            evolutionStage = data.evolutionStage,
            accessoryId = data.accessoryId,
            auraId = data.auraId,
            left = innerLeft,
            top = innerTop,
            side = innerSide,
            paint = fillPaint
        )

        // Name & evolution plaque below portrait
        val plaqueTop = portraitBottom + u * 1.8f
        val plaqueH = u * 8.2f
        val plaqueBottom = plaqueTop + plaqueH
        val plaqueW = (contentWidth * 0.84f).coerceAtLeast(portraitSide)
        val plaqueLeft = (w - plaqueW) / 2f
        val plaqueRight = plaqueLeft + plaqueW
        drawFramedBox(
            canvas = canvas,
            left = plaqueLeft,
            top = plaqueTop,
            right = plaqueRight,
            bottom = plaqueBottom,
            u = u,
            fillColor = palette.badgeBg,
            borderColor = palette.borderGold,
            shadowColor = palette.borderDark,
            paint = fillPaint
        )
        val petNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.badgeText
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = (w * 0.025f).coerceAtLeast(10f)
            textAlign = Paint.Align.CENTER
        }
        val stagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.borderGold
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = (w * 0.019f).coerceAtLeast(8f)
            textAlign = Paint.Align.CENTER
        }
        val stageLabel = "${data.evolutionStage.numeral} · ${data.evolutionStage.titlePl}"
        canvas.drawText(
            fitSingleLine(data.pet.name, petNamePaint, plaqueW - u * 4f),
            w / 2f,
            plaqueTop + u * 3.5f,
            petNamePaint
        )
        canvas.drawText(
            fitSingleLine(stageLabel, stagePaint, plaqueW - u * 4f),
            w / 2f,
            plaqueTop + u * 6.5f,
            stagePaint
        )

        // 5. Four segmented pixel attribute bars (MĄDROŚĆ, WYTRWAŁOŚĆ, SKUPIENIE, ERUDYCJA)
        val attrsTop = plaqueBottom + u * 2.4f
        val attrsH = u * 26.5f
        val attrsBottom = attrsTop + attrsH
        drawFramedBox(
            canvas = canvas,
            left = contentLeft,
            top = attrsTop,
            right = contentRight,
            bottom = attrsBottom,
            u = u,
            fillColor = palette.panelBg,
            borderColor = palette.borderGold,
            shadowColor = palette.borderDark,
            paint = fillPaint
        )
        drawAttributesSection(
            canvas = canvas,
            left = contentLeft,
            top = attrsTop,
            right = contentRight,
            bottom = attrsBottom,
            u = u,
            attributes = data.attributes,
            palette = palette,
            paint = fillPaint
        )

        // 6. Four stat tiles (CZAS, TOMY, SERIA, WYPRAWY)
        val statsTop = attrsBottom + u * 2.4f
        val statsH = u * 16.0f
        val statsBottom = statsTop + statsH
        drawStatTilesRow(
            canvas = canvas,
            left = contentLeft,
            top = statsTop,
            right = contentRight,
            bottom = statsBottom,
            u = u,
            data = data,
            palette = palette,
            paint = fillPaint
        )

        // 7. Bottom row: 4 Guild Boss Bestiary Seals
        val bossSectionTop = statsBottom + u * 2.6f
        val bossSectionBottom = h - outerPad - u * 6.2f
        drawBossBestiarySealsRow(
            canvas = canvas,
            left = contentLeft,
            top = bossSectionTop,
            right = contentRight,
            bottom = bossSectionBottom,
            u = u,
            bossDefeats = data.bossDefeats,
            palette = palette,
            paint = fillPaint
        )

        return bitmap
    }

    fun exportPngBytes(data: HeroCardData): ByteArray {
        val bitmap = renderHeroCardBitmap(data)
        return try {
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun writeTempShareFile(context: Context, data: HeroCardData): File {
        val dir = File(context.cacheDir, SHARE_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        val outFile = File(dir, SHARE_FILE_NAME)
        val bytes = exportPngBytes(data)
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
        val sharedRoot = File(context.cacheDir, SHARE_DIR_NAME).canonicalFile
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
            .appendPath(SHARE_DIR_NAME)
        for (segment in segments) {
            builder.appendPath(segment)
        }
        return builder.build()
    }

    private fun drawBayer2x2Dither(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        u: Float,
        tintArgb: Int
    ) {
        val cellPx = (u * 0.75f).roundToInt().coerceIn(2, 8)
        val tileSide = cellPx * 2
        val tile = createBitmap(tileSide, tileSide)
        val alpha = (tintArgb ushr 24) and 0xFF
        val rgb = tintArgb and 0x00FFFFFF
        val primary = (alpha shl 24) or rgb
        val secondary = ((alpha / 2).coerceAtLeast(1) shl 24) or rgb
        for (by in 0 until 2) {
            for (bx in 0 until 2) {
                val threshold = BAYER_2X2[by][bx]
                val pxColor = when (threshold) {
                    0 -> primary
                    1 -> secondary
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
        paint.color = palette.borderDark
        canvas.drawRect(pad, pad, w - pad, pad + b, paint)
        canvas.drawRect(pad, h - pad - b, w - pad, h - pad, paint)
        canvas.drawRect(pad, pad, pad + b, h - pad, paint)
        canvas.drawRect(w - pad - b, pad, w - pad, h - pad, paint)

        val g1 = pad + b
        val t1 = u * 1.6f
        paint.color = palette.borderGold
        canvas.drawRect(g1 + u, g1, w - g1 - u, g1 + t1, paint)
        canvas.drawRect(g1 + u, h - g1 - t1, w - g1 - u, h - g1, paint)
        canvas.drawRect(g1, g1 + u, g1 + t1, h - g1 - u, paint)
        canvas.drawRect(w - g1 - t1, g1 + u, w - g1, h - g1 - u, paint)

        val g2 = pad + u * 4.2f
        val t2 = u * 0.85f
        paint.color = palette.borderGold
        canvas.drawRect(g2, g2, w - g2, g2 + t2, paint)
        canvas.drawRect(g2, h - g2 - t2, w - g2, h - g2, paint)
        canvas.drawRect(g2, g2, g2 + t2, h - g2, paint)
        canvas.drawRect(w - g2 - t2, g2, w - g2, h - g2, paint)

        val rivetOuter = u * 2.1f
        val rivetInner = u * 0.95f
        val corners = listOf(
            g1 + t1 * 0.6f to g1 + t1 * 0.6f,
            w - g1 - t1 * 0.6f - rivetOuter to g1 + t1 * 0.6f,
            g1 + t1 * 0.6f to h - g1 - t1 * 0.6f - rivetOuter,
            w - g1 - t1 * 0.6f - rivetOuter to h - g1 - t1 * 0.6f - rivetOuter
        )
        for ((rx, ry) in corners) {
            paint.color = palette.borderDark
            canvas.drawRect(rx - u * 0.3f, ry - u * 0.3f, rx + rivetOuter + u * 0.3f, ry + rivetOuter + u * 0.3f, paint)
            paint.color = palette.borderGold
            canvas.drawRect(rx, ry, rx + rivetOuter, ry + rivetOuter, paint)
            paint.color = palette.rivetGlint
            canvas.drawRect(rx + u * 0.4f, ry + u * 0.4f, rx + u * 0.4f + rivetInner, ry + u * 0.4f + rivetInner, paint)
        }
    }

    private fun drawFramedBox(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        u: Float,
        fillColor: Int,
        borderColor: Int,
        shadowColor: Int,
        paint: Paint
    ) {
        val shadow = (u * 0.65f).coerceAtLeast(2f)
        val borderT = (u * 0.65f).coerceAtLeast(2f)
        paint.color = shadowColor
        canvas.drawRect(left + shadow, top + shadow, right + shadow, bottom + shadow, paint)
        paint.color = fillColor
        canvas.drawRect(left, top, right, bottom, paint)
        paint.color = borderColor
        canvas.drawRect(left, top, right, top + borderT, paint)
        canvas.drawRect(left, bottom - borderT, right, bottom, paint)
        canvas.drawRect(left, top, left + borderT, bottom, paint)
        canvas.drawRect(right - borderT, top, right, bottom, paint)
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
        val gap = u * 4.5f
        val barH = (u * 0.65f).coerceAtLeast(2f)
        paint.color = palette.borderGold
        canvas.drawRect(left, y - barH / 2f, (mid - gap).coerceAtLeast(left), y + barH / 2f, paint)
        canvas.drawRect((mid + gap).coerceAtMost(right), y - barH / 2f, right, y + barH / 2f, paint)

        val d = u * 0.65f
        val ox = mid - d * 2.5f
        val oy = y - d * 2.5f
        paint.color = palette.borderGold
        canvas.drawRect(ox + 2 * d, oy, ox + 3 * d, oy + 5 * d, paint)
        canvas.drawRect(ox + d, oy + d, ox + 4 * d, oy + 4 * d, paint)
        canvas.drawRect(ox, oy + 2 * d, ox + 5 * d, oy + 3 * d, paint)
        paint.color = palette.rivetGlint
        canvas.drawRect(ox + 2 * d, oy + 2 * d, ox + 3 * d, oy + 3 * d, paint)
    }

    private fun drawPortraitChecker(
        canvas: Canvas,
        left: Float,
        top: Float,
        side: Float,
        tintColor: Int,
        paint: Paint
    ) {
        val cells = 8
        val step = side / cells
        paint.color = (tintColor and 0x00FFFFFF) or (0x14 shl 24)
        for (cy in 0 until cells) {
            for (cx in 0 until cells) {
                if ((cx + cy) % 2 == 0) {
                    canvas.drawRect(
                        left + cx * step,
                        top + cy * step,
                        left + (cx + 1) * step,
                        top + (cy + 1) * step,
                        paint
                    )
                }
            }
        }
    }

    private fun drawCompanionPortrait(
        canvas: Canvas,
        pet: ReaderPet,
        evolutionStage: EvolutionStage,
        accessoryId: String,
        auraId: String,
        left: Float,
        top: Float,
        side: Float,
        paint: Paint
    ) {
        val sprites = PremiumMascotArt.speciesSprites
        val sprite = sprites[pet.species.coerceIn(0, sprites.lastIndex)]
        val cell = side / 32f

        // Species sanctuary glow & floor shadow
        paint.color = parseHexRgb(sprite.auraColor, alpha = 0x3A)
        canvas.drawRect(left + 4f * cell, top + 3f * cell, left + 28f * cell, top + 29f * cell, paint)
        paint.color = 0x421A1228
        canvas.drawRect(left + 7f * cell, top + 29f * cell, left + 25f * cell, top + 30.5f * cell, paint)

        val customAura = auraId.trim().takeIf { it.isNotEmpty() && !it.equals("none", ignoreCase = true) }
            ?.let { PremiumMascotArt.auraLayer(it) }
        val ornament = PremiumMascotArt.ornamentLayer(pet.evolution)
        val stageLayer = PremiumMascotArt.evolutionStageLayer(evolutionStage.stage)
        val gear = accessoryId.trim().takeIf { it.isNotEmpty() }
            ?.let { PremiumMascotArt.gearLayer(it) }

        val layers = buildList {
            if (customAura != null) add(customAura)
            addAll(sprite.layers)
            if (ornament != null) add(ornament)
            if (stageLayer != null) add(stageLayer)
            if (gear != null) add(gear)
        }

        for (layer in layers) {
            drawPixelLayer(canvas, layer, left, top, cell, paint)
        }
    }

    private fun drawPixelLayer(
        canvas: Canvas,
        layer: PremiumMascotArt.PixelLayer,
        left: Float,
        top: Float,
        cell: Float,
        paint: Paint
    ) {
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

    private fun drawAttributesSection(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        u: Float,
        attributes: HeroAttributes,
        palette: CardPalette,
        paint: Paint
    ) {
        val padX = u * 2.4f
        val padY = u * 2.0f
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = ((bottom - top) * 0.105f).coerceAtLeast(8f)
        }
        val titleY = top + padY + headerPaint.textSize * 0.85f
        canvas.drawText("ATRYBUTY BOHATERA", left + padX, titleY, headerPaint)

        val rows = listOf(
            Triple("MĄDROŚĆ", attributes.wisdom, 0xFF5D9CE5.toInt()),
            Triple("WYTRWAŁOŚĆ", attributes.stamina, 0xFFE87038.toInt()),
            Triple("SKUPIENIE", attributes.focus, 0xFFA974F0.toInt()),
            Triple("ERUDYCJA", attributes.erudition, 0xFF47B37B.toInt())
        )

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = ((bottom - top) * 0.095f).coerceAtLeast(8f)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = labelPaint.textSize
            textAlign = Paint.Align.RIGHT
        }

        val labelColW = (measureTextSafe(labelPaint, "WYTRWAŁOŚĆ") + u * 2f).coerceAtLeast(u * 16f)
        val valColW = (measureTextSafe(valPaint, "99/99") + u * 1.8f).coerceAtLeast(u * 8f)
        val barLeft = left + padX + labelColW
        val barRight = (right - padX - valColW).coerceAtLeast(barLeft + u * 10f)
        val rowsTop = titleY + u * 1.8f
        val rowsAvail = (bottom - padY - rowsTop).coerceAtLeast(40f)
        val rowStep = rowsAvail / rows.size
        val barH = (rowStep * 0.56f).coerceAtLeast(u * 1.8f)

        rows.forEachIndexed { index, (label, rawValue, barColor) ->
            val value = rawValue.coerceIn(1, 99)
            val cy = rowsTop + rowStep * index + rowStep / 2f
            canvas.drawText(label, left + padX, cy + labelPaint.textSize * 0.35f, labelPaint)

            drawSegmentedPixelBar(
                canvas = canvas,
                left = barLeft,
                top = cy - barH / 2f,
                right = barRight,
                bottom = cy + barH / 2f,
                u = u,
                fraction = value / 99f,
                segments = 18,
                activeColor = barColor,
                trackColor = palette.barTrack,
                borderColor = palette.borderDark,
                paint = paint
            )

            canvas.drawText(
                "$value/99",
                right - padX,
                cy + valPaint.textSize * 0.35f,
                valPaint
            )
        }
    }

    private fun drawSegmentedPixelBar(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        u: Float,
        fraction: Float,
        segments: Int,
        activeColor: Int,
        trackColor: Int,
        borderColor: Int,
        paint: Paint
    ) {
        val borderT = (u * 0.42f).coerceAtLeast(1.5f)
        paint.color = borderColor
        canvas.drawRect(left, top, right, bottom, paint)

        val inL = left + borderT
        val inT = top + borderT
        val inR = right - borderT
        val inB = bottom - borderT
        val inW = (inR - inL).coerceAtLeast(4f)
        val inH = (inB - inT).coerceAtLeast(4f)
        paint.color = trackColor
        canvas.drawRect(inL, inT, inR, inB, paint)

        val safeSegs = segments.coerceAtLeast(1)
        val gap = (u * 0.38f).coerceAtLeast(1f)
        val segW = ((inW - gap * (safeSegs - 1)) / safeSegs).coerceAtLeast(1f)
        val clamped = fraction.coerceIn(0f, 1f)
        val filledCount = if (clamped <= 0f) 0 else (clamped * safeSegs).roundToInt().coerceIn(1, safeSegs)
        val glintH = (inH * 0.28f).coerceAtLeast(1f)

        for (i in 0 until safeSegs) {
            val sL = inL + i * (segW + gap)
            val sR = if (i == safeSegs - 1) inR else (sL + segW).coerceAtMost(inR)
            val filled = i < filledCount
            paint.color = if (filled) activeColor else trackColor
            canvas.drawRect(sL, inT, sR, inB, paint)
            if (filled) {
                paint.color = 0x4DFFF4DA
                canvas.drawRect(sL, inT, sR, inT + glintH, paint)
            }
        }
    }

    private fun drawStatTilesRow(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        u: Float,
        data: HeroCardData,
        palette: CardPalette,
        paint: Paint
    ) {
        val timeText = formatReadingTime(data.totalMinutes)
        val tiles = listOf(
            "CZAS" to timeText,
            "TOMY" to data.completedBooksCount.coerceAtLeast(0).toString(),
            "SERIA" to "${data.streakDays.coerceAtLeast(0)} d.",
            "WYPRAWY" to data.expeditionsCompleted.coerceAtLeast(0).toString()
        )
        val gap = u * 1.6f
        val totalW = (right - left).coerceAtLeast(40f)
        val tileW = (totalW - gap * (tiles.size - 1)) / tiles.size

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = ((bottom - top) * 0.175f).coerceAtLeast(8f)
            textAlign = Paint.Align.CENTER
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = ((bottom - top) * 0.275f).coerceAtLeast(10f)
            textAlign = Paint.Align.CENTER
        }

        tiles.forEachIndexed { idx, (label, value) ->
            val tL = left + idx * (tileW + gap)
            val tR = tL + tileW
            drawFramedBox(
                canvas = canvas,
                left = tL,
                top = top,
                right = tR,
                bottom = bottom,
                u = u,
                fillColor = palette.panelBg,
                borderColor = palette.borderGold,
                shadowColor = palette.borderDark,
                paint = paint
            )
            // Small top accent bar inside tile
            paint.color = palette.borderGold
            canvas.drawRect(tL + u * 2f, top + u * 1.4f, tR - u * 2f, top + u * 1.9f, paint)

            val cx = (tL + tR) / 2f
            canvas.drawText(label, cx, top + (bottom - top) * 0.41f, labelPaint)
            canvas.drawText(
                fitSingleLine(value, valuePaint, tileW - u * 2.2f),
                cx,
                top + (bottom - top) * 0.77f,
                valuePaint
            )
        }
    }

    private fun drawBossBestiarySealsRow(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        u: Float,
        bossDefeats: Map<String, Int>,
        palette: CardPalette,
        paint: Paint
    ) {
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = ((bottom - top) * 0.115f).coerceAtLeast(8f)
        }
        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = headerPaint.textSize
            textAlign = Paint.Align.RIGHT
        }
        val defeatedSpeciesCount = BOSS_SEALS.count { (bossDefeats[it.id] ?: 0) >= 1 }
        val headerY = top + headerPaint.textSize
        canvas.drawText("BESTIARIUSZ BOSSÓW GILDII", left, headerY, headerPaint)
        canvas.drawText("$defeatedSpeciesCount/4 POKONANYCH", right, headerY, countPaint)

        val sealsTop = headerY + u * 1.6f
        val sealsBottom = bottom
        val gap = u * 1.6f
        val totalW = (right - left).coerceAtLeast(40f)
        val sealW = (totalW - gap * (BOSS_SEALS.size - 1)) / BOSS_SEALS.size
        val sealH = (sealsBottom - sealsTop).coerceAtLeast(36f)

        val bossNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = (sealH * 0.135f).coerceAtLeast(7f)
            textAlign = Paint.Align.CENTER
        }
        val countBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = (sealH * 0.145f).coerceAtLeast(8f)
            textAlign = Paint.Align.CENTER
        }

        BOSS_SEALS.forEachIndexed { idx, boss ->
            val defeats = (bossDefeats[boss.id] ?: 0).coerceAtLeast(0)
            val defeated = defeats >= 1
            val sL = left + idx * (sealW + gap)
            val sR = sL + sealW

            drawFramedBox(
                canvas = canvas,
                left = sL,
                top = sealsTop,
                right = sR,
                bottom = sealsBottom,
                u = u,
                fillColor = if (defeated) palette.badgeBg else palette.sealDimBg,
                borderColor = if (defeated) palette.borderGold else palette.sealDimBorder,
                shadowColor = palette.borderDark,
                paint = paint
            )

            // Gold corner pips on defeated seals
            if (defeated) {
                val pip = (u * 0.85f).coerceAtLeast(2f)
                paint.color = palette.rivetGlint
                canvas.drawRect(sL + u, sealsTop + u, sL + u + pip, sealsTop + u + pip, paint)
                canvas.drawRect(sR - u - pip, sealsTop + u, sR - u, sealsTop + u + pip, paint)
            }

            // 24x24 boss pixel sprite inside the seal
            val spriteSide = minOf(sealW * 0.62f, sealH * 0.48f).coerceAtLeast(24f)
            val spriteLeft = sL + (sealW - spriteSide) / 2f
            val spriteTop = sealsTop + u * 1.4f
            drawBossSprite(
                canvas = canvas,
                bossId = boss.id,
                defeated = defeated,
                left = spriteLeft,
                top = spriteTop,
                side = spriteSide,
                paint = paint
            )

            // Boss short name
            val cx = (sL + sR) / 2f
            bossNamePaint.color = if (defeated) palette.badgeText else palette.sealDimText
            canvas.drawText(
                fitSingleLine(boss.shortName, bossNamePaint, sealW - u * 2f),
                cx,
                spriteTop + spriteSide + bossNamePaint.textSize + u * 0.9f,
                bossNamePaint
            )

            // Bottom N× / 0× seal ribbon
            val pillW = (sealW - u * 3.2f).coerceAtLeast(u * 6f)
            val pillH = (u * 3.1f).coerceAtLeast(14f)
            val pillL = cx - pillW / 2f
            val pillR = cx + pillW / 2f
            val pillB = sealsBottom - u * 1.3f
            val pillT = pillB - pillH
            paint.color = if (defeated) palette.borderGold else palette.sealDimBorder
            canvas.drawRect(pillL, pillT, pillR, pillB, paint)
            if (defeated) {
                paint.color = palette.rivetGlint
                canvas.drawRect(pillL, pillT, pillR, pillT + (u * 0.45f).coerceAtLeast(1f), paint)
            }
            countBadgePaint.color = if (defeated) palette.borderDark else palette.sealDimBg
            canvas.drawText(
                "${defeats}×",
                cx,
                (pillT + pillB) / 2f + countBadgePaint.textSize * 0.35f,
                countBadgePaint
            )
        }
    }

    private fun drawBossSprite(
        canvas: Canvas,
        bossId: String,
        defeated: Boolean,
        left: Float,
        top: Float,
        side: Float,
        paint: Paint
    ) {
        val grid = bossSpriteGrid(bossId)
        val palette = bossSpritePaletteArgb(bossId)
        val cell = side / 24f
        for (y in grid.indices) {
            val row = grid[y]
            var x = 0
            while (x < row.length) {
                val ch = row[x]
                val baseColor = palette[ch]
                if (baseColor == null) {
                    x++
                    continue
                }
                var end = x + 1
                while (end < row.length && row[end] == ch) end++
                paint.color = if (defeated) baseColor else dimArgb(baseColor)
                canvas.drawRect(
                    left + x * cell,
                    top + y * cell,
                    left + end * cell + 0.3f,
                    top + (y + 1) * cell + 0.3f,
                    paint
                )
                x = end
            }
        }
    }

    private fun bossSpritePaletteArgb(bossId: String): Map<Char, Int> = when (bossId) {
        "distraction_golem" -> mapOf(
            '1' to 0xFF171B26.toInt(),
            '2' to 0xFF4B546B.toInt(),
            '3' to 0xFF7985A3.toInt(),
            '4' to 0xFFA8B4D0.toInt(),
            '5' to 0xFF39A6C8.toInt(),
            '6' to 0xFF6FF2FF.toInt(),
            '7' to 0xFFE5BC54.toInt()
        )
        "oblivion_archmage" -> mapOf(
            '1' to 0xFF140E24.toInt(),
            '2' to 0xFF3D2568.toInt(),
            '3' to 0xFF6642A2.toInt(),
            '4' to 0xFFE5BC54.toInt(),
            '5' to 0xFFE87AFF.toInt(),
            '6' to 0xFF8CE8FF.toInt(),
            '7' to 0xFF1F1734.toInt()
        )
        "insomnia_leviathan" -> mapOf(
            '1' to 0xFF0B1524.toInt(),
            '2' to 0xFF173A54.toInt(),
            '3' to 0xFF266B82.toInt(),
            '4' to 0xFF4CC2C4.toInt(),
            '5' to 0xFFA6FFF4.toInt(),
            '6' to 0xFFFFCA58.toInt(),
            '7' to 0xFF7A4E9E.toInt()
        )
        else -> mapOf(
            '1' to 0xFF260C14.toInt(),
            '2' to 0xFF8E1F32.toInt(),
            '3' to 0xFFCA3546.toInt(),
            '4' to 0xFFEE6458.toInt(),
            '5' to 0xFFE5BC54.toInt(),
            '6' to 0xFFFFE985.toInt(),
            '7' to 0xFFF08A3C.toInt()
        )
    }

    private fun dimArgb(color: Int): Int {
        val r = (color ushr 16) and 0xFF
        val g = (color ushr 8) and 0xFF
        val b = color and 0xFF
        val luma = ((r * 30 + g * 59 + b * 11) / 100).coerceIn(0, 255)
        val muted = (luma * 0.65f).roundToInt().coerceIn(24, 150)
        return (0x78 shl 24) or (muted shl 16) or (muted shl 8) or muted
    }

    private fun formatReadingTime(totalMinutes: Long): String {
        val safe = totalMinutes.coerceAtLeast(0L)
        if (safe < 60L) return "${safe}m"
        val hours = safe / 60L
        val mins = safe % 60L
        return if (mins == 0L) "${hours}h" else "${hours}h ${mins}m"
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
}
