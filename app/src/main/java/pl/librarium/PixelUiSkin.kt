package pl.librarium

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set
import kotlin.math.roundToInt

/** Selectable 16-bit RPG world visual skins across the entire Librarium shell. */
enum class AppUiSkin(val id: String, val label: String, val subtitle: String) {
    PIXEL_GRIMOIRE(
        "pixel_grimoire",
        "Gildia Skrybów 16-bit",
        "Pergamin i dąb za dnia, nocne sanktuarium po zmroku"
    ),
    COZY_PIXEL_WOOD(
        "cozy_pixel_wood",
        "Dębowa Tawerna 16-bit",
        "Ciepły dąb, mosiężne okucia i blask świec"
    ),
    RETRO_EINK_DITHER(
        "retro_eink_dither",
        "Karmazynowy Grimuar",
        "Stara księga z woskową pieczęcią i fakturą 4×4"
    ),
    CLASSIC_EDITORIAL(
        "classic_editorial",
        "Las Elfickich Kronik",
        "Szmaragdowy pergamin, mosiądz i złocone runy"
    );

    /** All four world themes share the cohesive 16-bit Pixel-Art RPG visual system. */
    val isPixelStyled: Boolean get() = true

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
    DICTIONARY,
    SEARCH,
    PLUS,
    CLOSE,
    SORT,
    CHECKLIST,
    GRID,
    SPINES,
    LIST,
    HEART,
    HEART_OUTLINE,
    MORE,
    LOCK,
    FOLDER,
    EDIT,
    TRASH,
    FIRE,
    SHIELD,
    BOSS_SKULL,
    PALETTE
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
    ),
    PixelIconKind.SEARCH to listOf(
        "....111111......",
        "..1112222111....",
        ".1122....2211...",
        ".12........21...",
        "112..22.....11..",
        "11...2......11..",
        "11..........11..",
        "11..........11..",
        ".11........11...",
        ".111......111...",
        "...1111111111...",
        "..........1111..",
        "...........1211.",
        "............1211",
        ".............111",
        "................"
    ),
    PixelIconKind.PLUS to listOf(
        "................",
        "......1111......",
        "......1221......",
        "......1221......",
        "......1221......",
        "..111112211111..",
        "..122222222221..",
        "..111112211111..",
        "......1221......",
        "......1221......",
        "......1221......",
        "......1111......",
        "................",
        "................",
        "................",
        "................"
    ),
    PixelIconKind.CLOSE to listOf(
        "................",
        "..111......111..",
        "..1211....1121..",
        "...1211..1121...",
        "....12111121....",
        ".....121121.....",
        "......1221......",
        "......1221......",
        ".....121121.....",
        "....12111121....",
        "...1211..1121...",
        "..1211....1121..",
        "..111......111..",
        "................",
        "................",
        "................"
    ),
    PixelIconKind.SORT to listOf(
        "................",
        ".111111111......",
        ".122222221...11.",
        ".............121",
        ".1111111.....121",
        ".1222221.....121",
        ".............121",
        ".11111.......121",
        ".12221.....11121",
        "............1221",
        ".111.........121",
        ".121..........1.",
        "................",
        "................",
        "................",
        "................"
    ),
    PixelIconKind.CHECKLIST to listOf(
        ".1111...........",
        ".1..1..11111111.",
        ".1221..12222221.",
        ".1111...........",
        "................",
        ".1111...........",
        ".1221..11111111.",
        ".1..1..12222221.",
        ".1111...........",
        "................",
        ".1111...........",
        ".1..1..111111...",
        ".1221..122221...",
        ".1111...........",
        "................",
        "................"
    ),
    PixelIconKind.GRID to listOf(
        "................",
        ".111111..111111.",
        ".122221..122221.",
        ".121121..121121.",
        ".121121..121121.",
        ".122221..122221.",
        ".111111..111111.",
        "................",
        "................",
        ".111111..111111.",
        ".122221..122221.",
        ".121121..121121.",
        ".121121..121121.",
        ".122221..122221.",
        ".111111..111111.",
        "................"
    ),
    PixelIconKind.SPINES to listOf(
        "................",
        ".1111.1111.1111.",
        ".1221.1111.1221.",
        ".1111.1221.1111.",
        ".1111.1111.1111.",
        ".1221.1111.1221.",
        ".1111.1221.1111.",
        ".1111.1111.1111.",
        ".1111.1111.1111.",
        ".1221.1221.1221.",
        ".1111.1111.1111.",
        ".1111.1111.1111.",
        ".1221.1221.1221.",
        ".1111.1111.1111.",
        ".11111111111111.",
        "................"
    ),
    PixelIconKind.LIST to listOf(
        "................",
        ".111............",
        ".121..111111111.",
        ".111..122222221.",
        "................",
        ".111............",
        ".121..111111111.",
        ".111..122222221.",
        "................",
        ".111............",
        ".121..111111111.",
        ".111..122222221.",
        "................",
        "................",
        "................",
        "................"
    ),
    PixelIconKind.HEART to listOf(
        "................",
        "..1111....1111..",
        ".112211..111111.",
        "1122111111111111",
        "1121111111111111",
        "1111111111111111",
        "1111111111111111",
        ".11111111111111.",
        "..111111111111..",
        "...1111111111...",
        "....11111111....",
        ".....111111.....",
        "......1111......",
        ".......11.......",
        "................",
        "................"
    ),
    PixelIconKind.HEART_OUTLINE to listOf(
        "................",
        "..1111....1111..",
        ".11..11..11..11.",
        "11....1111....11",
        "11.....11.....11",
        "11..2.........11",
        "11............11",
        ".11..........11.",
        "..11........11..",
        "...11......11...",
        "....11....11....",
        ".....11..11.....",
        "......1111......",
        ".......11.......",
        "................",
        "................"
    ),
    PixelIconKind.MORE to listOf(
        "................",
        "......1111......",
        "......1221......",
        "......1111......",
        "................",
        "......1111......",
        "......1221......",
        "......1111......",
        "................",
        "......1111......",
        "......1221......",
        "......1111......",
        "................",
        "................",
        "................",
        "................"
    ),
    PixelIconKind.LOCK to listOf(
        ".....111111.....",
        "....11....11....",
        "....11....11....",
        "....11....11....",
        "....11....11....",
        "..111111111111..",
        "..111111111111..",
        "..111112211111..",
        "..111122221111..",
        "..111112211111..",
        "..111112211111..",
        "..111112211111..",
        "..111111111111..",
        "..122222222221..",
        "..111111111111..",
        "................"
    ),
    PixelIconKind.FOLDER to listOf(
        "................",
        ".111111.........",
        ".1222211........",
        ".11111111111111.",
        ".12222222222221.",
        ".11111111111111.",
        ".11111111111111.",
        ".11111111111111.",
        ".11111111111111.",
        ".11111111111111.",
        ".11111111111111.",
        ".11111111111111.",
        ".12222222222221.",
        ".11111111111111.",
        "................",
        "................"
    ),
    PixelIconKind.EDIT to listOf(
        "...........1111.",
        "..........112211",
        ".........1122221",
        "........1122111.",
        ".......1111111..",
        "......1111111...",
        ".....1111111....",
        "....1111111.....",
        "...1111111......",
        "..1111111.......",
        "..122111........",
        ".112211.........",
        ".11111..........",
        ".111............",
        "................",
        "................"
    ),
    PixelIconKind.TRASH to listOf(
        ".....111111.....",
        "..111111111111..",
        "..122222222221..",
        "...1111111111...",
        "...11......11...",
        "...11.1..1.11...",
        "...11.1..1.11...",
        "...11.1..1.11...",
        "...11.1..1.11...",
        "...11.1..1.11...",
        "...11.1..1.11...",
        "...11.1..1.11...",
        "...11......11...",
        "...1111111111...",
        "....11111111....",
        "................"
    ),
    PixelIconKind.FIRE to listOf(
        ".......11.......",
        "......111.......",
        ".....1111.......",
        ".....11211......",
        "....1122111.....",
        "...111222111....",
        "...112222211....",
        "..11122222111...",
        "..11222222211...",
        "..11221222211...",
        "..11122222111...",
        "...111222111....",
        "....1112111.....",
        ".....11111......",
        "......111.......",
        "................"
    ),
    PixelIconKind.SHIELD to listOf(
        ".11111111111111.",
        ".11111122111111.",
        ".11111122111111.",
        ".11111122111111.",
        ".11222222222211.",
        ".11222222222211.",
        ".11111122111111.",
        "..111112211111..",
        "..111112211111..",
        "...1111221111...",
        "...1111221111...",
        "....11122111....",
        ".....112211.....",
        "......1221......",
        ".......11.......",
        "................"
    ),
    PixelIconKind.BOSS_SKULL to listOf(
        "...1111111111...",
        "..111111111111..",
        ".11111111111111.",
        ".11111111111111.",
        "1111221111221111",
        "1112221111222111",
        "1111221111221111",
        "1111111111111111",
        ".11111122111111.",
        ".11111222211111.",
        "..111111111111..",
        "...11.1111.11...",
        "...11.1..1.11...",
        "...1111111111...",
        "....11111111....",
        "................"
    ),
    PixelIconKind.PALETTE to listOf(
        "....11111111....",
        "..111111111111..",
        ".11122111221111.",
        ".11122111221111.",
        "1111111111112211",
        "1122111111112211",
        "1122111111111111",
        "1111111111111111",
        "111111...111111.",
        ".1111.....1111..",
        ".11111...11111..",
        "..11111111111...",
        "...111122111....",
        ".....111111.....",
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

/** 5x7 crisp RPG bitmap font supporting ASCII A-Z, 0-9, Polish diacritics, and UI symbols. */
private val PIXEL_BITMAP_FONT: Map<Char, List<String>> = mapOf(
    'A' to listOf(".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"),
    'B' to listOf("####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."),
    'C' to listOf(".####", "#....", "#....", "#....", "#....", "#....", ".####"),
    'D' to listOf("####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."),
    'E' to listOf("#####", "#....", "#....", "####.", "#....", "#....", "#####"),
    'F' to listOf("#####", "#....", "#....", "####.", "#....", "#....", "#...."),
    'G' to listOf(".####", "#....", "#....", "#..##", "#...#", "#...#", ".####"),
    'H' to listOf("#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"),
    'I' to listOf(".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###."),
    'J' to listOf("..###", "...#.", "...#.", "...#.", "#..#.", "#..#.", ".##.."),
    'K' to listOf("#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"),
    'L' to listOf("#....", "#....", "#....", "#....", "#....", "#....", "#####"),
    'M' to listOf("#...#", "##.##", "#.#.#", "#...#", "#...#", "#...#", "#...#"),
    'N' to listOf("#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"),
    'O' to listOf(".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."),
    'P' to listOf("####.", "#...#", "#...#", "####.", "#....", "#....", "#...."),
    'Q' to listOf(".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"),
    'R' to listOf("####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"),
    'S' to listOf(".####", "#....", "#....", ".###.", "....#", "....#", "####."),
    'T' to listOf("#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."),
    'U' to listOf("#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."),
    'V' to listOf("#...#", "#...#", "#...#", "#...#", ".#.#.", ".#.#.", "..#.."),
    'W' to listOf("#...#", "#...#", "#...#", "#.#.#", "#.#.#", "##.##", "#...#"),
    'X' to listOf("#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"),
    'Y' to listOf("#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."),
    'Z' to listOf("#####", "....#", "...#.", "..#..", ".#...", "#....", "#####"),
    'Ą' to listOf(".###.", "#...#", "#...#", "#####", "#...#", "#..##", "....#"),
    'Ć' to listOf("...#.", "..#..", ".###.", "#...#", "#....", "#...#", ".###."),
    'Ę' to listOf("#####", "#....", "####.", "#....", "#####", "...#.", "....#"),
    'Ł' to listOf("#....", "#..#.", "#.#..", "##...", "#....", "#....", "#####"),
    'Ń' to listOf("...#.", "..#..", "#...#", "##..#", "#.#.#", "#..##", "#...#"),
    'Ó' to listOf("...#.", "..#..", ".###.", "#...#", "#...#", "#...#", ".###."),
    'Ś' to listOf("...#.", "..#..", ".####", "#....", ".###.", "....#", "####."),
    'Ź' to listOf("...#.", "..#..", "#####", "...#.", "..#..", ".#...", "#####"),
    'Ż' to listOf("..#..", ".....", "#####", "...#.", "..#..", ".#...", "#####"),
    '0' to listOf(".###.", "#..##", "#.#.#", "#.#.#", "#.#.#", "##..#", ".###."),
    '1' to listOf("..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."),
    '2' to listOf(".###.", "#...#", "....#", "..##.", ".#...", "#....", "#####"),
    '3' to listOf("####.", "....#", "....#", ".###.", "....#", "....#", "####."),
    '4' to listOf("#...#", "#...#", "#...#", "#####", "....#", "....#", "....#"),
    '5' to listOf("#####", "#....", "####.", "....#", "....#", "#...#", ".###."),
    '6' to listOf(".###.", "#....", "####.", "#...#", "#...#", "#...#", ".###."),
    '7' to listOf("#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."),
    '8' to listOf(".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."),
    '9' to listOf(".###.", "#...#", "#...#", ".####", "....#", "....#", ".###."),
    '.' to listOf(".....", ".....", ".....", ".....", ".....", ".##..", ".##.."),
    ',' to listOf(".....", ".....", ".....", ".....", "..#..", "..#..", ".#..."),
    ':' to listOf(".....", "..#..", ".....", ".....", ".....", "..#..", "....."),
    '-' to listOf(".....", ".....", ".....", ".###.", ".....", ".....", "....."),
    '+' to listOf(".....", "..#..", "..#..", "#####", "..#..", "..#..", "....."),
    '/' to listOf("....#", "...#.", "...#.", "..#..", ".#...", ".#...", "#...."),
    '!' to listOf("..#..", "..#..", "..#..", "..#..", "..#..", ".....", "..#.."),
    '?' to listOf(".###.", "#...#", "....#", "..##.", "..#..", ".....", "..#.."),
    '✦' to listOf("..#..", "..#..", ".###.", "#####", ".###.", "..#..", "..#.."),
    '♥' to listOf(".....", ".#.#.", "#####", "#####", ".###.", "..#..", "....."),
    '·' to listOf(".....", ".....", ".....", "..#..", ".....", ".....", "....."),
    '•' to listOf(".....", ".....", "..#..", ".###.", "..#..", ".....", "....."),
    '(' to listOf("...#.", "..#..", ".#...", ".#...", ".#...", "..#..", "...#."),
    ')' to listOf(".#...", "..#..", "...#.", "...#.", "...#.", "..#..", ".#..."),
    '%' to listOf("##..#", "##.#.", "...#.", "..#..", ".#...", ".#.##", "#..##"),
    '\'' to listOf("..#..", "..#..", ".#...", ".....", ".....", ".....", "....."),
    '_' to listOf(".....", ".....", ".....", ".....", ".....", ".....", "#####"),
    ' ' to listOf(".....", ".....", ".....", ".....", ".....", ".....", ".....")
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

/** Resolves the 5x7 bitmap glyph rows ('.' / '#') for [ch], folding lowercase Polish letters. */
internal fun pixelBitmapGlyph(ch: Char): List<String>? {
    PIXEL_BITMAP_FONT[ch]?.let { return it }
    val upper = ch.uppercaseChar()
    return PIXEL_BITMAP_FONT[upper]
}

private fun wrapBitmapLines(raw: String, maxCharsPerLine: Int, maxLines: Int): List<String> {
    val limit = maxCharsPerLine.coerceAtLeast(1)
    val safeLines = maxLines.coerceAtLeast(1)
    val paragraphs = raw.split('\n')
    val result = mutableListOf<String>()
    for (paragraph in paragraphs) {
        if (result.size >= safeLines) break
        val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) {
            result.add("")
            continue
        }
        var current = ""
        for (word in words) {
            if (result.size >= safeLines) break
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (candidate.length <= limit) {
                current = candidate
            } else if (current.isNotEmpty()) {
                result.add(current)
                if (result.size >= safeLines) {
                    current = ""
                    break
                }
                current = word.take(limit)
            } else {
                result.add(word.take(limit))
                current = ""
            }
        }
        if (current.isNotEmpty() && result.size < safeLines) {
            result.add(current)
        }
    }
    return if (result.isEmpty()) listOf("") else result
}

/**
 * Crisp 5x7 pixel-art bitmap font renderer with Polish UTF-8 glyphs (`ĄĆĘŁŃÓŚŹŻ`)
 * snapped directly to integer pixel coordinates on Compose [Canvas].
 */
@Composable
internal fun PixelBitmapText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    pixelSize: Dp = 2.dp,
    maxLines: Int = 1
) {
    val density = LocalDensity.current
    val snappedPx = with(density) { pixelSize.toPx().roundToInt().toFloat().coerceAtLeast(1f) }
    val snappedDp = with(density) { snappedPx.toDp() }
    val safeText = text.ifEmpty { " " }

    BoxWithConstraints(
        modifier = modifier.semantics { this.text = AnnotatedString(text) }
    ) {
        val maxCols = if (constraints.hasBoundedWidth) {
            val widthPx = with(density) { maxWidth.toPx() }
            (((widthPx / snappedPx).toInt() + 1) / 6).coerceAtLeast(1)
        } else {
            safeText.length.coerceAtLeast(1)
        }
        val lines = remember(safeText, maxCols, maxLines) {
            wrapBitmapLines(safeText, maxCols, maxLines)
        }
        val maxLineChars = (lines.maxOfOrNull { it.length } ?: 1).coerceAtLeast(1)
        val totalGridCols = (maxLineChars * 6 - 1).coerceAtLeast(5)
        val totalGridRows = (lines.size * 7 + (lines.size - 1).coerceAtLeast(0) * 2).coerceAtLeast(7)
        val canvasWidth = snappedDp * totalGridCols
        val canvasHeight = snappedDp * totalGridRows

        Canvas(
            modifier = Modifier
                .width(if (constraints.hasBoundedWidth) canvasWidth.coerceAtMost(maxWidth) else canvasWidth)
                .height(canvasHeight)
        ) {
            val cell = snappedPx
            lines.forEachIndexed { lineIdx, line ->
                val baseRow = lineIdx * 9
                line.forEachIndexed { charIdx, ch ->
                    val glyph = pixelBitmapGlyph(ch) ?: PIXEL_BITMAP_FONT.getValue('?')
                    val baseCol = charIdx * 6
                    for (ry in 0 until 7) {
                        val rowStr = glyph[ry]
                        for (rx in 0 until 5) {
                            if (rowStr[rx] == '#') {
                                val x = (baseCol + rx) * cell
                                val y = (baseRow + ry) * cell
                                if (x + cell <= size.width + 0.5f) {
                                    drawRect(
                                        color = color,
                                        topLeft = Offset(x, y),
                                        size = Size(cell, cell)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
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

/**
 * Full-screen 16-bit RPG textured backdrop with parchment/oak scanlines, 4x4 Bayer dither,
 * and stepped gold corner ornaments.
 */
@Composable
internal fun PixelScreenBackdrop(
    modifier: Modifier = Modifier,
    skin: AppUiSkin = LocalUiSkin.current,
    content: @Composable BoxScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val ditherBrush = rememberBayerDitherBrush(
        scheme.onBackground.copy(alpha = if (skin == AppUiSkin.RETRO_EINK_DITHER) 0.048f else 0.026f)
    )
    val lineColor = scheme.onBackground.copy(
        alpha = when (skin) {
            AppUiSkin.COZY_PIXEL_WOOD -> 0.045f
            AppUiSkin.RETRO_EINK_DITHER -> 0.032f
            AppUiSkin.CLASSIC_EDITORIAL -> 0.034f
            AppUiSkin.PIXEL_GRIMOIRE -> 0.028f
        }
    )
    val bracketColor = scheme.primary.copy(alpha = 0.42f)

    Box(
        modifier = modifier
            .background(scheme.background)
            .drawBehind {
                drawRect(brush = ditherBrush)
                val u = 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f)
                val bandStep = (u * 5f).coerceAtLeast(8f)
                var y = bandStep
                while (y < size.height) {
                    drawRect(lineColor, Offset(0f, y), Size(size.width, u * 0.5f))
                    y += bandStep
                }
                val pad = u * 3f
                val arm = (u * 5f).coerceAtMost(size.minDimension / 6f)
                if (size.width > pad * 3f && size.height > pad * 3f) {
                    // Top-left gold corner bracket
                    drawRect(bracketColor, Offset(pad, pad), Size(arm, u))
                    drawRect(bracketColor, Offset(pad, pad), Size(u, arm))
                    // Top-right gold corner bracket
                    drawRect(bracketColor, Offset(size.width - pad - arm, pad), Size(arm, u))
                    drawRect(bracketColor, Offset(size.width - pad - u, pad), Size(u, arm))
                    // Bottom-left gold corner bracket
                    drawRect(bracketColor, Offset(pad, size.height - pad - u), Size(arm, u))
                    drawRect(bracketColor, Offset(pad, size.height - pad - arm), Size(u, arm))
                    // Bottom-right gold corner bracket
                    drawRect(bracketColor, Offset(size.width - pad - arm, size.height - pad - u), Size(arm, u))
                    drawRect(bracketColor, Offset(size.width - pad - u, size.height - pad - arm), Size(u, arm))
                }
            },
        content = content
    )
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
 * 9-slice stepped 16-bit RPG panel container with 2dp cut corners, hard 3dp drop shadow,
 * top-left/bottom-right bevels, 4x4 dither texture, and brass corner rivets.
 */
@Composable
internal fun PixelPanelSurface(
    modifier: Modifier = Modifier,
    skin: AppUiSkin = LocalUiSkin.current,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    shadowColor: Color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.34f),
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val rawContentColor = MaterialTheme.colorScheme.contentColorFor(containerColor)
    val contentColor = if (enabled) rawContentColor else rawContentColor.copy(alpha = 0.54f)
    val effectiveContainer = if (enabled) containerColor else containerColor.copy(alpha = 0.68f)
    val effectiveBorder = if (enabled) borderColor else borderColor.copy(alpha = 0.50f)
    val effectiveShadow = if (enabled) shadowColor else shadowColor.copy(alpha = 0.16f)

    val density = LocalDensity.current
    val stepPx = with(density) { 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f) }
    val shadowPx = with(density) { 3.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f) }
    val ditherBrush = rememberBayerDitherBrush(
        effectiveBorder.copy(alpha = if (skin == AppUiSkin.RETRO_EINK_DITHER) 0.045f else 0.022f)
    )
    val clickShape = remember(stepPx) { steppedPixelShape(stepPx) }
    val interactiveModifier = if (onClick != null) {
        modifier.clip(clickShape).clickable(enabled = enabled, onClick = onClick)
    } else {
        modifier
    }

    Box(
        interactiveModifier.drawBehind {
            val u = stepPx
            if (size.width <= u * 4f + shadowPx || size.height <= u * 4f + shadowPx) {
                drawRect(color = effectiveContainer)
                return@drawBehind
            }
            val pw = size.width - shadowPx
            val ph = size.height - shadowPx

            // Hard 3dp drop shadow without blur
            drawSteppedFilledRect(
                topLeft = Offset(shadowPx, shadowPx),
                rectSize = Size(pw, ph),
                step = u,
                color = effectiveShadow
            )
            // Stepped 9-slice panel fill
            drawSteppedFilledRect(
                topLeft = Offset.Zero,
                rectSize = Size(pw, ph),
                step = u,
                color = effectiveContainer
            )
            // Subtle 4x4 Bayer dither texture across interior
            if (pw > 2f * u && ph > 2f * u) {
                drawRect(
                    brush = ditherBrush,
                    topLeft = Offset(u, u),
                    size = Size(pw - 2f * u, ph - 2f * u)
                )
            }
            // Inner top-left bright bevel + bottom-right dark bevel
            if (pw > 4f * u && ph > 4f * u) {
                val highlightTint = Color(0xFFFFF3D9)
                val bevelAlpha = if (skin == AppUiSkin.RETRO_EINK_DITHER) 0.28f else 0.22f
                drawRect(
                    color = highlightTint.copy(alpha = bevelAlpha),
                    topLeft = Offset(2f * u, u),
                    size = Size(pw - 4f * u, u)
                )
                drawRect(
                    color = highlightTint.copy(alpha = 0.12f),
                    topLeft = Offset(u, 2f * u),
                    size = Size(u, ph - 4f * u)
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.14f),
                    topLeft = Offset(2f * u, ph - 2f * u),
                    size = Size(pw - 4f * u, u)
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.10f),
                    topLeft = Offset(pw - 2f * u, 2f * u),
                    size = Size(u, ph - 4f * u)
                )
            }
            // 9-slice stepped 2dp outer border + 4-connected corner pixels
            drawRect(effectiveBorder, Offset(u, 0f), Size(pw - 2f * u, u))
            drawRect(effectiveBorder, Offset(u, ph - u), Size(pw - 2f * u, u))
            drawRect(effectiveBorder, Offset(0f, u), Size(u, ph - 2f * u))
            drawRect(effectiveBorder, Offset(pw - u, u), Size(u, ph - 2f * u))
            drawRect(effectiveBorder, Offset(u, u), Size(u, u))
            drawRect(effectiveBorder, Offset(pw - 2f * u, u), Size(u, u))
            drawRect(effectiveBorder, Offset(u, ph - 2f * u), Size(u, u))
            drawRect(effectiveBorder, Offset(pw - 2f * u, ph - 2f * u), Size(u, u))

            // Corner brass/gold rivets
            if (pw >= 7f * u && ph >= 7f * u) {
                val rivetBase = when (skin) {
                    AppUiSkin.COZY_PIXEL_WOOD, AppUiSkin.PIXEL_GRIMOIRE -> Color(0xFFD29E44)
                    AppUiSkin.RETRO_EINK_DITHER -> Color(0xFFC85D53)
                    AppUiSkin.CLASSIC_EDITORIAL -> Color(0xFFB79948)
                }
                val rivetGlint = when (skin) {
                    AppUiSkin.COZY_PIXEL_WOOD, AppUiSkin.PIXEL_GRIMOIRE -> Color(0xFFF5D88A)
                    AppUiSkin.RETRO_EINK_DITHER -> Color(0xFFF2C29B)
                    AppUiSkin.CLASSIC_EDITORIAL -> Color(0xFFE7D896)
                }
                val corners = listOf(
                    Offset(u, u) to Offset(2f * u, 2f * u),
                    Offset(pw - 2f * u, u) to Offset(pw - 3f * u, 2f * u),
                    Offset(u, ph - 2f * u) to Offset(2f * u, ph - 3f * u),
                    Offset(pw - 2f * u, ph - 2f * u) to Offset(pw - 3f * u, ph - 3f * u)
                )
                for ((outerCorner, innerGlint) in corners) {
                    drawRect(rivetBase, outerCorner, Size(u, u))
                    drawRect(rivetGlint, innerGlint, Size(u * 0.75f, u * 0.75f))
                }
            }
        }
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Column(
                modifier = Modifier.padding(start = 2.dp, top = 2.dp, end = 5.dp, bottom = 5.dp),
                content = content
            )
        }
    }
}

/** 3D beveled 16-bit RPG action button with gold corner rivets and zero rounded corners. */
@Composable
internal fun PixelRpgButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: PixelIconKind? = null,
    primary: Boolean = true,
    enabled: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val rawContainer = if (primary) scheme.primary else scheme.surfaceVariant
    val rawContent = if (primary) scheme.onPrimary else scheme.onSurface
    val container = if (enabled) rawContainer else rawContainer.copy(alpha = 0.50f)
    val contentColor = if (enabled) rawContent else rawContent.copy(alpha = 0.56f)
    val borderColor = if (enabled) scheme.outline else scheme.outline.copy(alpha = 0.48f)
    val shadowColor = scheme.onBackground.copy(alpha = if (enabled) 0.36f else 0.14f)
    val goldRivet = if (enabled) Color(0xFFE6BE62) else Color(0xFFA68B50)

    val density = LocalDensity.current
    val u = with(density) { 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f) }
    val shadowPx = with(density) { 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f) }
    val shape = remember(u) { steppedPixelShape(u) }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .drawBehind {
                val bw = size.width - shadowPx
                val bh = size.height - shadowPx
                if (bw <= u * 3f || bh <= u * 3f) {
                    drawRect(container)
                    return@drawBehind
                }
                drawSteppedFilledRect(Offset(shadowPx, shadowPx), Size(bw, bh), u, shadowColor)
                drawSteppedFilledRect(Offset.Zero, Size(bw, bh), u, container)
                // Top-left bright bevel & bottom-right shadow bevel
                drawRect(Color(0xFFFFF4DA).copy(alpha = 0.28f), Offset(2f * u, u), Size(bw - 4f * u, u))
                drawRect(Color(0xFFFFF4DA).copy(alpha = 0.16f), Offset(u, 2f * u), Size(u, bh - 4f * u))
                drawRect(Color.Black.copy(alpha = 0.22f), Offset(2f * u, bh - 2f * u), Size(bw - 4f * u, u))
                drawRect(Color.Black.copy(alpha = 0.16f), Offset(bw - 2f * u, 2f * u), Size(u, bh - 4f * u))
                // 9-slice border
                drawRect(borderColor, Offset(u, 0f), Size(bw - 2f * u, u))
                drawRect(borderColor, Offset(u, bh - u), Size(bw - 2f * u, u))
                drawRect(borderColor, Offset(0f, u), Size(u, bh - 2f * u))
                drawRect(borderColor, Offset(bw - u, u), Size(u, bh - 2f * u))
                // Gold corner rivets
                drawRect(goldRivet, Offset(u, u), Size(u, u))
                drawRect(goldRivet, Offset(bw - 2f * u, u), Size(u, u))
                drawRect(goldRivet, Offset(u, bh - 2f * u), Size(u, u))
                drawRect(goldRivet, Offset(bw - 2f * u, bh - 2f * u), Size(u, u))
            }
            .padding(start = 12.dp, top = 8.dp, end = 14.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            if (icon != null) {
                PixelIcon16(
                    kind = icon,
                    tint = contentColor,
                    secondaryTint = if (primary) Color(0xFFF5D88A) else scheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = text,
                color = contentColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Crisp 16-bit square icon button with stepped frame and active gold accent. */
@Composable
internal fun PixelRpgIconButton(
    icon: PixelIconKind,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val container = when {
        !enabled -> scheme.surfaceVariant.copy(alpha = 0.50f)
        active -> scheme.primaryContainer
        else -> scheme.surfaceVariant
    }
    val border = when {
        !enabled -> scheme.outline.copy(alpha = 0.45f)
        active -> scheme.primary
        else -> scheme.outline
    }
    val effectiveTint = when {
        !enabled -> tint.copy(alpha = 0.45f)
        active -> scheme.primary
        else -> tint
    }
    val shadow = scheme.onBackground.copy(alpha = if (enabled) 0.28f else 0.12f)
    val density = LocalDensity.current
    val u = with(density) { 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f) }
    val shape = remember(u) { steppedPixelShape(u) }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 36.dp, minHeight = 36.dp)
            .clip(shape)
            .semantics {
                role = Role.Button
                if (contentDescription != null) this.contentDescription = contentDescription
            }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .drawBehind {
                val bw = size.width - u
                val bh = size.height - u
                if (bw <= u * 2f || bh <= u * 2f) {
                    drawRect(container)
                    return@drawBehind
                }
                drawSteppedFilledRect(Offset(u, u), Size(bw, bh), u, shadow)
                drawSteppedFilledRect(Offset.Zero, Size(bw, bh), u, container)
                drawRect(Color(0xFFFFF4DA).copy(alpha = 0.24f), Offset(u, u), Size(bw - 2f * u, u * 0.75f))
                drawRect(border, Offset(u, 0f), Size(bw - 2f * u, u))
                drawRect(border, Offset(u, bh - u), Size(bw - 2f * u, u))
                drawRect(border, Offset(0f, u), Size(u, bh - 2f * u))
                drawRect(border, Offset(bw - u, u), Size(u, bh - 2f * u))
                if (active) {
                    val gold = Color(0xFFE6BE62)
                    drawRect(gold, Offset(u, u), Size(u, u))
                    drawRect(gold, Offset(bw - 2f * u, u), Size(u, u))
                }
            }
            .padding(start = 6.dp, top = 6.dp, end = 8.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        PixelIcon16(
            kind = icon,
            tint = effectiveTint,
            secondaryTint = scheme.tertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** 16-bit runic plaque tab / chip with gold pin indicator when [selected]. */
@Composable
internal fun PixelRpgChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: PixelIconKind? = null
) {
    val scheme = MaterialTheme.colorScheme
    val container = if (selected) scheme.primaryContainer else scheme.surfaceVariant
    val border = if (selected) scheme.primary else scheme.outline
    val textColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface
    val shadow = scheme.onBackground.copy(alpha = 0.28f)

    val density = LocalDensity.current
    val u = with(density) { 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f) }
    val shape = remember(u) { steppedPixelShape(u) }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(shape)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .drawBehind {
                val bw = size.width - u
                val bh = size.height - u
                if (bw <= u * 3f || bh <= u * 3f) {
                    drawRect(container)
                    return@drawBehind
                }
                drawSteppedFilledRect(Offset(u, u), Size(bw, bh), u, shadow)
                drawSteppedFilledRect(Offset.Zero, Size(bw, bh), u, container)
                drawRect(
                    Color(0xFFFFF4DA).copy(alpha = if (selected) 0.30f else 0.16f),
                    Offset(2f * u, u),
                    Size(bw - 4f * u, u * 0.8f)
                )
                drawRect(border, Offset(u, 0f), Size(bw - 2f * u, u))
                drawRect(border, Offset(u, bh - u), Size(bw - 2f * u, u))
                drawRect(border, Offset(0f, u), Size(u, bh - 2f * u))
                drawRect(border, Offset(bw - u, u), Size(u, bh - 2f * u))
                drawRect(border, Offset(u, u), Size(u, u))
                drawRect(border, Offset(bw - 2f * u, u), Size(u, u))
                drawRect(border, Offset(u, bh - 2f * u), Size(u, u))
                drawRect(border, Offset(bw - 2f * u, bh - 2f * u), Size(u, u))
            }
            .padding(start = 10.dp, top = 7.dp, end = 12.dp, bottom = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(6.dp)
                        .background(Color(0xFFE5B856))
                )
            }
            if (leadingIcon != null) {
                PixelIcon16(
                    kind = leadingIcon,
                    tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    secondaryTint = scheme.tertiary,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                color = textColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Brick-segmented 16-bit RPG gauge slider with clickable `[-]` / `[+]` step buttons
 * and a glowing gold crystal marker.
 */
@Composable
internal fun PixelRpgSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    segments: Int = 14
) {
    val scheme = MaterialTheme.colorScheme
    val safeSegments = segments.coerceIn(4, 32)
    val start = valueRange.start
    val end = valueRange.endInclusive
    val span = (end - start).takeIf { it > 0f } ?: 1f
    val clampedValue = value.coerceIn(start, end)
    val fraction = ((clampedValue - start) / span).coerceIn(0f, 1f)
    val stepDelta = span / safeSegments

    fun updateFromX(xPx: Float, widthPx: Float) {
        if (widthPx <= 0f) return
        val nextFraction = (xPx / widthPx).coerceIn(0f, 1f)
        onValueChange((start + nextFraction * span).coerceIn(start, end))
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PixelSliderStepButton(
            symbol = "-",
            description = "Zmniejsz",
            onClick = { onValueChange((clampedValue - stepDelta).coerceIn(start, end)) }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
                .semantics {
                    setProgress { target ->
                        onValueChange(target.coerceIn(start, end))
                        true
                    }
                }
                .pointerInput(start, end, safeSegments) {
                    detectTapGestures { offset ->
                        updateFromX(offset.x, size.width.toFloat())
                    }
                }
                .pointerInput(start, end, safeSegments) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        updateFromX(change.position.x, size.width.toFloat())
                    }
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val u = 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f)
                if (size.width <= u * 4f || size.height <= u * 4f) return@Canvas
                val barTop = u
                val barHeight = (size.height - 2f * u).coerceAtLeast(u * 4f)

                // Outer frame & dark track
                drawRect(scheme.outline, Offset(0f, barTop), Size(size.width, barHeight))
                drawRect(
                    scheme.surfaceVariant,
                    Offset(u, barTop + u),
                    Size(size.width - 2f * u, barHeight - 2f * u)
                )

                val innerLeft = u + 1f
                val innerTop = barTop + u + 1f
                val innerWidth = (size.width - 2f * u - 2f).coerceAtLeast(1f)
                val innerHeight = (barHeight - 2f * u - 2f).coerceAtLeast(1f)
                val gap = (u * 0.75f).roundToInt().toFloat().coerceAtLeast(1f)
                val availableWidth = (innerWidth - gap * (safeSegments - 1)).coerceAtLeast(safeSegments.toFloat())
                val segStep = availableWidth / safeSegments
                val filledCount = if (fraction <= 0f) 0 else (fraction * safeSegments).roundToInt().coerceIn(1, safeSegments)

                for (i in 0 until safeSegments) {
                    val left = (innerLeft + i * (segStep + gap)).roundToInt().toFloat()
                    val right = if (i == safeSegments - 1) {
                        (innerLeft + innerWidth).roundToInt().toFloat()
                    } else {
                        (innerLeft + i * (segStep + gap) + segStep).roundToInt().toFloat()
                    }
                    val segW = (right - left).coerceAtLeast(1f)
                    val filled = i < filledCount
                    drawRect(
                        color = if (filled) scheme.primary else scheme.surface.copy(alpha = 0.55f),
                        topLeft = Offset(left, innerTop),
                        size = Size(segW, innerHeight)
                    )
                    if (filled) {
                        drawRect(
                            color = Color(0xFFFFF4DA).copy(alpha = 0.30f),
                            topLeft = Offset(left, innerTop),
                            size = Size(segW, (innerHeight * 0.28f).coerceAtLeast(1f))
                        )
                    }
                }

                // Glowing gold crystal marker snapped to current value position
                val crystalSize = (size.height * 0.72f).roundToInt().toFloat().coerceAtLeast(u * 4f)
                val crystalX = (innerLeft + fraction * innerWidth - crystalSize / 2f)
                    .coerceIn(0f, (size.width - crystalSize).coerceAtLeast(0f))
                val crystalY = ((size.height - crystalSize) / 2f).roundToInt().toFloat()
                drawRect(
                    color = scheme.outline,
                    topLeft = Offset(crystalX, crystalY),
                    size = Size(crystalSize, crystalSize)
                )
                drawRect(
                    color = Color(0xFFE5B856),
                    topLeft = Offset(crystalX + u * 0.75f, crystalY + u * 0.75f),
                    size = Size((crystalSize - u * 1.5f).coerceAtLeast(u), (crystalSize - u * 1.5f).coerceAtLeast(u))
                )
                drawRect(
                    color = Color(0xFFFFF3BE),
                    topLeft = Offset(crystalX + u * 1.25f, crystalY + u * 1.25f),
                    size = Size((crystalSize * 0.32f).coerceAtLeast(u), (crystalSize * 0.32f).coerceAtLeast(u))
                )
            }
        }

        PixelSliderStepButton(
            symbol = "+",
            description = "Zwiększ",
            onClick = { onValueChange((clampedValue + stepDelta).coerceIn(start, end)) }
        )
    }
}

@Composable
private fun PixelSliderStepButton(
    symbol: String,
    description: String,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val u = with(density) { 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f) }
    val shape = remember(u) { steppedPixelShape(u) }
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(shape)
            .semantics {
                role = Role.Button
                contentDescription = description
            }
            .clickable(role = Role.Button, onClick = onClick)
            .drawBehind {
                val bw = size.width - u
                val bh = size.height - u
                drawSteppedFilledRect(Offset(u, u), Size(bw, bh), u, scheme.onBackground.copy(alpha = 0.28f))
                drawSteppedFilledRect(Offset.Zero, Size(bw, bh), u, scheme.surfaceVariant)
                drawRect(Color(0xFFFFF4DA).copy(alpha = 0.26f), Offset(u, u), Size(bw - 2f * u, u * 0.75f))
                drawRect(scheme.outline, Offset(u, 0f), Size(bw - 2f * u, u))
                drawRect(scheme.outline, Offset(u, bh - u), Size(bw - 2f * u, u))
                drawRect(scheme.outline, Offset(0f, u), Size(u, bh - 2f * u))
                drawRect(scheme.outline, Offset(bw - u, u), Size(u, bh - 2f * u))
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp,
            color = scheme.onSurface
        )
    }
}

/** 16-bit lever switch displaying `[WŁ]` / `[WYŁ]`. */
@Composable
internal fun PixelRpgSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val trackColor = if (checked) scheme.primaryContainer else scheme.surfaceVariant
    val leverColor = if (checked) scheme.primary else scheme.surface
    val leverBorder = if (checked) Color(0xFFE5B856) else scheme.outline
    val label = if (checked) "WŁ" else "WYŁ"
    val labelColor = if (checked) scheme.onPrimaryContainer else scheme.onSurfaceVariant

    val density = LocalDensity.current
    val u = with(density) { 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f) }
    val shape = remember(u) { steppedPixelShape(u) }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 78.dp, minHeight = 32.dp)
            .clip(shape)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .drawBehind {
                val bw = size.width - u
                val bh = size.height - u
                if (bw <= u * 3f || bh <= u * 3f) {
                    drawRect(trackColor)
                    return@drawBehind
                }
                drawSteppedFilledRect(Offset(u, u), Size(bw, bh), u, scheme.onBackground.copy(alpha = 0.28f))
                drawSteppedFilledRect(Offset.Zero, Size(bw, bh), u, trackColor)
                drawRect(scheme.outline, Offset(u, 0f), Size(bw - 2f * u, u))
                drawRect(scheme.outline, Offset(u, bh - u), Size(bw - 2f * u, u))
                drawRect(scheme.outline, Offset(0f, u), Size(u, bh - 2f * u))
                drawRect(scheme.outline, Offset(bw - u, u), Size(u, bh - 2f * u))
            }
            .padding(start = 5.dp, top = 4.dp, end = 7.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (!checked) {
            Box(
                Modifier
                    .size(width = 22.dp, height = 20.dp)
                    .background(leverColor)
                    .drawBehind {
                        drawRect(leverBorder, Offset.Zero, Size(size.width, u))
                        drawRect(leverBorder, Offset(0f, size.height - u), Size(size.width, u))
                        drawRect(leverBorder, Offset.Zero, Size(u, size.height))
                        drawRect(leverBorder, Offset(size.width - u, 0f), Size(u, size.height))
                        drawRect(Color(0xFFFFF4DA).copy(alpha = 0.25f), Offset(u, u), Size(size.width - 2f * u, u))
                    }
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp,
            color = labelColor
        )
        if (checked) {
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .size(width = 22.dp, height = 20.dp)
                    .background(leverColor)
                    .drawBehind {
                        drawRect(leverBorder, Offset.Zero, Size(size.width, u))
                        drawRect(leverBorder, Offset(0f, size.height - u), Size(size.width, u))
                        drawRect(leverBorder, Offset.Zero, Size(u, size.height))
                        drawRect(leverBorder, Offset(size.width - u, 0f), Size(u, size.height))
                        drawRect(Color(0xFFFFF3BE).copy(alpha = 0.40f), Offset(u, u), Size(size.width - 2f * u, u))
                    }
            )
        }
    }
}

/** 9-slice parchment RPG search bar with pixel magnifying glass and clear `[X]` button. */
@Composable
internal fun PixelRpgSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearchAction: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    PixelPanelSurface(
        modifier = modifier,
        containerColor = scheme.surface,
        borderColor = scheme.outline
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 42.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelIcon16(
                kind = PixelIconKind.SEARCH,
                tint = scheme.primary,
                secondaryTint = scheme.tertiary,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = scheme.onSurface
                    ),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchAction?.invoke() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = placeholder }
                )
            }
            if (value.isNotEmpty()) {
                PixelRpgIconButton(
                    icon = PixelIconKind.CLOSE,
                    contentDescription = "Wyczyść",
                    onClick = { onValueChange("") },
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

/** 9-slice parchment RPG text input field with recessed inner bevel and monospace label. */
@Composable
internal fun PixelRpgTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    isPassword: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = scheme.onSurfaceVariant
            )
        }
        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            containerColor = scheme.surface,
            borderColor = scheme.outline
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = if (singleLine) 40.dp else 72.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = scheme.onSurface
                    ),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            if (label.isNotBlank()) contentDescription = label
                        }
                )
            }
        }
    }
}

/** 16-bit segmented RPG health/XP/Mana progress bar. */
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
                    color = Color(0xFFFFF4DA).copy(alpha = 0.30f),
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
            cover = Color(0xFF4A181F),
            spine = Color(0xFF290C11),
            foil = Color(0xFFF3DEC0),
            gem = Color(0xFFE69D73)
        )
    } else {
        PIXEL_COVER_PALETTES[paletteIndex]
    }
    val ditherBrush = rememberBayerDitherBrush(Color(0xFFFFF2D6).copy(alpha = 0.045f))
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
                drawRect(brush = ditherBrush)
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
                    drawRect(bracketColor, Offset(faceLeft, faceTop), Size(arm, u))
                    drawRect(bracketColor, Offset(faceLeft, faceTop), Size(u, arm))
                    drawRect(bracketColor, Offset(faceRight - arm, faceTop), Size(arm, u))
                    drawRect(bracketColor, Offset(faceRight - u, faceTop), Size(u, arm))
                    drawRect(bracketColor, Offset(faceLeft, faceBottom - u), Size(arm, u))
                    drawRect(bracketColor, Offset(faceLeft, faceBottom - arm), Size(u, arm))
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
                        fontFamily = FontFamily.Monospace,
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
                            fontFamily = FontFamily.Monospace,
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
                    color = Color(0xFFFFF5E4),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 11.sp else 13.sp,
                    lineHeight = if (compact) 14.sp else 17.sp,
                    maxLines = if (compact) 2 else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
