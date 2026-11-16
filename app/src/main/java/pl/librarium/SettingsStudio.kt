package pl.librarium

import android.content.Context
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.rememberColorPickerController
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import pl.librarium.data.ReadingInsights
import pl.librarium.network.CatalogCredentialsStore
import pl.librarium.reader.AmbientSoundPreset
import pl.librarium.reader.AmbientSoundscapePlayer
import pl.librarium.reader.CustomFontLoader
import pl.librarium.reader.ReaderTapZones
import pl.librarium.reader.ReadingPalettes
import pl.librarium.reader.TapAction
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

private enum class StudioTab(val title: String) {
    READER("Czytanie"), THEME("Wygląd"), CONTROL("Sterowanie"),
    LIBRARY("Biblioteka"), STATS("Statystyki")
}

@Composable
private fun StudioPanel(
    title: String, detail: String = "",
    content: @Composable ColumnScope.() -> Unit
) {
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val innerContent: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(9.dp)
                        .background(
                            MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(if (isPixelStyled) 0.dp else 3.dp)
                        )
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    title,
                    fontFamily = FontFamily.Serif,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (detail.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    detail,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .7f))
            Spacer(Modifier.height(15.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        }
    }
    if (isPixelStyled) {
        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surface,
            borderColor = MaterialTheme.colorScheme.outline,
            content = innerContent
        )
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(19.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .7f))
        ) {
            Column(content = innerContent)
        }
    }
}

/** Live preview reflects actual saved defaults, not a separate set of demo colors. */
@Composable
private fun StudioPagePreview(palette: Int, font: Float, leading: Float, margin: Float, spread: Boolean,
    custom: pl.librarium.reader.ReadingPalette = ReadingPalettes.byId(0)
) {
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val p = if (palette == 6) custom else ReadingPalettes.byId(palette)
    val bg = Color(p.background); val fg = Color(p.foreground)
    val cols = if (LocalConfiguration.current.screenWidthDp >= 880 && spread) 2 else 1
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = bg,
        shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 12.dp),
        border = BorderStroke(if (isPixelStyled) 2.dp else 1.dp, Color(p.accent).copy(alpha = if (isPixelStyled) .65f else .4f))
    ) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PODGLĄD STRONY", color = Color(p.accent), fontSize = 9.sp,
                    letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(if (cols == 2) "DWIE STRONY" else "JEDNA STRONA",
                    color = fg.copy(alpha = .7f), fontSize = 9.sp)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(cols) { index ->
                    Column(Modifier.weight(1f).padding(horizontal = (margin / 4f).coerceIn(4f, 15f).dp)) {
                        Text(if (index == 0) "Rozdział pierwszy" else "Dalszy ciąg",
                            color = fg, fontFamily = FontFamily.Serif,
                            fontSize = (font * .18f).coerceIn(16f, 29f).sp)
                        Spacer(Modifier.height(9.dp))
                        val size = (font * .135f).coerceIn(12f, 19f)
                        Text(
                            if (index == 0) "Książka pozwala na chwilę odłożyć codzienność. Wygodna typografia pomaga zanurzyć się w opowieści."
                            else "Na dużym ekranie tekst układa się w dwie kolumny. Kolory papieru i liter zawsze pozostają czytelne.",
                            color = fg, fontFamily = FontFamily.Serif,
                            fontSize = size.sp, lineHeight = (size * leading / 100f).sp
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("— " + (index + 1) + " —", fontSize = 10.sp,
                            color = fg.copy(alpha = .6f), textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth())
                    }
                }
            }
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
    flashcardCount: Int = 0
) {
    val ctx = LocalContext.current
    val prefs = remember(ctx) { ctx.getSharedPreferences("reader_settings", Context.MODE_PRIVATE) }
    val goals = remember(ctx) { ctx.getSharedPreferences("reading_goals", Context.MODE_PRIVATE) }
    val wide = LocalConfiguration.current.screenWidthDp >= 880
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
    val isPixelStyled = LocalUiSkin.current.isPixelStyled

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.fillMaxSize().widthIn(max = 1310.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 35.dp else 18.dp, vertical = 22.dp)
        ) {
            Text("KONFIGURACJA", fontSize = 10.sp, letterSpacing = 1.sp,
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(6.dp))
            Text("Dopasuj Librarium", style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground)
            Text("Kolory, czcionki i wygodne czytanie — po Twojemu.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(22.dp))
            if (!wide) {
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    StudioTab.entries.forEach { t ->
                        FilterChip(selected = t == tab, onClick = { tab = t }, label = { Text(t.title) })
                    }
                }
                Spacer(Modifier.height(15.dp))
            }
            Row(verticalAlignment = Alignment.Top) {
                if (wide) {
                    Column(Modifier.width(212.dp).padding(end = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        StudioTab.entries.forEach { t ->
                            val selectedTab = tab == t
                            if (isPixelStyled && selectedTab) {
                                PixelPanelSurface(
                                    onClick = { tab = t },
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    borderColor = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        t.title,
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Surface(
                                    onClick = { tab = t },
                                    color = if (selectedTab) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent,
                                    shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 12.dp)
                                ) {
                                    Text(
                                        t.title,
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        color = if (selectedTab) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (selectedTab) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                    when (tab) {
                        StudioTab.READER -> {
                            StudioPanel("Twoja idealna strona",
                                "Podgląd reaguje na zmiany. Ustawienia będą domyślne dla nowych książek; istniejące zachowują własne profile.") {
                                StudioPagePreview(palette, font, leading, margin, adaptive || spread, customPalette)
                                Text("Szybkie presety typografii", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                Row(Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    STUDIO_TYPOGRAPHY_PRESETS.forEach { preset ->
                                        val isCurrent = font.roundToInt() == preset.font &&
                                            leading.roundToInt() == preset.lineHeight &&
                                            margin.roundToInt() == preset.margin &&
                                            fontFamily == preset.fontChoice &&
                                            palette == preset.paletteMode
                                        FilterChip(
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
                                            },
                                            label = { Text(preset.label, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                Text("Wielkość pisma: " + font.roundToInt() + "%")
                                Slider(value = font, onValueChange = {
                                    font = it; prefs.edit { putInt("font", it.roundToInt()) }
                                }, valueRange = 80f..180f)
                                Text("Interlinia: " + leading.roundToInt() + "%")
                                Slider(value = leading, onValueChange = {
                                    leading = it; prefs.edit { putInt("lineHeight", it.roundToInt()) }
                                }, valueRange = 130f..210f)
                                Text("Marginesy: " + margin.roundToInt() + " dp")
                                Slider(value = margin, onValueChange = {
                                    margin = it; prefs.edit { putInt("innerPadding", it.roundToInt()) }
                                }, valueRange = 12f..64f)
                                Text("Szerokość tekstu: " + textWidth.roundToInt() + " dp")
                                Slider(value = textWidth, onValueChange = {
                                    textWidth = it; prefs.edit { putInt("textWidth", it.roundToInt()) }
                                }, valueRange = 480f..1000f)
                                Text("Krój liter", fontWeight = FontWeight.Medium)
                                Row(Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    listOf("Georgia", "Serif", "Sans").forEachIndexed { i, n ->
                                        FilterChip(selected = fontFamily == i && customFontPath.isBlank(), onClick = {
                                            fontFamily = i
                                            customFontPath = ""
                                            prefs.edit { putInt("fontChoice", i).putString("customFontPath", "") }
                                        }, label = { Text(n) })
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .7f))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Własna czcionka (.ttf / .otf)", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                        Text(
                                            if (customFontPath.isNotBlank()) "Aktywna: $customFontPath"
                                            else "Zaimportuj lokalny plik TTF/OTF do czytnika EPUB.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(onClick = {
                                        fontPicker.launch(arrayOf(
                                            "font/ttf", "font/otf",
                                            "application/x-font-ttf", "application/x-font-opentype",
                                            "application/octet-stream", "*/*"
                                        ))
                                    }) {
                                        Icon(Icons.Rounded.FontDownload, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Importuj TTF/OTF", fontSize = 11.sp)
                                    }
                                }
                                if (customFonts.isNotEmpty()) {
                                    Row(Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                        FilterChip(
                                            selected = customFontPath.isBlank(),
                                            onClick = {
                                                customFontPath = ""
                                                prefs.edit { putString("customFontPath", "") }
                                            },
                                            label = { Text("Domyślna") }
                                        )
                                        customFonts.forEach { file ->
                                            FilterChip(
                                                selected = customFontPath == file.name || customFontPath == file.absolutePath,
                                                onClick = {
                                                    customFontPath = file.name
                                                    prefs.edit { putString("customFontPath", file.name) }
                                                },
                                                label = { Text(file.name, fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                }
                                if (fontImportMessage.isNotBlank()) {
                                    Text(fontImportMessage, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            StudioPanel("Oprawa strony i nastrój czytnika",
                                "Ustaw domyślne obramowanie stron, mini-pupila na zakładce oraz dźwięki tła.") {
                                Text("Obramowanie strony", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                Row(Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    listOf(
                                        0 to "Czysta Strona",
                                        1 to "Ornamenty Grimuaru",
                                        2 to "Retro E-Ink"
                                    ).forEach { (frameId, frameLabel) ->
                                        FilterChip(
                                            selected = pageFrameMode == frameId,
                                            onClick = {
                                                pageFrameMode = frameId
                                                prefs.edit(commit = true) { putInt("pageFrameMode", frameId) }
                                            },
                                            label = { Text(frameLabel, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .7f))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Mini-Pupil na zakładce", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                        Text(
                                            if (bookmarkCompanion) "Towarzysz czuwa w rogu czytanej strony"
                                            else "Ukryty — tryb 100% skupienia",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = bookmarkCompanion,
                                        onCheckedChange = { enabled ->
                                            bookmarkCompanion = enabled
                                            prefs.edit(commit = true) { putBoolean("bookmarkCompanion", enabled) }
                                        }
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .7f))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (isPixelStyled) {
                                        PixelIcon16(PixelIconKind.SOUND, tint = MaterialTheme.colorScheme.primary,
                                            secondaryTint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text("Domyślny dźwięk tła", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                        Text(ambientPreset.description, fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Row(Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    AmbientSoundPreset.entries.forEach { preset ->
                                        FilterChip(
                                            selected = ambientPreset == preset,
                                            onClick = {
                                                ambientPreset = preset
                                                prefs.edit(commit = true) { putString("ambient_preset", preset.id) }
                                            },
                                            label = { Text(preset.label, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                Text("Głośność dźwięku tła: ${(ambientVolume * 100f).roundToInt()}%",
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Slider(
                                    value = ambientVolume,
                                    onValueChange = { vol ->
                                        val clamped = vol.coerceIn(0f, 1f)
                                        ambientVolume = clamped
                                        prefs.edit(commit = true) { putFloat("ambient_volume", clamped) }
                                    },
                                    valueRange = 0f..1f
                                )
                            }
                        }
                        StudioTab.THEME -> {
                            StudioPanel("Skórka interfejsu (UI Skin)",
                                "Wybierz styl graficzny okien, ramek i ikon w całej aplikacji.") {
                                val skinColumns = if (wide) 2 else 1
                                AppUiSkin.entries.chunked(skinColumns).forEach { rowSkins ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        rowSkins.forEach { option ->
                                            val active = uiSkin == option
                                            val iconKind = when (option) {
                                                AppUiSkin.PIXEL_GRIMOIRE -> PixelIconKind.BOOK
                                                AppUiSkin.COZY_PIXEL_WOOD -> PixelIconKind.CANDLE
                                                AppUiSkin.RETRO_EINK_DITHER -> PixelIconKind.SCROLL
                                                AppUiSkin.CLASSIC_EDITORIAL -> PixelIconKind.LIBRARY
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
                                                    Modifier.fillMaxWidth().padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Box(
                                                        Modifier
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
                                                            Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                option.label,
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                                                else MaterialTheme.colorScheme.onSurface
                                                            )
                                                            if (active) {
                                                                Text(
                                                                    "AKTYWNA",
                                                                    fontSize = 9.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = MaterialTheme.colorScheme.primary
                                                                )
                                                            }
                                                        }
                                                        Spacer(Modifier.height(2.dp))
                                                        Text(
                                                            option.subtitle,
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
                            StudioPanel("Interfejs aplikacji",
                                "Wybierz kolory samej aplikacji. Papier EPUB ustawiasz niezależnie.") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.DarkMode, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Tryb ciemny", modifier = Modifier.weight(1f))
                                    Switch(checked = darkMode, onCheckedChange = onDarkMode)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                 Row(verticalAlignment = Alignment.CenterVertically) {
                                     Column(Modifier.weight(1f)) {
                                         Text("Palety kolekcjonerskie", fontSize = 13.sp,
                                             fontWeight = FontWeight.SemiBold)
                                         Text("Poziom ${rewardLevel.level} · odblokuj poziomem lub Iskrami w Klubie RPG.",
                                             fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                     }
                                     Surface(
                                         color = MaterialTheme.colorScheme.primaryContainer,
                                         shape = RoundedCornerShape(10.dp)
                                     ) {
                                         Text(
                                             "✦ $sparks",
                                             modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                             fontSize = 11.sp,
                                             fontWeight = FontWeight.Bold,
                                             color = MaterialTheme.colorScheme.onPrimaryContainer
                                         )
                                     }
                                 }
                                 val paletteColumns = if (wide) 4 else 2
                                 ReadingRewards.themes.chunked(paletteColumns).forEach { rowThemes ->
                                     Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                         rowThemes.forEach { option ->
                                             val unlocked = ReadingRewards.isThemeUnlocked(
                                                 ctx, option.id, rewardLevel.level)
                                             val sparkCost = ReadingRewards.themeSparkCost(option.id)
                                             val canUnlockWithSparks = !unlocked && sparkCost > 0 && sparks >= sparkCost
                                             Surface(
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
                                                 },
                                                 enabled = unlocked || canUnlockWithSparks,
                                                 modifier = Modifier.weight(1f),
                                                 shape = RoundedCornerShape(14.dp),
                                                 color = if (uiPalette == option.id)
                                                     MaterialTheme.colorScheme.primaryContainer
                                                 else MaterialTheme.colorScheme.surfaceVariant,
                                                 border = BorderStroke(
                                                     if (uiPalette == option.id) 2.dp else 1.dp,
                                                     if (uiPalette == option.id) MaterialTheme.colorScheme.primary
                                                     else MaterialTheme.colorScheme.outlineVariant
                                                 )
                                             ) {
                                                 Column(Modifier.padding(9.dp)) {
                                                     Box(Modifier.fillMaxWidth().height(48.dp)
                                                         .background(Brush.horizontalGradient(listOf(
                                                             Color(option.swatchStart.toInt()),
                                                             Color(option.swatchEnd.toInt())
                                                         )), RoundedCornerShape(8.dp)),
                                                         contentAlignment = Alignment.Center) {
                                                         if (!unlocked) {
                                                             Row(
                                                                 verticalAlignment = Alignment.CenterVertically,
                                                                 horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                             ) {
                                                                 Icon(Icons.Rounded.Lock,
                                                                     "Zablokowany motyw", Modifier.size(16.dp),
                                                                     tint = Color.White)
                                                                 if (sparkCost > 0) {
                                                                     Surface(
                                                                         color = Color.Black.copy(alpha = .55f),
                                                                         shape = RoundedCornerShape(6.dp)
                                                                     ) {
                                                                         Text(
                                                                             "✦ $sparkCost",
                                                                             modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                                             fontSize = 9.sp,
                                                                             fontWeight = FontWeight.Bold,
                                                                             color = Color(0xFFFFE594)
                                                                         )
                                                                     }
                                                                 }
                                                             }
                                                         }
                                                     }
                                                     Spacer(Modifier.height(8.dp))
                                                     Text(option.name, fontSize = 11.sp,
                                                         color = MaterialTheme.colorScheme.onSurface,
                                                         fontWeight = if (uiPalette == option.id) FontWeight.Bold
                                                             else FontWeight.Normal)
                                                     Text(if (unlocked) {
                                                         if (uiPalette == option.id) "Aktywny" else "Dostępny"
                                                     } else if (canUnlockWithSparks) {
                                                         "Odblokuj za $sparkCost ✦"
                                                     } else {
                                                         "Poz. ${option.requiredLevel} · $sparkCost ✦"
                                                     },
                                                         fontSize = 10.sp,
                                                         color = if (canUnlockWithSparks) MaterialTheme.colorScheme.primary
                                                             else MaterialTheme.colorScheme.onSurfaceVariant)
                                                 }
                                             }
                                         }
                                         repeat(paletteColumns - rowThemes.size) {
                                             Spacer(Modifier.weight(1f))
                                         }
                                     }
                                 }
                                 Text("Pierwsze trzy motywy są dostępne od początku. Kolejne odblokujesz " +
                                     "poziomem czytelnika albo Iskrami zdobytymi w Klubie RPG.",
                                     fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StudioPanel("Papier i atrament",
                                "Sześć motywów o dobranym kontraście. Motyw czytnika jest niezależny od motywu aplikacji.") {
                                val columns = if (wide) 3 else 2
                                ReadingPalettes.choices.chunked(columns).forEachIndexed { row, colors ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                        colors.forEachIndexed { col, option ->
                                            val idx = row * columns + col
                                            Surface(
                                                modifier = Modifier.weight(1f).height(108.dp),
                                                onClick = {
                                                    palette = idx; prefs.edit { putInt("mode", idx) }
                                                },
                                                color = Color(option.background),
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(if (palette == idx) 3.dp else 1.dp,
                                                    if (palette == idx) MaterialTheme.colorScheme.secondary
                                                    else Color(option.accent).copy(alpha = .4f))
                                            ) {
                                                Column(Modifier.padding(11.dp),
                                                    verticalArrangement = Arrangement.SpaceBetween) {
                                                    Text("Aa", color = Color(option.foreground),
                                                        fontFamily = FontFamily.Serif, fontSize = 25.sp)
                                                    Text(option.name, color = Color(option.foreground), fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Mój papier — własne kolory", fontFamily = FontFamily.Serif, fontSize = 19.sp)
                                Surface(
                                    onClick = { palette = 6; prefs.edit { putInt("mode", 6) } },
                                    color = Color(customPalette.background),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(if (palette == 6) 3.dp else 1.dp,
                                        MaterialTheme.colorScheme.secondary),
                                    modifier = Modifier.fillMaxWidth().height(85.dp)
                                ) {
                                    Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Aa", color = Color(customPalette.foreground), fontSize = 28.sp,
                                            fontFamily = FontFamily.Serif)
                                        Spacer(Modifier.width(12.dp))
                                        Text("Wysoki kontrast: ${"%.1f".format(ReadingPalettes.contrast(customPalette))}:1",
                                            color = Color(customPalette.foreground), fontSize = 12.sp)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("bg" to "Papier", "ink" to "Litery", "accent" to "Linki").forEach { (key, name) ->
                                        OutlinedButton(onClick = {
                                            candidate = Color(when (key) {
                                                "ink" -> customInk
                                                "accent" -> customAccent
                                                else -> customBg
                                            })
                                            editingColor = key
                                        }, modifier = Modifier.weight(1f)) { Text(name, fontSize = 11.sp) }
                                    }
                                }
                                Text("Jeśli wybierzesz zbyt podobne kolory, Librarium automatycznie zapewni czytelny tekst.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                StudioPagePreview(palette, font, leading, margin, adaptive || spread, customPalette)
                            }
                        }
                        StudioTab.CONTROL -> {
                            StudioPanel("Strony i rozkładówki",
                                "Automatyczny układ opiera się na szerokości okna, również w trybie podzielonego ekranu.") {
                                @Composable fun option(label: String, checked: Boolean, enabled: Boolean = true,
                                                       changed: (Boolean) -> Unit) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(label, modifier = Modifier.weight(1f), fontSize = 13.sp)
                                        Switch(checked = checked, enabled = enabled, onCheckedChange = changed)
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
                                Text("Przesuń suwak czytnika, aby przejść do rozdziału EPUB lub strony PDF. " +
                                    "Przeskok następuje dopiero po puszczeniu suwaka.",
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StudioPanel("Animacja i jasność") {
                                Text("Przewracanie strony", fontSize = 13.sp)
                                Row(Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    listOf("Brak", "Przesuwanie", "Kartka").forEachIndexed { i, n ->
                                        FilterChip(selected = animation == i, onClick = {
                                            animation = i; prefs.edit { putInt("turnAnimation", i) }
                                        }, label = { Text(n) })
                                    }
                                }
                                if (animation != 0 && !reduceMotion) {
                                    Text("Czas przewracania: " + animationDuration.toInt() + " ms",
                                        fontSize = 12.sp)
                                    Slider(value = animationDuration, valueRange = 120f..850f,
                                        onValueChange = {
                                            animationDuration = it
                                            prefs.edit { putInt("turnDuration", it.toInt()) }
                                        })
                                }
                                Text("Animacja używa płynnej krzywej przyspieszania i nie obraca tekstu.",
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Strefy dotykowe przy krawędziach", fontSize = 13.sp)
                                Row(Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    listOf(0 to "Brak", 13 to "Standardowe", 22 to "Duże").forEach { (percent, label) ->
                                        FilterChip(selected = tapZone == percent,
                                            onClick = { tapZone = percent; prefs.edit { putInt("tapZone", percent) } },
                                            label = { Text(label) })
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .7f))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Konfigurator stref 3×3", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        Text("Dotknij kafelka, aby zmienić akcję strefy na ekranie czytnika.",
                                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = {
                                        prefs.edit {
                                            ReaderTapZones.gridKeys.flatten().forEach { remove(it) }
                                        }
                                        tapZonesRevision++
                                    }) { Text("Domyślne", fontSize = 11.sp) }
                                }
                                key(tapZonesRevision) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        for (row in 0..2) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                for (col in 0..2) {
                                                    val cellKey = ReaderTapZones.gridKeys[row][col]
                                                    val cellTitle = ReaderTapZones.gridLabels[row][col]
                                                    val action = ReaderTapZones.actionForCell(prefs, row, col)
                                                    Surface(
                                                        onClick = {
                                                            val actions = TapAction.entries
                                                            val next = actions[(actions.indexOf(action) + 1) % actions.size]
                                                            prefs.edit { putString(cellKey, next.key) }
                                                            tapZonesRevision++
                                                        },
                                                        modifier = Modifier.weight(1f).height(58.dp),
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = if (action == TapAction.NONE)
                                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)
                                                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = .65f),
                                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                                    ) {
                                                        Column(
                                                            Modifier.fillMaxSize().padding(6.dp),
                                                            verticalArrangement = Arrangement.Center,
                                                            horizontalAlignment = Alignment.CenterHorizontally
                                                        ) {
                                                            Text(
                                                                cellTitle,
                                                                fontSize = 9.sp,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1
                                                            )
                                                            Text(
                                                                action.label,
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
                                        Text("Przewracaj strony przyciskami głośności lub pilotem.",
                                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = volumeKeysTurnPages, onCheckedChange = {
                                        volumeKeysTurnPages = it
                                        prefs.edit { putBoolean("volumeKeysTurnPages", it) }
                                    })
                                }
                                Text("Ciepły filtr bursztynowy: ${(amberTint * 100).roundToInt()}%",
                                    fontSize = 13.sp)
                                Slider(
                                    value = amberTint,
                                    onValueChange = {
                                        val clamped = it.coerceIn(0f, 0.60f)
                                        amberTint = clamped
                                        prefs.edit { putFloat("amberTint", clamped) }
                                    },
                                    valueRange = 0f..0.60f
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Ogranicz animacje", modifier = Modifier.weight(1f), fontSize = 13.sp)
                                    Switch(checked = reduceMotion, onCheckedChange = {
                                        reduceMotion = it; prefs.edit { putBoolean("reduceMotion", it) }
                                    })
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Własna jasność czytnika", modifier = Modifier.weight(1f), fontSize = 13.sp)
                                    Switch(checked = brightness >= 0, onCheckedChange = {
                                        brightness = if (it) 45f else -1f
                                        prefs.edit { putInt("brightness", brightness.toInt()) }
                                    })
                                }
                                if (brightness >= 0) Slider(value = brightness, onValueChange = {
                                    brightness = it; prefs.edit { putInt("brightness", it.roundToInt()) }
                                }, valueRange = 5f..100f)
                                Text("Tryb skupienia aktywujesz w otwartej książce przyciskiem pełnego ekranu.",
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        StudioTab.LIBRARY -> {
                            StudioPanel("Lokalna biblioteka",
                                "Dodaj książkę: EPUB, PDF, FB2, MOBI, AZW3, TXT, MD, HTML, CBZ — bez połączenia z siecią.") {
                                Button(onClick = onImport) {
                                    Icon(Icons.Rounded.FileOpen, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Importuj książki")
                                }
                            }
                            StudioPanel("Źródła książek",
                                "Project Gutenberg, Wolne Lektury i Open Library działają bez logowania. Domena oraz sesje zapisują się lokalnie.") {
                                Text("Własny katalog OPDS 1.2",
                                    fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                OutlinedTextField(
                                    value = opdsTemplate, onValueChange = onOpdsTemplate,
                                    label = { Text("Adres wyszukiwania z {searchTerms}") },
                                    singleLine = true, modifier = Modifier.fillMaxWidth()
                                )
                                Text("Wprowadź adres URL OpenSearch OPDS 1.2 zawierający {searchTerms}. " +
                                    "Obsługiwane są publiczne katalogi HTTPS.",
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                HorizontalDivider()
                                Text("Z-Library — domena i sesja",
                                    fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                OutlinedTextField(
                                    value = zDomain, onValueChange = onZDomain,
                                    label = { Text("Aktywna domena Z-Library") },
                                    singleLine = true, modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    CatalogCredentialsStore.KNOWN_ZLIBRARY_HOSTS.forEach { host ->
                                        FilterChip(
                                            selected = zDomain.equals(host, ignoreCase = true),
                                            onClick = { onZDomain(host) },
                                            label = { Text(host, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(onClick = onOpenZLibraryBrowser) {
                                        Icon(Icons.Rounded.OpenInBrowser, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (zConnected) "Otwórz w przeglądarce (połączono)"
                                            else "Loguj w przeglądarce",
                                            fontSize = 11.sp
                                        )
                                    }
                                    if (zConnected) {
                                        TextButton(onClick = onDisconnectZLibrary) {
                                            Text("Rozłącz sesję", fontSize = 11.sp)
                                        }
                                    }
                                }
                                Text("Sesja Z-Library (ciasteczka i tokeny) jest bezpiecznie zapamiętywana między uruchomieniami aplikacji.",
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                HorizontalDivider()
                                Text("Anna’s Archive — lustra i klucz członkowski",
                                    fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                OutlinedTextField(
                                    value = annaDomain, onValueChange = onAnnaDomain,
                                    label = { Text("Domena Anna’s Archive") },
                                    singleLine = true, modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS.forEach { mirror ->
                                        FilterChip(
                                            selected = annaDomain.equals(mirror, ignoreCase = true),
                                            onClick = { onAnnaDomain(mirror) },
                                            label = { Text(mirror, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = annaMemberKey,
                                    onValueChange = onAnnaMemberKey,
                                    label = { Text("Klucz członkowski Anna’s Archive (opcjonalny)") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    trailingIcon = if (annaMemberKey.isNotBlank()) {{
                                        IconButton(onClick = { onAnnaMemberKey("") }) {
                                            Icon(Icons.Rounded.Close, "Wyczyść klucz")
                                        }
                                    }} else null,
                                    singleLine = true, modifier = Modifier.fillMaxWidth()
                                )
                                Text("Klucz członkowski pozwala na bezpośrednie szybkie pobieranie z poziomu wyszukiwarki w zakładce Katalogi.",
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            StudioPanel("Kopia całej biblioteki",
                                "Twoje książki, zakładki, notatki, półki i ustawienia pozostają pod Twoją kontrolą.") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Inventory2, null,
                                        tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("Lokalne archiwum ZIP", fontWeight = FontWeight.Medium)
                                        Text("Wybierz miejsce zapisania w pamięci urządzenia.",
                                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Button(onClick = onBackupExport, enabled = !backupBusy) {
                                    Icon(Icons.Rounded.SaveAlt, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Zapisz kopię bezpieczeństwa")
                                }
                                Text("Eksport obejmuje pliki książek i dane z bazy, bez haseł i adresów źródeł online.",
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StudioPanel("Odzyskaj dane",
                                "Sprawdź archiwum, a następnie połącz jego zawartość z istniejącą biblioteką.") {
                                OutlinedButton(onClick = onBackupImport, enabled = !backupBusy) {
                                    Icon(Icons.Rounded.RestorePage, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Przywróć kopię ZIP")
                                }
                                Text("Przywracanie nie usuwa dotychczasowych książek. Duplikaty plików są rozpoznawane po sumach kontrolnych. Dodawane są brakujące notatki oraz półki.",
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (backupBusy) {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    Text("Trwa przetwarzanie plików. Nie zamykaj aplikacji.",
                                        fontSize = 12.sp)
                                }
                            }
                            StudioPanel("Słownik offline",
                                "Własny słownik bez internetu — import pliku tekstowego UTF-8 TSV.") {
                                Text("Zainstalowane hasła: " + dictionaryEntries,
                                    fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                Text("Każda linia: słowo, TAB, definicja. Maksymalnie 60 000 haseł " +
                                    "w pliku do 12 MB. Słownik pozostaje lokalnie i jest dołączany do kopii.",
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedButton(onClick = onDictionaryImport) {
                                    Icon(Icons.AutoMirrored.Rounded.MenuBook, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Zaimportuj słownik TSV")
                                }
                            }
                            StudioPanel("WebDAV — kopia na własnym serwerze",
                                "Ręczne kopie i opcjonalny automatyczny zaszyfrowany backup raz na dobę.") {
                                OutlinedTextField(
                                    value = davUrl, onValueChange = { davUrl = it.take(1600) },
                                    label = { Text("Adres HTTPS pliku .zip lub .lbr na WebDAV") },
                                    singleLine = true, modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = davUser, onValueChange = { davUser = it.take(200) },
                                    label = { Text("Login WebDAV (opcjonalny)") },
                                    singleLine = true, modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = davPassword, onValueChange = { davPassword = it },
                                    visualTransformation = PasswordVisualTransformation(),
                                    label = { Text("Hasło WebDAV") },
                                    singleLine = true, modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = davArchivePassword,
                                    onValueChange = { davArchivePassword = it },
                                    visualTransformation = PasswordVisualTransformation(),
                                    label = { Text("Hasło szyfrowania .lbr (min. 12 znaków)") },
                                    singleLine = true, modifier = Modifier.fillMaxWidth()
                                )
                                Text("Adres .lbr tworzy szyfrowaną kopię AES-256-GCM. Hasło pozwala " +
                                    "przywrócić ją również na innym urządzeniu. Dla .zip pozostaw hasło puste.",
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        onWebDavUpload(davUrl.trim(), davUser, davPassword, davArchivePassword)
                                    }, enabled = !backupBusy && davUrl.startsWith("https://")) {
                                        Text("Wyślij kopię", fontSize = 12.sp)
                                    }
                                    OutlinedButton(onClick = {
                                        onWebDavRestore(davUrl.trim(), davUser, davPassword, davArchivePassword)
                                    }, enabled = !backupBusy && davUrl.startsWith("https://")) {
                                        Text("Pobierz i scal", fontSize = 12.sp)
                                    }
                                }
                                HorizontalDivider()
                                Text("Automatyczna zaszyfrowana kopia co 24 godziny",
                                    fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("Opcjonalnie: Wi-Fi/dostęp do sieci i naładowana bateria. " +
                                    "To backup wysyłany w jedną stronę, nie automatyczne scalanie konfliktów. " +
                                    "Dla każdego urządzenia wybierz inny plik .lbr.",
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (autoSyncEnabled) {
                                    OutlinedButton(onClick = onAutoSyncDisable) {
                                        Text("Wyłącz automatyczne kopie")
                                    }
                                } else {
                                    Button(
                                        onClick = { onAutoSyncEnable(davUrl.trim(), davUser,
                                            davPassword, davArchivePassword) },
                                        enabled = davUrl.startsWith("https://") &&
                                            davUrl.endsWith(".lbr", true) &&
                                            davArchivePassword.length >= 12
                                    ) { Text("Włącz automatyczne szyfrowane kopie") }
                                }
                            }
                            StudioPanel("Prywatność i bezpieczeństwo") {
                                Text("Librarium wysyła dane tylko po Twoim wyborze WebDAV lub włączeniu backupu. " +
                                    "Zwykły ZIP nie jest szyfrowany; plik .lbr jest zabezpieczony AES-GCM.",
                                    fontSize = 12.sp)
                                Text("Przywracanie jest obecnie bezpiecznym scalaniem, bez kasowania danych. W razie błędu walidacji archiwum biblioteka pozostaje bez zmian.",
                                    fontSize = 12.sp)
                            }
                        }
                        StudioTab.STATS -> {
                            val minutes = (dailySeconds.lastOrNull() ?: 0L) / 60L
                            val insights = ReadingInsights.from(dailySeconds, goal)
                            StudioPanel("Twój dzienny cel", "Statystyki pozostają na urządzeniu.") {
                                Text(minutes.toString() + " / " + goal + " min",
                                    fontFamily = FontFamily.Serif, fontSize = 28.sp)
                                val goalFraction = (minutes.toFloat() / goal).coerceIn(0f, 1f)
                                if (isPixelStyled) {
                                    PixelSegmentedProgress(
                                        fraction = goalFraction,
                                        modifier = Modifier.fillMaxWidth().height(16.dp),
                                        segments = 16
                                    )
                                } else {
                                    LinearProgressIndicator(progress = { goalFraction },
                                        modifier = Modifier.fillMaxWidth())
                                }
                                Row(Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    listOf(15, 30, 45, 60).forEach { g ->
                                        FilterChip(selected = goal == g, onClick = {
                                            goal = g; goals.edit { putInt("daily_minutes", g) }
                                        }, label = { Text(g.toString() + " min") })
                                    }
                                }
                            }
                            StudioPanel("Regularność czytania",
                                "Seria jest liczona na podstawie dni, w których faktycznie czytano. " +
                                "Dzisiejszy dzień nie przerywa serii, dopóki się nie skończy.") {
                                Row(Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(insights.currentStreakDays.toString() + " dni",
                                            fontSize = 25.sp, fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary)
                                        Text("Obecna seria", fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column {
                                        Text(insights.bestStreakInWindowDays.toString() + " dni",
                                            fontSize = 25.sp, fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface)
                                        Text("Najdłuższa z 30 dni", fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column {
                                        Text(insights.goalDaysLast7.toString() + "/7",
                                            fontSize = 25.sp, fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface)
                                        Text("Dni z celem", fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            StudioPanel("Ostatni tydzień") {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalAlignment = Alignment.Bottom) {
                                    dailySeconds.takeLast(7).forEachIndexed { i, seconds ->
                                        val spent = (seconds / 60).toInt()
                                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(spent.toString(), fontSize = 10.sp)
                                            Spacer(Modifier.height(6.dp))
                                            Box(Modifier.fillMaxWidth()
                                                .height((8 + spent.coerceAtMost(120) * .55f).dp)
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = .45f),
                                                    RoundedCornerShape(if (isPixelStyled) 0.dp else 5.dp)))
                                            Text(if (i == 6) "Dziś" else "-" + (6-i), fontSize = 10.sp)
                                        }
                                    }
                                }
                                Text("W tym tygodniu: " + (insights.weeklySeconds / 3600) +
                                    " h " + ((insights.weeklySeconds % 3600) / 60) + " min",
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Łącznie: " + (readingSeconds / 3600) + " h " +
                                    ((readingSeconds % 3600) / 60) + " min",
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            StudioPanel("Tryb skupienia i fiszki słownictwa",
                                "Sesje Pomodoro dają 1.5× XP i bonusowe Iskry, a fiszki utrwalają słówka ze słownika.") {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(focusSessions.toString(),
                                            fontSize = 25.sp, fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary)
                                        Text("Sesje Focus ($focusMinutes min)", fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(flashcardCount.toString(),
                                            fontSize = 25.sp, fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface)
                                        Text("Zapisane fiszki", fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    Text("Librarium 0.45 · Pixel Grimoire", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        AlertDialog(
            onDismissRequest = { editingColor = null },
            title = { Text(when(role) {"bg" -> "Kolor papieru";"ink" -> "Kolor liter";else -> "Kolor linków"}) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HsvColorPicker(
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                        controller = picker,
                        onColorChanged = { value -> if (value.fromUser) candidate = value.color }
                    )
                    Surface(color = Color(preview.background), shape = RoundedCornerShape(12.dp)) {
                        Text("Aa • Przykładowy tekst książki", color = Color(preview.foreground),
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            fontFamily = FontFamily.Serif)
                    }
                    Text("Tekst o zbyt niskim kontraście jest automatycznie korygowany.",
                        fontSize = 11.sp)
                }
            },
            confirmButton = { TextButton(onClick = {
                when(role) {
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
            }) { Text("Zapisz") } },
            dismissButton = { TextButton(onClick = { editingColor = null }) { Text("Anuluj") } }
        )
    }
}
