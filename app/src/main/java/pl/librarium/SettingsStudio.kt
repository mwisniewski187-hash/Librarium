package pl.librarium

import android.content.Context
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.edit
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.rememberColorPickerController
import pl.librarium.data.BookReview
import pl.librarium.data.LocalBook
import pl.librarium.data.LocalCoverThumbnails
import pl.librarium.data.ReadingInsights
import pl.librarium.network.CatalogCredentialsStore
import pl.librarium.reader.AmbientSoundPreset
import pl.librarium.reader.AmbientSoundscapePlayer
import pl.librarium.reader.CustomFontLoader
import pl.librarium.reader.FocusToolsSheetSection
import pl.librarium.reader.PixelSfxEngine
import pl.librarium.reader.ReaderTapZones
import pl.librarium.reader.ReadingFocusPrefs
import pl.librarium.reader.ReadingPalettes
import pl.librarium.reader.SfxTone
import pl.librarium.reader.TapAction
import pl.librarium.widget.LibrariumWidgets
import pl.librarium.widget.PixelWidgetRenderer
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

private data class StudioTypographyPreset(
    val id: String,
    val label: String,
    val font: Int,
    val lineHeight: Int,
    val margin: Int,
    val textWidth: Int,
    val fontChoice: Int,
    val paletteMode: Int,
    val amberTint: Float
)

private val STUDIO_TYPOGRAPHY_PRESETS = listOf(
    StudioTypographyPreset("book", "Wydanie Książkowe", 110, 172, 28, 720, 0, 0, 0f),
    StudioTypographyPreset("eink", "Kontrastowy E-Ink", 122, 162, 22, 800, 1, 0, 0f),
    StudioTypographyPreset("evening", "Wieczorny Relaks", 115, 180, 32, 700, 0, 2, 0.25f),
    StudioTypographyPreset("large", "Duży Druk", 152, 190, 20, 860, 2, 0, 0f)
)

private enum class StudioTab(val title: String, val icon: PixelIconKind) {
    READER("Czytanie", PixelIconKind.BOOK),
    THEME("Wygląd", PixelIconKind.PALETTE),
    CONTROL("Sterowanie", PixelIconKind.SETTINGS),
    LIBRARY("Biblioteka", PixelIconKind.LIBRARY),
    STATS("Statystyki", PixelIconKind.SCROLL)
}

@Composable
private fun StudioPanel(
    title: String,
    detail: String = "",
    icon: PixelIconKind = PixelIconKind.SCROLL,
    content: @Composable ColumnScope.() -> Unit
) {
    PixelPanelSurface(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surface,
        borderColor = MaterialTheme.colorScheme.outline
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .border(1.5.dp, MaterialTheme.colorScheme.outline),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon16(
                        kind = icon,
                        tint = MaterialTheme.colorScheme.primary,
                        secondaryTint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = title,
                    fontFamily = FontFamily.Serif,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (detail.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = detail,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        }
    }
}

/** Open Codex on a Wooden Lectern: oak frame around double-page parchment spread with pixel center spine binding. */
@Composable
private fun StudioPagePreview(
    palette: Int,
    font: Float,
    leading: Float,
    margin: Float,
    spread: Boolean,
    custom: pl.librarium.reader.ReadingPalette = ReadingPalettes.byId(0)
) {
    val p = if (palette == 6) custom else ReadingPalettes.byId(palette)
    val bg = Color(p.background)
    val fg = Color(p.foreground)
    val accentColor = Color(p.accent)
    val cols = if (LocalConfiguration.current.screenWidthDp >= 880 && spread) 2 else 1

    val oakDark = Color(0xFF472A14)
    val oakMid = Color(0xFF724624)
    val oakHighlight = Color(0xFF986137)
    val brass = Color(0xFFD6A84E)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(oakMid)
            .border(2.dp, oakDark)
            .padding(4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(oakMid)
                .border(1.5.dp, oakHighlight.copy(alpha = 0.65f))
                .padding(8.dp)
        ) {
            // Top lectern brass rail
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.size(6.dp).background(brass).border(1.dp, oakDark))
                    Text(
                        text = "PODGLĄD STRONY",
                        color = Color(0xFFF6E3BE),
                        fontSize = 9.sp,
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (cols == 2) "DWIE STRONY" else "JEDNA STRONA",
                        color = Color(0xFFE9D0A5),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Box(Modifier.size(6.dp).background(brass).border(1.dp, oakDark))
                }
            }

            // Open codex parchment spread
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .background(bg)
                    .border(2.dp, oakDark)
            ) {
                if (cols == 1) {
                    CodexSpineBinding(
                        spineColor = Color(0xFF3E2615),
                        stitchColor = brass,
                        pageBg = bg,
                        widthDp = 10
                    )
                }
                for (index in 0 until cols) {
                    if (index == 1) {
                        CodexSpineBinding(
                            spineColor = Color(0xFF3E2615),
                            stitchColor = brass,
                            pageBg = bg,
                            widthDp = 14
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(bg)
                            .padding(
                                horizontal = (margin / 3.5f).coerceIn(6f, 18f).dp,
                                vertical = 14.dp
                            )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (index == 0) "Rozdział pierwszy" else "Dalszy ciąg",
                                color = fg,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = (font * .17f).coerceIn(15f, 27f).sp
                            )
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(accentColor.copy(alpha = 0.7f))
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        val size = (font * .13f).coerceIn(12f, 18f)
                        Text(
                            text = if (index == 0) {
                                "Książka pozwala na chwilę odłożyć codzienność. Wygodna typografia pomaga zanurzyć się w opowieści."
                            } else {
                                "Na dużym ekranie tekst układa się w dwie kolumny. Kolory papieru i liter zawsze pozostają czytelne."
                            },
                            color = fg,
                            fontFamily = FontFamily.Serif,
                            fontSize = size.sp,
                            lineHeight = (size * leading / 100f).sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "— ${index + 1} —",
                            fontSize = 10.sp,
                            color = fg.copy(alpha = .65f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Wooden lectern lower lip with pixel highlight and brass rivets
            Spacer(Modifier.height(6.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            ) {
                drawRect(color = oakDark, topLeft = Offset.Zero, size = size)
                drawRect(
                    color = oakHighlight,
                    topLeft = Offset(2.dp.toPx(), 1.dp.toPx()),
                    size = Size((size.width - 4.dp.toPx()).coerceAtLeast(1f), 2.dp.toPx())
                )
                val rivet = 4.dp.toPx()
                drawRect(brass, Offset(4.dp.toPx(), 1.dp.toPx()), Size(rivet, rivet))
                drawRect(brass, Offset(size.width - 8.dp.toPx(), 1.dp.toPx()), Size(rivet, rivet))
            }
        }
    }
}

@Composable
private fun CodexSpineBinding(
    spineColor: Color,
    stitchColor: Color,
    pageBg: Color,
    widthDp: Int
) {
    Canvas(
        modifier = Modifier
            .width(widthDp.dp)
            .fillMaxHeight()
    ) {
        val w = size.width
        val h = size.height
        val creaseW = (w * 0.28f).coerceAtLeast(2f)
        val creaseX = (w - creaseW) / 2f
        // Soft pixel shadow steps from page into spine crease
        drawRect(
            color = Color.Black.copy(alpha = 0.14f),
            topLeft = Offset.Zero,
            size = Size(w, h)
        )
        drawRect(
            color = pageBg.copy(alpha = 0.25f),
            topLeft = Offset(0f, 0f),
            size = Size(creaseX, h)
        )
        drawRect(
            color = spineColor,
            topLeft = Offset(creaseX, 0f),
            size = Size(creaseW, h)
        )
        // Stitched binding notches
        val bands = 5
        val bandH = 3.dp.toPx()
        for (i in 0 until bands) {
            val y = h * (0.14f + i * 0.18f)
            drawRect(
                color = stitchColor,
                topLeft = Offset((creaseX - 2f).coerceAtLeast(0f), y),
                size = Size((creaseW + 4f).coerceAtMost(w), bandH)
            )
        }
    }
}

@Composable
private fun PixelColorRuneSwatch(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    PixelPanelSurface(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        borderColor = MaterialTheme.colorScheme.outline,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(color)
                    .border(2.dp, MaterialTheme.colorScheme.outline)
            ) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .align(Alignment.TopStart)
                        .padding(2.dp)
                        .background(Color.White.copy(alpha = 0.55f))
                )
            }
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun SettingsStudio(
    zDomain: String, onZDomain: (String) -> Unit,
    opdsTemplate: String = "", onOpdsTemplate: (String) -> Unit = {},
    annaDomain: String = "", onAnnaDomain: (String) -> Unit = {},
    darkMode: Boolean, onDarkMode: (Boolean) -> Unit,
    uiPalette: Int = 0, onUiPalette: (Int) -> Unit = {},
    uiSkin: AppUiSkin = AppUiSkin.PIXEL_GRIMOIRE,
    onUiSkin: (AppUiSkin) -> Unit = {},
    pixelCovers16Bit: Boolean? = null,
    onPixelCovers16Bit: ((Boolean) -> Unit)? = null,
    rewardLevel: ReaderLevel = ReadingRewards.progress(0L),
    readingSeconds: Long, dailySeconds: List<Long>, onImport: () -> Unit,
    dictionaryEntries: Int = 0, onDictionaryImport: () -> Unit = {},
    onBackupExport: () -> Unit = {}, onBackupImport: () -> Unit = {}, backupBusy: Boolean = false,
    onWebDavUpload: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onWebDavRestore: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    autoSyncEnabled: Boolean = false,
    onAutoSyncEnable: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onAutoSyncDisable: () -> Unit = {},
    annaMemberKey: String = "",
    onAnnaMemberKey: (String) -> Unit = {},
    zConnected: Boolean = false,
    onOpenZLibraryBrowser: () -> Unit = {},
    onDisconnectZLibrary: () -> Unit = {},
    onThemeUnlocked: () -> Unit = {},
    yearlySeconds: List<Long> = emptyList(),
    booksFinishedThisYear: Int = 0,
    flashcardCount: Int = 0,
    chronicleBooks: List<LocalBook> = emptyList(),
    chronicleReviews: Map<String, BookReview> = emptyMap(),
    onOpenBook: (LocalBook) -> Unit = {},
    onEditReview: (LocalBook) -> Unit = {},
    onOpenHeroCard: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val prefs = remember(ctx) { ctx.getSharedPreferences("reader_settings", Context.MODE_PRIVATE) }
    val goals = remember(ctx) { ctx.getSharedPreferences("reading_goals", Context.MODE_PRIVATE) }
    val wide = LocalConfiguration.current.screenWidthDp >= 880
    var localPixelCovers by remember(ctx) {
        mutableStateOf(LocalCoverThumbnails.isPixelCoversEnabled(ctx))
    }
    val effectivePixelCovers = pixelCovers16Bit ?: localPixelCovers
    var tab by remember { mutableStateOf(StudioTab.READER) }
    var palette by remember { mutableIntStateOf(prefs.getInt("mode", 0).coerceIn(0, 6)) }
    var customBg by remember { mutableIntStateOf(prefs.getInt("customBg", 0xFFFCFBF7.toInt())) }
    var customInk by remember { mutableIntStateOf(prefs.getInt("customInk", 0xFF242A26.toInt())) }
    var customAccent by remember { mutableIntStateOf(prefs.getInt("customAccent", 0xFF88693C.toInt())) }
    val customPalette = ReadingPalettes.custom(customBg, customInk, customAccent)
    var editingColor by remember { mutableStateOf<String?>(null) }
    var candidate by remember { mutableStateOf(Color(customBg)) }
    var font by remember { mutableFloatStateOf(prefs.getInt("font", 110).toFloat().coerceIn(80f, 180f)) }
    var leading by remember { mutableFloatStateOf(prefs.getInt("lineHeight", 172).toFloat().coerceIn(130f, 210f)) }
    var margin by remember { mutableFloatStateOf(prefs.getInt("innerPadding", 28).toFloat().coerceIn(12f, 64f)) }
    var textWidth by remember { mutableFloatStateOf(prefs.getInt("textWidth", 720).toFloat().coerceIn(480f, 1000f)) }
    var fontFamily by remember { mutableIntStateOf(prefs.getInt("fontChoice", 0).coerceIn(0, 2)) }
    var paginated by remember { mutableStateOf(prefs.getBoolean("pageMode", true)) }
    var adaptive by remember { mutableStateOf(prefs.getBoolean("adaptiveSpread", true)) }
    var spread by remember { mutableStateOf(prefs.getBoolean("twoPages", true)) }
    var pdfSpread by remember { mutableStateOf(prefs.getBoolean("pdfSpread", true)) }
    var timelineEnabled by remember { mutableStateOf(prefs.getBoolean("timeline", wide)) }
    var animation by remember { mutableIntStateOf(prefs.getInt("turnAnimation", 1).coerceIn(0, 2)) }
    var animationDuration by remember {
        mutableFloatStateOf(prefs.getInt("turnDuration", 350).toFloat().coerceIn(120f, 850f))
    }
    var tapZone by remember { mutableIntStateOf(prefs.getInt("tapZone", 13).coerceIn(0, 30)) }
    var tapZonesRevision by remember { mutableIntStateOf(0) }
    var volumeKeysTurnPages by remember {
        mutableStateOf(prefs.getBoolean("volumeKeysTurnPages", false))
    }
    var amberTint by remember {
        val raw = prefs.all["amberTint"]
        val initial = when (raw) {
            is Float -> raw.coerceIn(0f, 0.60f)
            is Int -> (raw / 100f).coerceIn(0f, 0.60f)
            is Double -> raw.toFloat().coerceIn(0f, 0.60f)
            else -> 0f
        }
        mutableFloatStateOf(initial)
    }
    var customFontPath by remember {
        mutableStateOf(prefs.getString("customFontPath", "").orEmpty())
    }
    var fontsRevision by remember { mutableIntStateOf(0) }
    val customFonts = remember(ctx.filesDir, fontsRevision) {
        CustomFontLoader.availableFonts(ctx.filesDir)
    }
    var fontImportMessage by remember { mutableStateOf("") }
    var focusConfig by remember(ctx) { mutableStateOf(ReadingFocusPrefs.load(ctx)) }
    var widgetPinFeedback by remember { mutableStateOf("") }
    val fontPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val res = runCatching {
                val rawName = ctx.contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                    ?: uri.lastPathSegment
                    ?: "custom_font.ttf"
                val bytes = ctx.contentResolver.openInputStream(uri)?.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > 20L * 1024L * 1024L) {
                            throw IllegalArgumentException("Plik czcionki przekracza limit 20 MB")
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                } ?: throw IllegalArgumentException("Nie można odczytać pliku czcionki")
                if (bytes.size < 12) throw IllegalArgumentException("Nieprawidłowy plik czcionki")
                val extFromName = rawName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val isOtfMagic = bytes[0] == 'O'.code.toByte() && bytes[1] == 'T'.code.toByte() &&
                    bytes[2] == 'T'.code.toByte() && bytes[3] == 'O'.code.toByte()
                val isTtfMagic = (bytes[0] == 0.toByte() && bytes[1] == 1.toByte() &&
                    bytes[2] == 0.toByte() && bytes[3] == 0.toByte()) ||
                    (bytes[0] == 't'.code.toByte() && bytes[1] == 'r'.code.toByte() &&
                        bytes[2] == 'u'.code.toByte() && bytes[3] == 'e'.code.toByte())
                val resolvedExt = when {
                    extFromName in setOf("ttf", "otf") -> extFromName
                    isOtfMagic -> "otf"
                    isTtfMagic -> "ttf"
                    else -> throw IllegalArgumentException("Wybierz plik .ttf lub .otf")
                }
                val base = rawName.substringBeforeLast('.')
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .trim('_')
                    .ifBlank { "czcionka" }
                    .take(48)
                val targetDir = CustomFontLoader.fontsDirectory(ctx.filesDir)
                targetDir.mkdirs()
                val dest = File(targetDir, "$base.$resolvedExt")
                dest.writeBytes(bytes)
                dest.name
            }
            res.onSuccess { savedName ->
                customFontPath = savedName
                prefs.edit { putString("customFontPath", savedName) }
                fontsRevision++
                fontImportMessage = "Zaimportowano czcionkę: $savedName"
            }.onFailure { err ->
                fontImportMessage = err.message ?: "Błąd importu czcionki"
            }
        }
    }
    var reduceMotion by remember { mutableStateOf(prefs.getBoolean("reduceMotion", false)) }
    var brightness by remember { mutableFloatStateOf(prefs.getInt("brightness", -1).toFloat()) }
    var pageFrameMode by remember { mutableIntStateOf(prefs.getInt("pageFrameMode", 0).coerceIn(0, 2)) }
    var bookmarkCompanion by remember { mutableStateOf(prefs.getBoolean("bookmarkCompanion", true)) }
    var ambientPreset by remember { mutableStateOf(AmbientSoundscapePlayer.currentPreset(ctx)) }
    var ambientVolume by remember { mutableFloatStateOf(AmbientSoundscapePlayer.currentVolume(ctx)) }
    var pixelSfxEnabled by remember { mutableStateOf(PixelSfxEngine.isEnabled(ctx)) }
    var goal by remember { mutableIntStateOf(goals.getInt("daily_minutes", 30).coerceIn(5, 180)) }
    var annualGoal by remember {
        mutableIntStateOf(goals.getInt("annual_goal", 24).takeIf { it in listOf(12, 24, 36, 52) } ?: 24)
    }
    var davUrl by remember { mutableStateOf("") }
    var davUser by remember { mutableStateOf("") }
    var davPassword by remember { mutableStateOf("") }
    var davArchivePassword by remember { mutableStateOf("") }
    var unlockedRevision by remember { mutableIntStateOf(0) }
    val sparks = remember(unlockedRevision, uiPalette, rewardLevel.level) { ReadingGame.sparks(ctx) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        PixelDitherBackdrop(
            modifier = Modifier.fillMaxSize(),
            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.045f)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1310.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 35.dp else 18.dp, vertical = 22.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PixelIcon16(
                    kind = PixelIconKind.PALETTE,
                    tint = MaterialTheme.colorScheme.secondary,
                    secondaryTint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                PixelBitmapText(
                    text = "KUŹNIA SKRYBY",
                    color = MaterialTheme.colorScheme.secondary,
                    pixelSize = 2.dp
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Dopasuj Librarium",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Kolory, czcionki i wygodne czytanie — po Twojemu.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            if (!wide) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    StudioTab.entries.forEach { t ->
                        PixelRpgChip(
                            label = t.title,
                            selected = t == tab,
                            onClick = { tab = t },
                            leadingIcon = t.icon
                        )
                    }
                }
                Spacer(Modifier.height(15.dp))
            }
            Row(verticalAlignment = Alignment.Top) {
                if (wide) {
                    Column(
                        modifier = Modifier
                            .width(224.dp)
                            .padding(end = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioTab.entries.forEach { t ->
                            val selectedTab = tab == t
                            PixelPanelSurface(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = if (selectedTab) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                                borderColor = if (selectedTab) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                onClick = { tab = t }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .background(
                                                if (selectedTab) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surface
                                            )
                                            .border(1.dp, MaterialTheme.colorScheme.outline),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PixelIcon16(
                                            kind = t.icon,
                                            tint = if (selectedTab) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.primary,
                                            secondaryTint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = t.title,
                                        modifier = Modifier.weight(1f),
                                        color = if (selectedTab) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (selectedTab) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp
                                    )
                                    if (selectedTab) {
                                        PixelIcon16(
                                            kind = PixelIconKind.FIRE,
                                            tint = MaterialTheme.colorScheme.primary,
                                            secondaryTint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                    when (tab) {
                        StudioTab.READER -> {
                            StudioPanel(
                                title = "Twoja idealna strona",
                                detail = "Podgląd reaguje na zmiany. Ustawienia będą domyślne dla nowych książek; istniejące zachowują własne profile.",
                                icon = PixelIconKind.BOOK
                            ) {
                                StudioPagePreview(palette, font, leading, margin, adaptive || spread, customPalette)
                                Text("Szybkie presety typografii", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    STUDIO_TYPOGRAPHY_PRESETS.forEach { preset ->
                                        val isCurrent = font.roundToInt() == preset.font &&
                                            leading.roundToInt() == preset.lineHeight &&
                                            margin.roundToInt() == preset.margin &&
                                            fontFamily == preset.fontChoice &&
                                            palette == preset.paletteMode
                                        PixelRpgChip(
                                            label = preset.label,
                                            selected = isCurrent,
                                            onClick = {
                                                font = preset.font.toFloat()
                                                leading = preset.lineHeight.toFloat()
                                                margin = preset.margin.toFloat()
                                                textWidth = preset.textWidth.toFloat()
                                                fontFamily = preset.fontChoice
                                                palette = preset.paletteMode
                                                amberTint = preset.amberTint
                                                prefs.edit {
                                                    putInt("font", preset.font)
                                                    putInt("lineHeight", preset.lineHeight)
                                                    putInt("innerPadding", preset.margin)
                                                    putInt("textWidth", preset.textWidth)
                                                    putInt("fontChoice", preset.fontChoice)
                                                    putInt("mode", preset.paletteMode)
                                                    putFloat("amberTint", preset.amberTint)
                                                }
                                            }
                                        )
                                    }
                                }
                                Text("Wielkość pisma: " + font.roundToInt() + "%")
                                PixelRpgSlider(
                                    value = font,
                                    onValueChange = {
                                        font = it
                                        prefs.edit { putInt("font", it.roundToInt()) }
                                    },
                                    valueRange = 80f..180f,
                                    segments = 16,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("Interlinia: " + leading.roundToInt() + "%")
                                PixelRpgSlider(
                                    value = leading,
                                    onValueChange = {
                                        leading = it
                                        prefs.edit { putInt("lineHeight", it.roundToInt()) }
                                    },
                                    valueRange = 130f..210f,
                                    segments = 16,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("Marginesy: " + margin.roundToInt() + " dp")
                                PixelRpgSlider(
                                    value = margin,
                                    onValueChange = {
                                        margin = it
                                        prefs.edit { putInt("innerPadding", it.roundToInt()) }
                                    },
                                    valueRange = 12f..64f,
                                    segments = 14,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("Szerokość tekstu: " + textWidth.roundToInt() + " dp")
                                PixelRpgSlider(
                                    value = textWidth,
                                    onValueChange = {
                                        textWidth = it
                                        prefs.edit { putInt("textWidth", it.roundToInt()) }
                                    },
                                    valueRange = 480f..1000f,
                                    segments = 14,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("Krój liter", fontWeight = FontWeight.Medium)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    listOf("Georgia", "Serif", "Sans").forEachIndexed { i, n ->
                                        PixelRpgChip(
                                            label = n,
                                            selected = fontFamily == i && customFontPath.isBlank(),
                                            onClick = {
                                                fontFamily = i
                                                customFontPath = ""
                                                prefs.edit { putInt("fontChoice", i).putString("customFontPath", "") }
                                            }
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Własna czcionka (.ttf / .otf)", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                        Text(
                                            text = if (customFontPath.isNotBlank()) "Aktywna: $customFontPath"
                                            else "Zaimportuj lokalny plik TTF/OTF do czytnika EPUB.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PixelRpgButton(
                                        text = "Importuj TTF/OTF",
                                        icon = PixelIconKind.PLUS,
                                        primary = false,
                                        onClick = {
                                            fontPicker.launch(
                                                arrayOf(
                                                    "font/ttf", "font/otf",
                                                    "application/x-font-ttf", "application/x-font-opentype",
                                                    "application/octet-stream", "*/*"
                                                )
                                            )
                                        }
                                    )
                                }
                                if (customFonts.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        PixelRpgChip(
                                            label = "Domyślna",
                                            selected = customFontPath.isBlank(),
                                            onClick = {
                                                customFontPath = ""
                                                prefs.edit { putString("customFontPath", "") }
                                            }
                                        )
                                        customFonts.forEach { file ->
                                            PixelRpgChip(
                                                label = file.name,
                                                selected = customFontPath == file.name || customFontPath == file.absolutePath,
                                                onClick = {
                                                    customFontPath = file.name
                                                    prefs.edit { putString("customFontPath", file.name) }
                                                }
                                            )
                                        }
                                    }
                                }
                                if (fontImportMessage.isNotBlank()) {
                                    Text(fontImportMessage, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            StudioPanel(
                                title = "Skupienie i czytanie",
                                detail = "Bionic Reading w EPUB oraz pikselowa linijka czytania.",
                                icon = PixelIconKind.CANDLE
                            ) {
                                FocusToolsSheetSection(
                                    config = focusConfig,
                                    showBionicControls = true,
                                    onConfigChange = { next ->
                                        focusConfig = next
                                        ReadingFocusPrefs.save(ctx, next)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            StudioPanel(
                                title = "Oprawa strony i nastrój czytnika",
                                detail = "Ustaw domyślne obramowanie stron, mini-pupila na zakładce oraz dźwięki tła.",
                                icon = PixelIconKind.SOUND
                            ) {
                                Text("Obramowanie strony", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    listOf(
                                        0 to "Czysta Strona",
                                        1 to "Ornamenty Grimuaru",
                                        2 to "Retro E-Ink"
                                    ).forEach { (frameId, frameLabel) ->
                                        PixelRpgChip(
                                            label = frameLabel,
                                            selected = pageFrameMode == frameId,
                                            onClick = {
                                                pageFrameMode = frameId
                                                prefs.edit(commit = true) { putInt("pageFrameMode", frameId) }
                                            }
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Mini-Pupil na zakładce", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                        Text(
                                            text = if (bookmarkCompanion) "Towarzysz czuwa w rogu czytanej strony"
                                            else "Ukryty — tryb 100% skupienia",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PixelRpgSwitch(
                                        checked = bookmarkCompanion,
                                        onCheckedChange = { enabled ->
                                            bookmarkCompanion = enabled
                                            prefs.edit(commit = true) { putBoolean("bookmarkCompanion", enabled) }
                                        }
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PixelIcon16(
                                        kind = PixelIconKind.SOUND,
                                        tint = MaterialTheme.colorScheme.primary,
                                        secondaryTint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text("Domyślny dźwięk tła", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                        Text(
                                            text = ambientPreset.description,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    AmbientSoundPreset.entries.forEach { preset ->
                                        PixelRpgChip(
                                            label = preset.label,
                                            selected = ambientPreset == preset,
                                            leadingIcon = if (preset != AmbientSoundPreset.OFF) PixelIconKind.SOUND else null,
                                            onClick = {
                                                ambientPreset = preset
                                                prefs.edit(commit = true) { putString("ambient_preset", preset.id) }
                                            }
                                        )
                                    }
                                }
                                Text(
                                    text = "Głośność dźwięku tła: ${(ambientVolume * 100f).roundToInt()}%",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                PixelRpgSlider(
                                    value = ambientVolume,
                                    onValueChange = { vol ->
                                        val clamped = vol.coerceIn(0f, 1f)
                                        ambientVolume = clamped
                                        prefs.edit(commit = true) { putFloat("ambient_volume", clamped) }
                                    },
                                    valueRange = 0f..1f,
                                    segments = 14,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PixelIcon16(
                                        kind = PixelIconKind.SOUND,
                                        tint = MaterialTheme.colorScheme.primary,
                                        secondaryTint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "Dźwięki interfejsu 8-bit (Chiptune SFX)",
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = if (pixelSfxEnabled) {
                                                "Efekty 8-bit przy prezentach, alchemii i ukończonym rozdziale"
                                            } else {
                                                "Efekty chiptune wyciszone"
                                            },
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PixelRpgSwitch(
                                        checked = pixelSfxEnabled,
                                        onCheckedChange = { enabled ->
                                            pixelSfxEnabled = enabled
                                            PixelSfxEngine.setEnabled(ctx, enabled)
                                            if (enabled) PixelSfxEngine.play(ctx, SfxTone.CLICK)
                                        }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    PixelRpgButton(
                                        text = "Test dźwięku",
                                        onClick = { PixelSfxEngine.play(ctx, SfxTone.GIFT_CHIME) },
                                        icon = PixelIconKind.SOUND,
                                        primary = false,
                                        enabled = pixelSfxEnabled
                                    )
                                }
                            }
                        }

                        StudioTab.THEME -> {
                            StudioPanel(
                                title = "Skórka interfejsu (UI Skin)",
                                detail = "Wybierz styl graficzny okien, ramek i ikon w całej aplikacji.",
                                icon = PixelIconKind.PALETTE
                            ) {
                                val skinColumns = if (wide) 2 else 1
                                AppUiSkin.entries.chunked(skinColumns).forEach { rowSkins ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        rowSkins.forEach { option ->
                                            val active = uiSkin == option
                                            val iconKind = when (option) {
                                                AppUiSkin.PIXEL_GRIMOIRE -> PixelIconKind.BOOK
                                                AppUiSkin.COZY_PIXEL_WOOD -> PixelIconKind.CANDLE
                                                AppUiSkin.RETRO_EINK_DITHER -> PixelIconKind.SCROLL
                                                AppUiSkin.CLASSIC_EDITORIAL -> PixelIconKind.PALETTE
                                            }
                                            PixelPanelSurface(
                                                modifier = Modifier.weight(1f),
                                                skin = option,
                                                containerColor = if (active) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                                borderColor = if (active) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outline,
                                                onClick = { onUiSkin(option) }
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .background(
                                                                if (active) MaterialTheme.colorScheme.primary
                                                                else MaterialTheme.colorScheme.surface
                                                            )
                                                            .border(1.5.dp, MaterialTheme.colorScheme.outline),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        PixelIcon16(
                                                            kind = iconKind,
                                                            tint = if (active) MaterialTheme.colorScheme.onPrimary
                                                            else MaterialTheme.colorScheme.primary,
                                                            secondaryTint = MaterialTheme.colorScheme.tertiary,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                    Column(Modifier.weight(1f)) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                text = option.label,
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                                                else MaterialTheme.colorScheme.onSurface
                                                            )
                                                            if (active) {
                                                                Text(
                                                                    text = "AKTYWNA",
                                                                    fontSize = 9.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = MaterialTheme.colorScheme.primary
                                                                )
                                                            }
                                                        }
                                                        Spacer(Modifier.height(2.dp))
                                                        Text(
                                                            text = option.subtitle,
                                                            fontSize = 11.sp,
                                                            lineHeight = 15.sp,
                                                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        repeat(skinColumns - rowSkins.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            StudioPanel(
                                title = "Interfejs aplikacji",
                                detail = "Wybierz kolory samej aplikacji. Papier EPUB ustawiasz niezależnie.",
                                icon = PixelIconKind.CANDLE
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PixelIcon16(
                                        kind = PixelIconKind.CANDLE,
                                        tint = MaterialTheme.colorScheme.primary,
                                        secondaryTint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Tryb ciemny", modifier = Modifier.weight(1f))
                                    PixelRpgSwitch(checked = darkMode, onCheckedChange = onDarkMode)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PixelIcon16(
                                        kind = PixelIconKind.GRID,
                                        tint = MaterialTheme.colorScheme.primary,
                                        secondaryTint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "Okładki 16-bit (SNES/GBA)",
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = if (effectivePixelCovers) {
                                                "Kwantyzacja SNES/GBA z ditherem 2×2 i pikselowym grzbietem"
                                            } else {
                                                "Oryginalne okładki w wysokiej rozdzielczości"
                                            },
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PixelRpgSwitch(
                                        checked = effectivePixelCovers,
                                        onCheckedChange = { enabled ->
                                            localPixelCovers = enabled
                                            LocalCoverThumbnails.setPixelCoversEnabled(ctx, enabled)
                                            onPixelCovers16Bit?.invoke(enabled)
                                        }
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "Palety kolekcjonerskie",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Poziom ${rewardLevel.level} · odblokuj poziomem lub Iskrami w Klubie RPG.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PixelPanelSurface(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        borderColor = MaterialTheme.colorScheme.outline
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            PixelIcon16(
                                                kind = PixelIconKind.SPARK,
                                                tint = MaterialTheme.colorScheme.primary,
                                                secondaryTint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "✦ $sparks",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                                val paletteColumns = if (wide) 4 else 2
                                ReadingRewards.themes.chunked(paletteColumns).forEach { rowThemes ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        rowThemes.forEach { option ->
                                            val unlocked = ReadingRewards.isThemeUnlocked(
                                                ctx, option.id, rewardLevel.level
                                            )
                                            val sparkCost = ReadingRewards.themeSparkCost(option.id)
                                            val canUnlockWithSparks = !unlocked && sparkCost > 0 && sparks >= sparkCost
                                            val isSelected = uiPalette == option.id
                                            PixelPanelSurface(
                                                modifier = Modifier.weight(1f),
                                                enabled = unlocked || canUnlockWithSparks,
                                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.surfaceVariant,
                                                borderColor = if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant,
                                                onClick = {
                                                    if (unlocked) {
                                                        onUiPalette(option.id)
                                                    } else if (canUnlockWithSparks &&
                                                        ReadingRewards.unlockThemeWithSparks(ctx, option.id, rewardLevel.level)
                                                    ) {
                                                        unlockedRevision++
                                                        onUiPalette(option.id)
                                                        onThemeUnlocked()
                                                    }
                                                }
                                            ) {
                                                Column(Modifier.padding(9.dp)) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(48.dp)
                                                            .border(1.5.dp, MaterialTheme.colorScheme.outline),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Row(Modifier.fillMaxSize()) {
                                                            Box(
                                                                Modifier
                                                                    .weight(1f)
                                                                    .fillMaxHeight()
                                                                    .background(Color(option.swatchStart.toInt()))
                                                            )
                                                            Box(
                                                                Modifier
                                                                    .weight(1f)
                                                                    .fillMaxHeight()
                                                                    .background(Color(option.swatchEnd.toInt()))
                                                            )
                                                        }
                                                        if (!unlocked) {
                                                            Row(
                                                                modifier = Modifier
                                                                    .background(Color.Black.copy(alpha = 0.62f))
                                                                    .border(1.dp, Color(0xFFE7C77D))
                                                                    .padding(horizontal = 5.dp, vertical = 3.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                            ) {
                                                                PixelIcon16(
                                                                    kind = PixelIconKind.LOCK,
                                                                    tint = Color.White,
                                                                    secondaryTint = Color(0xFFE7C77D),
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                                if (sparkCost > 0) {
                                                                    Text(
                                                                        text = "✦ $sparkCost",
                                                                        fontSize = 9.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = Color(0xFFFFE594)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                    Spacer(Modifier.height(8.dp))
                                                    Text(
                                                        text = option.name,
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                    Text(
                                                        text = if (unlocked) {
                                                            if (isSelected) "Aktywny" else "Dostępny"
                                                        } else if (canUnlockWithSparks) {
                                                            "Odblokuj za $sparkCost ✦"
                                                        } else {
                                                            "Poz. ${option.requiredLevel} · $sparkCost ✦"
                                                        },
                                                        fontSize = 10.sp,
                                                        color = if (canUnlockWithSparks) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                        repeat(paletteColumns - rowThemes.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                                Text(
                                    text = "Pierwsze trzy motywy są dostępne od początku. Kolejne odblokujesz " +
                                        "poziomem czytelnika albo Iskrami zdobytymi w Klubie RPG.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StudioPanel(
                                title = "Papier i atrament",
                                detail = "Sześć motywów o dobranym kontraście. Motyw czytnika jest niezależny od motywu aplikacji.",
                                icon = PixelIconKind.BOOK
                            ) {
                                val columns = if (wide) 3 else 2
                                ReadingPalettes.choices.chunked(columns).forEachIndexed { row, colors ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                        colors.forEachIndexed { col, option ->
                                            val idx = row * columns + col
                                            val selected = palette == idx
                                            PixelPanelSurface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(108.dp),
                                                containerColor = Color(option.background),
                                                borderColor = if (selected) MaterialTheme.colorScheme.secondary
                                                else Color(option.accent).copy(alpha = 0.7f),
                                                onClick = {
                                                    palette = idx
                                                    prefs.edit { putInt("mode", idx) }
                                                }
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(11.dp),
                                                    verticalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.Top
                                                    ) {
                                                        Text(
                                                            text = "Aa",
                                                            color = Color(option.foreground),
                                                            fontFamily = FontFamily.Serif,
                                                            fontSize = 25.sp
                                                        )
                                                        if (selected) {
                                                            Box(
                                                                Modifier
                                                                    .size(8.dp)
                                                                    .background(Color(option.accent))
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = option.name,
                                                        color = Color(option.foreground),
                                                        fontSize = 11.sp,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                }
                                            }
                                        }
                                        repeat(columns - colors.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Mój papier — własne kolory", fontFamily = FontFamily.Serif, fontSize = 19.sp)
                                PixelPanelSurface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(85.dp),
                                    containerColor = Color(customPalette.background),
                                    borderColor = if (palette == 6) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.outline,
                                    onClick = { palette = 6; prefs.edit { putInt("mode", 6) } }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(17.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Aa",
                                            color = Color(customPalette.foreground),
                                            fontSize = 28.sp,
                                            fontFamily = FontFamily.Serif
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = "Wysoki kontrast: ${"%.1f".format(ReadingPalettes.contrast(customPalette))}:1",
                                            color = Color(customPalette.foreground),
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        Triple("bg", "Papier", Color(customBg)),
                                        Triple("ink", "Litery", Color(customInk)),
                                        Triple("accent", "Linki", Color(customAccent))
                                    ).forEach { (key, name, swatchColor) ->
                                        PixelColorRuneSwatch(
                                            label = name,
                                            color = swatchColor,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                candidate = swatchColor
                                                editingColor = key
                                            }
                                        )
                                    }
                                }
                                Text(
                                    text = "Jeśli wybierzesz zbyt podobne kolory, Librarium automatycznie zapewni czytelny tekst.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                                StudioPagePreview(palette, font, leading, margin, adaptive || spread, customPalette)
                            }
                            StudioPanel(
                                title = "Widżety Ekranu Głównego (4×2 i 2×2)",
                                detail = "Pikselowy towarzysz, bieżąca książka i seria dni bezpośrednio na pulpicie.",
                                icon = PixelIconKind.GRID
                            ) {
                                val widgetSnapshot = remember(ctx, uiSkin, rewardLevel.level, unlockedRevision) {
                                    PixelWidgetRenderer.loadSnapshot(ctx)
                                }
                                val companionPreviewBitmap = remember(
                                    widgetSnapshot.pet,
                                    widgetSnapshot.evolutionStage,
                                    widgetSnapshot.accessoryId,
                                    uiSkin
                                ) {
                                    PixelWidgetRenderer.renderCompanionBitmap(
                                        pet = widgetSnapshot.pet,
                                        evolutionStage = widgetSnapshot.evolutionStage,
                                        accessoryId = widgetSnapshot.accessoryId,
                                        skin = uiSkin,
                                        sizePx = 128
                                    )
                                }
                                DisposableEffect(companionPreviewBitmap) {
                                    onDispose {
                                        if (!companionPreviewBitmap.isRecycled) {
                                            companionPreviewBitmap.recycle()
                                        }
                                    }
                                }
                                val companionPreview = remember(companionPreviewBitmap) {
                                    companionPreviewBitmap.takeUnless { it.isRecycled }?.asImageBitmap()
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (companionPreview != null) {
                                        Image(
                                            bitmap = companionPreview,
                                            contentDescription = "Podgląd towarzysza w widżecie",
                                            contentScale = ContentScale.Fit,
                                            filterQuality = FilterQuality.None,
                                            modifier = Modifier
                                                .size(64.dp)
                                                .border(2.dp, MaterialTheme.colorScheme.outline)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "${widgetSnapshot.pet.name} · ${widgetSnapshot.bookTitle}",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Seria: ${widgetSnapshot.streakDays} dni · Dzisiaj: ${widgetSnapshot.todayMinutes}/${widgetSnapshot.dailyGoalMinutes} min",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PixelRpgButton(
                                        text = "Przypnij 4×2",
                                        icon = PixelIconKind.GRID,
                                        primary = true,
                                        onClick = {
                                            val ok = LibrariumWidgets.requestPinWidget(ctx, compact = false)
                                            widgetPinFeedback = if (ok) {
                                                "Wysłano prośbę o przypięcie widżetu 4×2."
                                            } else {
                                                "Dodaj widżet Librarium 4×2 przez długie przytrzymanie pulpitu."
                                            }
                                        }
                                    )
                                    PixelRpgButton(
                                        text = "Przypnij 2×2",
                                        icon = PixelIconKind.COMPANION,
                                        primary = false,
                                        onClick = {
                                            val ok = LibrariumWidgets.requestPinWidget(ctx, compact = true)
                                            widgetPinFeedback = if (ok) {
                                                "Wysłano prośbę o przypięcie widżetu 2×2."
                                            } else {
                                                "Dodaj widżet Librarium 2×2 przez długie przytrzymanie pulpitu."
                                            }
                                        }
                                    )
                                }
                                if (widgetPinFeedback.isNotBlank()) {
                                    Text(
                                        text = widgetPinFeedback,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        StudioTab.CONTROL -> {
                            StudioPanel(
                                title = "Strony i rozkładówki",
                                detail = "Automatyczny układ opiera się na szerokości okna, również w trybie podzielonego ekranu.",
                                icon = PixelIconKind.SCROLL
                            ) {
                                @Composable
                                fun option(
                                    label: String,
                                    checked: Boolean,
                                    enabled: Boolean = true,
                                    changed: (Boolean) -> Unit
                                ) {
                                    Row(
                                        modifier = Modifier.alpha(if (enabled) 1f else 0.5f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(label, modifier = Modifier.weight(1f), fontSize = 13.sp)
                                        PixelRpgSwitch(
                                            checked = checked,
                                            onCheckedChange = { if (enabled) changed(it) }
                                        )
                                    }
                                }
                                option("Stronicowanie EPUB", paginated) {
                                    paginated = it; prefs.edit { putBoolean("pageMode", it) }
                                }
                                option("Inteligentny układ na tablet", adaptive) {
                                    adaptive = it; prefs.edit { putBoolean("adaptiveSpread", it) }
                                }
                                option("Wymuś dwie strony", spread, !adaptive) {
                                    spread = it; prefs.edit { putBoolean("twoPages", it) }
                                }
                                option("Rozkładówka PDF", pdfSpread) {
                                    pdfSpread = it; prefs.edit { putBoolean("pdfSpread", it) }
                                }
                                option("Oś postępu całej książki", timelineEnabled) {
                                    timelineEnabled = it
                                    prefs.edit { putBoolean("timeline", it) }
                                }
                                Text(
                                    text = "Przesuń suwak czytnika, aby przejść do rozdziału EPUB lub strony PDF. " +
                                        "Przeskok następuje dopiero po puszczeniu suwaka.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StudioPanel(
                                title = "Animacja i jasność",
                                icon = PixelIconKind.SHIELD
                            ) {
                                Text("Przewracanie strony", fontSize = 13.sp)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    listOf("Brak", "Przesuwanie", "Kartka").forEachIndexed { i, n ->
                                        PixelRpgChip(
                                            label = n,
                                            selected = animation == i,
                                            onClick = {
                                                animation = i
                                                prefs.edit { putInt("turnAnimation", i) }
                                            }
                                        )
                                    }
                                }
                                if (animation != 0 && !reduceMotion) {
                                    Text(
                                        text = "Czas przewracania: " + animationDuration.toInt() + " ms",
                                        fontSize = 12.sp
                                    )
                                    PixelRpgSlider(
                                        value = animationDuration,
                                        valueRange = 120f..850f,
                                        segments = 14,
                                        modifier = Modifier.fillMaxWidth(),
                                        onValueChange = {
                                            animationDuration = it
                                            prefs.edit { putInt("turnDuration", it.toInt()) }
                                        }
                                    )
                                }
                                Text(
                                    text = "Animacja używa płynnej krzywej przyspieszania i nie obraca tekstu.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text("Strefy dotykowe przy krawędziach", fontSize = 13.sp)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    listOf(0 to "Brak", 13 to "Standardowe", 22 to "Duże").forEach { (percent, label) ->
                                        PixelRpgChip(
                                            label = label,
                                            selected = tapZone == percent,
                                            onClick = {
                                                tapZone = percent
                                                prefs.edit { putInt("tapZone", percent) }
                                            }
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Konfigurator stref 3×3", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        Text(
                                            text = "Dotknij kafelka, aby zmienić akcję strefy na ekranie czytnika.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PixelRpgButton(
                                        text = "Domyślne",
                                        primary = false,
                                        onClick = {
                                            prefs.edit {
                                                ReaderTapZones.gridKeys.flatten().forEach { remove(it) }
                                            }
                                            tapZonesRevision++
                                        }
                                    )
                                }
                                key(tapZonesRevision) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        for (row in 0..2) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                for (col in 0..2) {
                                                    val cellKey = ReaderTapZones.gridKeys[row][col]
                                                    val cellTitle = ReaderTapZones.gridLabels[row][col]
                                                    val action = ReaderTapZones.actionForCell(prefs, row, col)
                                                    PixelPanelSurface(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(58.dp),
                                                        containerColor = if (action == TapAction.NONE) {
                                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)
                                                        } else {
                                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = .75f)
                                                        },
                                                        borderColor = if (action == TapAction.NONE) {
                                                            MaterialTheme.colorScheme.outlineVariant
                                                        } else {
                                                            MaterialTheme.colorScheme.outline
                                                        },
                                                        onClick = {
                                                            val actions = TapAction.entries
                                                            val next = actions[(actions.indexOf(action) + 1) % actions.size]
                                                            prefs.edit { putString(cellKey, next.key) }
                                                            tapZonesRevision++
                                                        }
                                                    ) {
                                                        Column(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .padding(6.dp),
                                                            verticalArrangement = Arrangement.Center,
                                                            horizontalAlignment = Alignment.CenterHorizontally
                                                        ) {
                                                            Text(
                                                                text = cellTitle,
                                                                fontSize = 9.sp,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1
                                                            )
                                                            Text(
                                                                text = action.label,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Klawisze głośności / Bluetooth", fontSize = 13.sp)
                                        Text(
                                            text = "Przewracaj strony przyciskami głośności lub pilotem.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PixelRpgSwitch(
                                        checked = volumeKeysTurnPages,
                                        onCheckedChange = {
                                            volumeKeysTurnPages = it
                                            prefs.edit { putBoolean("volumeKeysTurnPages", it) }
                                        }
                                    )
                                }
                                Text(
                                    text = "Ciepły filtr bursztynowy: ${(amberTint * 100).roundToInt()}%",
                                    fontSize = 13.sp
                                )
                                PixelRpgSlider(
                                    value = amberTint,
                                    onValueChange = {
                                        val clamped = it.coerceIn(0f, 0.60f)
                                        amberTint = clamped
                                        prefs.edit { putFloat("amberTint", clamped) }
                                    },
                                    valueRange = 0f..0.60f,
                                    segments = 14,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Ogranicz animacje", modifier = Modifier.weight(1f), fontSize = 13.sp)
                                    PixelRpgSwitch(
                                        checked = reduceMotion,
                                        onCheckedChange = {
                                            reduceMotion = it
                                            prefs.edit { putBoolean("reduceMotion", it) }
                                        }
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Własna jasność czytnika", modifier = Modifier.weight(1f), fontSize = 13.sp)
                                    PixelRpgSwitch(
                                        checked = brightness >= 0,
                                        onCheckedChange = {
                                            brightness = if (it) 45f else -1f
                                            prefs.edit { putInt("brightness", brightness.toInt()) }
                                        }
                                    )
                                }
                                if (brightness >= 0) {
                                    PixelRpgSlider(
                                        value = brightness,
                                        onValueChange = {
                                            brightness = it
                                            prefs.edit { putInt("brightness", it.roundToInt()) }
                                        },
                                        valueRange = 5f..100f,
                                        segments = 16,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Text(
                                    text = "Tryb skupienia aktywujesz w otwartej książce przyciskiem pełnego ekranu.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        StudioTab.LIBRARY -> {
                            StudioPanel(
                                title = "Lokalna biblioteka",
                                detail = "Dodaj książkę: EPUB, PDF, FB2, MOBI, AZW3, TXT, MD, HTML, CBZ — bez połączenia z siecią.",
                                icon = PixelIconKind.FOLDER
                            ) {
                                PixelRpgButton(
                                    text = "Importuj książki",
                                    onClick = onImport,
                                    icon = PixelIconKind.FOLDER,
                                    primary = true
                                )
                            }
                            StudioPanel(
                                title = "Źródła książek",
                                detail = "Project Gutenberg, Wolne Lektury i Open Library działają bez logowania. Domena oraz sesje zapisują się lokalnie.",
                                icon = PixelIconKind.DISCOVER
                            ) {
                                Text("Własny katalog OPDS 1.2", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                PixelRpgTextField(
                                    value = opdsTemplate,
                                    onValueChange = onOpdsTemplate,
                                    label = "Adres wyszukiwania z {searchTerms}",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Wprowadź adres URL OpenSearch OPDS 1.2 zawierający {searchTerms}. " +
                                        "Obsługiwane są publiczne katalogi HTTPS.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text("Z-Library — domena i sesja", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                PixelRpgTextField(
                                    value = zDomain,
                                    onValueChange = onZDomain,
                                    label = "Aktywna domena Z-Library",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    CatalogCredentialsStore.KNOWN_ZLIBRARY_HOSTS.forEach { host ->
                                        PixelRpgChip(
                                            label = host,
                                            selected = zDomain.equals(host, ignoreCase = true),
                                            onClick = { onZDomain(host) }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PixelRpgButton(
                                        text = if (zConnected) "Otwórz w przeglądarce (połączono)"
                                        else "Loguj w przeglądarce",
                                        onClick = onOpenZLibraryBrowser,
                                        icon = PixelIconKind.DISCOVER,
                                        primary = false
                                    )
                                    if (zConnected) {
                                        PixelRpgButton(
                                            text = "Rozłącz sesję",
                                            onClick = onDisconnectZLibrary,
                                            icon = PixelIconKind.CLOSE,
                                            primary = false
                                        )
                                    }
                                }
                                Text(
                                    text = "Sesja Z-Library (ciasteczka i tokeny) jest bezpiecznie zapamiętywana między uruchomieniami aplikacji.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text("Anna’s Archive — lustra i klucz członkowski", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                PixelRpgTextField(
                                    value = annaDomain,
                                    onValueChange = onAnnaDomain,
                                    label = "Domena Anna’s Archive",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS.forEach { mirror ->
                                        PixelRpgChip(
                                            label = mirror,
                                            selected = annaDomain.equals(mirror, ignoreCase = true),
                                            onClick = { onAnnaDomain(mirror) }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PixelRpgTextField(
                                        value = annaMemberKey,
                                        onValueChange = onAnnaMemberKey,
                                        label = "Klucz członkowski Anna’s Archive (opcjonalny)",
                                        isPassword = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (annaMemberKey.isNotBlank()) {
                                        PixelRpgIconButton(
                                            icon = PixelIconKind.CLOSE,
                                            contentDescription = "Wyczyść klucz",
                                            onClick = { onAnnaMemberKey("") }
                                        )
                                    }
                                }
                                Text(
                                    text = "Klucz członkowski pozwala na bezpośrednie szybkie pobieranie z poziomu wyszukiwarki w zakładce Katalogi.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StudioPanel(
                                title = "Kopia całej biblioteki",
                                detail = "Twoje książki, zakładki, notatki, półki i ustawienia pozostają pod Twoją kontrolą.",
                                icon = PixelIconKind.SHIELD
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PixelIcon16(
                                        kind = PixelIconKind.FOLDER,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        secondaryTint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text("Lokalne archiwum ZIP", fontWeight = FontWeight.Medium)
                                        Text(
                                            text = "Wybierz miejsce zapisania w pamięci urządzenia.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                PixelRpgButton(
                                    text = "Zapisz kopię bezpieczeństwa",
                                    onClick = onBackupExport,
                                    icon = PixelIconKind.DOWNLOADS,
                                    primary = true,
                                    enabled = !backupBusy
                                )
                                Text(
                                    text = "Eksport obejmuje pliki książek i dane z bazy, bez haseł i adresów źródeł online.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StudioPanel(
                                title = "Odzyskaj dane",
                                detail = "Sprawdź archiwum, a następnie połącz jego zawartość z istniejącą biblioteką.",
                                icon = PixelIconKind.SCROLL
                            ) {
                                PixelRpgButton(
                                    text = "Przywróć kopię ZIP",
                                    onClick = onBackupImport,
                                    icon = PixelIconKind.SCROLL,
                                    primary = false,
                                    enabled = !backupBusy
                                )
                                Text(
                                    text = "Przywracanie nie usuwa dotychczasowych książek. Duplikaty plików są rozpoznawane po sumach kontrolnych. Dodawane są brakujące notatki oraz półki.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (backupBusy) {
                                    PixelSegmentedProgress(
                                        fraction = 0.65f,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(14.dp),
                                        segments = 16
                                    )
                                    Text("Trwa przetwarzanie plików. Nie zamykaj aplikacji.", fontSize = 12.sp)
                                }
                            }
                            StudioPanel(
                                title = "Słownik offline",
                                detail = "Własny słownik bez internetu — import pliku tekstowego UTF-8 TSV.",
                                icon = PixelIconKind.DICTIONARY
                            ) {
                                Text(
                                    text = "Zainstalowane hasła: " + dictionaryEntries,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "Każda linia: słowo, TAB, definicja. Maksymalnie 60 000 haseł " +
                                        "w pliku do 12 MB. Słownik pozostaje lokalnie i jest dołączany do kopii.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                PixelRpgButton(
                                    text = "Zaimportuj słownik TSV",
                                    onClick = onDictionaryImport,
                                    icon = PixelIconKind.DICTIONARY,
                                    primary = false
                                )
                            }
                            StudioPanel(
                                title = "WebDAV — kopia na własnym serwerze",
                                detail = "Ręczne kopie i opcjonalny automatyczny zaszyfrowany backup raz na dobę.",
                                icon = PixelIconKind.LOCK
                            ) {
                                PixelRpgTextField(
                                    value = davUrl,
                                    onValueChange = { davUrl = it.take(1600) },
                                    label = "Adres HTTPS pliku .zip lub .lbr na WebDAV",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                PixelRpgTextField(
                                    value = davUser,
                                    onValueChange = { davUser = it.take(200) },
                                    label = "Login WebDAV (opcjonalny)",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                PixelRpgTextField(
                                    value = davPassword,
                                    onValueChange = { davPassword = it },
                                    label = "Hasło WebDAV",
                                    isPassword = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                PixelRpgTextField(
                                    value = davArchivePassword,
                                    onValueChange = { davArchivePassword = it },
                                    label = "Hasło szyfrowania .lbr (min. 12 znaków)",
                                    isPassword = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Adres .lbr tworzy szyfrowaną kopię AES-256-GCM. Hasło pozwala " +
                                        "przywrócić ją również na innym urządzeniu. Dla .zip pozostaw hasło puste.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PixelRpgButton(
                                        text = "Wyślij kopię",
                                        onClick = {
                                            onWebDavUpload(davUrl.trim(), davUser, davPassword, davArchivePassword)
                                        },
                                        icon = PixelIconKind.DOWNLOADS,
                                        primary = true,
                                        enabled = !backupBusy && davUrl.startsWith("https://")
                                    )
                                    PixelRpgButton(
                                        text = "Pobierz i scal",
                                        onClick = {
                                            onWebDavRestore(davUrl.trim(), davUser, davPassword, davArchivePassword)
                                        },
                                        icon = PixelIconKind.SCROLL,
                                        primary = false,
                                        enabled = !backupBusy && davUrl.startsWith("https://")
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text("Automatyczna zaszyfrowana kopia co 24 godziny", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    text = "Opcjonalnie: Wi-Fi/dostęp do sieci i naładowana bateria. " +
                                        "To backup wysyłany w jedną stronę, nie automatyczne scalanie konfliktów. " +
                                        "Dla każdego urządzenia wybierz inny plik .lbr.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (autoSyncEnabled) {
                                    PixelRpgButton(
                                        text = "Wyłącz automatyczne kopie",
                                        onClick = onAutoSyncDisable,
                                        icon = PixelIconKind.CLOSE,
                                        primary = false
                                    )
                                } else {
                                    PixelRpgButton(
                                        text = "Włącz automatyczne szyfrowane kopie",
                                        onClick = {
                                            onAutoSyncEnable(davUrl.trim(), davUser, davPassword, davArchivePassword)
                                        },
                                        icon = PixelIconKind.SHIELD,
                                        primary = true,
                                        enabled = davUrl.startsWith("https://") &&
                                            davUrl.endsWith(".lbr", true) &&
                                            davArchivePassword.length >= 12
                                    )
                                }
                            }
                            StudioPanel(
                                title = "Prywatność i bezpieczeństwo",
                                icon = PixelIconKind.SHIELD
                            ) {
                                Text(
                                    text = "Librarium wysyła dane tylko po Twoim wyborze WebDAV lub włączeniu backupu. " +
                                        "Zwykły ZIP nie jest szyfrowany; plik .lbr jest zabezpieczony AES-GCM.",
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Przywracanie jest obecnie bezpiecznym scalaniem, bez kasowania danych. W razie błędu walidacji archiwum biblioteka pozostaje bez zmian.",
                                    fontSize = 12.sp
                                )
                            }
                        }

                        StudioTab.STATS -> {
                            val minutes = (dailySeconds.lastOrNull() ?: 0L) / 60L
                            val insights = ReadingInsights.from(dailySeconds, goal)
                            StudioPanel(
                                title = "Twój dzienny cel",
                                detail = "Statystyki pozostają na urządzeniu.",
                                icon = PixelIconKind.CROWN
                            ) {
                                Text(
                                    text = minutes.toString() + " / " + goal + " min",
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 28.sp
                                )
                                val goalFraction = (minutes.toFloat() / goal).coerceIn(0f, 1f)
                                PixelSegmentedProgress(
                                    fraction = goalFraction,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(16.dp),
                                    segments = 16
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    listOf(15, 30, 45, 60).forEach { g ->
                                        PixelRpgChip(
                                            label = g.toString() + " min",
                                            selected = goal == g,
                                            onClick = {
                                                goal = g
                                                goals.edit { putInt("daily_minutes", g) }
                                            }
                                        )
                                    }
                                }
                            }
                            StudioPanel(
                                title = "Regularność czytania",
                                detail = "Seria jest liczona na podstawie dni, w których faktycznie czytano. " +
                                    "Dzisiejszy dzień nie przerywa serii, dopóki się nie skończy.",
                                icon = PixelIconKind.FIRE
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = insights.currentStreakDays.toString() + " dni",
                                            fontSize = 25.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text("Obecna seria", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column {
                                        Text(
                                            text = insights.bestStreakInWindowDays.toString() + " dni",
                                            fontSize = 25.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text("Najdłuższa z 30 dni", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column {
                                        Text(
                                            text = insights.goalDaysLast7.toString() + "/7",
                                            fontSize = 25.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text("Dni z celem", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            StudioPanel(
                                title = "Ostatni tydzień",
                                icon = PixelIconKind.SCROLL
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    dailySeconds.takeLast(7).forEachIndexed { i, seconds ->
                                        val spent = (seconds / 60).toInt()
                                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(spent.toString(), fontSize = 10.sp)
                                            Spacer(Modifier.height(6.dp))
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height((8 + spent.coerceAtMost(120) * .55f).dp)
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.72f))
                                                    .border(1.dp, MaterialTheme.colorScheme.outline)
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            Text(if (i == 6) "Dziś" else "-" + (6 - i), fontSize = 10.sp)
                                        }
                                    }
                                }
                                Text(
                                    text = "W tym tygodniu: " + (insights.weeklySeconds / 3600) +
                                        " h " + ((insights.weeklySeconds % 3600) / 60) + " min",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Łącznie: " + (readingSeconds / 3600) + " h " +
                                        ((readingSeconds % 3600) / 60) + " min",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            YearlyReadingHeatmap(
                                yearlySeconds = yearlySeconds.ifEmpty { dailySeconds },
                                dailyGoalMinutes = goal
                            )
                            AnnualReadingChallengeCard(
                                booksFinishedThisYear = booksFinishedThisYear,
                                annualGoal = annualGoal,
                                onSelectGoal = { nextGoal ->
                                    annualGoal = nextGoal
                                    goals.edit { putInt("annual_goal", nextGoal) }
                                }
                            )
                            val focusSessions = remember(readingSeconds, flashcardCount) {
                                ReadingGame.focusSessionsCompleted(ctx)
                            }
                            val focusMinutes = remember(readingSeconds, flashcardCount) {
                                ReadingGame.focusMinutesTotal(ctx)
                            }
                            StudioPanel(
                                title = "Tryb skupienia i fiszki słownictwa",
                                detail = "Sesje Pomodoro dają 1.5× XP i bonusowe Iskry, a fiszki utrwalają słówka ze słownika.",
                                icon = PixelIconKind.HOURGLASS
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(
                                            text = focusSessions.toString(),
                                            fontSize = 25.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text("Sesje Focus ($focusMinutes min)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = flashcardCount.toString(),
                                            fontSize = 25.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text("Zapisane fiszki", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            val dashboardStats = remember(rewardLevel, readingSeconds, dailySeconds, booksFinishedThisYear, flashcardCount, unlockedRevision) {
                                GameStats(
                                    lifetimeMinutes = maxOf(rewardLevel.totalMinutes, readingSeconds / 60L),
                                    dailySeconds = dailySeconds,
                                    totalBooks = maxOf(booksFinishedThisYear, 1),
                                    finishedBooks = booksFinishedThisYear,
                                    notes = flashcardCount,
                                    level = rewardLevel.level,
                                    chaptersCompleted = ReadingGame.chaptersCompletedTotal(ctx),
                                    todayChapters = ReadingGame.todayChaptersCount(ctx),
                                    dictionaryLookups = ReadingGame.dictionaryLookupsTotal(ctx),
                                    formatsCount = ReadingGame.formatsReadCount(ctx).coerceAtLeast(1)
                                )
                            }
                            HeroAndWorldMapDashboardSection(
                                stats = dashboardStats,
                                selectedPetLevel = ReadingRewards.selectedPet(ctx, rewardLevel.level),
                                focusSessions = focusSessions,
                                onStateChanged = {
                                    unlockedRevision++
                                    onThemeUnlocked()
                                }
                            )
                            StudioPanel(
                                title = "Karta Bohatera 16-bit",
                                detail = "Eksportuj i udostępnij pikselową kartę statystyk sezonu (1080×1350 PNG).",
                                icon = PixelIconKind.CROWN
                            ) {
                                PixelRpgButton(
                                    text = "Karta Bohatera PNG",
                                    onClick = onOpenHeroCard,
                                    icon = PixelIconKind.CROWN,
                                    primary = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (chronicleBooks.isNotEmpty() || chronicleReviews.isNotEmpty()) {
                                ReaderChroniclePanel(
                                    books = chronicleBooks,
                                    reviews = chronicleReviews,
                                    onOpenBook = onOpenBook,
                                    onEditReview = onEditReview
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Librarium 0.51 · Mistrzowski Czytnik",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Librarium 0.45 · Pixel Grimoire",
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }
    }

    val role = editingColor
    if (role != null) {
        val picker = rememberColorPickerController()
        val preview = ReadingPalettes.custom(
            if (role == "bg") candidate.toArgb() else customBg,
            if (role == "ink") candidate.toArgb() else customInk,
            if (role == "accent") candidate.toArgb() else customAccent
        )
        Dialog(
            onDismissRequest = { editingColor = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                PixelPanelSurface(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outline
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelIcon16(
                                kind = PixelIconKind.PALETTE,
                                tint = MaterialTheme.colorScheme.primary,
                                secondaryTint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when (role) {
                                    "bg" -> "Kolor papieru"
                                    "ink" -> "Kolor liter"
                                    else -> "Kolor linków"
                                },
                                fontFamily = FontFamily.Serif,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        HsvColorPicker(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            controller = picker,
                            onColorChanged = { value -> if (value.fromUser) candidate = value.color }
                        )
                        PixelPanelSurface(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = Color(preview.background),
                            borderColor = Color(preview.accent)
                        ) {
                            Text(
                                text = "Aa • Przykładowy tekst książki",
                                color = Color(preview.foreground),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                fontFamily = FontFamily.Serif
                            )
                        }
                        Text(
                            text = "Tekst o zbyt niskim kontraście jest automatycznie korygowany.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                        ) {
                            PixelRpgButton(
                                text = "Anuluj",
                                onClick = { editingColor = null },
                                primary = false
                            )
                            PixelRpgButton(
                                text = "Zapisz",
                                onClick = {
                                    when (role) {
                                        "bg" -> customBg = candidate.toArgb() or 0xFF000000.toInt()
                                        "ink" -> customInk = candidate.toArgb() or 0xFF000000.toInt()
                                        else -> customAccent = candidate.toArgb() or 0xFF000000.toInt()
                                    }
                                    prefs.edit {
                                        putInt("customBg", customBg).putInt("customInk", customInk)
                                            .putInt("customAccent", customAccent).putInt("mode", 6)
                                    }
                                    palette = 6
                                    editingColor = null
                                },
                                primary = true
                            )
                        }
                    }
                }
            }
        }
    }
}
