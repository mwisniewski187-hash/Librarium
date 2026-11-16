package pl.librarium

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set
import kotlin.math.roundToInt

/** Selectable app-wide 16-bit pixel-art and editorial visual skins. */
enum class AppUiSkin(val id: String, val label: String, val subtitle: String) {
    PIXEL_GRIMOIRE(
        "pixel_grimoire",
        "Pixel Grimoire 16-bit",
        "Pikselowe ramy 9-slice, twarde cienie i ikony 16×16"
    ),
    COZY_PIXEL_WOOD(
        "cozy_pixel_wood",
        "Drewniana Biblioteczka",
        "Dębowe gzymsy, mosiężne okucia i pergamin"
    ),
    RETRO_EINK_DITHER(
        "retro_eink_dither",
        "Retro Dither E-Ink",
        "Wysoki kontrast i faktura szachownicy 4×4"
    ),
    CLASSIC_EDITORIAL(
        "classic_editorial",
        "Klasyczny Wydawniczy",
        "Gładkie karty Material 3"
    );

    val isPixelStyled: Boolean get() = this != CLASSIC_EDITORIAL

    companion object {
        fun fromId(raw: String?): AppUiSkin {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull { it.id.equals(clean, ignoreCase = true) } ?: PIXEL_GRIMOIRE
        }
    }
}

/** Device-local persistence for the chosen UI skin inside the shared "settings" preferences. */
object UiSkinStore {
    private const val PREFS_NAME = "settings"
    private const val KEY_UI_SKIN = "uiSkin"

    fun load(context: Context): AppUiSkin {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppUiSkin.fromId(prefs.getString(KEY_UI_SKIN, AppUiSkin.PIXEL_GRIMOIRE.id))
    }

    fun save(context: Context, skin: AppUiSkin) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_UI_SKIN, skin.id)
        }
    }
}

/** Active UI skin propagated from [LibrariumTheme] down to chrome, cards, and covers. */
internal val LocalUiSkin = compositionLocalOf { AppUiSkin.PIXEL_GRIMOIRE }

/** Hand-crafted 16x16 pixel-art icon catalog used by navigation, RPG panels, and reader chrome. */
enum class PixelIconKind {
    LIBRARY,
    COMPANION,
    DISCOVER,
    DOWNLOADS,
    SETTINGS,
    CANDLE,
    SPARK,
    SCROLL,
    SWORD,
    POTION,
    HOURGLASS,
    SOUND,
    BOOK,
    CROWN,
    FOOTNOTE,
    DICTIONARY
}

private val PIXEL_ICON_GRIDS: Map<PixelIconKind, List<String>> = mapOf(
    PixelIconKind.LIBRARY to listOf(
        "................",
        "..1111..........",
        "..1221..111.....",
        "..1111..121...11",
        "..1111..111..121",
        "..1221..111..111",
        "..1111..121.111.",
        "..1111..111.121.",
        "..1111..111.111.",
        "..1221..121.111.",
        "..1111..111.121.",
        "..1111..111.111.",
        ".11111111111111.",
        ".12222222222221.",
        ".11111111111111.",
        "................"
    ),
    PixelIconKind.COMPANION to listOf(
        ".............2..",
        "..11.......11...",
        "..121.....121...",
        "..11111111111...",
        "..11111111111...",
        ".1111111111111..",
        ".1121111111211..",
        ".1121111111211..",
        ".1111112111111..",
        "..11111111111...",
        "..11121112111...",
        "...111111111....",
        "...112222211....",
        "..11111111111...",
        "..11111111111...",
        "................"
    ),
    PixelIconKind.DISCOVER to listOf(
        ".....111111.....",
        "...111.22.111...",
        "..11........11..",
        ".11.......2..11.",
        ".11......22..11.",
        "11......222...11",
        "11.....221....11",
        "12....2121....21",
        "12....112.....21",
        "11...111......11",
        ".11..11......11.",
        ".11..1.......11.",
        "..11........11..",
        "...111.22.111...",
        ".....111111.....",
        "................"
    ),
    PixelIconKind.DOWNLOADS to listOf(
        "......1111......",
        "......1221......",
        "......1221......",
        "......1221......",
        "......1221......",
        "...1111221111...",
        "....11122111....",
        ".....112211.....",
        "......1221......",
        ".......11.......",
        ".11..........11.",
        ".11..........11.",
        ".11111111111111.",
        ".12222222222221.",
        ".11111111111111.",
        "................"
    ),
    PixelIconKind.SETTINGS to listOf(
        "......1111......",
        "......1111......",
        "..11..1111..11..",
        ".11111111111111.",
        ".11111222211111.",
        "..11122..22111..",
        "111112....211111",
        "111112....211111",
        "111112....211111",
        "111112....211111",
        "..11122..22111..",
        ".11111222211111.",
        ".11111111111111.",
        "..11..1111..11..",
        "......1111......",
        "......1111......"
    ),
    PixelIconKind.CANDLE to listOf(
        ".......2........",
        "......222.......",
        "......222.......",
        ".....22222......",
        ".....22122......",
        "......111.......",
        ".....11111......",
        ".....12111......",
        ".....12111......",
        ".....11111......",
        ".....11111......",
        ".....11111......",
        "...111111111....",
        "..11222222211...",
        "..11111111111...",
        "................"
    ),
    PixelIconKind.SPARK to listOf(
        ".......1........",
        ".......1........",
        "......121.......",
        "......121.......",
        ".....11211......",
        "..11112221111...",
        "111222222222111.",
        "....1122211.....",
        ".....11211......",
        "......121.......",
        "......121....2..",
        ".......1....222.",
        ".......1.....2..",
        "..2.............",
        ".222............",
        "..2............."
    ),
    PixelIconKind.SCROLL to listOf(
        "...11111111111..",
        "..1222222222111.",
        "..1111111111111.",
        "...11.......11..",
        "...11.22222.11..",
        "...11.......11..",
        "...11.22222.11..",
        "...11.......11..",
        "...11.222...11..",
        "...11.......11..",
        "...11......211..",
        ".1111111111221..",
        "1222222222111...",
        ".1111111111.....",
        "................",
        "................"
    ),
    PixelIconKind.SWORD to listOf(
        "............1111",
        "...........11211",
        "..........11211.",
        ".........11211..",
        "........11211...",
        ".......11211....",
        "......11211.....",
        "..2..11211......",
        "..2211211.......",
        "...22211........",
        "...11222........",
        "..111.222.......",
        ".111....2.......",
        "121.............",
        "111.............",
        "................"
    ),
    PixelIconKind.POTION to listOf(
        "......2222......",
        "......2222......",
        ".....111111.....",
        "......1..1......",
        "......1..1......",
        ".....11..11.....",
        "....11....11....",
        "...11..2...11...",
        "..11........11..",
        "..112222222211..",
        "..112212222211..",
        "..112222122211..",
        "..112222222211..",
        "...1122222211...",
        "....11111111....",
        "................"
    ),
    PixelIconKind.HOURGLASS to listOf(
        "..111111111111..",
        "..122222222221..",
        "...11......11...",
        "...11.2222.11...",
        "....11.22.11....",
        ".....112211.....",
        "......1221......",
        ".......12.......",
        "......12.1......",
        ".....11.211.....",
        "....11.22.11....",
        "...11.2222.11...",
        "...1122222211...",
        "..122222222221..",
        "..111111111111..",
        "................"
    ),
    PixelIconKind.SOUND to listOf(
        "........1.......",
        ".......11...2...",
        "......111....2..",
        ".....1111..2..2.",
        ".11111111...2.2.",
        ".11111111.2..2.2",
        ".11111111..2.2.2",
        ".11111111..2.2.2",
        ".11111111..2.2.2",
        ".11111111.2..2.2",
        ".11111111...2.2.",
        ".....1111..2..2.",
        "......111....2..",
        ".......11...2...",
        "........1.......",
        "................"
    ),
    PixelIconKind.BOOK to listOf(
        "................",
        ".111111..111111.",
        "11....1111....11",
        "11.22..11..22.11",
        "11.....11.....11",
        "11.222.11.222.11",
        "11.....11.....11",
        "11.222.11.222.11",
        "11.....11.....11",
        "11.22..11..2..11",
        "11.....11..2..11",
        "1111111111121111",
        "1111111111121111",
        "...........22...",
        "...........2....",
        "................"
    ),
    PixelIconKind.CROWN to listOf(
        "................",
        "................",
        ".......11.......",
        "..1...1221...1..",
        "..11..1111..11..",
        ".121.111111.121.",
        ".11111122111111.",
        ".11111111111111.",
        ".11211111111211.",
        ".11111122111111.",
        ".11111111111111.",
        ".12222222222221.",
        ".11111111111111.",
        "..111111111111..",
        "................",
        "................"
    ),
    PixelIconKind.FOOTNOTE to listOf(
        "..111111111.....",
        "..1.......11....",
        "..1.11111.121...",
        "..1.......1111..",
        "..1.1111111111..",
        "..1..........1..",
        "..1.1111111..1..",
        "..1..........1..",
        "..1.111111...1..",
        "..1..........1..",
        "..1..2222222.1..",
        "..1..2.....2.1..",
        "..1..2222222.1..",
        "..111111111111..",
        "................",
        "................"
    ),
    PixelIconKind.DICTIONARY to listOf(
        "..11111111111...",
        ".11.........12..",
        ".11.222222..11..",
        ".11.........12..",
        ".11.111111..11..",
        ".11.........12..",
        ".11.111111..11..",
        ".11.........11..",
        ".11.111111..11..",
        ".11.........11..",
        ".1111111111111..",
        ".1222222222221..",
        ".1111111111111..",
        "..11111111111...",
        "................",
        "................"
    )
)

private val PROCEDURAL_COVER_GRIDS: List<List<String>> = listOf(
    // 0: Grimoire Rune
    listOf(
        ".......22.......",
        "......1111......",
        ".....11..11.....",
        "....11.22.11....",
        "...11..22..11...",
        "..11..2112..11..",
        ".11..211112..11.",
        "11..21122112..11",
        "11..21122112..11",
        ".11..211112..11.",
        "..11..2112..11..",
        "...11..22..11...",
        "....11.22.11....",
        ".....11..11.....",
        "......1111......",
        ".......22......."
    ),
    // 1: Alchemy Potion
    listOf(
        "......2222......",
        ".....111111.....",
        "......1221......",
        "......1..1......",
        "..2...1..1...2..",
        ".....11..11.....",
        "....11....11....",
        "...11..2...11...",
        "..11........11..",
        "..112222222211..",
        "..112212222211..",
        "..112222122211..",
        "..112222222211..",
        "...1122222211...",
        "....11111111....",
        ".....111111....."
    ),
    // 2: Night Astrolabe
    listOf(
        ".....111111.....",
        "...111....111...",
        "..11....2...11..",
        ".11...111....11.",
        ".11..111..2..11.",
        "11..111.......11",
        "11..111.......11",
        "11..111....2..11",
        "11..111.......11",
        "11...111......11",
        ".11...111..2.11.",
        ".11.....111..11.",
        "..11........11..",
        "...111.22.111...",
        ".....111111.....",
        "......2..2......"
    ),
    // 3: Sword & Shield
    listOf(
        ".......22.......",
        "..111112211111..",
        ".11..222222..11.",
        ".11....22....11.",
        ".11....22....11.",
        ".11....22....11.",
        ".11....22....11.",
        ".11....22....11.",
        "..11...22...11..",
        "..11...22...11..",
        "...11..22..11...",
        "....11.22.11....",
        ".....11..11.....",
        "......1111......",
        ".......11.......",
        "................"
    ),
    // 4: Hourglass
    listOf(
        "2.111111111111.2",
        "..122222222221..",
        "...11......11...",
        "...11.2222.11...",
        "....11.22.11....",
        ".....112211.....",
        "......1221......",
        ".2.....12.....2.",
        "......12.1......",
        ".....11.211.....",
        "....11.22.11....",
        "...11.2222.11...",
        "...1122222211...",
        "..122222222221..",
        "2.111111111111.2",
        "................"
    ),
    // 5: Owl Emblem
    listOf(
        "...11......11...",
        "...1111111111...",
        "....11111111....",
        "...1122112211...",
        "...1122112211...",
        "...1111221111...",
        "..111111111111..",
        ".111.112211.111.",
        "111..112211..111",
        "11...111111...11",
        "11...111111...11",
        ".....111111.....",
        "......1111......",
        ".....22..22.....",
        "................",
        "................"
    )
)

/** Standard 4x4 ordered Bayer threshold matrix (0..15) for crisp pixel dithering. */
private val BAYER_4X4 = arrayOf(
    intArrayOf(0, 8, 2, 10),
    intArrayOf(12, 4, 14, 6),
    intArrayOf(3, 11, 1, 9),
    intArrayOf(15, 7, 13, 5)
)

/** Returns the deterministic 16x16 pixel-art grid for [kind] using '.', '1', and '2'. */
internal fun pixelIconGrid(kind: PixelIconKind): List<String> =
    PIXEL_ICON_GRIDS.getValue(kind)

/** Returns one of 6 deterministic 16x16 book cover emblem grids based on `title.hashCode()`. */
internal fun proceduralCoverGrid(title: String): List<String> {
    val index = Math.floorMod(title.hashCode(), PROCEDURAL_COVER_GRIDS.size)
    return PROCEDURAL_COVER_GRIDS[index]
}

/** Renders a 16x16 pixel grid snapped to whole screen pixels using horizontal run batching. */
private fun DrawScope.drawPixelGrid(
    grid: List<String>,
    primary: Color,
    secondary: Color
) {
    val rowCount = grid.size.coerceAtLeast(1)
    val colCount = grid.firstOrNull()?.length?.coerceAtLeast(1) ?: 16
    val side = size.minDimension
    if (side <= 0f) return
    val cellX = side / colCount
    val cellY = side / rowCount
    val originX = (size.width - side) / 2f
    val originY = (size.height - side) / 2f

    for (y in 0 until rowCount) {
        val row = grid[y]
        val top = (originY + y * cellY).roundToInt().toFloat()
        val bottom = (originY + (y + 1) * cellY).roundToInt().toFloat()
        val heightPx = (bottom - top).coerceAtLeast(1f)
        var x = 0
        while (x < row.length) {
            val token = row[x]
            if (token == '.') {
                x++
                continue
            }
            var end = x + 1
            while (end < row.length && row[end] == token) {
                end++
            }
            val color = if (token == '2') secondary else primary
            val left = (originX + x * cellX).roundToInt().toFloat()
            val right = (originX + end * cellX).roundToInt().toFloat()
            drawRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size((right - left).coerceAtLeast(1f), heightPx)
            )
            x = end
        }
    }
}

/** Crisp 16x16 integer-grid pixel-art icon drawn on Compose [Canvas]. */
@SuppressLint("ModifierParameter")
@Composable
internal fun PixelIcon16(
    kind: PixelIconKind,
    tint: Color = MaterialTheme.colorScheme.primary,
    secondaryTint: Color = MaterialTheme.colorScheme.tertiary,
    modifier: Modifier = Modifier.size(20.dp)
) {
    val grid = remember(kind) { pixelIconGrid(kind) }
    Canvas(modifier) {
        drawPixelGrid(grid = grid, primary = tint, secondary = secondaryTint)
    }
}

/** Builds a tiled 4x4 Bayer dithering [ShaderBrush] snapped to device pixel density. */
@Composable
private fun rememberBayerDitherBrush(tint: Color): ShaderBrush {
    val cellPx = with(LocalDensity.current) { 2.dp.toPx().roundToInt().coerceIn(2, 6) }
    return remember(tint.value, cellPx) {
        val tileSide = cellPx * 4
        val bitmap = createBitmap(tileSide, tileSide)
        val primaryArgb = tint.toArgb()
        val secondaryArgb = tint.copy(alpha = tint.alpha * 0.5f).toArgb()
        for (by in 0 until 4) {
            for (bx in 0 until 4) {
                val threshold = BAYER_4X4[by][bx]
                val pixelArgb = when {
                    threshold < 4 -> primaryArgb
                    threshold < 8 -> secondaryArgb
                    else -> 0
                }
                if (pixelArgb == 0) continue
                val startY = by * cellPx
                val startX = bx * cellPx
                for (py in startY until startY + cellPx) {
                    for (px in startX until startX + cellPx) {
                        bitmap[px, py] = pixelArgb
                    }
                }
            }
        }
        ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
}

/** Tiled Bayer 4x4 pixel-dithering texture overlay. */
@Composable
internal fun PixelDitherBackdrop(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
) {
    val brush = rememberBayerDitherBrush(tint)
    Canvas(modifier) {
        drawRect(brush = brush)
    }
}

private fun steppedPixelShape(stepPx: Float) = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val s = stepPx.coerceIn(0f, minOf(w, h) / 4f)
    moveTo(s, 0f)
    lineTo(w - s, 0f)
    lineTo(w - s, s)
    lineTo(w, s)
    lineTo(w, h - s)
    lineTo(w - s, h - s)
    lineTo(w - s, h)
    lineTo(s, h)
    lineTo(s, h - s)
    lineTo(0f, h - s)
    lineTo(0f, s)
    lineTo(s, s)
    close()
}

private fun DrawScope.drawSteppedFilledRect(
    topLeft: Offset,
    rectSize: Size,
    step: Float,
    color: Color
) {
    val s = step.coerceIn(1f, minOf(rectSize.width, rectSize.height) / 4f)
    drawRect(
        color = color,
        topLeft = Offset(topLeft.x + s, topLeft.y),
        size = Size((rectSize.width - 2f * s).coerceAtLeast(0f), rectSize.height)
    )
    drawRect(
        color = color,
        topLeft = Offset(topLeft.x, topLeft.y + s),
        size = Size(rectSize.width, (rectSize.height - 2f * s).coerceAtLeast(0f))
    )
}

/**
 * 9-slice stepped 16-bit panel container with 2dp cut corners, hard drop shadow, and bevel.
 * Falls back to a smooth rounded Material 3 [Surface] when [AppUiSkin.CLASSIC_EDITORIAL] is active.
 */
@Composable
internal fun PixelPanelSurface(
    modifier: Modifier = Modifier,
    skin: AppUiSkin = LocalUiSkin.current,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    shadowColor: Color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.28f),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val contentColor = MaterialTheme.colorScheme.contentColorFor(containerColor)
    if (!skin.isPixelStyled) {
        val shape = RoundedCornerShape(18.dp)
        val border = BorderStroke(1.dp, borderColor.copy(alpha = 0.30f))
        if (onClick != null) {
            Surface(
                onClick = onClick,
                modifier = modifier,
                shape = shape,
                color = containerColor,
                contentColor = contentColor,
                border = border,
                shadowElevation = 2.dp
            ) {
                Column(content = content)
            }
        } else {
            Surface(
                modifier = modifier,
                shape = shape,
                color = containerColor,
                contentColor = contentColor,
                border = border,
                shadowElevation = 2.dp
            ) {
                Column(content = content)
            }
        }
        return
    }

    val stepPx = with(LocalDensity.current) { 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f) }
    val ditherBrush = if (skin == AppUiSkin.RETRO_EINK_DITHER) {
        rememberBayerDitherBrush(borderColor.copy(alpha = 0.045f))
    } else {
        null
    }
    val clickShape = remember(stepPx) { steppedPixelShape(stepPx) }
    val interactiveModifier = if (onClick != null) {
        modifier.clip(clickShape).clickable(onClick = onClick)
    } else {
        modifier
    }

    Box(
        interactiveModifier.drawBehind {
            val u = stepPx
            if (size.width <= u * 4f || size.height <= u * 4f) {
                drawRect(color = containerColor)
                return@drawBehind
            }
            val pw = size.width - u
            val ph = size.height - u

            // Hard 2dp drop shadow without blur
            drawSteppedFilledRect(
                topLeft = Offset(u, u),
                rectSize = Size(pw, ph),
                step = u,
                color = shadowColor
            )
            // Stepped panel fill
            drawSteppedFilledRect(
                topLeft = Offset.Zero,
                rectSize = Size(pw, ph),
                step = u,
                color = containerColor
            )
            // Optional subtle 4x4 Bayer texture for E-Ink mode
            if (ditherBrush != null && pw > 2f * u && ph > 2f * u) {
                drawRect(
                    brush = ditherBrush,
                    topLeft = Offset(u, u),
                    size = Size(pw - 2f * u, ph - 2f * u)
                )
            }
            // Inner top & left bevel highlight + soft bottom edge shade
            if (pw > 4f * u && ph > 4f * u) {
                val bevelAlpha = if (skin == AppUiSkin.RETRO_EINK_DITHER) 0.32f else 0.22f
                drawRect(
                    color = Color.White.copy(alpha = bevelAlpha),
                    topLeft = Offset(2f * u, u),
                    size = Size(pw - 4f * u, u)
                )
                drawRect(
                    color = Color.White.copy(alpha = 0.11f),
                    topLeft = Offset(u, 2f * u),
                    size = Size(u, ph - 4f * u)
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.08f),
                    topLeft = Offset(2f * u, ph - 2f * u),
                    size = Size(pw - 4f * u, u)
                )
            }
            // 9-slice stepped 2dp outer border + 4-connected corner pixels
            drawRect(borderColor, Offset(u, 0f), Size(pw - 2f * u, u))
            drawRect(borderColor, Offset(u, ph - u), Size(pw - 2f * u, u))
            drawRect(borderColor, Offset(0f, u), Size(u, ph - 2f * u))
            drawRect(borderColor, Offset(pw - u, u), Size(u, ph - 2f * u))
            drawRect(borderColor, Offset(u, u), Size(u, u))
            drawRect(borderColor, Offset(pw - 2f * u, u), Size(u, u))
            drawRect(borderColor, Offset(u, ph - 2f * u), Size(u, u))
            drawRect(borderColor, Offset(pw - 2f * u, ph - 2f * u), Size(u, u))

            // Warm brass corner rivets for wooden bookshelf skin
            if (skin == AppUiSkin.COZY_PIXEL_WOOD && pw >= 6f * u && ph >= 6f * u) {
                val brassBase = Color(0xFFD29E44)
                val brassGlint = Color(0xFFF5D88A)
                val corners = listOf(
                    Offset(u, u) to Offset(2f * u, 2f * u),
                    Offset(pw - 2f * u, u) to Offset(pw - 3f * u, 2f * u),
                    Offset(u, ph - 2f * u) to Offset(2f * u, ph - 3f * u),
                    Offset(pw - 2f * u, ph - 2f * u) to Offset(pw - 3f * u, ph - 3f * u)
                )
                for ((outerCorner, innerGlint) in corners) {
                    drawRect(brassBase, outerCorner, Size(u, u))
                    drawRect(brassGlint, innerGlint, Size(u, u))
                }
            }
        }
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Column(
                modifier = Modifier.padding(start = 2.dp, top = 2.dp, end = 4.dp, bottom = 4.dp),
                content = content
            )
        }
    }
}

/** 16-bit segmented RPG health/XP progress bar. */
@Composable
internal fun PixelSegmentedProgress(
    fraction: Float,
    modifier: Modifier = Modifier,
    segments: Int = 14,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    borderColor: Color = MaterialTheme.colorScheme.outline
) {
    val safeSegments = segments.coerceAtLeast(1)
    val clamped = fraction.coerceIn(0f, 1f)
    val filledCount = if (clamped <= 0f) {
        0
    } else {
        (clamped * safeSegments).roundToInt().coerceIn(1, safeSegments)
    }

    Canvas(modifier.defaultMinSize(minWidth = 64.dp, minHeight = 14.dp)) {
        val u = 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f)
        if (size.width <= u * 3f || size.height <= u * 3f) return@Canvas

        // Outer crisp frame & track
        drawRect(color = borderColor)
        drawRect(
            color = trackColor,
            topLeft = Offset(u, u),
            size = Size(size.width - 2f * u, size.height - 2f * u)
        )

        val innerLeft = u + 1f
        val innerTop = u + 1f
        val innerWidth = (size.width - 2f * u - 2f).coerceAtLeast(1f)
        val innerHeight = (size.height - 2f * u - 2f).coerceAtLeast(1f)
        val gap = (u * 0.75f).roundToInt().toFloat().coerceAtLeast(1f)
        val totalGaps = gap * (safeSegments - 1)
        val availableWidth = (innerWidth - totalGaps).coerceAtLeast(safeSegments.toFloat())
        val step = availableWidth / safeSegments
        val highlightH = (innerHeight * 0.28f).roundToInt().toFloat().coerceAtLeast(1f)

        for (index in 0 until safeSegments) {
            val segLeft = (innerLeft + index * (step + gap)).roundToInt().toFloat()
            val segRight = if (index == safeSegments - 1) {
                (innerLeft + innerWidth).roundToInt().toFloat()
            } else {
                (innerLeft + index * (step + gap) + step).roundToInt().toFloat()
            }
            val segW = (segRight - segLeft).coerceAtLeast(1f)
            val isFilled = index < filledCount
            val segColor = if (isFilled) activeColor else trackColor.copy(alpha = 0.85f)
            drawRect(
                color = segColor,
                topLeft = Offset(segLeft, innerTop),
                size = Size(segW, innerHeight)
            )
            if (isFilled) {
                drawRect(
                    color = Color.White.copy(alpha = 0.28f),
                    topLeft = Offset(segLeft, innerTop),
                    size = Size(segW, highlightH)
                )
            }
        }
    }
}

private data class PixelCoverPalette(
    val cover: Color,
    val spine: Color,
    val foil: Color,
    val gem: Color
)

private val PIXEL_COVER_PALETTES = listOf(
    PixelCoverPalette(Color(0xFF233256), Color(0xFF151E37), Color(0xFFE7C77D), Color(0xFF8BE2F4)),
    PixelCoverPalette(Color(0xFF1E4438), Color(0xFF112921), Color(0xFFE4C57A), Color(0xFF9BF0B4)),
    PixelCoverPalette(Color(0xFF3E294C), Color(0xFF271832), Color(0xFFF0D59A), Color(0xFFE6A5F5)),
    PixelCoverPalette(Color(0xFF5A272D), Color(0xFF39161B), Color(0xFFE9CFA0), Color(0xFFFFB28B)),
    PixelCoverPalette(Color(0xFF4C3623), Color(0xFF302013), Color(0xFFECCE87), Color(0xFFA7DFBA)),
    PixelCoverPalette(Color(0xFF243B4B), Color(0xFF14242F), Color(0xFFDCDFEA), Color(0xFFF2C17A))
)

/**
 * Hand-crafted 16-bit book cover with stitched leather spine, pixel corner brackets,
 * deterministic 16x16 heraldic emblem, format ribbon, and crisp serif title.
 */
@Composable
internal fun ProceduralPixelBookCover(
    title: String,
    format: String,
    modifier: Modifier = Modifier,
    isSeries: Boolean = false
) {
    val skin = LocalUiSkin.current
    val grid = remember(title) { proceduralCoverGrid(title) }
    val paletteIndex = remember(title) { Math.floorMod(title.hashCode(), PIXEL_COVER_PALETTES.size) }
    val palette = if (skin == AppUiSkin.RETRO_EINK_DITHER) {
        PixelCoverPalette(
            cover = Color(0xFF1F2227),
            spine = Color(0xFF111316),
            foil = Color(0xFFF3F3EE),
            gem = Color(0xFFC2C6CC)
        )
    } else {
        PIXEL_COVER_PALETTES[paletteIndex]
    }
    val ditherBrush = if (skin == AppUiSkin.RETRO_EINK_DITHER) {
        rememberBayerDitherBrush(Color.White.copy(alpha = 0.06f))
    } else {
        null
    }
    val borderInk = MaterialTheme.colorScheme.outline

    BoxWithConstraints(
        modifier = modifier
            .background(palette.cover)
            .drawBehind {
                val u = 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f)
                val spineW = (size.width * 0.11f).roundToInt().toFloat().coerceIn(u * 3f, u * 6f)

                // Binding spine and stitched notches
                drawRect(color = palette.spine, topLeft = Offset.Zero, size = Size(spineW, size.height))
                drawRect(
                    color = palette.foil.copy(alpha = 0.45f),
                    topLeft = Offset(spineW, 0f),
                    size = Size(u, size.height)
                )
                if (ditherBrush != null) {
                    drawRect(brush = ditherBrush)
                }
                val stitchCount = 5
                val stitchStartY = size.height * 0.14f
                val stitchSpan = size.height * 0.72f
                for (i in 0 until stitchCount) {
                    val sy = (stitchStartY + stitchSpan * (i / (stitchCount - 1f))).roundToInt().toFloat()
                    drawRect(
                        color = palette.foil.copy(alpha = 0.75f),
                        topLeft = Offset(u, sy),
                        size = Size((spineW - 2f * u).coerceAtLeast(u), u)
                    )
                }

                // Pixel corner brackets inside cover face
                val faceLeft = spineW + u * 2.5f
                val faceRight = size.width - u * 2f
                val faceTop = u * 2f
                val faceBottom = size.height - u * 2f
                val arm = (u * 3f).coerceAtMost((faceRight - faceLeft) / 4f)
                if (faceRight > faceLeft + arm * 2f && faceBottom > faceTop + arm * 2f) {
                    val bracketColor = palette.foil.copy(alpha = 0.85f)
                    // Top-left
                    drawRect(bracketColor, Offset(faceLeft, faceTop), Size(arm, u))
                    drawRect(bracketColor, Offset(faceLeft, faceTop), Size(u, arm))
                    // Top-right
                    drawRect(bracketColor, Offset(faceRight - arm, faceTop), Size(arm, u))
                    drawRect(bracketColor, Offset(faceRight - u, faceTop), Size(u, arm))
                    // Bottom-left
                    drawRect(bracketColor, Offset(faceLeft, faceBottom - u), Size(arm, u))
                    drawRect(bracketColor, Offset(faceLeft, faceBottom - arm), Size(u, arm))
                    // Bottom-right
                    drawRect(bracketColor, Offset(faceRight - arm, faceBottom - u), Size(arm, u))
                    drawRect(bracketColor, Offset(faceRight - u, faceBottom - arm), Size(u, arm))
                }

                // Crisp 2dp outer border
                drawRect(borderInk, Offset.Zero, Size(size.width, u))
                drawRect(borderInk, Offset(0f, size.height - u), Size(size.width, u))
                drawRect(borderInk, Offset.Zero, Size(u, size.height))
                drawRect(borderInk, Offset(size.width - u, 0f), Size(u, size.height))
            }
    ) {
        val compact = maxWidth < 115.dp || maxHeight < 160.dp
        val emblemSize = if (compact) 30.dp else 44.dp
        val startPad = if (compact) 14.dp else 20.dp
        val endPad = if (compact) 7.dp else 11.dp
        val vPad = if (compact) 7.dp else 11.dp
        val formatLabel = format.trim().ifEmpty { "EBOOK" }.uppercase()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = startPad, end = endPad, top = vPad, bottom = vPad),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .background(palette.foil)
                        .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = formatLabel,
                        color = palette.spine,
                        fontSize = if (compact) 7.sp else 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1
                    )
                }
                if (isSeries) {
                    Box(
                        Modifier
                            .background(palette.gem.copy(alpha = 0.24f))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "SERIA",
                            color = palette.foil,
                            fontSize = if (compact) 6.sp else 7.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(emblemSize)) {
                    drawPixelGrid(grid = grid, primary = palette.foil, secondary = palette.gem)
                }
            }

            Column(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .width(if (compact) 20.dp else 28.dp)
                        .height(2.dp)
                        .background(palette.foil)
                )
                Spacer(Modifier.height(if (compact) 4.dp else 6.dp))
                Text(
                    text = title.ifBlank { "Bez tytułu" },
                    color = Color.White,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 11.sp else 14.sp,
                    lineHeight = if (compact) 14.sp else 18.sp,
                    maxLines = if (compact) 2 else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
