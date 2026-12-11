package pl.librarium.reader

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.view.KeyEvent
import android.view.MotionEvent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.os.Handler
import android.os.Looper
import android.text.Html
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.app.Activity
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.selection.SelectionContainer
import kotlinx.coroutines.delay
import pl.librarium.AppUiSkin
import pl.librarium.CompanionEvolution
import pl.librarium.CompanionPortrait
import pl.librarium.DramatisPersonaeDialog
import pl.librarium.LocalUiSkin
import pl.librarium.PetAura
import pl.librarium.PixelAuraCanvas
import pl.librarium.PixelIcon16
import pl.librarium.PixelIconKind
import pl.librarium.PixelPanelSurface
import pl.librarium.PixelPetActivityProps
import pl.librarium.PixelRpgButton
import pl.librarium.PixelRpgChip
import pl.librarium.PixelRpgIconButton
import pl.librarium.PixelRpgSlider
import pl.librarium.PixelRpgSwitch
import pl.librarium.PixelRpgTextField
import pl.librarium.widget.LibrariumWidgets
import pl.librarium.PixelSegmentedProgress
import pl.librarium.PixelSpeechBubble
import pl.librarium.ReaderPet
import pl.librarium.ReadingGame
import pl.librarium.ReadingRewards
import pl.librarium.VocabGrimoireDialog
import pl.librarium.data.Bookmark
import pl.librarium.data.BuiltinOfflineLexicon
import pl.librarium.data.LibraryDb
import pl.librarium.data.LocalBook
import pl.librarium.data.PixelQuoteCardExporter
import pl.librarium.data.ReaderNote
import pl.librarium.data.VocabFlashcard
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Pure helper estimating remaining reading minutes across remaining chapters. */
fun estimateRemainingMinutes(
    totalChapters: Int,
    currentChapter: Int,
    chapterFraction: Float,
    avgMinutesPerChapter: Float = 14f
): Int {
    if (totalChapters <= 0) return 0
    val current = currentChapter.coerceIn(0, totalChapters - 1)
    val fraction = if (chapterFraction.isFinite()) chapterFraction.coerceIn(0f, 1f) else 0f
    val avg = if (avgMinutesPerChapter.isFinite()) avgMinutesPerChapter.coerceIn(1f, 240f) else 14f
    val remainingChapters = (1f - fraction) + (totalChapters - 1 - current).coerceAtLeast(0)
    return ceil(remainingChapters * avg).toInt().coerceAtLeast(0)
}

enum class TapAction(val key: String, val label: String) {
    PREV_PAGE("prev", "Poprzednia"),
    NEXT_PAGE("next", "Następna"),
    TOGGLE_MENU("menu", "Menu"),
    BOOKMARK("bookmark", "Zakładka"),
    NONE("none", "Brak");

    companion object {
        fun parse(raw: String?, fallback: TapAction): TapAction =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: fallback
    }
}

internal object ReaderTapZones {
    val gridKeys = listOf(
        listOf("tapActionTopLeft", "tapActionTopCenter", "tapActionTopRight"),
        listOf("tapActionMiddleLeft", "tapActionCenter", "tapActionMiddleRight"),
        listOf("tapActionBottomLeft", "tapActionBottomCenter", "tapActionBottomRight")
    )

    val gridLabels = listOf(
        listOf("Góra-Lewo", "Góra-Środek", "Góra-Prawo"),
        listOf("Środek-Lewo", "Środek", "Środek-Prawo"),
        listOf("Dół-Lewo", "Dół-Środek", "Dół-Prawo")
    )

    fun defaultAction(row: Int, col: Int): TapAction = when (col) {
        0 -> TapAction.PREV_PAGE
        2 -> TapAction.NEXT_PAGE
        else -> TapAction.NONE
    }

    fun actionForCell(prefs: SharedPreferences, row: Int, col: Int): TapAction {
        val key = gridKeys.getOrNull(row)?.getOrNull(col) ?: return TapAction.NONE
        val default = defaultAction(row, col)
        return TapAction.parse(prefs.getString(key, default.key), default)
    }

    fun resolve(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        tapZonePercent: Int,
        prefs: SharedPreferences
    ): TapAction {
        if (width <= 0f || height <= 0f) return TapAction.NONE
        val zone = (tapZonePercent.coerceIn(0, 45)) / 100f
        val col = when {
            zone > 0f && x < width * zone -> 0
            zone > 0f && x > width * (1f - zone) -> 2
            else -> 1
        }
        val row = when {
            y < height / 3f -> 0
            y > height * 2f / 3f -> 2
            else -> 1
        }
        return actionForCell(prefs, row, col)
    }
}

internal object CustomFontLoader {
    const val VIRTUAL_PREFIX = "__librarium_custom_font__/"
    private val VALID_EXTENSIONS = setOf("ttf", "otf")
    private const val MAX_FONT_BYTES = 20L * 1024L * 1024L

    fun fontsDirectory(filesDir: File): File = File(filesDir, "fonts")

    fun availableFonts(filesDir: File): List<File> {
        val dir = fontsDirectory(filesDir)
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles().orEmpty()
            .filter { file ->
                file.isFile &&
                    file.length() in 1L..MAX_FONT_BYTES &&
                    file.extension.lowercase(Locale.ROOT) in VALID_EXTENSIONS
            }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    fun resolveFontFile(filesDir: File, customFontPath: String): File? {
        val clean = customFontPath.trim()
        if (clean.isBlank()) return null
        return runCatching {
            val baseDir = fontsDirectory(filesDir).canonicalFile
            val candidate = if (clean.contains('/') || clean.contains('\\')) {
                File(clean).canonicalFile
            } else {
                File(baseDir, clean).canonicalFile
            }
            if (candidate.parentFile != baseDir) return null
            if (!candidate.isFile || candidate.length() !in 1L..MAX_FONT_BYTES) return null
            if (candidate.extension.lowercase(Locale.ROOT) !in VALID_EXTENSIONS) return null
            candidate
        }.getOrNull()
    }

    fun injectFontCss(html: String, fontFile: File): String {
        val encodedName = URLEncoder.encode(fontFile.name, "UTF-8").replace("+", "%20")
        val ext = fontFile.extension.lowercase(Locale.ROOT)
        val format = if (ext == "otf") "opentype" else "truetype"
        val customStyle = """
            <style data-librarium-custom-font="true">
            @font-face {
              font-family: 'LibrariumCustom';
              src: url('https://librarium.local/$VIRTUAL_PREFIX$encodedName') format('$format');
              font-weight: normal;
              font-style: normal;
            }
            html body, html body p, html body li, html body div, html body span, html body blockquote {
              font-family: 'LibrariumCustom', serif !important;
            }
            </style>
        """.trimIndent()
        val headClose = Regex("</head>", RegexOption.IGNORE_CASE).find(html)
        return if (headClose != null) {
            html.substring(0, headClose.range.first) + customStyle + html.substring(headClose.range.first)
        } else {
            customStyle + html
        }
    }
}

@Composable
fun ReaderScreen(
    book: LocalBook, db: LibraryDb, onClose: () -> Unit,
    onReadingLogged: (Int) -> Unit = {},
    onChapterCompleted: () -> Unit = {},
    liveRpgBanner: String = "",
    onFocusSessionCompleted: (Int) -> Unit = {},
    onFlashcardQuizReward: () -> Unit = {},
    onBookFinished: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentSkin = LocalUiSkin.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("reader_settings", android.content.Context.MODE_PRIVATE) }
    fun storedInt(key: String, default: Int): Int = prefs.getInt("${book.id}.$key", prefs.getInt(key, default))
    fun storeInt(key: String, value: Int) { prefs.edit { putInt("${book.id}.$key", value) } }
    var fontSize by remember(book.id) { mutableFloatStateOf(storedInt("font", 110).toFloat()) }
    // Tablet-first typography: limit line length instead of stretching text edge to edge.
    var textWidth by remember(book.id) { mutableFloatStateOf(storedInt("textWidth", 720).toFloat()) }
    var innerPadding by remember(book.id) { mutableFloatStateOf(storedInt("innerPadding", 28).toFloat()) }
    var lineHeight by remember(book.id) { mutableFloatStateOf(storedInt("lineHeight", 172).toFloat() / 100f) }
    var fontChoice by remember(book.id) { mutableIntStateOf(storedInt("fontChoice", 0)) }
    var savedPersonalProfile by remember(book.id) { mutableStateOf(prefs.contains("custom.font")) }
    var focusMode by remember(book.id) { mutableStateOf(false) }
    val availableWidthDp = LocalConfiguration.current.screenWidthDp
    var showTimeline by remember(book.id) {
        mutableStateOf(prefs.getBoolean("timeline", availableWidthDp >= 600))
    }
    var pageMode by remember(book.id) { mutableStateOf(prefs.getBoolean("pageMode", true)) }
    var requestedSpread by remember(book.id) { mutableStateOf(prefs.getBoolean("twoPages", true)) }
    // Auto mode derives the spread from the actual window width (including split-screen).
    var adaptiveSpread by remember(book.id) { mutableStateOf(prefs.getBoolean("adaptiveSpread", true)) }
    val columnCount = PageLayout.spreadColumns(availableWidthDp, if (adaptiveSpread) true else requestedSpread)
    var pageIndex by remember(book.id) { mutableIntStateOf(prefs.getInt("page_${book.id}", 0)) }
    // Store the fraction of a chapter, not a pixel coordinate or page number: both change on reflow.
    var chapterFraction by remember(book.id) { mutableFloatStateOf(
        if (prefs.getInt("fraction_chapter_${book.id}", -1) == book.chapter)
            prefs.getFloat("fraction_${book.id}", 0f).coerceIn(0f, 1f) else 0f
    ) }
    var pageCount by remember(book.id) { mutableIntStateOf(1) }
    var animatedTarget by remember(book.id) { mutableIntStateOf(-1) }
    var jumpToEnd by remember(book.id) { mutableStateOf(false) }
    var mode by remember(book.id) { mutableIntStateOf(storedInt("mode", 0).coerceIn(0, 6)) }
    var turnAnimation by remember(book.id) { mutableIntStateOf(storedInt("turnAnimation", 1).coerceIn(0, 2)) } // 0 none, 1 slide, 2 leaf
    var turnDuration by remember(book.id) { mutableFloatStateOf(storedInt("turnDuration", 350).toFloat().coerceIn(120f, 850f)) }
    var tapZonePercent by remember(book.id) { mutableIntStateOf(storedInt("tapZone", 13).coerceIn(0, 30)) }
    var reducedMotion by remember(book.id) { mutableStateOf(prefs.getBoolean("reduceMotion", false)) }
    var brightnessPercent by remember(book.id) { mutableFloatStateOf(storedInt("brightness", -1).toFloat()) }
    var amberTint by remember(book.id) {
        val raw = prefs.all["amberTint"]
        val initial = when (raw) {
            is Float -> raw.coerceIn(0f, 0.60f)
            is Int -> (raw / 100f).coerceIn(0f, 0.60f)
            is Double -> raw.toFloat().coerceIn(0f, 0.60f)
            else -> 0f
        }
        mutableFloatStateOf(initial)
    }
    var volumeKeysTurnPages by remember(book.id) {
        mutableStateOf(prefs.getBoolean("volumeKeysTurnPages", false))
    }
    var customFontPath by remember(book.id) {
        mutableStateOf(prefs.getString("customFontPath", "").orEmpty())
    }
    val availableCustomFonts = remember(context.filesDir) { CustomFontLoader.availableFonts(context.filesDir) }
    val activeCustomFontFile = remember(customFontPath, context.filesDir) {
        CustomFontLoader.resolveFontFile(context.filesDir, customFontPath)
    }
    var tapZonesRevision by remember { mutableIntStateOf(0) }
    var chapter by remember(book.id) { mutableIntStateOf(book.chapter) }
    var scroll by remember(book.id) { mutableIntStateOf(book.scrollY) }
    var restoreScroll by remember(book.id) { mutableIntStateOf(book.scrollY) }
    var pdfPage by remember(book.id) { mutableIntStateOf(book.pdfPage) }
    var showPdfJump by remember(book.id) { mutableStateOf(false) }
    var showPdfThumbnails by remember(book.id) { mutableStateOf(false) }
    var showPdfCrop by remember(book.id) { mutableStateOf(false) }
    var showPdfOcr by remember(book.id) { mutableStateOf(false) }
    var pdfOcrText by remember(book.id) { mutableStateOf("") }
    var pdfOcrBusy by remember(book.id) { mutableStateOf(false) }
    var pdfCropBusy by remember(book.id) { mutableStateOf(false) }
    var pdfCrop by remember(book.id) { mutableFloatStateOf(storedInt("pdfCrop", 0).toFloat().coerceIn(0f, 12f)) }
    var pdfSpread by remember(book.id) { mutableStateOf(prefs.getBoolean("pdfSpread", true)) }
    val pdfColumns = PageLayout.spreadColumns(availableWidthDp, pdfSpread)
    var showReaderMenu by remember(book.id) { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchText by remember(book.id) { mutableStateOf("") }
    var searchMatches by remember(book.id) { mutableIntStateOf(0) }
    var searchCurrent by remember(book.id) { mutableIntStateOf(0) }
    var showBookmarks by remember { mutableStateOf(false) }
    var bookmarkToRename by remember(book.id) { mutableStateOf<Bookmark?>(null) }
    var bookmarkToDelete by remember(book.id) { mutableStateOf<Bookmark?>(null) }
    var bookmarkLabelDraft by remember(book.id) { mutableStateOf("") }
    var showNotes by remember { mutableStateOf(false) }
    var showNoteEditor by remember { mutableStateOf(false) }
    var selectedQuote by remember(book.id) { mutableStateOf("") }
    var noteDraft by remember(book.id) { mutableStateOf("") }
    var noteColor by remember(book.id) { mutableStateOf("yellow") }
    var editingNoteId by remember(book.id) { mutableStateOf<Long?>(null) }
    var notes by remember(book.id) { mutableStateOf(db.readerNotes(book.id)) }
    var footnoteText by remember(book.id) { mutableStateOf("") }
    var showFootnote by remember { mutableStateOf(false) }
    var activeFootnote by remember(book.id) { mutableStateOf<EpubFootnote?>(null) }
    var showAllChapterFootnotes by remember(book.id) { mutableStateOf(false) }
    var pageFrameMode by remember(book.id) {
        mutableIntStateOf(prefs.getInt("pageFrameMode", 0).coerceIn(0, 2))
    }
    var bookmarkCompanion by remember(book.id) {
        mutableStateOf(prefs.getBoolean("bookmarkCompanion", true))
    }
    var lastActivityElapsedMs by remember(book.id) {
        mutableLongStateOf(android.os.SystemClock.elapsedRealtime())
    }
    var companionSleeping by remember(book.id) { mutableStateOf(false) }
    var companionSparkleUntilMs by remember(book.id) { mutableLongStateOf(0L) }
    var companionSparkling by remember(book.id) { mutableStateOf(false) }
    var companionReactionKey by remember(book.id) { mutableIntStateOf(0) }
    var companionLevelVersion by remember(book.id) { mutableIntStateOf(0) }
    var ambientPreset by remember(book.id) {
        mutableStateOf(AmbientSoundscapePlayer.currentPreset(context))
    }
    var ambientVolume by remember(book.id) {
        mutableFloatStateOf(AmbientSoundscapePlayer.currentVolume(context))
    }
    var ambientActive by remember(book.id) {
        mutableStateOf(AmbientSoundscapePlayer.isPlaying())
    }
    var showDictionary by remember(book.id) { mutableStateOf(false) }
    var dictionaryWord by remember(book.id) { mutableStateOf("") }
    var dictionaryDefinition by remember(book.id) { mutableStateOf("") }
    var dictionaryFlashcardSaved by remember(book.id) { mutableStateOf(false) }
    var selectionSnippet by remember(book.id) { mutableStateOf("") }
    var flashcardCount by remember(book.id) { mutableIntStateOf(db.flashcardCount()) }
    var showFlashcardQuiz by remember(book.id) { mutableStateOf(false) }
    var quizCards by remember(book.id) { mutableStateOf<List<VocabFlashcard>>(emptyList()) }
    var quizIndex by remember(book.id) { mutableIntStateOf(0) }
    var quizShowAnswer by remember(book.id) { mutableStateOf(false) }
    var quizReviewedCount by remember(book.id) { mutableIntStateOf(0) }
    var focusTimerMinutes by remember(book.id) { mutableIntStateOf(25) }
    var focusTimerRunning by remember(book.id) { mutableStateOf(false) }
    var focusSecondsRemaining by remember(book.id) { mutableIntStateOf(0) }
    var showFocusTimerDialog by remember(book.id) { mutableStateOf(false) }
    var activeExpedition by remember(book.id) { mutableStateOf<ActiveExpedition?>(null) }
    var pendingExpeditionLoot by remember(book.id) { mutableStateOf<ExpeditionLoot?>(null) }
    var showExpeditionPicker by remember(book.id) { mutableStateOf(false) }
    var showVocabGrimoire by remember(book.id) { mutableStateOf(false) }
    var pendingReaderAnkiTsv by remember(book.id) { mutableStateOf("") }
    var activeSleepTimer by remember(book.id) { mutableStateOf<ActiveSleepTimer?>(null) }
    var showSleepTimerDialog by remember(book.id) { mutableStateOf(false) }
    var focusConfig by remember(book.id) { mutableStateOf(ReadingFocusPrefs.load(context)) }
    val latestFocusConfig by rememberUpdatedState(focusConfig)
    LaunchedEffect(book.id, focusConfig) {
        delay(250L)
        ReadingFocusPrefs.save(context, focusConfig)
    }
    DisposableEffect(book.id) {
        onDispose {
            ReadingFocusPrefs.save(context, latestFocusConfig)
        }
    }
    var showFocusToolsDialog by remember(book.id) { mutableStateOf(false) }
    var showDramatisDialog by remember(book.id) { mutableStateOf(false) }
    var dramatisPrefillName by remember(book.id) { mutableStateOf("") }
    var localRpgBanner by remember(book.id) { mutableStateOf("") }
    var notesExportFeedback by remember(book.id) { mutableStateOf("") }
    val exportAnkiTsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/tab-separated-values")
    ) { uri ->
        val tsv = pendingReaderAnkiTsv
        pendingReaderAnkiTsv = ""
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(tsv.toByteArray(Charsets.UTF_8))
                        } ?: error("Nie można zapisać pliku")
                    }.isSuccess
                }
                localRpgBanner = if (ok) {
                    "Wyeksportowano talię Anki (.tsv)."
                } else {
                    "Nie udało się zapisać pliku Anki TSV."
                }
            }
        }
    }
    val exportNotesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            val md = ReaderNotesExporter.exportToMarkdown(book.title, book.author, notes)
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(md.toByteArray(Charsets.UTF_8))
                }
            }.isSuccess
            notesExportFeedback = if (ok) "Wyeksportowano notatki (.md)" else "Nie udało się zapisać pliku"
        }
    }
    var showToc by remember { mutableStateOf(false) }
    var bookmarks by remember { mutableStateOf(db.bookmarks(book.id)) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pendingReadingJump by remember(book.id) { mutableStateOf<ReaderJump?>(null) }
    val archive = remember(book.id) { if (book.format == "epub") runCatching { EpubArchive(File(book.filePath)) }.getOrNull() else null }
    DisposableEffect(archive) { onDispose { archive?.close() } }
    val cbzArchive = remember(book.id) { if (book.format == "cbz") runCatching { CbzArchive(File(book.filePath)) }.getOrNull() else null }
    DisposableEffect(cbzArchive) { onDispose { cbzArchive?.close() } }
    val pdfCount = remember(book.id) { if (book.format == "pdf") pdfPages(File(book.filePath)) else 0 }
    val displayedPdfPage = PdfSpread.start(pdfPage, pdfCount, pdfColumns == 2)
    val cbzCount = cbzArchive?.pageCount ?: 0
    var cbzPage by remember(book.id) { mutableIntStateOf(book.pdfPage.coerceIn(0, (cbzCount - 1).coerceAtLeast(0))) }
    var showCbzJump by remember(book.id) { mutableStateOf(false) }
    var cbzSpread by remember(book.id) { mutableStateOf(prefs.getBoolean("cbzSpread", true)) }
    var mangaRtl by remember(book.id) {
        mutableStateOf(prefs.getBoolean("${book.id}.mangaRtl", prefs.getBoolean("mangaRtl", false)))
    }
    var cbzAutoCrop by remember(book.id) {
        mutableStateOf(prefs.getBoolean("${book.id}.cbzAutoCrop", prefs.getBoolean("cbzAutoCrop", false)))
    }
    val cbzColumns = PageLayout.spreadColumns(availableWidthDp, cbzSpread)
    val displayedCbzPage = PdfSpread.start(cbzPage, cbzCount, cbzColumns == 2)
    LaunchedEffect(localRpgBanner) {
        if (localRpgBanner.isNotBlank()) {
            delay(4500L)
            localRpgBanner = ""
        }
    }
    LaunchedEffect(focusTimerRunning) {
        while (focusTimerRunning && focusSecondsRemaining > 0) {
            delay(1000L)
            if (focusTimerRunning) {
                focusSecondsRemaining = (focusSecondsRemaining - 1).coerceAtLeast(0)
            }
        }
        if (focusTimerRunning && focusSecondsRemaining == 0) {
            focusTimerRunning = false
            onFocusSessionCompleted(focusTimerMinutes)
            if (liveRpgBanner.isBlank()) {
                val xpPreview = ((focusTimerMinutes * 1.5) + 0.5).toInt()
                localRpgBanner = "✦ Sesja skupienia ${focusTimerMinutes} min ukończona! +$xpPreview min XP"
            }
        }
    }
    val completedChapters = remember(book.id) { mutableSetOf<Int>() }
    fun noteReaderActivity() {
        lastActivityElapsedMs = android.os.SystemClock.elapsedRealtime()
        companionSleeping = false
    }
    val currentRewardLevel = remember(book.id, chapter, companionLevelVersion) {
        val effective = ReadingRewards.totalEffectiveSeconds(context) { db.readingTimeSeconds() }
        ReadingRewards.progress(effective).level
    }
    val activePet = remember(currentRewardLevel) {
        ReadingRewards.petForLevel(ReadingRewards.selectedPet(context, currentRewardLevel))
    }
    fun completeExpedition(current: ActiveExpedition) {
        val stageBonusPercent = if (
            CompanionEvolution.stateFor(context, activePet.unlockLevel).unlockedStage.stage >= 2
        ) 10 else 0
        val loot = ReadingExpeditionStore.recordCompletion(
            context = context,
            preset = current.preset,
            elapsedSeconds = current.elapsedSeconds,
            stageBonusPercent = stageBonusPercent
        )
        ReadingGame.awardBonusSparks(context, loot.sparks)
        CompanionEvolution.awardBondXp(context, activePet.unlockLevel, loot.bondXp)
        ReadingGame.recordBossReadingProgress(context, loot.bossDamage)
        PixelSfxEngine.play(context, SfxTone.CHEST_OPEN)
        companionLevelVersion++
        activeExpedition = null
        pendingExpeditionLoot = loot
    }
    LaunchedEffect(book.id, bookmarkCompanion) {
        if (!bookmarkCompanion) {
            companionSleeping = false
            return@LaunchedEffect
        }
        while (bookmarkCompanion) {
            val now = android.os.SystemClock.elapsedRealtime()
            companionSleeping = (now - lastActivityElapsedMs) > 45_000L
            companionSparkling = now < companionSparkleUntilMs
            delay(1000L)
        }
    }
    val chapterFootnotes by produceState<List<EpubFootnote>>(
        initialValue = emptyList(),
        archive,
        chapter
    ) {
        value = if (archive == null) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                runCatching { EpubFootnoteExtractor.extractFootnotes(archive.rawChapter(chapter)) }
                    .getOrDefault(emptyList())
            }
        }
    }
    val chapterWords = remember(archive) { archive?.chapterWordCounts.orEmpty() }
    LaunchedEffect(archive, chapter) {
        val source = archive ?: return@LaunchedEffect
        withContext(Dispatchers.IO) { source.prefetchNearby(chapter) }
    }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var speaking by remember { mutableStateOf(false) }
    var ttsSpeed by remember(book.id) {
        mutableFloatStateOf(prefs.getFloat("ttsSpeed", 1f).coerceIn(.6f, 1.8f))
    }
    LaunchedEffect(speaking) {
        AmbientSoundscapePlayer.setDucking(speaking)
    }
    DisposableEffect(book.id) {
        onDispose {
            AmbientSoundscapePlayer.setDucking(false)
        }
    }
    DisposableEffect(book.id) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                // Android chooses an installed voice appropriate for the system language.
            }
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId?.endsWith("-final") == true) {
                    Handler(Looper.getMainLooper()).post { speaking = false }
                }
            }
            @Suppress("OVERRIDE_DEPRECATION")
            override fun onError(utteranceId: String?) {
                Handler(Looper.getMainLooper()).post { speaking = false }
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                Handler(Looper.getMainLooper()).post { speaking = false }
            }
        })
        tts = engine
        onDispose {
            engine.stop()
            engine.shutdown()
            tts = null
            AmbientSoundscapePlayer.setDucking(false)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var paused by remember(book.id) {
        mutableStateOf(!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    val foregroundReading = remember(book.id) { ForegroundReadingSession() }
    val isExpeditionRunning = activeExpedition != null
    LaunchedEffect(isExpeditionRunning, paused) {
        if (!isExpeditionRunning || paused) return@LaunchedEffect
        while (!paused) {
            activeExpedition ?: break
            delay(1000L)
            if (paused) break
            val latest = activeExpedition ?: break
            val updated = latest.copy(elapsedSeconds = latest.elapsedSeconds + 1)
            if (updated.preset != ExpeditionPreset.UNTIL_CHAPTER &&
                updated.isReadyToClaim(chapterCompleted = false)
            ) {
                completeExpedition(updated)
                break
            } else {
                activeExpedition = updated
            }
        }
    }
    DisposableEffect(book.id, lifecycleOwner) {
        val lifecycle = lifecycleOwner.lifecycle
        fun recordForegroundInterval() {
            val seconds = foregroundReading.stop(android.os.SystemClock.elapsedRealtime())
            if (seconds >= 5) {
                db.logReadingSession(book.id, seconds)
                onReadingLogged(seconds)
                LibrariumWidgets.refreshAll(context)
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    paused = false
                    foregroundReading.start(android.os.SystemClock.elapsedRealtime())
                    webView?.onResume()
                    if (ambientActive && ambientPreset != AmbientSoundPreset.OFF && ambientVolume > 0f) {
                        AmbientSoundscapePlayer.start(context, ambientPreset, ambientVolume)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    paused = true
                    recordForegroundInterval()
                    webView?.onPause()
                    AmbientSoundscapePlayer.stop()
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            paused = false
            foregroundReading.start(android.os.SystemClock.elapsedRealtime())
        }
        onDispose {
            recordForegroundInterval()
            AmbientSoundscapePlayer.stop()
            lifecycle.removeObserver(observer)
        }
    }

    val customPalette = ReadingPalettes.custom(
        prefs.getInt("customBg", 0xFFFCFBF7.toInt()),
        prefs.getInt("customInk", 0xFF242A26.toInt()),
        prefs.getInt("customAccent", 0xFF88693C.toInt())
    )
    val palette = if (mode == 6) customPalette else ReadingPalettes.byId(mode)
    val background = Color(palette.background)
    val foreground = Color(palette.foreground)
    val readerAccent = Color(palette.accent)
    // Hide system bars in the distraction-free reading mode, restore upon exit.
    val activity = context as? Activity
    val originalBrightness = remember(activity) { activity?.window?.attributes?.screenBrightness ?: -1f }
    LaunchedEffect(brightnessPercent, activity) {
        activity?.window?.let { window ->
            window.attributes = window.attributes.apply {
                screenBrightness = if (brightnessPercent < 0f) originalBrightness
                    else (brightnessPercent / 100f).coerceIn(0.05f, 1f)
            }
        }
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { window ->
                window.attributes = window.attributes.apply { screenBrightness = originalBrightness }
            }
        }
    }
    DisposableEffect(focusMode, activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (focusMode) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else controller?.show(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    fun persistFraction() {
        prefs.edit {
            putFloat("fraction_${book.id}", chapterFraction)
            putInt("fraction_chapter_${book.id}", chapter)
        }
    }
    fun captureAnchor() {
        if (book.format != "epub") return
        val expectedChapter = chapter
        webView?.evaluateJavascript(EpubAnchors.captureScript()) { raw ->
            if (expectedChapter == chapter) {
                EpubAnchors.parseJavascriptResult(raw, expectedChapter)?.let { anchor ->
                    prefs.edit { putString("anchor_" + book.id, anchor.encode()) }
                }
            }
        }
    }
    fun save() {
        when (book.format) {
            "epub" -> {
                captureAnchor()
                if (pageMode) prefs.edit { putInt("page_${book.id}", pageIndex) }
                persistFraction()
                db.updateEpubPosition(book.id, chapter, if (pageMode) scroll else webView?.scrollY ?: scroll)
            }
            "cbz" -> db.updatePdfPage(book.id, cbzPage)
            else -> db.updatePdfPage(book.id, pdfPage)
        }
        LibrariumWidgets.refreshAll(context)
    }
    fun expireSleepTimer() {
        tts?.stop()
        speaking = false
        AmbientSoundscapePlayer.stop()
        AmbientSoundscapePlayer.setDucking(false)
        ambientActive = false
        activeSleepTimer = null
        save()
        localRpgBanner = "⏱ Timer snu wyciszył lektora i dźwięk tła."
    }
    fun markChapterCompleted(doneChapter: Int) {
        if (completedChapters.add(doneChapter)) {
            companionLevelVersion++
            companionSparkleUntilMs = android.os.SystemClock.elapsedRealtime() + 4500L
            companionSparkling = true
            companionReactionKey++
            companionSleeping = false
            PixelSfxEngine.play(context, SfxTone.CHAPTER_DONE)
            onChapterCompleted()
            val currentExpedition = activeExpedition
            if (currentExpedition != null && currentExpedition.preset == ExpeditionPreset.UNTIL_CHAPTER) {
                completeExpedition(currentExpedition)
            }
            val currentTimer = activeSleepTimer
            if (currentTimer != null && currentTimer.isExpired(chapterCompleted = true)) {
                expireSleepTimer()
            }
        }
    }
    val activeSleepTimerPreset = activeSleepTimer?.preset
    LaunchedEffect(book.id, activeSleepTimerPreset) {
        if (activeSleepTimerPreset == null ||
            activeSleepTimerPreset == SleepTimerPreset.OFF ||
            activeSleepTimerPreset == SleepTimerPreset.END_OF_CHAPTER
        ) {
            return@LaunchedEffect
        }
        while (true) {
            delay(1000L)
            val current = activeSleepTimer ?: break
            if (current.preset == SleepTimerPreset.OFF || current.preset == SleepTimerPreset.END_OF_CHAPTER) {
                break
            }
            val next = current.tick()
            if (next.isExpired(chapterCompleted = false)) {
                expireSleepTimer()
                break
            } else {
                activeSleepTimer = next
            }
        }
    }
    // Android system back closes active overlays/dialogs before saving position and leaving the reader.
    BackHandler {
        when {
            selectionSnippet.isNotBlank() -> selectionSnippet = ""
            showVocabGrimoire -> {
                showVocabGrimoire = false
                flashcardCount = db.flashcardCount()
            }
            showSleepTimerDialog -> showSleepTimerDialog = false
            showFlashcardQuiz -> showFlashcardQuiz = false
            showDictionary -> showDictionary = false
            showDramatisDialog -> {
                showDramatisDialog = false
                dramatisPrefillName = ""
            }
            showExpeditionPicker -> showExpeditionPicker = false
            showFocusToolsDialog -> showFocusToolsDialog = false
            showFocusTimerDialog -> showFocusTimerDialog = false
            showNoteEditor -> showNoteEditor = false
            showFootnote -> showFootnote = false
            showAppearance -> showAppearance = false
            showSearch -> showSearch = false
            showBookmarks -> showBookmarks = false
            showNotes -> showNotes = false
            showToc -> showToc = false
            showPdfThumbnails -> showPdfThumbnails = false
            showPdfJump -> showPdfJump = false
            showPdfCrop -> showPdfCrop = false
            showPdfOcr -> showPdfOcr = false
            showCbzJump -> showCbzJump = false
            focusMode -> focusMode = false
            else -> {
                tts?.stop()
                speaking = false
                AmbientSoundscapePlayer.setDucking(false)
                save()
                onClose()
            }
        }
    }
    fun finishBookNow() {
        noteReaderActivity()
        tts?.stop()
        speaking = false
        AmbientSoundscapePlayer.setDucking(false)
        save()
        PixelSfxEngine.play(context, SfxTone.BOOK_VICTORY)
        onBookFinished()
    }
    fun changeChapter(newChapter: Int, position: Int = 0, lastPage: Boolean = false) {
        if (chapter == newChapter) return
        noteReaderActivity()
        tts?.stop()
        speaking = false
        AmbientSoundscapePlayer.setDucking(false)
        save()
        chapter = newChapter; restoreScroll = position; scroll = position
        pageIndex = 0; pageCount = 1; jumpToEnd = lastPage; animatedTarget = -1
        chapterFraction = if (lastPage) 1f else 0f
        persistFraction()
        prefs.edit { putInt("page_${book.id}", 0) }
        db.updateEpubPosition(book.id, chapter, position)
        LibrariumWidgets.refreshAll(context)
    }
    /**
     * Search results and bookmarks target a location in the destination chapter,
     * not an outdated page number from the previously displayed XHTML document.
     */
    fun navigateToJump(jump: ReaderJump, reloadLayout: Boolean = false) {
        val epub = archive ?: return
        if (jump.chapter !in epub.chapters.indices) return
        val chapterChanged = chapter != jump.chapter
        if (chapterChanged) changeChapter(jump.chapter)
        if (chapterChanged || reloadLayout) {
            pendingReadingJump = jump
            chapterFraction = jump.fraction ?: 0f
            persistFraction()
            return
        }
        chapterFraction = jump.fraction ?: 0f
        persistFraction()
        if (pageMode) {
            val target = jump.pageIndex(pageCount)
            pageIndex = target
            prefs.edit { putInt("page_${book.id}", target) }
            webView?.evaluateJavascript("window.scrollTo($target * window.innerWidth,0);", null)
        } else if (jump.scrollY != null) {
            webView?.scrollTo(0, jump.scrollY)
        } else {
            val target = chapterFraction
            webView?.evaluateJavascript(
                "(function(){var d=document.scrollingElement||document.documentElement;" +
                    "window.scrollTo(0,Math.round($target*Math.max(0,d.scrollHeight-window.innerHeight)));})()",
                null
            )
        }
        jump.highlightQuery?.let { webView?.findAllAsync(it) }
        webView?.postDelayed({ captureAnchor() }, 260L)
    }

    fun turnPage(direction: Int) {
        val epub = archive ?: return
        noteReaderActivity()
        if (pageMode) {
            val target = pageIndex + direction
            if (target in 0 until pageCount) {
                pageIndex = target
                chapterFraction = ReadingPosition.fraction(target, pageCount)
                persistFraction()
                prefs.edit { putInt("page_${book.id}", target) }
                val effectiveAnimation = if (reducedMotion) 0 else turnAnimation
                animatedTarget = if (effectiveAnimation == 0) -1 else target
                webView?.evaluateJavascript(
                    PageTurnScript.build(target, effectiveAnimation, turnDuration.roundToInt(), direction),
                    null
                )
                webView?.postDelayed({
                    if (animatedTarget == target) animatedTarget = -1
                    if (pageIndex == target) captureAnchor()
                }, if (effectiveAnimation == 0) 110L else turnDuration.toLong() + 120L)
                if (direction > 0 && chapter == epub.chapters.lastIndex && target == pageCount - 1) {
                    markChapterCompleted(chapter)
                }
            } else if (direction > 0 && chapter < epub.chapters.lastIndex) {
                markChapterCompleted(chapter)
                changeChapter(chapter + 1)
            } else if (direction < 0 && chapter > 0) {
                changeChapter(chapter - 1, lastPage = true)
            }
        } else if (direction > 0 && chapter < epub.chapters.lastIndex) {
            markChapterCompleted(chapter)
            changeChapter(chapter + 1)
        } else if (direction < 0 && chapter > 0) {
            changeChapter(chapter - 1)
        }
    }
    fun seekWholeBook(destination: Float) {
        noteReaderActivity()
        if (book.format == "pdf") {
            if (pdfCount <= 0) return
            val fraction = destination.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
            val next = (fraction * (pdfCount - 1).coerceAtLeast(0)).roundToInt()
            pdfPage = PdfSpread.start(next, pdfCount, pdfColumns == 2)
            db.updatePdfPage(book.id, pdfPage)
            LibrariumWidgets.refreshAll(context)
            return
        }
        if (book.format == "cbz") {
            if (cbzCount <= 0) return
            val fraction = destination.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
            val next = (fraction * (cbzCount - 1).coerceAtLeast(0)).roundToInt()
            cbzPage = PdfSpread.start(next, cbzCount, cbzColumns == 2)
            db.updatePdfPage(book.id, cbzPage)
            LibrariumWidgets.refreshAll(context)
            return
        }
        val epub = archive ?: return
        if (epub.chapters.isEmpty()) return
        val location = ReadingTimelinePosition.seek(destination, chapterWords)
        val nextChapter = location.chapter.coerceIn(0, epub.chapters.lastIndex)
        // An old text anchor must not override the explicitly selected position.
        prefs.edit { remove("anchor_" + book.id) }
        val sameChapter = nextChapter == chapter
        if (!sameChapter) changeChapter(nextChapter)
        chapterFraction = location.fraction
        persistFraction()
        if (sameChapter) {
            if (pageMode) {
                pageIndex = ReadingPosition.page(chapterFraction, pageCount)
                prefs.edit { putInt("page_" + book.id, pageIndex) }
                webView?.evaluateJavascript("window.scrollTo(" + pageIndex + " * window.innerWidth, 0);", null)
            } else {
                val part = chapterFraction
                webView?.evaluateJavascript(
                    "(function(){var d=document.scrollingElement||document.documentElement;" +
                        "window.scrollTo(0,Math.round(" + part +
                        "*Math.max(0,d.scrollHeight-window.innerHeight)));})()", null)
            }
            webView?.postDelayed({ captureAnchor() }, 180)
        }
    }

    fun readAloud() {
        val source = archive ?: return
        if (speaking) {
            tts?.stop()
            speaking = false
            AmbientSoundscapePlayer.setDucking(false)
            return
        }
        tts?.setSpeechRate(ttsSpeed)
        try {
            val html = String(source.readEntry(source.chapters[chapter]))
            val plain = Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT).toString()
            val chunks = SpeechChunks.fromText(plain,
                (TextToSpeech.getMaxSpeechInputLength() - 128).coerceAtMost(3000))
            if (chunks.isEmpty()) return
            chunks.forEachIndexed { index, text ->
                val id = "librarium-${book.id}-$index" + if (index == chunks.lastIndex) "-final" else ""
                tts?.speak(text, if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
            }
            speaking = true
        } catch (_: Exception) { speaking = false }
    }

    fun addCurrentBookmark() {
        noteReaderActivity()
        val place = if (pageMode) -(pageIndex + 1) else (webView?.scrollY ?: scroll)
        val label = if (pageMode)
            "Rozdział " + (chapter + 1) + ", strona " + (pageIndex + 1)
        else "Rozdział " + (chapter + 1)
        db.addBookmark(book.id, chapter, place, label,
            if (pageMode) ReadingPosition.fraction(pageIndex, pageCount) else chapterFraction)
        bookmarks = db.bookmarks(book.id)
    }

    fun requestPdfOcr() {
        if (pdfOcrBusy) return
        pdfOcrBusy = true
        scope.launch {
            try {
                pdfOcrText = PdfTextTools.recognizeLatinPage(File(book.filePath), displayedPdfPage)
                if (pdfOcrText.isBlank()) pdfOcrText =
                    "Na tej stronie nie znaleziono rozpoznawalnego tekstu."
                showPdfOcr = true
            } catch (e: Exception) {
                pdfOcrText = "OCR nie powiodło się: " + (e.message ?: "błąd modelu")
                showPdfOcr = true
            } finally {
                pdfOcrBusy = false
            }
        }
    }

    fun togglePdfSpread() {
        pdfSpread = !pdfSpread
        if (pdfSpread) pdfPage = PdfSpread.start(pdfPage, pdfCount, true)
        prefs.edit { putBoolean("pdfSpread", pdfSpread) }
    }

    fun turnPdf(direction: Int) {
        if (pdfCount <= 0) return
        noteReaderActivity()
        val twoUp = pdfColumns == 2
        val target = if (direction > 0) {
            PdfSpread.next(pdfPage, pdfCount, twoUp)
        } else {
            PdfSpread.previous(pdfPage, pdfCount, twoUp)
        }
        if (target != pdfPage) {
            pdfPage = target
            db.updatePdfPage(book.id, target)
            LibrariumWidgets.refreshAll(context)
        }
    }

    fun toggleCbzSpread() {
        cbzSpread = !cbzSpread
        if (cbzSpread) cbzPage = PdfSpread.start(cbzPage, cbzCount, true)
        prefs.edit { putBoolean("cbzSpread", cbzSpread) }
    }

    fun turnCbz(direction: Int) {
        if (cbzCount <= 0) return
        noteReaderActivity()
        val twoUp = cbzColumns == 2
        val target = if (direction > 0) {
            PdfSpread.next(cbzPage, cbzCount, twoUp)
        } else {
            PdfSpread.previous(cbzPage, cbzCount, twoUp)
        }
        if (target != cbzPage) {
            cbzPage = target
            db.updatePdfPage(book.id, target)
            LibrariumWidgets.refreshAll(context)
        }
    }

    fun turnActiveBookPage(direction: Int) {
        noteReaderActivity()
        when (book.format) {
            "epub" -> turnPage(direction)
            "pdf" -> turnPdf(direction)
            "cbz" -> turnCbz(direction)
        }
    }

    fun executeTapAction(action: TapAction, isMangaRtl: Boolean = false) {
        noteReaderActivity()
        when (action) {
            TapAction.PREV_PAGE -> turnActiveBookPage(if (isMangaRtl) 1 else -1)
            TapAction.NEXT_PAGE -> turnActiveBookPage(if (isMangaRtl) -1 else 1)
            TapAction.TOGGLE_MENU -> focusMode = !focusMode
            TapAction.BOOKMARK -> addCurrentBookmark()
            TapAction.NONE -> Unit
        }
    }

    fun openInlineDictionary(rawWord: String) {
        noteReaderActivity()
        val clean = rawWord.trim { !it.isLetter() && !it.isDigit() }.take(120)
        dictionaryWord = clean
        dictionaryDefinition = if (clean.isNotEmpty()) {
            ReadingGame.recordDictionaryLookup(context)
            db.lookupDictionaryWithBuiltin(clean).orEmpty()
        } else {
            ""
        }
        dictionaryFlashcardSaved = false
        showDictionary = true
    }

    fun startFlashcardQuiz() {
        val cards = db.flashcards().take(5)
        quizCards = cards
        quizIndex = 0
        quizShowAnswer = false
        quizReviewedCount = 0
        showFlashcardQuiz = true
    }

    fun selectAmbientPreset(next: AmbientSoundPreset) {
        noteReaderActivity()
        ambientPreset = next
        if (next == AmbientSoundPreset.OFF) {
            AmbientSoundscapePlayer.start(context, AmbientSoundPreset.OFF, ambientVolume)
            ambientActive = false
        } else {
            val vol = if (ambientVolume <= 0.02f) 0.45f else ambientVolume
            ambientVolume = vol
            AmbientSoundscapePlayer.start(context, next, vol)
            ambientActive = true
        }
    }

    fun updateAmbientVolume(nextVol: Float) {
        val clamped = nextVol.coerceIn(0f, 1f)
        ambientVolume = clamped
        if (ambientPreset != AmbientSoundPreset.OFF && clamped > 0f && !AmbientSoundscapePlayer.isPlaying()) {
            AmbientSoundscapePlayer.start(context, ambientPreset, clamped)
            ambientActive = true
        } else {
            AmbientSoundscapePlayer.setVolume(context, clamped)
            ambientActive = clamped > 0f && ambientPreset != AmbientSoundPreset.OFF
        }
    }

    val effectiveBanner = buildString {
        if (focusTimerRunning) {
            val mins = focusSecondsRemaining / 60
            val secs = focusSecondsRemaining % 60
            append("⏱ Skupienie: %02d:%02d".format(mins, secs))
        }
        val extra = liveRpgBanner.ifBlank { localRpgBanner }
        if (extra.isNotBlank()) {
            if (isNotEmpty()) append("  ·  ")
            append(extra)
        }
    }

    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent { keyEvent ->
            if (volumeKeysTurnPages && keyEvent.type == KeyEventType.KeyDown) {
                when (keyEvent.key) {
                    Key.VolumeUp -> { turnActiveBookPage(-1); true }
                    Key.VolumeDown -> { turnActiveBookPage(1); true }
                    else -> false
                }
            } else false
        }
    ) {
    Column(Modifier.fillMaxSize().background(background)) {
        if (effectiveBanner.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelIcon16(
                        kind = if (focusTimerRunning) PixelIconKind.HOURGLASS else PixelIconKind.SPARK,
                        tint = MaterialTheme.colorScheme.primary,
                        secondaryTint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = effectiveBanner,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(MaterialTheme.colorScheme.outline)
                )
            }
        }
        if (!focusMode) {
            ReaderTopBar(
                bookTitle = book.title,
                bookFormat = book.format,
                availableWidthDp = availableWidthDp,
                speaking = speaking,
                ambientActive = ambientActive,
                ambientPreset = ambientPreset,
                focusTimerRunning = focusTimerRunning,
                pdfOcrBusy = pdfOcrBusy,
                pdfSpread = pdfSpread,
                mangaRtl = mangaRtl,
                cbzAutoCrop = cbzAutoCrop,
                cbzSpread = cbzSpread,
                bookmarkCompanion = bookmarkCompanion,
                focusConfig = focusConfig,
                showTimeline = showTimeline,
                expeditionActive = activeExpedition != null,
                flashcardCount = flashcardCount,
                showReaderMenu = showReaderMenu,
                onAction = { action ->
                    when (action) {
                        is ReaderTopBarAction.SetMenu -> showReaderMenu = action.open
                        ReaderTopBarAction.Close -> {
                            tts?.stop()
                            speaking = false
                            AmbientSoundscapePlayer.setDucking(false)
                            save()
                            onClose()
                        }
                        ReaderTopBarAction.ReadAloud -> readAloud()
                        ReaderTopBarAction.AddBookmark -> addCurrentBookmark()
                        ReaderTopBarAction.ShowSearch -> showSearch = true
                        ReaderTopBarAction.ShowToc -> showToc = true
                        ReaderTopBarAction.ShowNotes -> showNotes = true
                        ReaderTopBarAction.ShowBookmarks -> showBookmarks = true
                        ReaderTopBarAction.OpenDictionary -> openInlineDictionary(selectionSnippet)
                        ReaderTopBarAction.ShowFocusTimer -> showFocusTimerDialog = true
                        ReaderTopBarAction.ShowAppearance -> showAppearance = true
                        ReaderTopBarAction.ShowPdfThumbnails -> showPdfThumbnails = true
                        ReaderTopBarAction.ShowPdfCrop -> showPdfCrop = true
                        ReaderTopBarAction.RequestPdfOcr -> requestPdfOcr()
                        ReaderTopBarAction.ShowPdfJump -> showPdfJump = true
                        ReaderTopBarAction.TogglePdfSpread -> togglePdfSpread()
                        ReaderTopBarAction.ToggleMangaRtl -> {
                            mangaRtl = !mangaRtl
                            prefs.edit { putBoolean("${book.id}.mangaRtl", mangaRtl) }
                        }
                        ReaderTopBarAction.ToggleCbzAutoCrop -> {
                            cbzAutoCrop = !cbzAutoCrop
                            prefs.edit { putBoolean("${book.id}.cbzAutoCrop", cbzAutoCrop) }
                        }
                        ReaderTopBarAction.ShowCbzJump -> showCbzJump = true
                        ReaderTopBarAction.ToggleCbzSpread -> toggleCbzSpread()
                        ReaderTopBarAction.ToggleBookmarkCompanion -> {
                            bookmarkCompanion = !bookmarkCompanion
                            prefs.edit { putBoolean("bookmarkCompanion", bookmarkCompanion) }
                        }
                        ReaderTopBarAction.ShowFocusTools -> showFocusToolsDialog = true
                        ReaderTopBarAction.ShowDramatis -> {
                            dramatisPrefillName = ""
                            showDramatisDialog = true
                        }
                        ReaderTopBarAction.ShowExpeditionPicker -> showExpeditionPicker = true
                        ReaderTopBarAction.ToggleTimeline -> {
                            showTimeline = !showTimeline
                            prefs.edit { putBoolean("timeline", showTimeline) }
                        }
                        ReaderTopBarAction.EnterFocusMode -> focusMode = true
                    }
                }
            )
        }
        if (focusMode) Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End
        ) {
            PixelRpgButton(
                text = "Pokaż menu",
                icon = PixelIconKind.SETTINGS,
                primary = false,
                onClick = { focusMode = false }
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ReaderBookViewport(
                book = book,
                db = db,
                prefs = prefs,
                archive = archive,
                cbzArchive = cbzArchive,
                chapter = chapter,
                fontSize = fontSize,
                mode = mode,
                restoreScroll = restoreScroll,
                textWidth = textWidth,
                innerPadding = innerPadding,
                lineHeight = lineHeight,
                fontChoice = fontChoice,
                pageMode = pageMode,
                columnCount = columnCount,
                availableWidthDp = availableWidthDp,
                palette = palette,
                activeCustomFontFile = activeCustomFontFile,
                focusConfig = focusConfig,
                volumeKeysTurnPages = volumeKeysTurnPages,
                tapZonePercent = tapZonePercent,
                chapterFootnotes = chapterFootnotes,
                animatedTarget = animatedTarget,
                chapterFraction = chapterFraction,
                pageIndex = pageIndex,
                pageCount = pageCount,
                jumpToEnd = jumpToEnd,
                pendingReadingJump = pendingReadingJump,
                pdfCount = pdfCount,
                pdfColumns = pdfColumns,
                pdfPage = pdfPage,
                pdfCrop = pdfCrop,
                cbzCount = cbzCount,
                cbzColumns = cbzColumns,
                cbzPage = cbzPage,
                cbzAutoCrop = cbzAutoCrop,
                mangaRtl = mangaRtl,
                background = background,
                foreground = foreground,
                onTurnPdf = ::turnPdf,
                onTurnCbz = ::turnCbz,
                onExecuteTapAction = { action, rtl -> executeTapAction(action, isMangaRtl = rtl) },
                onEvent = { event ->
                    when (event) {
                        ReaderViewportEvent.ResetChapter -> chapter = 0
                        is ReaderViewportEvent.WebViewChanged -> webView = event.view
                        ReaderViewportEvent.NoteActivity -> noteReaderActivity()
                        is ReaderViewportEvent.TurnEpubPage -> turnPage(event.direction)
                        is ReaderViewportEvent.ExecuteEpubTapAction -> executeTapAction(event.action)
                        is ReaderViewportEvent.ScrollChanged -> scroll = event.newY
                        is ReaderViewportEvent.PageChanged -> {
                            pageIndex = event.newPage
                            chapterFraction = event.fraction
                            persistFraction()
                        }
                        is ReaderViewportEvent.ChapterFractionUpdated -> {
                            chapterFraction = event.fraction
                            persistFraction()
                        }
                        ReaderViewportEvent.CaptureAnchor -> captureAnchor()
                        is ReaderViewportEvent.SearchProgress -> {
                            searchCurrent = event.current
                            searchMatches = event.total
                        }
                        is ReaderViewportEvent.OpenFootnote -> {
                            activeFootnote = event.footnote
                            footnoteText = event.footnote.text
                            showAllChapterFootnotes = false
                            showFootnote = true
                        }
                        is ReaderViewportEvent.SelectionChanged -> selectionSnippet = event.snippet
                        is ReaderViewportEvent.PageCountDetected -> pageCount = event.count
                        ReaderViewportEvent.ConsumeJumpToEnd -> jumpToEnd = false
                        ReaderViewportEvent.ConsumePendingJump -> pendingReadingJump = null
                        is ReaderViewportEvent.PageRestored -> {
                            pageIndex = event.index
                            chapterFraction = event.fraction
                            persistFraction()
                        }
                    }
                }
            )
            ReaderPageFrameOverlay(
                mode = pageFrameMode,
                accent = readerAccent,
                foreground = foreground,
                modifier = Modifier.fillMaxSize()
            )
            if (book.format == "epub" || book.format == "pdf") {
                ReadingRulerOverlay(
                    config = focusConfig,
                    onPositionChange = { nextPos ->
                        focusConfig = focusConfig.copy(rulerPositionFraction = nextPos)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (bookmarkCompanion) {
                BookmarkMiniPetRibbon(
                    pet = activePet,
                    readerLevel = currentRewardLevel,
                    sleeping = companionSleeping,
                    sparkling = companionSparkling,
                    reducedMotion = reducedMotion,
                    reactionKey = companionReactionKey,
                    accent = readerAccent,
                    background = background,
                    onTap = {
                        noteReaderActivity()
                        companionReactionKey++
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 12.dp)
                )
            }
            if (!focusMode && book.format == "epub" && chapterFootnotes.isNotEmpty() && selectionSnippet.isBlank()) {
                PixelPanelSurface(
                    onClick = {
                        noteReaderActivity()
                        activeFootnote = chapterFootnotes.firstOrNull()
                        footnoteText = activeFootnote?.text.orEmpty()
                        showAllChapterFootnotes = chapterFootnotes.size > 1
                        showFootnote = true
                    },
                    containerColor = background.copy(alpha = 0.94f),
                    borderColor = readerAccent.copy(alpha = 0.85f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PixelIcon16(
                            kind = PixelIconKind.FOOTNOTE,
                            tint = readerAccent,
                            secondaryTint = foreground,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Przypisy (${chapterFootnotes.size})",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = readerAccent
                        )
                    }
                }
            }
        }
        activeExpedition?.let { expedition ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = if (expedition.collapsed) Alignment.CenterEnd else Alignment.Center
            ) {
                ReaderExpeditionStrip(
                    expedition = expedition,
                    petName = activePet.name,
                    onToggleCollapse = {
                        activeExpedition = activeExpedition?.let { it.copy(collapsed = !it.collapsed) }
                    },
                    onOpenControls = { showExpeditionPicker = true },
                    reducedMotion = reducedMotion
                )
            }
        }
        if (speaking || activeSleepTimer != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                TtsAudiobookMiniBar(
                    speaking = speaking,
                    ttsSpeed = ttsSpeed,
                    sleepTimer = activeSleepTimer,
                    ambientPlaying = ambientActive,
                    ambientDucked = speaking && ambientActive,
                    onTogglePlayPause = { readAloud() },
                    onSpeedChange = { next ->
                        ttsSpeed = next
                        prefs.edit { putFloat("ttsSpeed", next) }
                        tts?.setSpeechRate(next)
                    },
                    onOpenSleepTimer = { showSleepTimerDialog = true },
                    onStop = {
                        tts?.stop()
                        speaking = false
                        AmbientSoundscapePlayer.setDucking(false)
                        activeSleepTimer = null
                    }
                )
            }
        }
        if (!focusMode) {
            ReaderBottomBar(
                bookFormat = book.format,
                archive = archive,
                showTimeline = showTimeline,
                chapter = chapter,
                chapterFraction = chapterFraction,
                chapterWords = chapterWords,
                pageMode = pageMode,
                pageIndex = pageIndex,
                pageCount = pageCount,
                displayedPdfPage = displayedPdfPage,
                pdfCount = pdfCount,
                pdfColumns = pdfColumns,
                displayedCbzPage = displayedCbzPage,
                cbzCount = cbzCount,
                cbzColumns = cbzColumns,
                mangaRtl = mangaRtl,
                onSeekWholeBook = { seekWholeBook(it) },
                onTurnPage = { turnPage(it) },
                onTurnPdf = { turnPdf(it) },
                onTurnCbz = { turnCbz(it) },
                onOpenPdfJump = { showPdfJump = true },
                onOpenCbzJump = { showCbzJump = true },
                onFinishEpubBook = {
                    markChapterCompleted(chapter)
                    finishBookNow()
                },
                onFinishSpreadBook = { finishBookNow() }
            )
        }
    }
    if (book.format == "epub" && selectionSnippet.isNotBlank() && !showDictionary && !showNoteEditor) {
        PixelPanelSurface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 78.dp, start = 16.dp, end = 16.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            borderColor = MaterialTheme.colorScheme.outline
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PixelRpgButton(
                    text = "Słownik: ${selectionSnippet.take(18)}",
                    icon = PixelIconKind.DICTIONARY,
                    primary = true,
                    onClick = {
                        val word = selectionSnippet.split(Regex("\\s+")).firstOrNull().orEmpty()
                        openInlineDictionary(word)
                    }
                )
                PixelRpgButton(
                    text = "Notatka",
                    icon = PixelIconKind.EDIT,
                    primary = false,
                    onClick = {
                        selectedQuote = selectionSnippet
                        noteDraft = ""
                        noteColor = "yellow"
                        editingNoteId = null
                        showNoteEditor = true
                    }
                )
                PixelRpgButton(
                    text = "+ Postać",
                    icon = PixelIconKind.PLUS,
                    primary = false,
                    onClick = {
                        dramatisPrefillName = selectionSnippet.trim().take(60)
                        showDramatisDialog = true
                    }
                )
                PixelRpgIconButton(
                    icon = PixelIconKind.CLOSE,
                    contentDescription = "Zamknij pasek zaznaczenia",
                    onClick = { selectionSnippet = "" }
                )
            }
        }
    }
    if (amberTint > 0.005f) {
        // Non-touch-blocking warm amber light filter overlay (pointer passthrough).
        Box(
            Modifier.fillMaxSize()
                .background(Color(0xFFFF9800).copy(alpha = amberTint.coerceIn(0f, 0.60f)))
        )
    }
    }

    if (showPdfThumbnails && book.format == "pdf") {
        PdfThumbnailNavigator(
            file = File(book.filePath),
            count = pdfCount, selected = displayedPdfPage,
            onSelect = { destination ->
                pdfPage = PdfSpread.start(destination, pdfCount, pdfColumns == 2)
                db.updatePdfPage(book.id, pdfPage)
                showPdfThumbnails = false
            },
            onDismiss = { showPdfThumbnails = false }
        )
    }
    if (showPdfCrop && book.format == "pdf") {
        ReaderPdfCropDialog(
            pdfCrop = pdfCrop,
            pdfCropBusy = pdfCropBusy,
            onPdfCropChange = {
                pdfCrop = it
                storeInt("pdfCrop", it.roundToInt())
            },
            onResetCrop = {
                pdfCrop = 0f
                storeInt("pdfCrop", 0)
            },
            onAutoSuggestCrop = {
                pdfCropBusy = true
                scope.launch {
                    try {
                        val suggested = withContext(Dispatchers.IO) {
                            val bitmap = PdfTextTools.render(File(book.filePath), displayedPdfPage, 950)
                            try { PdfTextTools.suggestedCrop(bitmap) }
                            finally { bitmap.recycle() }
                        }
                        pdfCrop = suggested
                        storeInt("pdfCrop", suggested.roundToInt())
                    } finally { pdfCropBusy = false }
                }
            },
            onDismiss = { showPdfCrop = false }
        )
    }

    if (showPdfOcr && book.format == "pdf") {
        ReaderPdfOcrPanel(
            displayedPdfPage = displayedPdfPage,
            pdfOcrText = pdfOcrText,
            background = background,
            foreground = foreground,
            onDismiss = { showPdfOcr = false }
        )
    }
    if (showDictionary) {
        ReaderDictionaryDialog(
            db = db,
            flashcardCount = flashcardCount,
            word = dictionaryWord,
            definition = dictionaryDefinition,
            flashcardSaved = dictionaryFlashcardSaved,
            onWordChange = { dictionaryWord = it },
            onDefinitionChange = { dictionaryDefinition = it },
            onSearch = { openInlineDictionary(dictionaryWord) },
            onOpenQuiz = {
                showDictionary = false
                startFlashcardQuiz()
            },
            onOpenGrimoire = {
                showDictionary = false
                showVocabGrimoire = true
            },
            onSaveFlashcard = {
                val def = dictionaryDefinition.ifBlank {
                    db.lookupDictionaryWithBuiltin(dictionaryWord).orEmpty()
                        .ifBlank { "Pojęcie z „${book.title}”" }
                }
                db.saveFlashcard(dictionaryWord, def, book.title)
                flashcardCount = db.flashcardCount()
                dictionaryFlashcardSaved = true
            },
            onDismiss = { showDictionary = false }
        )
    }
    if (showFlashcardQuiz) {
        ReaderFlashcardQuizDialog(
            quizCards = quizCards,
            quizIndex = quizIndex,
            quizShowAnswer = quizShowAnswer,
            quizReviewedCount = quizReviewedCount,
            onRevealAnswer = { quizShowAnswer = true },
            onReviewGrade = { currentCard, remembered ->
                db.reviewFlashcard(currentCard.id, remembered = remembered)
                quizReviewedCount++
                quizShowAnswer = false
                if (remembered && quizIndex + 1 >= quizCards.size) {
                    ReadingRewards.addBonusXpMinutes(context, 5)
                    onFlashcardQuizReward()
                    localRpgBanner = "✦ Quiz fiszek ukończony! +5 min XP"
                }
                quizIndex++
            },
            onDismiss = { showFlashcardQuiz = false }
        )
    }
    if (showSleepTimerDialog) {
        SleepTimerPickerDialog(
            activeTimer = activeSleepTimer,
            onSelectPreset = { preset ->
                activeSleepTimer = ActiveSleepTimer.fromPreset(preset)
                showSleepTimerDialog = false
            },
            onDismiss = { showSleepTimerDialog = false }
        )
    }
    if (showVocabGrimoire) {
        VocabGrimoireDialog(
            db = db,
            onExportAnkiTsv = { tsv ->
                pendingReaderAnkiTsv = tsv
                exportAnkiTsvLauncher.launch("librarium-grimuar-anki.tsv")
            },
            onAwardReviewReward = { sparks, bondXp ->
                ReadingGame.awardBonusSparks(context, sparks)
                CompanionEvolution.awardBondXp(context, activePet.unlockLevel, bondXp)
                LibrariumWidgets.refreshAll(context)
                companionLevelVersion++
                flashcardCount = db.flashcardCount()
                localRpgBanner = "✦ Grimuar Słów: +$sparks iskier · +$bondXp więzi"
            },
            onDismiss = {
                showVocabGrimoire = false
                flashcardCount = db.flashcardCount()
            }
        )
    }
    if (showExpeditionPicker) {
        ExpeditionPickerDialog(
            activeExpedition = activeExpedition,
            completedCount = ReadingExpeditionStore.completedCount(context),
            onStart = { preset ->
                ReadingExpeditionStore.saveLastPreset(context, preset)
                activeExpedition = ActiveExpedition(
                    preset = preset,
                    startedAtMs = System.currentTimeMillis(),
                    elapsedSeconds = 0,
                    collapsed = false
                )
                showExpeditionPicker = false
            },
            onCancel = {
                activeExpedition = null
                showExpeditionPicker = false
            },
            onDismiss = { showExpeditionPicker = false }
        )
    }
    pendingExpeditionLoot?.let { loot ->
        ExpeditionChestDialog(
            loot = loot,
            petName = activePet.name,
            onCollect = { pendingExpeditionLoot = null },
            reducedMotion = reducedMotion
        )
    }
    if (showFocusToolsDialog) {
        ReaderFocusToolsDialog(
            focusConfig = focusConfig,
            showBionicControls = book.format == "epub",
            onConfigChange = { next ->
                if (next.bionicStrength != focusConfig.bionicStrength) {
                    restoreScroll = webView?.scrollY ?: scroll
                }
                focusConfig = next
                ReadingFocusPrefs.save(context, next)
            },
            onDismiss = { showFocusToolsDialog = false }
        )
    }
    if (showDramatisDialog) {
        DramatisPersonaeDialog(
            db = db,
            bookId = book.id,
            bookTitle = book.title,
            currentChapter = chapter,
            onDismiss = {
                showDramatisDialog = false
                dramatisPrefillName = ""
            },
            prefillName = dramatisPrefillName
        )
    }
    if (showFocusTimerDialog) {
        ReaderFocusTimerDialog(
            focusTimerMinutes = focusTimerMinutes,
            focusTimerRunning = focusTimerRunning,
            focusSecondsRemaining = focusSecondsRemaining,
            focusConfig = focusConfig,
            showBionicControls = book.format == "epub",
            ambientPreset = ambientPreset,
            ambientActive = ambientActive,
            ambientVolume = ambientVolume,
            onSelectMinutes = { focusTimerMinutes = it },
            onStartTimer = {
                focusSecondsRemaining = focusTimerMinutes * 60
                focusTimerRunning = true
                showFocusTimerDialog = false
            },
            onStopTimer = {
                focusTimerRunning = false
                focusSecondsRemaining = 0
                showFocusTimerDialog = false
            },
            onFocusConfigChange = { next ->
                if (next.bionicStrength != focusConfig.bionicStrength) {
                    restoreScroll = webView?.scrollY ?: scroll
                }
                focusConfig = next
                ReadingFocusPrefs.save(context, next)
            },
            onSelectAmbientPreset = ::selectAmbientPreset,
            onUpdateAmbientVolume = ::updateAmbientVolume,
            onDismiss = { showFocusTimerDialog = false }
        )
    }
    if (showFootnote) {
        ReaderFootnoteDialog(
            activeFootnote = activeFootnote,
            footnoteText = footnoteText,
            chapterFootnotes = chapterFootnotes,
            showAllChapterFootnotes = showAllChapterFootnotes,
            background = background,
            foreground = foreground,
            readerAccent = readerAccent,
            onShowAll = { showAllChapterFootnotes = true },
            onDismiss = { showFootnote = false }
        )
    }
    if (showNotes && archive != null) {
        ReaderNotesSidePanel(
            book = book,
            notes = notes,
            background = background,
            foreground = foreground,
            readerAccent = readerAccent,
            activePet = activePet,
            currentSkin = currentSkin,
            notesExportFeedback = notesExportFeedback,
            onNotesExportFeedback = { notesExportFeedback = it },
            onAddNote = {
                showNotes = false
                selectedQuote = ""
                noteDraft = ""
                noteColor = "yellow"
                editingNoteId = null
                showNoteEditor = true
                webView?.evaluateJavascript("window.getSelection().toString().slice(0,2000)") { raw ->
                    selectedQuote = runCatching { org.json.JSONArray("[$raw]").optString(0) }.getOrDefault("").trim()
                }
            },
            onExportNotes = {
                val safeName = book.title.replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").trim('_').ifBlank { "notatki" }
                exportNotesLauncher.launch("${safeName}_notatki.md")
            },
            onJumpToNote = { note ->
                showNotes = false
                if (note.chapter != chapter) changeChapter(note.chapter)
                chapterFraction = note.fraction.coerceIn(0f, 1f)
                persistFraction()
                if (pageMode) {
                    pageIndex = ReadingPosition.page(chapterFraction, pageCount)
                    webView?.postDelayed({
                        webView?.evaluateJavascript("window.scrollTo($pageIndex * window.innerWidth,0)", null)
                    }, 220)
                } else {
                    val f = chapterFraction
                    webView?.postDelayed({
                        webView?.evaluateJavascript("(function(){var d=document.scrollingElement||document.documentElement;window.scrollTo(0,Math.round($f*Math.max(0,d.scrollHeight-window.innerHeight)));})()", null)
                    }, 220)
                }
            },
            onEditNote = { note ->
                showNotes = false
                editingNoteId = note.id
                selectedQuote = note.quote
                noteDraft = note.comment
                noteColor = note.highlightColor
                showNoteEditor = true
            },
            onDeleteNote = { note ->
                db.deleteReaderNote(note.id)
                notes = db.readerNotes(book.id)
                webView?.evaluateJavascript(ReadingHighlights.script(notes, chapter), null)
            },
            onDismiss = { showNotes = false }
        )
    }
    if (showNoteEditor && archive != null) {
        ReaderNoteEditorDialog(
            editing = editingNoteId != null,
            selectedQuote = selectedQuote,
            noteDraft = noteDraft,
            noteColor = noteColor,
            onNoteDraftChange = { noteDraft = it },
            onNoteColorChange = { noteColor = it },
            onSave = {
                val toUpdate = editingNoteId
                if (toUpdate == null) db.addReaderNote(
                    book.id, chapter, chapterFraction, selectedQuote, noteDraft, noteColor
                ) else {
                    db.updateReaderNote(toUpdate, book.id, noteDraft)
                    db.setNoteColor(toUpdate, book.id, noteColor)
                }
                editingNoteId = null
                notes = db.readerNotes(book.id)
                webView?.evaluateJavascript(ReadingHighlights.script(notes, chapter), null)
                showNoteEditor = false
                showNotes = true
            },
            onOpenDictionary = { word -> openInlineDictionary(word) },
            onDismiss = { showNoteEditor = false; showNotes = true }
        )
    }

    if (showPdfJump && pdfCount > 0) {
        PageJumpDialog(
            title = "Przejdź do strony PDF",
            count = pdfCount,
            currentPage = displayedPdfPage,
            onSelect = { destination ->
                pdfPage = PdfSpread.start(destination, pdfCount, pdfColumns == 2)
                db.updatePdfPage(book.id, pdfPage)
                showPdfJump = false
            },
            onDismiss = { showPdfJump = false }
        )
    }
    if (showCbzJump && cbzCount > 0) {
        PageJumpDialog(
            title = "Przejdź do strony CBZ",
            count = cbzCount,
            currentPage = displayedCbzPage,
            onSelect = { destination ->
                cbzPage = PdfSpread.start(destination, cbzCount, cbzColumns == 2)
                db.updatePdfPage(book.id, cbzPage)
                showCbzJump = false
            },
            onDismiss = { showCbzJump = false }
        )
    }
    if (showAppearance) {
        ReaderAppearanceDialog(
            values = ReaderAppearanceValues(
                fontSize = fontSize,
                textWidth = textWidth,
                innerPadding = innerPadding,
                lineHeight = lineHeight,
                mode = mode,
                fontChoice = fontChoice,
                savedPersonalProfile = savedPersonalProfile,
                pageMode = pageMode,
                adaptiveSpread = adaptiveSpread,
                requestedSpread = requestedSpread,
                columnCount = columnCount,
                availableWidthDp = availableWidthDp,
                customFontPath = customFontPath,
                brightnessPercent = brightnessPercent,
                amberTint = amberTint,
                showTimeline = showTimeline,
                tapZonePercent = tapZonePercent,
                tapZonesRevision = tapZonesRevision,
                volumeKeysTurnPages = volumeKeysTurnPages,
                reducedMotion = reducedMotion,
                ttsSpeed = ttsSpeed,
                turnAnimation = turnAnimation,
                turnDuration = turnDuration,
                pageFrameMode = pageFrameMode,
                bookmarkCompanion = bookmarkCompanion,
                focusConfig = focusConfig,
                ambientPreset = ambientPreset,
                ambientActive = ambientActive,
                ambientVolume = ambientVolume
            ),
            bookFormat = book.format,
            prefs = prefs,
            availableCustomFonts = availableCustomFonts,
            onAction = { action ->
                when (action) {
                    is ReaderAppearanceAction.ApplyPreset -> {
                        val preset = action.preset
                        fontSize = preset.fontPercent.toFloat()
                        textWidth = preset.textWidthDp.toFloat()
                        innerPadding = preset.marginDp.toFloat()
                        lineHeight = preset.lineHeightPercent / 100f
                        mode = preset.theme
                        fontChoice = preset.fontFamily
                        storeInt("font", preset.fontPercent)
                        storeInt("textWidth", preset.textWidthDp)
                        storeInt("innerPadding", preset.marginDp)
                        storeInt("lineHeight", preset.lineHeightPercent)
                        storeInt("mode", preset.theme)
                        storeInt("fontChoice", preset.fontFamily)
                    }
                    ReaderAppearanceAction.SaveProfile -> {
                        prefs.edit {
                            putInt("custom.font", fontSize.roundToInt())
                                .putInt("custom.width", textWidth.roundToInt())
                                .putInt("custom.margin", innerPadding.roundToInt())
                                .putInt("custom.line", (lineHeight * 100).roundToInt())
                                .putInt("custom.family", fontChoice)
                                .putInt("custom.theme", mode)
                        }
                        savedPersonalProfile = true
                    }
                    ReaderAppearanceAction.LoadProfile -> {
                        fontSize = prefs.getInt("custom.font", 110).toFloat()
                        textWidth = prefs.getInt("custom.width", 720).toFloat()
                        innerPadding = prefs.getInt("custom.margin", 28).toFloat()
                        lineHeight = prefs.getInt("custom.line", 172) / 100f
                        fontChoice = prefs.getInt("custom.family", 0)
                        mode = prefs.getInt("custom.theme", 0)
                        storeInt("font", fontSize.roundToInt())
                        storeInt("textWidth", textWidth.roundToInt())
                        storeInt("innerPadding", innerPadding.roundToInt())
                        storeInt("lineHeight", (lineHeight * 100).roundToInt())
                        storeInt("fontChoice", fontChoice)
                        storeInt("mode", mode)
                    }
                    is ReaderAppearanceAction.PageMode -> {
                        pageMode = action.enabled
                        prefs.edit { putBoolean("pageMode", action.enabled) }
                    }
                    ReaderAppearanceAction.AdaptiveSpread -> {
                        adaptiveSpread = true
                        prefs.edit { putBoolean("adaptiveSpread", true) }
                    }
                    is ReaderAppearanceAction.ManualSpread -> {
                        adaptiveSpread = false
                        requestedSpread = action.twoPages
                        prefs.edit {
                            putBoolean("adaptiveSpread", false)
                                .putBoolean("twoPages", action.twoPages)
                        }
                    }
                    is ReaderAppearanceAction.FontSize -> {
                        restoreScroll = webView?.scrollY ?: scroll
                        fontSize = action.value
                        storeInt("font", action.value.toInt())
                    }
                    is ReaderAppearanceAction.TextWidth -> {
                        restoreScroll = webView?.scrollY ?: scroll
                        textWidth = action.value
                        storeInt("textWidth", action.value.toInt())
                    }
                    is ReaderAppearanceAction.InnerPadding -> {
                        restoreScroll = webView?.scrollY ?: scroll
                        innerPadding = action.value
                        storeInt("innerPadding", action.value.toInt())
                    }
                    is ReaderAppearanceAction.LineHeight -> {
                        restoreScroll = webView?.scrollY ?: scroll
                        lineHeight = action.value
                        storeInt("lineHeight", (action.value * 100).roundToInt())
                    }
                    is ReaderAppearanceAction.FontChoice -> {
                        restoreScroll = webView?.scrollY ?: scroll
                        fontChoice = action.index
                        storeInt("fontChoice", action.index)
                    }
                    is ReaderAppearanceAction.CustomFontPath -> {
                        restoreScroll = webView?.scrollY ?: scroll
                        customFontPath = action.path
                        prefs.edit { putString("customFontPath", action.path) }
                    }
                    is ReaderAppearanceAction.Brightness -> {
                        brightnessPercent = action.value
                        storeInt("brightness", action.value.roundToInt())
                    }
                    is ReaderAppearanceAction.AmberTint -> {
                        val clamped = action.value.coerceIn(0f, 0.60f)
                        amberTint = clamped
                        prefs.edit { putFloat("amberTint", clamped) }
                    }
                    is ReaderAppearanceAction.Mode -> {
                        mode = action.mode
                        storeInt("mode", action.mode)
                    }
                    is ReaderAppearanceAction.ShowTimeline -> {
                        showTimeline = action.enabled
                        prefs.edit { putBoolean("timeline", action.enabled) }
                    }
                    is ReaderAppearanceAction.TapZonePercent -> {
                        tapZonePercent = action.percent
                        storeInt("tapZone", action.percent)
                    }
                    ReaderAppearanceAction.IncrementTapZones -> tapZonesRevision++
                    is ReaderAppearanceAction.VolumeKeys -> {
                        volumeKeysTurnPages = action.enabled
                        prefs.edit { putBoolean("volumeKeysTurnPages", action.enabled) }
                    }
                    is ReaderAppearanceAction.ReducedMotion -> {
                        reducedMotion = action.enabled
                        prefs.edit { putBoolean("reduceMotion", action.enabled) }
                    }
                    is ReaderAppearanceAction.TtsSpeed -> {
                        ttsSpeed = action.speed
                        prefs.edit { putFloat("ttsSpeed", action.speed) }
                        tts?.setSpeechRate(action.speed)
                    }
                    is ReaderAppearanceAction.TurnAnimation -> {
                        turnAnimation = action.index
                        storeInt("turnAnimation", action.index)
                    }
                    is ReaderAppearanceAction.TurnDuration -> {
                        turnDuration = action.ms
                        storeInt("turnDuration", action.ms.roundToInt())
                    }
                    is ReaderAppearanceAction.PageFrameMode -> {
                        pageFrameMode = action.frameId
                        prefs.edit { putInt("pageFrameMode", action.frameId) }
                    }
                    is ReaderAppearanceAction.BookmarkCompanion -> {
                        bookmarkCompanion = action.enabled
                        prefs.edit { putBoolean("bookmarkCompanion", action.enabled) }
                    }
                    is ReaderAppearanceAction.FocusConfig -> {
                        if (action.config.bionicStrength != focusConfig.bionicStrength) {
                            restoreScroll = webView?.scrollY ?: scroll
                        }
                        focusConfig = action.config
                        ReadingFocusPrefs.save(context, action.config)
                    }
                    is ReaderAppearanceAction.SelectAmbientPreset -> selectAmbientPreset(action.preset)
                    is ReaderAppearanceAction.UpdateAmbientVolume -> updateAmbientVolume(action.volume)
                    ReaderAppearanceAction.Dismiss -> showAppearance = false
                }
            }
        )
    }
    if (showSearch && archive != null) {
        ReaderSearchDialog(
            archive = archive,
            searchText = searchText,
            onSearchTextChange = {
                searchText = it
                webView?.findAllAsync(it)
            },
            onSelectHit = { hit ->
                navigateToJump(
                    ReaderJump.search(hit.chapterIndex, hit.approximateFraction, searchText)
                )
                showSearch = false
            },
            onDismiss = {
                showSearch = false
                webView?.clearMatches()
            }
        )
    }
    if (showToc && archive != null) {
        ReaderTocDialog(
            archive = archive,
            currentChapter = chapter,
            onSelectChapter = { targetChapter ->
                if (targetChapter != chapter) changeChapter(targetChapter)
                else {
                    pageIndex = 0
                    restoreScroll = 0
                    webView?.evaluateJavascript("window.scrollTo(0,0)", null)
                }
                showToc = false
            },
            onDismiss = { showToc = false }
        )
    }
    ReaderBookmarksDialogs(
        db = db,
        bookId = book.id,
        showBookmarks = showBookmarks,
        bookmarks = bookmarks,
        bookmarkToRename = bookmarkToRename,
        bookmarkToDelete = bookmarkToDelete,
        bookmarkLabelDraft = bookmarkLabelDraft,
        onAddCurrentBookmark = { addCurrentBookmark() },
        onSelectBookmark = { mark ->
            val paged = mark.scrollY < 0
            val modeChange = pageMode != paged
            if (modeChange) {
                pageMode = paged
                prefs.edit { putBoolean("pageMode", paged) }
            }
            navigateToJump(ReaderJump.bookmark(mark), reloadLayout = modeChange)
            showBookmarks = false
        },
        onStartRename = { mark ->
            bookmarkToRename = mark
            bookmarkLabelDraft = mark.label
        },
        onStartDelete = { mark -> bookmarkToDelete = mark },
        onDismissBookmarks = { showBookmarks = false },
        onDismissRename = { bookmarkToRename = null },
        onDismissDelete = { bookmarkToDelete = null },
        onDraftChange = { bookmarkLabelDraft = it },
        onBookmarksUpdated = { bookmarks = it }
    )
}

@Composable
private fun ReaderNotesSidePanel(
    book: LocalBook,
    notes: List<ReaderNote>,
    background: Color,
    foreground: Color,
    readerAccent: Color,
    activePet: ReaderPet,
    currentSkin: AppUiSkin,
    notesExportFeedback: String,
    onNotesExportFeedback: (String) -> Unit,
    onAddNote: () -> Unit,
    onExportNotes: () -> Unit,
    onJumpToNote: (ReaderNote) -> Unit,
    onEditNote: (ReaderNote) -> Unit,
    onDeleteNote: (ReaderNote) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ReaderSidePanel(
        title = "Notatki na marginesie",
        background = background,
        foreground = foreground,
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelRpgButton(
                text = "Dodaj notatkę",
                icon = PixelIconKind.PLUS,
                primary = true,
                onClick = onAddNote
            )
            PixelRpgButton(
                text = "Eksportuj notatki (.md)",
                icon = PixelIconKind.SCROLL,
                primary = false,
                enabled = notes.isNotEmpty(),
                onClick = onExportNotes
            )
        }
        if (notesExportFeedback.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(notesExportFeedback, color = readerAccent, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        if (notes.isEmpty()) Text(
            "Brak notatek. Zaznacz tekst w EPUB i dodaj pierwszy komentarz.",
            color = foreground.copy(alpha = .7f),
            fontSize = 13.sp
        )
        notes.forEach { note ->
            HorizontalDivider(color = foreground.copy(alpha = .12f))
            Spacer(Modifier.height(8.dp))
            Text(
                "Rozdział ${note.chapter + 1} · ${ReaderNotesExporter.colorBadge(note.highlightColor)}",
                color = readerAccent,
                fontSize = 12.sp
            )
            if (note.quote.isNotBlank()) Text(
                "„${note.quote}”",
                color = foreground,
                fontFamily = FontFamily.Serif,
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
            if (note.comment.isNotBlank()) Text(note.comment, color = foreground, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PixelRpgButton(
                    text = "Przejdź",
                    primary = false,
                    onClick = { onJumpToNote(note) }
                )
                PixelRpgButton(
                    text = "Edytuj",
                    icon = PixelIconKind.EDIT,
                    primary = false,
                    onClick = { onEditNote(note) }
                )
                PixelRpgButton(
                    text = "Karta PNG",
                    icon = PixelIconKind.PALETTE,
                    primary = false,
                    onClick = {
                        val quoteText = note.quote.ifBlank { note.comment }.ifBlank { book.title }
                        scope.launch {
                            runCatching {
                                val uri = withContext(Dispatchers.IO) {
                                    val file = PixelQuoteCardExporter.writeTempShareFile(
                                        context = context,
                                        quote = quoteText,
                                        bookTitle = book.title,
                                        author = book.author,
                                        pet = activePet,
                                        skin = currentSkin
                                    )
                                    PixelQuoteCardExporter.shareUriForFile(context, file)
                                }
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, "${book.title} — Karta cytatu")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Udostępnij kartę cytatu"))
                            }.onFailure { err ->
                                onNotesExportFeedback("Nie udało się utworzyć karty PNG: ${err.message ?: "błąd"}")
                            }
                        }
                    }
                )
                PixelRpgButton(
                    text = "Usuń",
                    icon = PixelIconKind.TRASH,
                    primary = false,
                    onClick = { onDeleteNote(note) }
                )
            }
            Spacer(Modifier.height(9.dp))
        }
    }
}

@Composable
private fun ReaderNoteEditorDialog(
    editing: Boolean,
    selectedQuote: String,
    noteDraft: String,
    noteColor: String,
    onNoteDraftChange: (String) -> Unit,
    onNoteColorChange: (String) -> Unit,
    onSave: () -> Unit,
    onOpenDictionary: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    ReaderRpgDialog(
        onDismiss = onDismiss,
        title = if (!editing) "Zaznaczenie i komentarz" else "Edytuj notatkę",
        icon = PixelIconKind.EDIT,
        actions = {
            PixelRpgButton(
                text = "Anuluj",
                onClick = onDismiss,
                primary = false
            )
            PixelRpgButton(
                text = "Zapisz",
                enabled = noteDraft.isNotBlank() || selectedQuote.isNotBlank(),
                primary = true,
                onClick = onSave
            )
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedQuote.isBlank()) {
                Text(
                    text = "Zaznacz fragment w książce przed otwarciem panelu lub dodaj notatkę do bieżącej strony.",
                    fontSize = 12.sp
                )
            } else {
                Text("„$selectedQuote”", fontFamily = FontFamily.Serif, fontSize = 14.sp)
            }
            Text("Kolor podkreślenia", fontSize = 12.sp)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "yellow" to "Żółty",
                    "mint" to "Miętowy",
                    "rose" to "Różowy",
                    "blue" to "Niebieski"
                ).forEach { (code, label) ->
                    PixelRpgChip(
                        label = label,
                        selected = noteColor == code,
                        onClick = { onNoteColorChange(code) }
                    )
                }
            }
            PixelRpgTextField(
                value = noteDraft,
                onValueChange = { onNoteDraftChange(it.take(4000)) },
                label = "Twoja notatka",
                singleLine = false,
                modifier = Modifier.fillMaxWidth()
            )
            if (selectedQuote.isNotBlank()) {
                Text("Zewnętrzne źródła — otwierają przeglądarkę", fontSize = 11.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelRpgButton(
                        text = "Słownik offline",
                        icon = PixelIconKind.DICTIONARY,
                        primary = false,
                        onClick = {
                            val word = selectedQuote.split(Regex("\\s+")).firstOrNull().orEmpty()
                            onOpenDictionary(word)
                        }
                    )
                    PixelRpgButton(
                        text = "Tłumacz",
                        icon = PixelIconKind.DISCOVER,
                        primary = false,
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        ("https://translate.google.com/?sl=auto&tl=pl&text=" +
                                            Uri.encode(selectedQuote.take(1200)) + "&op=translate").toUri()
                                    )
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderSearchDialog(
    archive: EpubArchive,
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    onSelectHit: (EpubSearchHit) -> Unit,
    onDismiss: () -> Unit
) {
    val hits by produceState(initialValue = emptyList<EpubSearchHit>(), searchText, archive) {
        value = if (searchText.trim().length < 2) emptyList()
        else withContext(Dispatchers.IO) { archive.searchText(searchText) }
    }
    ReaderRpgDialog(
        onDismiss = onDismiss,
        title = "Szukaj w całej książce",
        icon = PixelIconKind.SEARCH,
        actions = {
            PixelRpgButton(
                text = "Zamknij",
                onClick = onDismiss,
                primary = false
            )
        }
    ) {
        PixelRpgTextField(
            value = searchText,
            onValueChange = onSearchTextChange,
            label = "Słowo lub fragment",
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "${hits.size} wyników (maks. 60)",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(
            modifier = Modifier
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            hits.forEach { hit ->
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    onClick = { onSelectHit(hit) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Rozdział ${hit.chapterIndex + 1}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(hit.excerpt, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderTocDialog(
    archive: EpubArchive,
    currentChapter: Int,
    onSelectChapter: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ReaderRpgDialog(
        onDismiss = onDismiss,
        title = "Spis treści",
        icon = PixelIconKind.LIST,
        actions = {
            PixelRpgButton(
                text = "Zamknij",
                onClick = onDismiss,
                primary = false
            )
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            archive.tableOfContents().forEach { entry ->
                val current = entry.chapterIndex == currentChapter
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (current) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    borderColor = if (current) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                    onClick = { onSelectChapter(entry.chapterIndex) }
                ) {
                    Text(
                        text = entry.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        fontSize = 13.sp,
                        fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                        color = if (current) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderBookmarksDialogs(
    db: LibraryDb,
    bookId: String,
    showBookmarks: Boolean,
    bookmarks: List<Bookmark>,
    bookmarkToRename: Bookmark?,
    bookmarkToDelete: Bookmark?,
    bookmarkLabelDraft: String,
    onAddCurrentBookmark: () -> Unit,
    onSelectBookmark: (Bookmark) -> Unit,
    onStartRename: (Bookmark) -> Unit,
    onStartDelete: (Bookmark) -> Unit,
    onDismissBookmarks: () -> Unit,
    onDismissRename: () -> Unit,
    onDismissDelete: () -> Unit,
    onDraftChange: (String) -> Unit,
    onBookmarksUpdated: (List<Bookmark>) -> Unit
) {
    if (showBookmarks) {
        ReaderRpgDialog(
            onDismiss = onDismissBookmarks,
            title = "Twoje zakładki",
            subtitle = "Wróć do zapisanego miejsca albo uporządkuj zakładki.",
            icon = PixelIconKind.SCROLL,
            actions = {
                PixelRpgButton(
                    text = "Dodaj bieżącą",
                    icon = PixelIconKind.PLUS,
                    primary = false,
                    onClick = onAddCurrentBookmark
                )
                PixelRpgButton(
                    text = "Gotowe",
                    onClick = onDismissBookmarks,
                    primary = true
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (bookmarks.isEmpty()) Text("Brak zapisanych zakładek", fontSize = 13.sp)
                bookmarks.forEach { mark ->
                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        borderColor = MaterialTheme.colorScheme.outlineVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectBookmark(mark) }
                            ) {
                                Text(
                                    text = mark.label,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Rozdział " + (mark.chapter + 1),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp
                                )
                            }
                            PixelRpgIconButton(
                                icon = PixelIconKind.EDIT,
                                contentDescription = "Zmień nazwę zakładki",
                                onClick = { onStartRename(mark) }
                            )
                            PixelRpgIconButton(
                                icon = PixelIconKind.TRASH,
                                contentDescription = "Usuń zakładkę",
                                tint = MaterialTheme.colorScheme.error,
                                onClick = { onStartDelete(mark) }
                            )
                        }
                    }
                }
            }
        }
    }
    if (bookmarkToRename != null) {
        ReaderRpgDialog(
            onDismiss = onDismissRename,
            title = "Zmień nazwę zakładki",
            icon = PixelIconKind.EDIT,
            maxWidth = 440.dp,
            actions = {
                PixelRpgButton(
                    text = "Anuluj",
                    onClick = onDismissRename,
                    primary = false
                )
                PixelRpgButton(
                    text = "Zapisz",
                    enabled = bookmarkLabelDraft.trim().isNotEmpty(),
                    primary = true,
                    onClick = {
                        if (db.renameBookmark(bookmarkToRename.id, bookId, bookmarkLabelDraft)) {
                            onBookmarksUpdated(db.bookmarks(bookId))
                            onDismissRename()
                        }
                    }
                )
            }
        ) {
            PixelRpgTextField(
                value = bookmarkLabelDraft,
                onValueChange = { onDraftChange(it.take(120)) },
                label = "Nazwa zakładki",
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Maksymalnie 120 znaków",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (bookmarkToDelete != null) {
        ReaderRpgDialog(
            onDismiss = onDismissDelete,
            title = "Usunąć zakładkę?",
            icon = PixelIconKind.TRASH,
            maxWidth = 440.dp,
            actions = {
                PixelRpgButton(
                    text = "Anuluj",
                    onClick = onDismissDelete,
                    primary = false
                )
                PixelRpgButton(
                    text = "Usuń",
                    icon = PixelIconKind.TRASH,
                    primary = true,
                    onClick = {
                        db.deleteBookmark(bookmarkToDelete.id, bookId)
                        onBookmarksUpdated(db.bookmarks(bookId))
                        onDismissDelete()
                    }
                )
            }
        ) {
            Text(
                text = "„" + bookmarkToDelete.label + "” zostanie usunięta. Tekst książki pozostanie bez zmian.",
                fontSize = 13.sp
            )
        }
    }
}

private fun pdfPages(file: File): Int = runCatching {
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { it.pageCount }
    }
}.getOrDefault(0)

@Composable
private fun SpreadPageFooter(
    displayedPage: Int,
    totalCount: Int,
    twoUp: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenJump: () -> Unit,
    onFinishBook: (() -> Unit)? = null
) {
    val pageText = if (twoUp && displayedPage == 0) "Okładka · 1 / $totalCount"
    else if (twoUp && displayedPage + 1 < totalCount) "${displayedPage + 1}–${displayedPage + 2} / $totalCount"
    else "${displayedPage + 1} / $totalCount"
    val fraction = if (totalCount <= 1) 0f else (displayedPage.toFloat() / (totalCount - 1)).coerceIn(0f, 1f)
    val canAdvance = PdfSpread.next(displayedPage, totalCount, twoUp) > displayedPage
    val atEnd = !canAdvance && totalCount > 0 && onFinishBook != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelRpgButton(
            text = "◀ Poprzednia",
            onClick = onPrevious,
            primary = false,
            enabled = displayedPage > 0
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PixelRpgButton(
                text = pageText,
                onClick = onOpenJump,
                primary = false
            )
            Spacer(Modifier.height(3.dp))
            PixelSegmentedProgress(
                fraction = fraction,
                modifier = Modifier
                    .widthIn(max = 160.dp)
                    .fillMaxWidth()
                    .height(8.dp),
                segments = 12
            )
        }
        PixelRpgButton(
            text = if (atEnd) "Ukończ tom ✓" else "Następna ▶",
            onClick = {
                if (atEnd) onFinishBook?.invoke() else onNext()
            },
            primary = atEnd,
            enabled = canAdvance || atEnd
        )
    }
}

@Composable
private fun PageJumpDialog(
    title: String,
    count: Int,
    currentPage: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var pageInput by remember(title, currentPage) {
        mutableStateOf((currentPage + 1).toString())
    }
    val validPage = PdfPageJump.pageIndex(pageInput, count)
    ReaderRpgDialog(
        onDismiss = onDismiss,
        title = title,
        icon = PixelIconKind.SEARCH,
        maxWidth = 460.dp,
        actions = {
            PixelRpgButton(
                text = "Anuluj",
                onClick = onDismiss,
                primary = false
            )
            PixelRpgButton(
                text = "Przejdź",
                enabled = validPage != null,
                primary = true,
                onClick = { validPage?.let(onSelect) }
            )
        }
    ) {
        Text(
            text = "Dokument ma $count stron. Możesz wpisać dokładny numer.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PixelRpgTextField(
            value = pageInput,
            onValueChange = { raw ->
                if (raw.length <= 9) pageInput = raw.filter { it in '0'..'9' }
            },
            label = "Numer strony (1–$count)",
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (validPage == null) "Wpisz numer od 1 do $count"
            else "Przejdziesz na stronę ${validPage + 1}",
            fontSize = 11.sp,
            color = if (validPage == null) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (count > 1) {
            PixelRpgSlider(
                value = (validPage?.plus(1) ?: (currentPage + 1)).toFloat()
                    .coerceIn(1f, count.toFloat()),
                onValueChange = { pageInput = it.roundToInt().toString() },
                valueRange = 1f..count.toFloat(),
                segments = 14,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PdfCanvas(
    book: LocalBook,
    page: Int,
    background: Color,
    renderWidth: Int,
    cropPercent: Float,
    tapZonePercent: Int = 13,
    onTurnPage: (Int) -> Unit = {},
    onTapZone: ((Float, Float, Float, Float) -> Unit)? = null
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, book.id, page, renderWidth, cropPercent.roundToInt()) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(File(book.filePath), ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        if (page !in 0 until renderer.pageCount) null
                        else renderer.openPage(page).use { p ->
                            val (width, height) = PdfRenderBudget.dimensions(p.width, p.height, renderWidth)
                            val factor = width.toFloat() / p.width.coerceAtLeast(1)
                            val bmp = createBitmap(width, height)
                            Canvas(bmp).drawColor(AndroidColor.WHITE)
                            val trim = (cropPercent / 100f).coerceIn(0f, .12f)
                            val zoom = factor / (1f - 2f * trim)
                            val matrix = Matrix().apply {
                                setScale(zoom, zoom)
                                postTranslate(-p.width * trim * zoom, -p.height * trim * zoom)
                            }
                            p.render(bmp, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            }.getOrNull()
        }
    }
    ZoomablePageCanvas(bitmap, page, background, tapZonePercent, onTurnPage, mangaRtl = false, onTapZone = onTapZone)
}

@Composable
private fun CbzCanvas(
    archive: CbzArchive,
    bookId: String,
    page: Int,
    background: Color,
    maxWidth: Int,
    maxHeight: Int,
    tapZonePercent: Int = 13,
    onTurnPage: (Int) -> Unit = {},
    autoCrop: Boolean = false,
    mangaRtl: Boolean = false,
    onTapZone: ((Float, Float, Float, Float) -> Unit)? = null
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, bookId, page, maxWidth, maxHeight, autoCrop) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val raw = archive.renderPage(page, maxWidth, maxHeight) ?: return@runCatching null
                if (!autoCrop) return@runCatching raw
                val cropped = CbzArchive.autoCropMargins(raw)
                if (cropped !== raw && !raw.isRecycled) raw.recycle()
                cropped
            }.getOrNull()
        }
    }
    ZoomablePageCanvas(bitmap, page, background, tapZonePercent, onTurnPage, mangaRtl = mangaRtl, onTapZone = onTapZone)
}

@Composable
private fun ZoomablePageCanvas(
    bitmap: Bitmap?,
    page: Int,
    background: Color,
    tapZonePercent: Int,
    onTurnPage: (Int) -> Unit,
    mangaRtl: Boolean = false,
    onTapZone: ((Float, Float, Float, Float) -> Unit)? = null
) {
    var scale by remember(page) { mutableFloatStateOf(1f) }
    var offset by remember(page) { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.Center) {
        if (bitmap == null) {
            PixelPanelSurface(
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outline
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.HOURGLASS,
                        tint = MaterialTheme.colorScheme.primary,
                        secondaryTint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Ładowanie strony…",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        } else {
            DisposableEffect(bitmap) {
                onDispose {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
            Image(
                bitmap = bitmap.asImageBitmap(), contentDescription = "Strona ${page + 1}",
                modifier = Modifier.fillMaxSize()
                    .pointerInput(page, tapZonePercent, mangaRtl, onTurnPage, onTapZone) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2f
                                }
                            },
                            onTap = { tapPos ->
                                if (scale <= 1.05f && size.width > 0 && size.height > 0) {
                                    if (onTapZone != null) {
                                        onTapZone(tapPos.x, tapPos.y, size.width.toFloat(), size.height.toFloat())
                                    } else if (tapZonePercent > 0) {
                                        val zone = tapZonePercent / 100f
                                        if (tapPos.x > size.width * (1f - zone)) onTurnPage(if (mangaRtl) -1 else 1)
                                        else if (tapPos.x < size.width * zone) onTurnPage(if (mangaRtl) 1 else -1)
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(page, mangaRtl, onTurnPage) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var totalDx = 0f
                            var totalDy = 0f
                            var pinched = false
                            val touchSlop = viewConfiguration.touchSlop
                            val minSwipePx = 72.dp.toPx()
                            val maxVerticalPx = 75.dp.toPx()
                            do {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.count { it.pressed }
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (pressed > 1 || kotlin.math.abs(zoomChange - 1f) > 0.01f) {
                                    pinched = true
                                }
                                if (pinched || scale > 1.05f) {
                                    val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                                    scale = nextScale
                                    val maxX = size.width * (nextScale - 1f) / 2f
                                    val maxY = size.height * (nextScale - 1f) / 2f
                                    offset = if (nextScale > 1f) Offset(
                                        (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                        (offset.y + panChange.y).coerceIn(-maxY, maxY)
                                    ) else Offset.Zero
                                    if (pinched || kotlin.math.hypot(panChange.x, panChange.y) > touchSlop / 2f) {
                                        event.changes.forEach { if (it.pressed) it.consume() }
                                    }
                                } else {
                                    totalDx += panChange.x
                                    totalDy += panChange.y
                                    if (kotlin.math.abs(totalDx) > touchSlop &&
                                        kotlin.math.abs(totalDx) > kotlin.math.abs(totalDy)
                                    ) {
                                        event.changes.forEach { if (it.pressed) it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                            if (!pinched && scale <= 1.05f &&
                                kotlin.math.abs(totalDx) > minSwipePx &&
                                kotlin.math.abs(totalDy) < maxVerticalPx
                            ) {
                                val step = if (mangaRtl) {
                                    if (totalDx > 0) 1 else -1
                                } else {
                                    if (totalDx < 0) 1 else -1
                                }
                                onTurnPage(step)
                            }
                        }
                    }
                    .graphicsLayer(scaleX = scale, scaleY = scale,
                        translationX = offset.x, translationY = offset.y),
                contentScale = ContentScale.Fit
            )
        }
    }
}

@Composable
private fun ReaderPageFrameOverlay(
    mode: Int,
    accent: Color,
    foreground: Color,
    modifier: Modifier = Modifier
) {
    if (mode !in 1..2) return
    Canvas(modifier = modifier) {
        if (mode == 1) {
            val px = 3.dp.toPx().coerceAtLeast(2f)
            val margin = 6.dp.toPx()
            val primary = accent.copy(alpha = 0.72f)
            val secondary = foreground.copy(alpha = 0.28f)

            fun drawCorner(originX: Float, originY: Float, dirX: Float, dirY: Float) {
                fun block(cx: Int, cy: Int, w: Int = 1, h: Int = 1, color: Color = primary) {
                    val left = if (dirX > 0) originX + cx * px else originX - (cx + w) * px
                    val top = if (dirY > 0) originY + cy * px else originY - (cy + h) * px
                    drawRect(
                        color = color,
                        topLeft = Offset(left, top),
                        size = Size(w * px, h * px)
                    )
                }
                // Crisp 16-bit Grimoire corner filigree
                block(0, 0, w = 8, h = 1)
                block(0, 0, w = 1, h = 8)
                block(2, 2, w = 4, h = 1, color = secondary)
                block(2, 2, w = 1, h = 4, color = secondary)
                block(1, 1, w = 1, h = 1)
                block(8, 1, w = 1, h = 1)
                block(1, 8, w = 1, h = 1)
                block(4, 4, w = 1, h = 1)
            }

            drawCorner(margin, margin, 1f, 1f)
            drawCorner(size.width - margin, margin, -1f, 1f)
            drawCorner(margin, size.height - margin, 1f, -1f)
            drawCorner(size.width - margin, size.height - margin, -1f, -1f)
        } else if (mode == 2) {
            val outerInset = 4.dp.toPx()
            val innerInset = 8.dp.toPx()
            val outerStroke = 2.dp.toPx()
            val innerStroke = 1.dp.toPx()
            if (size.width > innerInset * 2f && size.height > innerInset * 2f) {
                drawRect(
                    color = foreground.copy(alpha = 0.55f),
                    topLeft = Offset(outerInset, outerInset),
                    size = Size(size.width - outerInset * 2f, size.height - outerInset * 2f),
                    style = Stroke(width = outerStroke)
                )
                drawRect(
                    color = foreground.copy(alpha = 0.28f),
                    topLeft = Offset(innerInset, innerInset),
                    size = Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
                    style = Stroke(width = innerStroke)
                )
                val tick = 3.dp.toPx()
                val tickColor = accent.copy(alpha = 0.65f)
                drawRect(tickColor, Offset(outerInset, outerInset), Size(tick, tick))
                drawRect(tickColor, Offset(size.width - outerInset - tick, outerInset), Size(tick, tick))
                drawRect(tickColor, Offset(outerInset, size.height - outerInset - tick), Size(tick, tick))
                drawRect(tickColor, Offset(size.width - outerInset - tick, size.height - outerInset - tick), Size(tick, tick))
            }
        }
    }
}

@Composable
private fun BookmarkMiniPetRibbon(
    pet: pl.librarium.ReaderPet,
    readerLevel: Int,
    sleeping: Boolean,
    sparkling: Boolean,
    reducedMotion: Boolean,
    reactionKey: Int,
    accent: Color,
    background: Color,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accessoryId = remember(pet.unlockLevel, reactionKey) { ReadingGame.equippedAccessory(context) }
    val aura = remember(pet.unlockLevel, reactionKey) { ReadingGame.equippedAura(context) }
    val evoStage = ReadingGame.petEvolutionStage(maxOf(readerLevel, pet.unlockLevel))
    val evoBadge = when (evoStage) {
        3 -> "III · MISTRZ"
        2 -> "II · STRAŻNIK"
        else -> "I · CHOWANIEC"
    }
    val bubbleText = when {
        sparkling -> "✦ Rozdział ukończony! Brawo!"
        sleeping -> "Zzz… ${pet.name} drzemie"
        reactionKey > 0 -> "${pet.name} czuwa nad lekturą!"
        else -> ""
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (bubbleText.isNotEmpty()) {
            PixelSpeechBubble(
                text = bubbleText,
                modifier = Modifier.width(126.dp)
            )
        }
        PixelPanelSurface(
            onClick = onTap,
            containerColor = background.copy(alpha = 0.95f),
            borderColor = if (sparkling) Color(0xFFE5BC54) else accent.copy(alpha = 0.90f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .background(Color(0xFF1D152B).copy(alpha = 0.92f))
                        .border(1.5.dp, Color(0xFFE5BC54)),
                    contentAlignment = Alignment.Center
                ) {
                    if (aura != PetAura.NONE) {
                        PixelAuraCanvas(
                            auraId = aura.id,
                            animated = !sleeping && !reducedMotion,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                    CompanionPortrait(
                        pet = pet,
                        modifier = Modifier.size(66.dp),
                        animated = !sleeping && !reducedMotion,
                        reducedMotion = reducedMotion,
                        reactionKey = reactionKey,
                        accessoryId = accessoryId
                    )
                    PixelPetActivityProps(
                        showCrystal = evoStage >= 2,
                        modifier = Modifier.matchParentSize(),
                        steamFrame = reactionKey
                    )
                    when {
                        sparkling -> Text(
                            text = "✦ ✦",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE5BC54),
                            lineHeight = 10.sp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                        )
                        sleeping -> Text(
                            text = "Zzz",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFEEBD),
                            lineHeight = 10.sp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = evoBadge,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (sparkling) Color(0xFFE5BC54) else accent,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                // Carved oak & gold pixel ledge
                androidx.compose.foundation.Canvas(
                    Modifier
                        .width(80.dp)
                        .height(8.dp)
                ) {
                    val u = 2.dp.toPx().coerceAtLeast(1.5f)
                    drawRect(Color(0xFFE5BC54), Offset.Zero, Size(size.width, u))
                    drawRect(Color(0xFF7D4E2D), Offset(0f, u), Size(size.width, (size.height - 2f * u).coerceAtLeast(u)))
                    drawRect(Color(0xFF472814), Offset(0f, size.height - u), Size(size.width, u))
                    drawRect(Color(0xFFFFE594), Offset(u * 2f, u), Size(u * 2f, u))
                    drawRect(Color(0xFFFFE594), Offset(size.width - u * 4f, u), Size(u * 2f, u))
                }
            }
        }
    }
}

private sealed interface ReaderTopBarAction {
    data class SetMenu(val open: Boolean) : ReaderTopBarAction
    data object Close : ReaderTopBarAction
    data object ReadAloud : ReaderTopBarAction
    data object AddBookmark : ReaderTopBarAction
    data object ShowSearch : ReaderTopBarAction
    data object ShowToc : ReaderTopBarAction
    data object ShowNotes : ReaderTopBarAction
    data object ShowBookmarks : ReaderTopBarAction
    data object OpenDictionary : ReaderTopBarAction
    data object ShowFocusTimer : ReaderTopBarAction
    data object ShowAppearance : ReaderTopBarAction
    data object ShowPdfThumbnails : ReaderTopBarAction
    data object ShowPdfCrop : ReaderTopBarAction
    data object RequestPdfOcr : ReaderTopBarAction
    data object ShowPdfJump : ReaderTopBarAction
    data object TogglePdfSpread : ReaderTopBarAction
    data object ToggleMangaRtl : ReaderTopBarAction
    data object ToggleCbzAutoCrop : ReaderTopBarAction
    data object ShowCbzJump : ReaderTopBarAction
    data object ToggleCbzSpread : ReaderTopBarAction
    data object ToggleBookmarkCompanion : ReaderTopBarAction
    data object ShowFocusTools : ReaderTopBarAction
    data object ShowDramatis : ReaderTopBarAction
    data object ShowExpeditionPicker : ReaderTopBarAction
    data object ToggleTimeline : ReaderTopBarAction
    data object EnterFocusMode : ReaderTopBarAction
}

private sealed interface ReaderViewportEvent {
    data object ResetChapter : ReaderViewportEvent
    data class WebViewChanged(val view: WebView?) : ReaderViewportEvent
    data object NoteActivity : ReaderViewportEvent
    data class TurnEpubPage(val direction: Int) : ReaderViewportEvent
    data class ExecuteEpubTapAction(val action: TapAction) : ReaderViewportEvent
    data class ScrollChanged(val newY: Int) : ReaderViewportEvent
    data class PageChanged(val newPage: Int, val fraction: Float) : ReaderViewportEvent
    data class ChapterFractionUpdated(val fraction: Float) : ReaderViewportEvent
    data object CaptureAnchor : ReaderViewportEvent
    data class SearchProgress(val current: Int, val total: Int) : ReaderViewportEvent
    data class OpenFootnote(val footnote: EpubFootnote) : ReaderViewportEvent
    data class SelectionChanged(val snippet: String) : ReaderViewportEvent
    data class PageCountDetected(val count: Int) : ReaderViewportEvent
    data object ConsumeJumpToEnd : ReaderViewportEvent
    data object ConsumePendingJump : ReaderViewportEvent
    data class PageRestored(val index: Int, val fraction: Float) : ReaderViewportEvent
}

@Composable
private fun ReaderBookViewport(
    book: LocalBook,
    db: LibraryDb,
    prefs: SharedPreferences,
    archive: EpubArchive?,
    cbzArchive: CbzArchive?,
    chapter: Int,
    fontSize: Float,
    mode: Int,
    restoreScroll: Int,
    textWidth: Float,
    innerPadding: Float,
    lineHeight: Float,
    fontChoice: Int,
    pageMode: Boolean,
    columnCount: Int,
    availableWidthDp: Int,
    palette: ReadingPalette,
    activeCustomFontFile: File?,
    focusConfig: ReadingFocusConfig,
    volumeKeysTurnPages: Boolean,
    tapZonePercent: Int,
    chapterFootnotes: List<EpubFootnote>,
    animatedTarget: Int,
    chapterFraction: Float,
    pageIndex: Int,
    pageCount: Int,
    jumpToEnd: Boolean,
    pendingReadingJump: ReaderJump?,
    pdfCount: Int,
    pdfColumns: Int,
    pdfPage: Int,
    pdfCrop: Float,
    cbzCount: Int,
    cbzColumns: Int,
    cbzPage: Int,
    cbzAutoCrop: Boolean,
    mangaRtl: Boolean,
    background: Color,
    foreground: Color,
    onTurnPdf: (Int) -> Unit,
    onTurnCbz: (Int) -> Unit,
    onExecuteTapAction: (TapAction, Boolean) -> Unit,
    onEvent: (ReaderViewportEvent) -> Unit
) {
    val context = LocalContext.current
    var activeWebView by remember(book.id) { mutableStateOf<WebView?>(null) }
    when (book.format) {
        "epub" -> if (archive != null) {
            val safeChapter = if (chapter >= archive.chapters.size) {
                onEvent(ReaderViewportEvent.ResetChapter)
                0
            } else chapter
            val chapterPath = archive.chapters[safeChapter]
            val customFontKey = activeCustomFontFile?.name.orEmpty()
            val marker = "$safeChapter:$fontSize:$mode:$restoreScroll:$textWidth:$innerPadding:$lineHeight:$fontChoice:$pageMode:$columnCount:$availableWidthDp:${palette.background}:${palette.foreground}:${palette.accent}:$customFontKey:${focusConfig.bionicStrength.level}"
            val latestChapter by rememberUpdatedState(safeChapter)
            val latestVolumeKeys by rememberUpdatedState(volumeKeysTurnPages)
            val latestTapZonePercent by rememberUpdatedState(tapZonePercent)
            val latestPageMode by rememberUpdatedState(pageMode)
            val latestPageCount by rememberUpdatedState(pageCount)
            val latestPageIndex by rememberUpdatedState(pageIndex)
            val latestAnimatedTarget by rememberUpdatedState(animatedTarget)
            val latestChapterFraction by rememberUpdatedState(chapterFraction)
            val latestRestoreScroll by rememberUpdatedState(restoreScroll)
            val latestJumpToEnd by rememberUpdatedState(jumpToEnd)
            val latestPendingJump by rememberUpdatedState(pendingReadingJump)
            val latestCustomFontFile by rememberUpdatedState(activeCustomFontFile)
            val latestChapterPath by rememberUpdatedState(chapterPath)
            val latestChapterFootnotes by rememberUpdatedState(chapterFootnotes)
            LaunchedEffect(activeWebView, chapterFootnotes) {
                val idsJson = org.json.JSONArray(chapterFootnotes.map { it.id }).toString()
                activeWebView?.evaluateJavascript(
                    "window.__librariumKnownFootnoteIds = $idsJson;",
                    null
                )
            }
            @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
            val setupEpubView = { view: WebView ->
                view.setBackgroundColor(AndroidColor.TRANSPARENT)
                // Only app-authored evaluateJavascript drives page turns. EPUB
                // HTML receives a restrictive CSP forbidding document scripts.
                view.settings.javaScriptEnabled = true
                view.settings.allowFileAccess = false
                view.settings.allowContentAccess = false
                view.settings.domStorageEnabled = false
                view.settings.setSupportZoom(false)
                view.settings.loadsImagesAutomatically = true
                view.settings.javaScriptCanOpenWindowsAutomatically = false
                view.settings.setSupportMultipleWindows(false)
                view.settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            }
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setupEpubView(this)
                        setOnKeyListener { _, code, event ->
                            if (event.action == KeyEvent.ACTION_DOWN) {
                                if (latestVolumeKeys && (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN)) {
                                    onEvent(ReaderViewportEvent.TurnEpubPage(if (code == KeyEvent.KEYCODE_VOLUME_DOWN) 1 else -1))
                                    return@setOnKeyListener true
                                }
                                if (latestPageMode &&
                                    code in listOf(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_PAGE_UP)) {
                                    onEvent(ReaderViewportEvent.TurnEpubPage(if (code == KeyEvent.KEYCODE_DPAD_RIGHT || code == KeyEvent.KEYCODE_PAGE_DOWN) 1 else -1))
                                    return@setOnKeyListener true
                                }
                            }
                            false
                        }
                        var downX = 0f
                        var downY = 0f
                        var downTime = 0L
                        setOnTouchListener { view, event ->
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN -> {
                                    onEvent(ReaderViewportEvent.NoteActivity)
                                    downX = event.x; downY = event.y; downTime = android.os.SystemClock.uptimeMillis()
                                }
                                MotionEvent.ACTION_UP -> {
                                    onEvent(ReaderViewportEvent.NoteActivity)
                                    postDelayed({
                                        evaluateJavascript(
                                            "(function(){var h=window.__librariumFootnoteHref||'';var t=window.__librariumFootnoteText||'';window.__librariumFootnoteHref='';window.__librariumFootnoteText='';return [h,t];})()"
                                        ) { raw ->
                                            val arr = runCatching { org.json.JSONArray(raw) }.getOrNull()
                                            val href = arr?.optString(0).orEmpty().trim()
                                            val domNote = arr?.optString(1).orEmpty().trim()
                                            if (href.isNotEmpty() || domNote.isNotEmpty()) {
                                                val extracted = if (href.isNotEmpty()) {
                                                    runCatching {
                                                        EpubFootnoteExtractor.findFootnoteByHref(
                                                            archive.rawChapter(latestChapter),
                                                            href
                                                        )
                                                    }.getOrNull()
                                                } else null
                                                val resolvedText = extracted?.text?.takeIf { it.isNotBlank() } ?: domNote
                                                if (resolvedText.isNotEmpty()) {
                                                    onEvent(
                                                        ReaderViewportEvent.OpenFootnote(
                                                            extracted ?: EpubFootnote(
                                                                id = href.removePrefix("#").ifBlank { "fn" },
                                                                label = href.removePrefix("#").removePrefix("fn").removePrefix("-").ifBlank { "•" },
                                                                text = resolvedText
                                                            )
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                        evaluateJavascript("(function(){return (window.getSelection()||'').toString().trim().slice(0,120);})()") { raw ->
                                            val selected = runCatching { org.json.JSONArray("[$raw]").optString(0) }.getOrDefault("").trim()
                                            onEvent(ReaderViewportEvent.SelectionChanged(selected))
                                        }
                                    }, 140)
                                    val dx = event.x - downX
                                    val dy = event.y - downY
                                    val elapsed = android.os.SystemClock.uptimeMillis() - downTime
                                    val density = view.resources.displayMetrics.density.coerceAtLeast(1f)
                                    val maxDy = 75f * density
                                    val minSwipeDx = 72f * density
                                    val maxTapSlop = 22f * density
                                    if (kotlin.math.abs(dx) < maxTapSlop && kotlin.math.abs(dy) < maxTapSlop && elapsed < 480) {
                                        view.performClick()
                                    }
                                    if (elapsed < 480 && kotlin.math.abs(dy) < maxDy) {
                                        if (latestPageMode && kotlin.math.abs(dx) > minSwipeDx) {
                                            onEvent(ReaderViewportEvent.TurnEpubPage(if (dx < 0) 1 else -1))
                                        } else if (kotlin.math.abs(dx) < maxTapSlop && kotlin.math.abs(dy) < maxTapSlop) {
                                            val action = ReaderTapZones.resolve(
                                                x = event.x,
                                                y = event.y,
                                                width = view.width.toFloat(),
                                                height = view.height.toFloat(),
                                                tapZonePercent = latestTapZonePercent,
                                                prefs = prefs
                                            )
                                            if (latestPageMode || (action != TapAction.PREV_PAGE && action != TapAction.NEXT_PAGE)) {
                                                onEvent(ReaderViewportEvent.ExecuteEpubTapAction(action))
                                            }
                                        }
                                    }
                                }
                            }
                            false
                        }
                        var lastSaved = 0L
                        setOnScrollChangeListener { _, newX, newY, _, _ ->
                            onEvent(ReaderViewportEvent.ScrollChanged(newY))
                            val curPageCount = latestPageCount
                            if (latestPageMode && latestAnimatedTarget < 0 && width > 0 && curPageCount > 1) {
                                val newPage = PageLayout.clampPage((newX.toFloat() / width).roundToInt(), curPageCount)
                                if (newPage != latestPageIndex) {
                                    onEvent(ReaderViewportEvent.PageChanged(newPage, ReadingPosition.fraction(newPage, curPageCount)))
                                }
                            }
                            val now = android.os.SystemClock.elapsedRealtime()
                            if (now - lastSaved >= 1200L) {
                                lastSaved = now
                                val expectedChapter = latestChapter
                                if (!latestPageMode) {
                                    evaluateJavascript("(function(){var d=document.scrollingElement||document.documentElement;return Math.max(0,Math.min(1,window.scrollY/Math.max(1,d.scrollHeight-window.innerHeight)));})()") { result ->
                                        if (expectedChapter == latestChapter) {
                                            result.trim('\"').toFloatOrNull()?.coerceIn(0f, 1f)?.let { frac ->
                                                onEvent(ReaderViewportEvent.ChapterFractionUpdated(frac))
                                            }
                                        }
                                    }
                                }
                                onEvent(ReaderViewportEvent.CaptureAnchor)
                                db.updateEpubPosition(book.id, expectedChapter, newY)
                            }
                        }
                        setFindListener { active, total, _ ->
                            onEvent(ReaderViewportEvent.SearchProgress(active + 1, total))
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val target = request?.url ?: return true
                                if (target.scheme == "https" && target.host == "librarium.local" &&
                                    !target.encodedFragment.isNullOrBlank()) {
                                    val path = runCatching {
                                        URLDecoder.decode(target.encodedPath.orEmpty().removePrefix("/"), "UTF-8")
                                    }.getOrNull() ?: return true
                                    val id = runCatching {
                                        URLDecoder.decode(target.encodedFragment, "UTF-8")
                                    }.getOrNull() ?: return true
                                    val fromExtractor = runCatching {
                                        if (path == latestChapterPath) {
                                            EpubFootnoteExtractor.findFootnoteByHref(archive.rawChapter(latestChapter), "#$id")
                                        } else {
                                            null
                                        }
                                    }.getOrNull()
                                    val resolved = fromExtractor ?: archive.footnoteEntryText(path, id)?.let { text ->
                                        EpubFootnote(id = id, label = id.removePrefix("fn").removePrefix("-").ifBlank { "•" }, text = text)
                                    } ?: runCatching {
                                        EpubFootnoteExtractor.findFootnoteByHref(String(archive.readEntry(path)), "#$id")
                                    }.getOrNull()
                                    if (resolved != null) {
                                        onEvent(ReaderViewportEvent.OpenFootnote(resolved))
                                    }
                                }
                                return true
                            }
                            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                val url = request?.url ?: return null
                                if (url.scheme != "https" || url.host != "librarium.local")
                                    return WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                                val path = URLDecoder.decode(url.encodedPath.orEmpty().removePrefix("/"), "UTF-8")
                                if (path.isBlank()) return null
                                if (path.startsWith(CustomFontLoader.VIRTUAL_PREFIX)) {
                                    val fontName = path.removePrefix(CustomFontLoader.VIRTUAL_PREFIX)
                                    val fontFile = latestCustomFontFile?.takeIf { it.name == fontName }
                                        ?: CustomFontLoader.resolveFontFile(context.filesDir, fontName)
                                        ?: return WebResourceResponse("text/plain", "UTF-8", 404, "Not found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                                    val mime = if (fontFile.extension.equals("otf", ignoreCase = true)) "font/otf" else "font/ttf"
                                    return runCatching {
                                        WebResourceResponse(mime, null, FileInputStream(fontFile))
                                    }.getOrElse {
                                        WebResourceResponse("text/plain", "UTF-8", 404, "Not found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                                    }
                                }
                                return try {
                                    val bytes = archive.readEntry(path)
                                    WebResourceResponse(archive.mime(path), null, ByteArrayInputStream(bytes))
                                } catch (_: Exception) {
                                    WebResourceResponse("text/plain", "UTF-8", 404, "Not found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                                }
                            }
                            override fun onPageFinished(view: WebView?, url: String?) {
                                val chapterAtLoad = latestChapter
                                view?.postDelayed({
                                    if (latestChapter == chapterAtLoad)
                                        view.evaluateJavascript(
                                            ReadingHighlights.script(db.readerNotes(book.id), chapterAtLoad), null)
                                }, 650L)
                                val knownIdsJson = org.json.JSONArray(latestChapterFootnotes.map { it.id }).toString()
                                view?.evaluateJavascript(
                                    """(function(){
                                        window.__librariumKnownFootnoteIds = $knownIdsJson;
                                        if(window.__librariumFootnoteHook)return;
                                        window.__librariumFootnoteHook=true;
                                        document.addEventListener('click',function(e){
                                            var a=e.target.closest&&e.target.closest('a[href]');
                                            if(!a)return;
                                            var href=a.getAttribute('href')||'';
                                            if(href.charAt(0)!=='#')return;
                                            var id;try{id=decodeURIComponent(href.slice(1))}catch(err){return}
                                            var target=document.getElementById(id);
                                            var known=window.__librariumKnownFootnoteIds||[];
                                            var isKnown=known.indexOf(id)!==-1;
                                            var targetTag=target&&target.tagName?target.tagName.toLowerCase():'';
                                            var targetRole=target?(target.getAttribute('epub:type')||'')+' '+(target.getAttribute('role')||'')+' '+(target.className||''):'';
                                            var marker=(a.getAttribute('epub:type')||'')+' '+(a.getAttribute('role')||'')+' '+(a.className||'')+' '+id+' '+targetRole;
                                            var looksLikeNote=isKnown||targetTag==='aside'||/noteref|footnote|endnote|doc-noteref|doc-footnote|przypis|fn[-_]?[0-9]|note[-_]?[0-9]/i.test(marker);
                                            if(!looksLikeNote)return;
                                            var value=target?(target.innerText||target.textContent||'').trim():'';
                                            if(!value && !isKnown)return;
                                            window.__librariumFootnoteHref=href;
                                            window.__librariumFootnoteText=value.slice(0,4000);
                                            e.preventDefault();e.stopPropagation();
                                        },true);
                                    })();""".trimIndent(), null
                                )
                                if (latestPageMode) {
                                    view?.postDelayed({
                                        if (latestChapter != chapterAtLoad) return@postDelayed
                                        view.evaluateJavascript("(function(){return Math.max(1, Math.ceil(document.documentElement.scrollWidth / window.innerWidth));})()") { result ->
                                            if (latestChapter != chapterAtLoad) return@evaluateJavascript
                                            val jump = latestPendingJump?.takeIf { it.overridesSavedAnchor(chapterAtLoad) }
                                            val detectedCount = result.trim('"').toIntOrNull()?.coerceIn(1, 100000) ?: 1
                                            onEvent(ReaderViewportEvent.PageCountDetected(detectedCount))
                                            val toEnd = latestJumpToEnd
                                            onEvent(ReaderViewportEvent.ConsumeJumpToEnd)
                                            val fallback = when {
                                                jump != null -> jump.pageIndex(detectedCount)
                                                toEnd -> detectedCount - 1
                                                else -> ReadingPosition.page(latestChapterFraction, detectedCount)
                                            }
                                            val saved = if (toEnd || jump != null) null else EpubAnchors.parse(
                                                prefs.getString("anchor_" + book.id, null), latestChapter)
                                            fun showPage(index: Int, alreadyScrolled: Boolean) {
                                                val safeIndex = index.coerceIn(0, detectedCount - 1)
                                                onEvent(ReaderViewportEvent.PageRestored(safeIndex, ReadingPosition.fraction(safeIndex, detectedCount)))
                                                if (!alreadyScrolled) view.evaluateJavascript(
                                                    "window.scrollTo($safeIndex * window.innerWidth, 0);", null)
                                                prefs.edit { putInt("page_" + book.id, safeIndex) }
                                                if (jump != null) {
                                                    onEvent(ReaderViewportEvent.ConsumePendingJump)
                                                    jump.highlightQuery?.let { phrase ->
                                                        view.postDelayed({
                                                            if (latestChapter == chapterAtLoad) view.findAllAsync(phrase)
                                                        }, 250L)
                                                    }
                                                    view.postDelayed({
                                                        if (latestChapter == chapterAtLoad) onEvent(ReaderViewportEvent.CaptureAnchor)
                                                    }, 300L)
                                                }
                                            }
                                            if (saved == null) showPage(fallback, false)
                                            else view.evaluateJavascript(EpubAnchors.restoreScript(saved, true)) { raw ->
                                                val found = raw.trim('"').toIntOrNull()
                                                if (found != null && found in 0 until detectedCount)
                                                    showPage(found, true)
                                                else showPage(fallback, false)
                                            }
                                        }
                                    }, 200)
                                } else view?.postDelayed({
                                    if (latestChapter != chapterAtLoad) return@postDelayed
                                    val jump = latestPendingJump?.takeIf {
                                        it.overridesSavedAnchor(chapterAtLoad)
                                    }
                                    fun fallbackScroll() {
                                        if (jump?.scrollY != null) {
                                            view.scrollTo(0, jump.scrollY)
                                        } else if (latestChapterFraction > 0f || latestRestoreScroll == 0 || jump != null) {
                                            val fraction = (jump?.fraction ?: latestChapterFraction).coerceIn(0f, 1f)
                                            view.evaluateJavascript("(function(){var d=document.scrollingElement||document.documentElement;window.scrollTo(0,Math.round($fraction*Math.max(0,d.scrollHeight-window.innerHeight)));})()", null)
                                        } else view.scrollTo(0, latestRestoreScroll)
                                    }
                                    val saved = if (jump == null) EpubAnchors.parse(
                                        prefs.getString("anchor_" + book.id, null), latestChapter) else null
                                    if (saved == null) fallbackScroll()
                                    else view.evaluateJavascript(EpubAnchors.restoreScript(saved, false)) { raw ->
                                        if (raw.trim('"') != "ok") fallbackScroll()
                                    }
                                    if (jump != null) {
                                        onEvent(ReaderViewportEvent.ConsumePendingJump)
                                        jump.highlightQuery?.let { phrase ->
                                            view.postDelayed({
                                                if (latestChapter == chapterAtLoad) view.findAllAsync(phrase)
                                            }, 260L)
                                        }
                                        view.postDelayed({
                                            if (latestChapter == chapterAtLoad) onEvent(ReaderViewportEvent.CaptureAnchor)
                                        }, 350L)
                                    }
                                }, 180)
                            }
                        }
                    }.also {
                        activeWebView = it
                        onEvent(ReaderViewportEvent.WebViewChanged(it))
                    }
                },
                update = { view ->
                    if (view.tag != marker) {
                        view.tag = marker
                        val rawHtml = archive.html(
                            safeChapter, fontSize.toInt(), mode == 1, mode == 2,
                            textWidth.toInt(), innerPadding.toInt(), lineHeight, fontChoice,
                            pageMode, columnCount, mode, if (mode == 6) palette else null
                        )
                        val bionicHtml = BionicHtmlProcessor.apply(rawHtml, focusConfig.bionicStrength)
                        val content = activeCustomFontFile?.let { fontFile ->
                            CustomFontLoader.injectFontCss(bionicHtml, fontFile)
                        } ?: bionicHtml
                        view.loadDataWithBaseURL(
                            "https://librarium.local/$chapterPath", content,
                            "text/html", "UTF-8", null
                        )
                    }
                },
                onRelease = { view ->
                    if (activeWebView === view) activeWebView = null
                    onEvent(ReaderViewportEvent.WebViewChanged(null))
                    view.stopLoading()
                    view.loadUrl("about:blank")
                    view.onPause()
                    view.removeAllViews()
                    view.destroy()
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text("Nie udało się otworzyć EPUB. Plik może być uszkodzony lub zabezpieczony DRM.",
                modifier = Modifier.padding(25.dp), color = foreground)
        }
        "pdf" -> if (pdfCount > 0) {
            val pdfFocusRequester = remember { FocusRequester() }
            LaunchedEffect(book.id, pdfCount) {
                runCatching { pdfFocusRequester.requestFocus() }
            }
            val pdfTapResolver: (Float, Float, Float, Float) -> Unit = { x, y, w, h ->
                onExecuteTapAction(ReaderTapZones.resolve(x, y, w, h, tapZonePercent, prefs), false)
            }
            Box(
                Modifier.fillMaxSize()
                    .focusRequester(pdfFocusRequester)
                    .focusable()
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown) {
                            when (keyEvent.key) {
                                Key.DirectionRight, Key.PageDown -> { onTurnPdf(1); true }
                                Key.DirectionLeft, Key.PageUp -> { onTurnPdf(-1); true }
                                else -> false
                            }
                        } else false
                    }
            ) {
                if (pdfColumns == 2) {
                    val (left, right) = PdfSpread.pages(pdfPage, pdfCount, true)
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            if (left != null) PdfCanvas(book, left, background, 1350, pdfCrop, tapZonePercent, onTurnPdf, pdfTapResolver)
                        }
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            if (right != null) PdfCanvas(book, right, background, 1350, pdfCrop, tapZonePercent, onTurnPdf, pdfTapResolver)
                        }
                    }
                } else PdfCanvas(book, pdfPage, background, 2000, pdfCrop, tapZonePercent, onTurnPdf, pdfTapResolver)
            }
        } else Text("PDF jest uszkodzony lub zabezpieczony.", modifier = Modifier.padding(24.dp), color = foreground)
        "cbz" -> if (cbzArchive != null && cbzCount > 0) {
            val cbzFocusRequester = remember { FocusRequester() }
            LaunchedEffect(book.id, cbzCount) {
                runCatching { cbzFocusRequester.requestFocus() }
            }
            val cbzTapResolver: (Float, Float, Float, Float) -> Unit = { x, y, w, h ->
                onExecuteTapAction(ReaderTapZones.resolve(x, y, w, h, tapZonePercent, prefs), mangaRtl)
            }
            Box(
                Modifier.fillMaxSize()
                    .focusRequester(cbzFocusRequester)
                    .focusable()
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown) {
                            when (keyEvent.key) {
                                Key.DirectionRight -> { onTurnCbz(if (mangaRtl) -1 else 1); true }
                                Key.DirectionLeft -> { onTurnCbz(if (mangaRtl) 1 else -1); true }
                                Key.PageDown -> { onTurnCbz(1); true }
                                Key.PageUp -> { onTurnCbz(-1); true }
                                else -> false
                            }
                        } else false
                    }
            ) {
                if (cbzColumns == 2) {
                    val (first, second) = PdfSpread.pages(cbzPage, cbzCount, true)
                    val left = if (mangaRtl) second else first
                    val right = if (mangaRtl) first else second
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            if (left != null) CbzCanvas(cbzArchive, book.id, left, background, 1350, 2200, tapZonePercent, onTurnCbz, cbzAutoCrop, mangaRtl, cbzTapResolver)
                        }
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            if (right != null) CbzCanvas(cbzArchive, book.id, right, background, 1350, 2200, tapZonePercent, onTurnCbz, cbzAutoCrop, mangaRtl, cbzTapResolver)
                        }
                    }
                } else {
                    CbzCanvas(cbzArchive, book.id, cbzPage, background, 2000, 2600, tapZonePercent, onTurnCbz, cbzAutoCrop, mangaRtl, cbzTapResolver)
                }
            }
        } else Text("Nie udało się otworzyć archiwum CBZ.", modifier = Modifier.padding(24.dp), color = foreground)
    }
}

@Composable
private fun ReaderTopBar(
    bookTitle: String,
    bookFormat: String,
    availableWidthDp: Int,
    speaking: Boolean,
    ambientActive: Boolean,
    ambientPreset: AmbientSoundPreset,
    focusTimerRunning: Boolean,
    pdfOcrBusy: Boolean,
    pdfSpread: Boolean,
    mangaRtl: Boolean,
    cbzAutoCrop: Boolean,
    cbzSpread: Boolean,
    bookmarkCompanion: Boolean,
    focusConfig: ReadingFocusConfig,
    showTimeline: Boolean,
    expeditionActive: Boolean,
    flashcardCount: Int,
    showReaderMenu: Boolean,
    onAction: (ReaderTopBarAction) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = if (availableWidthDp >= 980) 12.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PixelRpgIconButton(
                icon = PixelIconKind.CLOSE,
                contentDescription = "Zamknij książkę",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = { onAction(ReaderTopBarAction.Close) }
            )
            Box(Modifier.width(3.dp).height(26.dp).background(MaterialTheme.colorScheme.primary))
            PixelIcon16(
                kind = PixelIconKind.BOOK,
                tint = MaterialTheme.colorScheme.primary,
                secondaryTint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = "EKWIPUNEK SKRYBY  /  " + bookFormat.uppercase(),
                    fontSize = 9.sp,
                    letterSpacing = 1.1.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = bookTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontFamily = FontFamily.Serif,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (bookFormat == "epub") {
                if (availableWidthDp >= 980) {
                    PixelRpgIconButton(
                        icon = PixelIconKind.SOUND,
                        contentDescription = "Czytaj na głos",
                        active = speaking,
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { onAction(ReaderTopBarAction.ReadAloud) }
                    )
                    PixelRpgIconButton(
                        icon = PixelIconKind.PLUS,
                        contentDescription = "Dodaj zakładkę",
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { onAction(ReaderTopBarAction.AddBookmark) }
                    )
                    PixelRpgIconButton(
                        icon = PixelIconKind.SEARCH,
                        contentDescription = "Wyszukaj",
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { onAction(ReaderTopBarAction.ShowSearch) }
                    )
                    PixelRpgIconButton(
                        icon = PixelIconKind.LIST,
                        contentDescription = "Spis treści",
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { onAction(ReaderTopBarAction.ShowToc) }
                    )
                    PixelRpgIconButton(
                        icon = PixelIconKind.EDIT,
                        contentDescription = "Notatki",
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { onAction(ReaderTopBarAction.ShowNotes) }
                    )
                    PixelRpgIconButton(
                        icon = PixelIconKind.SCROLL,
                        contentDescription = "Zakładki",
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { onAction(ReaderTopBarAction.ShowBookmarks) }
                    )
                    PixelRpgIconButton(
                        icon = PixelIconKind.DICTIONARY,
                        contentDescription = "Słownik i fiszki",
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { onAction(ReaderTopBarAction.OpenDictionary) }
                    )
                }
                PixelRpgIconButton(
                    icon = PixelIconKind.HOURGLASS,
                    contentDescription = "Timer skupienia i dźwięki tła",
                    active = focusTimerRunning || (ambientActive && ambientPreset != AmbientSoundPreset.OFF),
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { onAction(ReaderTopBarAction.ShowFocusTimer) }
                )
                PixelRpgIconButton(
                    icon = PixelIconKind.PALETTE,
                    contentDescription = "Typografia i motyw",
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { onAction(ReaderTopBarAction.ShowAppearance) }
                )
            } else if (bookFormat == "pdf") {
                PixelRpgIconButton(
                    icon = PixelIconKind.GRID,
                    contentDescription = "Miniatury PDF",
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { onAction(ReaderTopBarAction.ShowPdfThumbnails) }
                )
                if (availableWidthDp >= 980) {
                    PixelRpgButton(
                        text = "Marginesy",
                        onClick = { onAction(ReaderTopBarAction.ShowPdfCrop) },
                        primary = false
                    )
                    PixelRpgIconButton(
                        icon = PixelIconKind.DICTIONARY,
                        contentDescription = "OCR offline",
                        tint = MaterialTheme.colorScheme.onSurface,
                        enabled = !pdfOcrBusy,
                        onClick = { onAction(ReaderTopBarAction.RequestPdfOcr) }
                    )
                    PixelRpgIconButton(
                        icon = PixelIconKind.SEARCH,
                        contentDescription = "Przejdź do strony",
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { onAction(ReaderTopBarAction.ShowPdfJump) }
                    )
                    PixelRpgIconButton(
                        icon = PixelIconKind.BOOK,
                        contentDescription = "Rozkładówka PDF",
                        active = pdfSpread,
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { onAction(ReaderTopBarAction.TogglePdfSpread) }
                    )
                }
                PixelRpgIconButton(
                    icon = PixelIconKind.HOURGLASS,
                    contentDescription = "Timer skupienia i dźwięki tła",
                    active = focusTimerRunning || (ambientActive && ambientPreset != AmbientSoundPreset.OFF),
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { onAction(ReaderTopBarAction.ShowFocusTimer) }
                )
            } else if (bookFormat == "cbz") {
                if (availableWidthDp >= 980) {
                    PixelRpgChip(
                        label = if (mangaRtl) "Kierunek: RTL (Manga)" else "Kierunek: LTR",
                        selected = mangaRtl,
                        onClick = { onAction(ReaderTopBarAction.ToggleMangaRtl) }
                    )
                    PixelRpgChip(
                        label = if (cbzAutoCrop) "Auto-Crop: Wł." else "Auto-Crop",
                        selected = cbzAutoCrop,
                        onClick = { onAction(ReaderTopBarAction.ToggleCbzAutoCrop) }
                    )
                    PixelRpgIconButton(
                        icon = PixelIconKind.SEARCH,
                        contentDescription = "Przejdź do strony",
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { onAction(ReaderTopBarAction.ShowCbzJump) }
                    )
                    PixelRpgIconButton(
                        icon = PixelIconKind.BOOK,
                        contentDescription = "Rozkładówka CBZ",
                        active = cbzSpread,
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { onAction(ReaderTopBarAction.ToggleCbzSpread) }
                    )
                }
                PixelRpgIconButton(
                    icon = PixelIconKind.HOURGLASS,
                    contentDescription = "Timer skupienia i dźwięki tła",
                    active = focusTimerRunning || (ambientActive && ambientPreset != AmbientSoundPreset.OFF),
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { onAction(ReaderTopBarAction.ShowFocusTimer) }
                )
            }
            if (availableWidthDp >= 720) {
                if (ambientActive && ambientPreset != AmbientSoundPreset.OFF) {
                    PixelRpgChip(
                        label = ambientPreset.label,
                        selected = true,
                        leadingIcon = PixelIconKind.SOUND,
                        onClick = { onAction(ReaderTopBarAction.ShowFocusTimer) }
                    )
                }
                PixelRpgChip(
                    label = if (bookmarkCompanion) "Tryb 100% Skupienia" else "Pokaż mini-pupila",
                    selected = !bookmarkCompanion,
                    leadingIcon = PixelIconKind.COMPANION,
                    onClick = { onAction(ReaderTopBarAction.ToggleBookmarkCompanion) }
                )
            }
            if (availableWidthDp < 980) {
                Box {
                    PixelRpgIconButton(
                        icon = PixelIconKind.MORE,
                        contentDescription = "Więcej narzędzi",
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { onAction(ReaderTopBarAction.SetMenu(true)) }
                    )
                    DropdownMenu(
                        expanded = showReaderMenu,
                        onDismissRequest = { onAction(ReaderTopBarAction.SetMenu(false)) },
                        shape = RectangleShape,
                        containerColor = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        if (bookFormat == "epub") {
                            DropdownMenuItem(
                                text = { Text(if (speaking) "Zatrzymaj czytanie" else "Czytaj na głos") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ReadAloud) }
                            )
                            DropdownMenuItem(
                                text = { Text("Dodaj zakładkę") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.AddBookmark) }
                            )
                            DropdownMenuItem(
                                text = { Text("Wyszukaj w książce") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ShowSearch) }
                            )
                            DropdownMenuItem(
                                text = { Text("Spis treści") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ShowToc) }
                            )
                            DropdownMenuItem(
                                text = { Text("Zakładki") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ShowBookmarks) }
                            )
                            DropdownMenuItem(
                                text = { Text("Notatki i zaznaczenia") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ShowNotes) }
                            )
                            DropdownMenuItem(
                                text = { Text("Słownik i fiszki ($flashcardCount)") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.OpenDictionary) }
                            )
                        } else if (bookFormat == "cbz") {
                            DropdownMenuItem(
                                text = { Text("Przejdź do strony") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ShowCbzJump) }
                            )
                            DropdownMenuItem(
                                text = { Text("Jedna / dwie strony") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ToggleCbzSpread) }
                            )
                            DropdownMenuItem(
                                text = { Text(if (mangaRtl) "Kierunek: RTL (Manga) ✓" else "Kierunek: RTL (Manga)") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ToggleMangaRtl) }
                            )
                            DropdownMenuItem(
                                text = { Text(if (cbzAutoCrop) "Auto-Crop marginesów ✓" else "Auto-Crop marginesów") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ToggleCbzAutoCrop) }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Przytnij marginesy") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ShowPdfCrop) }
                            )
                            DropdownMenuItem(
                                text = { Text("Rozpoznaj tekst (OCR)") },
                                enabled = !pdfOcrBusy,
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.RequestPdfOcr) }
                            )
                            DropdownMenuItem(
                                text = { Text("Przejdź do strony") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ShowPdfJump) }
                            )
                            DropdownMenuItem(
                                text = { Text("Jedna / dwie strony") },
                                onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.TogglePdfSpread) }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (bookmarkCompanion) "Tryb 100% Skupienia" else "Pokaż mini-pupila") },
                            onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ToggleBookmarkCompanion) }
                        )
                        DropdownMenuItem(
                            text = { Text("Skupienie (Bionic / Linijka)") },
                            onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ShowFocusTools) }
                        )
                        DropdownMenuItem(
                            text = { Text("Postacie") },
                            onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ShowDramatis) }
                        )
                        DropdownMenuItem(
                            text = { Text("Wyprawa") },
                            onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ShowExpeditionPicker) }
                        )
                        DropdownMenuItem(
                            text = { Text("Dźwięki tła (${if (ambientActive) ambientPreset.label else "Cisza"})") },
                            onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ShowFocusTimer) }
                        )
                        DropdownMenuItem(
                            text = { Text(if (showTimeline) "Ukryj postęp" else "Pokaż postęp") },
                            onClick = { onAction(ReaderTopBarAction.SetMenu(false)); onAction(ReaderTopBarAction.ToggleTimeline) }
                        )
                    }
                }
            } else {
                PixelRpgIconButton(
                    icon = PixelIconKind.CANDLE,
                    contentDescription = "Skupienie",
                    active = focusConfig.bionicStrength != BionicStrength.OFF || focusConfig.rulerEnabled,
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { onAction(ReaderTopBarAction.ShowFocusTools) }
                )
                PixelRpgIconButton(
                    icon = PixelIconKind.SHIELD,
                    contentDescription = "Postacie",
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { onAction(ReaderTopBarAction.ShowDramatis) }
                )
                PixelRpgIconButton(
                    icon = PixelIconKind.SCROLL,
                    contentDescription = if (showTimeline) "Ukryj postęp" else "Pokaż postęp",
                    active = showTimeline,
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { onAction(ReaderTopBarAction.ToggleTimeline) }
                )
            }
            PixelRpgIconButton(
                icon = PixelIconKind.SWORD,
                contentDescription = "Wyprawa",
                active = expeditionActive,
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = { onAction(ReaderTopBarAction.ShowExpeditionPicker) }
            )
            PixelRpgIconButton(
                icon = PixelIconKind.SPARK,
                contentDescription = "Tryb skupienia",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = { onAction(ReaderTopBarAction.EnterFocusMode) }
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(MaterialTheme.colorScheme.outline)
        )
    }
}

private data class ReaderAppearanceValues(
    val fontSize: Float,
    val textWidth: Float,
    val innerPadding: Float,
    val lineHeight: Float,
    val mode: Int,
    val fontChoice: Int,
    val savedPersonalProfile: Boolean,
    val pageMode: Boolean,
    val adaptiveSpread: Boolean,
    val requestedSpread: Boolean,
    val columnCount: Int,
    val availableWidthDp: Int,
    val customFontPath: String,
    val brightnessPercent: Float,
    val amberTint: Float,
    val showTimeline: Boolean,
    val tapZonePercent: Int,
    val tapZonesRevision: Int,
    val volumeKeysTurnPages: Boolean,
    val reducedMotion: Boolean,
    val ttsSpeed: Float,
    val turnAnimation: Int,
    val turnDuration: Float,
    val pageFrameMode: Int,
    val bookmarkCompanion: Boolean,
    val focusConfig: ReadingFocusConfig,
    val ambientPreset: AmbientSoundPreset,
    val ambientActive: Boolean,
    val ambientVolume: Float
)

private sealed interface ReaderAppearanceAction {
    data class ApplyPreset(val preset: ReadingPreset) : ReaderAppearanceAction
    data object SaveProfile : ReaderAppearanceAction
    data object LoadProfile : ReaderAppearanceAction
    data class PageMode(val enabled: Boolean) : ReaderAppearanceAction
    data object AdaptiveSpread : ReaderAppearanceAction
    data class ManualSpread(val twoPages: Boolean) : ReaderAppearanceAction
    data class FontSize(val value: Float) : ReaderAppearanceAction
    data class TextWidth(val value: Float) : ReaderAppearanceAction
    data class InnerPadding(val value: Float) : ReaderAppearanceAction
    data class LineHeight(val value: Float) : ReaderAppearanceAction
    data class FontChoice(val index: Int) : ReaderAppearanceAction
    data class CustomFontPath(val path: String) : ReaderAppearanceAction
    data class Brightness(val value: Float) : ReaderAppearanceAction
    data class AmberTint(val value: Float) : ReaderAppearanceAction
    data class Mode(val mode: Int) : ReaderAppearanceAction
    data class ShowTimeline(val enabled: Boolean) : ReaderAppearanceAction
    data class TapZonePercent(val percent: Int) : ReaderAppearanceAction
    data object IncrementTapZones : ReaderAppearanceAction
    data class VolumeKeys(val enabled: Boolean) : ReaderAppearanceAction
    data class ReducedMotion(val enabled: Boolean) : ReaderAppearanceAction
    data class TtsSpeed(val speed: Float) : ReaderAppearanceAction
    data class TurnAnimation(val index: Int) : ReaderAppearanceAction
    data class TurnDuration(val ms: Float) : ReaderAppearanceAction
    data class PageFrameMode(val frameId: Int) : ReaderAppearanceAction
    data class BookmarkCompanion(val enabled: Boolean) : ReaderAppearanceAction
    data class FocusConfig(val config: ReadingFocusConfig) : ReaderAppearanceAction
    data class SelectAmbientPreset(val preset: AmbientSoundPreset) : ReaderAppearanceAction
    data class UpdateAmbientVolume(val volume: Float) : ReaderAppearanceAction
    data object Dismiss : ReaderAppearanceAction
}

@Composable
private fun ReaderAppearanceDialog(
    values: ReaderAppearanceValues,
    bookFormat: String,
    prefs: SharedPreferences,
    availableCustomFonts: List<File>,
    onAction: (ReaderAppearanceAction) -> Unit
) {
    ReaderRpgDialog(
        onDismiss = { onAction(ReaderAppearanceAction.Dismiss) },
        title = "Twoja idealna strona",
        subtitle = "TYPOGRAFIA I UKŁAD",
        icon = PixelIconKind.PALETTE,
        maxWidth = 600.dp,
        actions = {
            PixelRpgButton(
                text = "Gotowe",
                onClick = { onAction(ReaderAppearanceAction.Dismiss) },
                primary = true
            )
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 500.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Szybkie profile czytania", fontWeight = FontWeight.SemiBold)
            Text(
                text = "Dopasowane do 13-calowego tabletu; zmiany zapisują się osobno dla książki.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ReadingPresets.presets.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { preset ->
                        PixelRpgButton(
                            text = preset.title,
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = { onAction(ReaderAppearanceAction.ApplyPreset(preset)) }
                        )
                    }
                    if (pair.size < 2) Spacer(Modifier.weight(1f))
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PixelRpgButton(
                    text = "Zapisz mój profil",
                    primary = false,
                    onClick = { onAction(ReaderAppearanceAction.SaveProfile) }
                )
                if (values.savedPersonalProfile) {
                    PixelRpgButton(
                        text = "Wczytaj profil",
                        primary = false,
                        onClick = { onAction(ReaderAppearanceAction.LoadProfile) }
                    )
                }
            }
            Text("Tryb czytania", fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PixelRpgChip(
                    label = "Strony",
                    selected = values.pageMode,
                    onClick = { onAction(ReaderAppearanceAction.PageMode(true)) }
                )
                PixelRpgChip(
                    label = "Przewijanie",
                    selected = !values.pageMode,
                    onClick = { onAction(ReaderAppearanceAction.PageMode(false)) }
                )
            }
            if (values.pageMode) {
                Text(
                    text = "Układ książki: ${if (values.columnCount == 2) "dwie strony" else "jedna strona"}",
                    fontSize = 13.sp
                )
                PixelRpgChip(
                    label = "Automatyczny · szerokość okna",
                    selected = values.adaptiveSpread,
                    onClick = { onAction(ReaderAppearanceAction.AdaptiveSpread) }
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PixelRpgChip(
                        label = "Dwie strony",
                        selected = !values.adaptiveSpread && values.requestedSpread,
                        onClick = { onAction(ReaderAppearanceAction.ManualSpread(true)) }
                    )
                    PixelRpgChip(
                        label = "Jedna strona",
                        selected = !values.adaptiveSpread && !values.requestedSpread,
                        onClick = { onAction(ReaderAppearanceAction.ManualSpread(false)) }
                    )
                }
                if (values.availableWidthDp < 840) {
                    Text(
                        text = "Przy wąskim oknie czytnik chroni czytelność i pokazuje jedną stronę.",
                        fontSize = 11.sp
                    )
                }
            }
            Text("Rozmiar czcionki: ${values.fontSize.roundToInt()}%")
            PixelRpgSlider(
                value = values.fontSize,
                onValueChange = { onAction(ReaderAppearanceAction.FontSize(it)) },
                valueRange = 80f..180f,
                segments = 16,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Szerokość tekstu: ${values.textWidth.roundToInt()} dp", fontSize = 13.sp)
            PixelRpgSlider(
                value = values.textWidth,
                onValueChange = { onAction(ReaderAppearanceAction.TextWidth(it)) },
                valueRange = 480f..1000f,
                segments = 14,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Marginesy wewnętrzne: ${values.innerPadding.roundToInt()} dp", fontSize = 13.sp)
            PixelRpgSlider(
                value = values.innerPadding,
                onValueChange = { onAction(ReaderAppearanceAction.InnerPadding(it)) },
                valueRange = 12f..64f,
                segments = 14,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Interlinia: ${(values.lineHeight * 100).roundToInt()}%", fontSize = 13.sp)
            PixelRpgSlider(
                value = values.lineHeight,
                onValueChange = { onAction(ReaderAppearanceAction.LineHeight(it)) },
                valueRange = 1.3f..2.1f,
                segments = 16,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Krój czcionki", fontSize = 13.sp)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Georgia", "Serif", "Sans").forEachIndexed { index, label ->
                    PixelRpgChip(
                        label = label,
                        selected = values.fontChoice == index,
                        onClick = { onAction(ReaderAppearanceAction.FontChoice(index)) }
                    )
                }
            }
            if (availableCustomFonts.isNotEmpty()) {
                Text("Własna czcionka (files/fonts)", fontSize = 12.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PixelRpgChip(
                        label = "Domyślna",
                        selected = values.customFontPath.isBlank(),
                        onClick = { onAction(ReaderAppearanceAction.CustomFontPath("")) }
                    )
                    availableCustomFonts.forEach { file ->
                        PixelRpgChip(
                            label = file.nameWithoutExtension,
                            selected = values.customFontPath == file.name || values.customFontPath == file.absolutePath,
                            onClick = { onAction(ReaderAppearanceAction.CustomFontPath(file.name)) }
                        )
                    }
                }
            }
            Text("Jasność ekranu tabletu", fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Własna jasność w czytniku", fontSize = 12.sp, modifier = Modifier.weight(1f))
                PixelRpgSwitch(
                    checked = values.brightnessPercent >= 0f,
                    onCheckedChange = { enabled ->
                        onAction(ReaderAppearanceAction.Brightness(if (enabled) 45f else -1f))
                    }
                )
            }
            if (values.brightnessPercent >= 0f) {
                Text("${values.brightnessPercent.roundToInt()}%", fontSize = 11.sp)
                PixelRpgSlider(
                    value = values.brightnessPercent.coerceIn(5f, 100f),
                    onValueChange = { onAction(ReaderAppearanceAction.Brightness(it)) },
                    valueRange = 5f..100f,
                    segments = 16,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    text = "Jasność sterowana przez system Android",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Ciepłe światło wieczorne (filtr bursztynowy): ${(values.amberTint * 100).roundToInt()}%",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            PixelRpgSlider(
                value = values.amberTint.coerceIn(0f, 0.60f),
                onValueChange = { onAction(ReaderAppearanceAction.AmberTint(it)) },
                valueRange = 0f..0.60f,
                segments = 14,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Kolor papieru i tekstu")
            ReadingPalettes.choices.chunked(3).forEachIndexed { rowIndex, choices ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    choices.forEachIndexed { column, p ->
                        val index = rowIndex * 3 + column
                        PixelRpgChip(
                            label = p.name,
                            selected = values.mode == index,
                            onClick = { onAction(ReaderAppearanceAction.Mode(index)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            PixelRpgChip(
                label = "Mój papier",
                selected = values.mode == 6,
                onClick = { onAction(ReaderAppearanceAction.Mode(6)) }
            )
            Text(
                text = "Kolory własnego papieru edytujesz w Reader Studio → Wygląd. Tekst zawsze zachowuje wysoki kontrast.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Kontrast tekstu automatycznie dopasowany do wybranego tła.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Oś postępu całej książki", modifier = Modifier.weight(1f), fontSize = 12.sp)
                PixelRpgSwitch(
                    checked = values.showTimeline,
                    onCheckedChange = { onAction(ReaderAppearanceAction.ShowTimeline(it)) }
                )
            }
            Text(
                text = "Przesuń suwak i puść, aby przejść do wybranego miejsca. " +
                    "Rozdziały EPUB są ważone długością tekstu.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("Strefy dotykowe zmiany strony", fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0 to "Wyłączone", 13 to "Standardowe", 22 to "Duże").forEach { (percent, label) ->
                    PixelRpgChip(
                        label = label,
                        selected = values.tapZonePercent == percent,
                        onClick = { onAction(ReaderAppearanceAction.TapZonePercent(percent)) }
                    )
                }
            }
            Text(
                text = "Układ stref dotykowych 3×3 (dotknij, aby zmienić)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            key(values.tapZonesRevision) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (row in 0..2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            for (col in 0..2) {
                                val action = ReaderTapZones.actionForCell(prefs, row, col)
                                val cellLabel = ReaderTapZones.gridLabels[row][col]
                                PixelPanelSurface(
                                    modifier = Modifier.weight(1f),
                                    containerColor = if (action == TapAction.NONE) {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                                    },
                                    borderColor = if (action == TapAction.NONE) {
                                        MaterialTheme.colorScheme.outlineVariant
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                    onClick = {
                                        val all = TapAction.entries
                                        val next = all[(all.indexOf(action) + 1) % all.size]
                                        prefs.edit { putString(ReaderTapZones.gridKeys[row][col], next.key) }
                                        onAction(ReaderAppearanceAction.IncrementTapZones)
                                    }
                                ) {
                                    Text(
                                        text = "$cellLabel\n${action.label}",
                                        fontSize = 9.sp,
                                        lineHeight = 11.sp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Przewracanie stron klawiszami głośności", modifier = Modifier.weight(1f), fontSize = 12.sp)
                PixelRpgSwitch(
                    checked = values.volumeKeysTurnPages,
                    onCheckedChange = { onAction(ReaderAppearanceAction.VolumeKeys(it)) }
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ogranicz animacje", modifier = Modifier.weight(1f), fontSize = 12.sp)
                PixelRpgSwitch(
                    checked = values.reducedMotion,
                    onCheckedChange = { onAction(ReaderAppearanceAction.ReducedMotion(it)) }
                )
            }
            Text(
                text = "Czytanie na głos — tempo: " + ((values.ttsSpeed * 100).roundToInt()) + "%",
                fontWeight = FontWeight.SemiBold
            )
            PixelRpgSlider(
                value = values.ttsSpeed,
                onValueChange = { onAction(ReaderAppearanceAction.TtsSpeed(it)) },
                valueRange = .6f..1.8f,
                segments = 14,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Odtwarzanie tekstu używa zainstalowanego silnika Android TTS.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("Animacja przewracania stron", fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Bez animacji", "Przesuwanie", "Kartka").forEachIndexed { index, label ->
                    PixelRpgChip(
                        label = label,
                        selected = values.turnAnimation == index,
                        onClick = { onAction(ReaderAppearanceAction.TurnAnimation(index)) }
                    )
                }
            }
            if (!values.reducedMotion && values.turnAnimation != 0) {
                Text(
                    text = "Czas przewracania: " + values.turnDuration.roundToInt() + " ms",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PixelRpgSlider(
                    value = values.turnDuration,
                    onValueChange = { onAction(ReaderAppearanceAction.TurnDuration(it)) },
                    valueRange = 120f..850f,
                    segments = 14,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text("Obramowanie strony", fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    0 to "Czysta Strona",
                    1 to "Ornamenty Grimuaru",
                    2 to "Retro E-Ink"
                ).forEach { (frameId, frameLabel) ->
                    PixelRpgChip(
                        label = frameLabel,
                        selected = values.pageFrameMode == frameId,
                        onClick = { onAction(ReaderAppearanceAction.PageFrameMode(frameId)) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Mini-pupil na zakładce", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(
                        text = if (values.bookmarkCompanion) "Widoczny w rogu strony" else "Tryb 100% Skupienia aktywny",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                PixelRpgSwitch(
                    checked = values.bookmarkCompanion,
                    onCheckedChange = { onAction(ReaderAppearanceAction.BookmarkCompanion(it)) }
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FocusToolsSheetSection(
                config = values.focusConfig,
                showBionicControls = bookFormat == "epub",
                onConfigChange = { onAction(ReaderAppearanceAction.FocusConfig(it)) },
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            AmbientSoundscapeControls(
                selectedPreset = values.ambientPreset,
                isPlaying = values.ambientActive,
                volume = values.ambientVolume,
                onSelectPreset = { onAction(ReaderAppearanceAction.SelectAmbientPreset(it)) },
                onVolumeChange = { onAction(ReaderAppearanceAction.UpdateAmbientVolume(it)) }
            )
        }
    }
}

@Composable
private fun ReaderBottomBar(
    bookFormat: String,
    archive: EpubArchive?,
    showTimeline: Boolean,
    chapter: Int,
    chapterFraction: Float,
    chapterWords: List<Int>,
    pageMode: Boolean,
    pageIndex: Int,
    pageCount: Int,
    displayedPdfPage: Int,
    pdfCount: Int,
    pdfColumns: Int,
    displayedCbzPage: Int,
    cbzCount: Int,
    cbzColumns: Int,
    mangaRtl: Boolean,
    onSeekWholeBook: (Float) -> Unit,
    onTurnPage: (Int) -> Unit,
    onTurnPdf: (Int) -> Unit,
    onTurnCbz: (Int) -> Unit,
    onOpenPdfJump: () -> Unit,
    onOpenCbzJump: () -> Unit,
    onFinishEpubBook: () -> Unit,
    onFinishSpreadBook: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(MaterialTheme.colorScheme.outline)
        )
        if (showTimeline && bookFormat == "epub" && archive != null) {
            ReadingTimeline(
                progress = ReadingTimelinePosition.progress(chapter, chapterFraction, chapterWords),
                subtitle = "Rozdział " + (chapter + 1) + " z " + archive.chapters.size +
                    "  ·  " + (if (pageMode) "Strona " + (pageIndex + 1) + " z " + pageCount else "Przewijanie"),
                foreground = MaterialTheme.colorScheme.onSurface,
                accent = MaterialTheme.colorScheme.primary,
                onSeek = onSeekWholeBook
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (showTimeline && bookFormat == "pdf" && pdfCount > 0) {
            ReadingTimeline(
                progress = if (pdfCount <= 1) 0f else displayedPdfPage.toFloat() / (pdfCount - 1),
                subtitle = "PDF  ·  Strona " + (displayedPdfPage + 1) + " z " + pdfCount,
                foreground = MaterialTheme.colorScheme.onSurface,
                accent = MaterialTheme.colorScheme.primary,
                onSeek = onSeekWholeBook
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (showTimeline && bookFormat == "cbz" && cbzCount > 0) {
            ReadingTimeline(
                progress = if (cbzCount <= 1) 0f else displayedCbzPage.toFloat() / (cbzCount - 1),
                subtitle = if (mangaRtl) "CBZ RTL  ·  Strona " + (displayedCbzPage + 1) + " z " + cbzCount
                else "CBZ  ·  Strona " + (displayedCbzPage + 1) + " z " + cbzCount,
                foreground = MaterialTheme.colorScheme.onSurface,
                accent = MaterialTheme.colorScheme.primary,
                onSeek = onSeekWholeBook
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (bookFormat == "epub" && archive != null) {
            val bookProgress = ReadingTimelinePosition.progress(chapter, chapterFraction, chapterWords)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelRpgButton(
                    text = if (pageMode) "◀ Strona" else "◀ Poprzedni",
                    onClick = { onTurnPage(-1) },
                    primary = false,
                    enabled = chapter > 0 || (pageMode && pageIndex > 0)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (pageMode) "${pageIndex + 1} / $pageCount · ${(bookProgress * 100).roundToInt()}%"
                        else "${chapter + 1} / ${archive.chapters.size}",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(3.dp))
                    PixelSegmentedProgress(
                        fraction = bookProgress,
                        modifier = Modifier
                            .widthIn(max = 180.dp)
                            .fillMaxWidth()
                            .height(10.dp),
                        segments = 12
                    )
                    val totalMinutes = ReadingTime.remainingMinutes(chapterWords, chapter, chapterFraction)
                        .takeIf { it > 0 } ?: estimateRemainingMinutes(archive.chapters.size, chapter, chapterFraction)
                    val chapterMinutes = ReadingTime.chapterMinutes(
                        chapterWords.getOrElse(chapter) { 0 },
                        chapterFraction
                    ).takeIf { it > 0 } ?: estimateRemainingMinutes(1, 0, chapterFraction)
                    if (totalMinutes > 0 || chapterMinutes > 0) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "~${chapterMinutes} min w rozdziale · ~${totalMinutes} min do końca",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val atBookEnd = chapter >= archive.chapters.lastIndex && (!pageMode || pageIndex >= pageCount - 1)
                PixelRpgButton(
                    text = if (atBookEnd) "Ukończ tom ✓" else if (pageMode) "Strona ▶" else "Następny ▶",
                    onClick = {
                        if (atBookEnd) onFinishEpubBook() else onTurnPage(1)
                    },
                    primary = atBookEnd,
                    enabled = true
                )
            }
        }
        if (bookFormat == "pdf") {
            SpreadPageFooter(
                displayedPage = displayedPdfPage,
                totalCount = pdfCount,
                twoUp = pdfColumns == 2,
                onPrevious = { onTurnPdf(-1) },
                onNext = { onTurnPdf(1) },
                onOpenJump = onOpenPdfJump,
                onFinishBook = onFinishSpreadBook
            )
        }
        if (bookFormat == "cbz" && cbzCount > 0) {
            SpreadPageFooter(
                displayedPage = displayedCbzPage,
                totalCount = cbzCount,
                twoUp = cbzColumns == 2,
                onPrevious = { onTurnCbz(-1) },
                onNext = { onTurnCbz(1) },
                onOpenJump = onOpenCbzJump,
                onFinishBook = onFinishSpreadBook
            )
        }
    }
}

@Composable
private fun ReaderPdfCropDialog(
    pdfCrop: Float,
    pdfCropBusy: Boolean,
    onPdfCropChange: (Float) -> Unit,
    onResetCrop: () -> Unit,
    onAutoSuggestCrop: () -> Unit,
    onDismiss: () -> Unit
) {
    ReaderRpgDialog(
        onDismiss = onDismiss,
        title = "Przycinanie marginesów PDF",
        icon = PixelIconKind.SETTINGS,
        actions = {
            PixelRpgButton(
                text = "Reset",
                onClick = onResetCrop,
                primary = false
            )
            PixelRpgButton(
                text = "Gotowe",
                onClick = onDismiss,
                primary = true
            )
        }
    ) {
        Text(
            text = "Odetnij puste brzegi stron — przydatne na tablecie 13″. Wartość jest zapisywana tylko dla tej książki.",
            fontSize = 12.sp
        )
        Text("Przycięcie: ${pdfCrop.roundToInt()}% z każdej strony", fontSize = 12.sp)
        PixelRpgSlider(
            value = pdfCrop,
            onValueChange = onPdfCropChange,
            valueRange = 0f..12f,
            segments = 12,
            modifier = Modifier.fillMaxWidth()
        )
        PixelRpgButton(
            text = if (pdfCropBusy) "Analizuję stronę…" else "Automatycznie dobierz margines",
            icon = PixelIconKind.SPARK,
            primary = false,
            enabled = !pdfCropBusy,
            onClick = onAutoSuggestCrop
        )
        Text(
            text = "W przypadku ilustracji przy brzegu strony zmniejsz przycięcie.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun ReaderPdfOcrPanel(
    displayedPdfPage: Int,
    pdfOcrText: String,
    background: Color,
    foreground: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    ReaderSidePanel(
        title = "Tekst ze strony PDF (OCR offline)",
        background = background,
        foreground = foreground,
        onDismiss = onDismiss
    ) {
        Text(
            "Strona " + (displayedPdfPage + 1) +
                ". Rozpoznawanie łacińskiego alfabetu działa bez internetu.",
            color = foreground.copy(alpha = .7f),
            fontSize = 12.sp
        )
        Spacer(Modifier.height(10.dp))
        SelectionContainer {
            Text(pdfOcrText, color = foreground, fontSize = 15.sp, lineHeight = 23.sp)
        }
        Spacer(Modifier.height(15.dp))
        PixelRpgButton(
            text = "Kopiuj rozpoznany tekst",
            icon = PixelIconKind.SCROLL,
            primary = false,
            onClick = {
                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                    as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Librarium OCR", pdfOcrText))
            }
        )
    }
}

@Composable
private fun ReaderFocusToolsDialog(
    focusConfig: ReadingFocusConfig,
    showBionicControls: Boolean,
    onConfigChange: (ReadingFocusConfig) -> Unit,
    onDismiss: () -> Unit
) {
    ReaderRpgDialog(
        onDismiss = onDismiss,
        title = "Skupienie i czytanie",
        icon = PixelIconKind.CANDLE,
        actions = {
            PixelRpgButton(
                text = "Gotowe",
                onClick = onDismiss,
                primary = true
            )
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FocusToolsSheetSection(
                config = focusConfig,
                showBionicControls = showBionicControls,
                onConfigChange = onConfigChange,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ReaderFocusTimerDialog(
    focusTimerMinutes: Int,
    focusTimerRunning: Boolean,
    focusSecondsRemaining: Int,
    focusConfig: ReadingFocusConfig,
    showBionicControls: Boolean,
    ambientPreset: AmbientSoundPreset,
    ambientActive: Boolean,
    ambientVolume: Float,
    onSelectMinutes: (Int) -> Unit,
    onStartTimer: () -> Unit,
    onStopTimer: () -> Unit,
    onFocusConfigChange: (ReadingFocusConfig) -> Unit,
    onSelectAmbientPreset: (AmbientSoundPreset) -> Unit,
    onUpdateAmbientVolume: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    ReaderRpgDialog(
        onDismiss = onDismiss,
        title = "Minutnik skupienia i dźwięki tła",
        icon = PixelIconKind.HOURGLASS,
        actions = {
            PixelRpgButton(
                text = "Anuluj",
                onClick = onDismiss,
                primary = false
            )
            if (focusTimerRunning) {
                PixelRpgButton(
                    text = "Zatrzymaj",
                    icon = PixelIconKind.CLOSE,
                    primary = true,
                    onClick = onStopTimer
                )
            } else {
                PixelRpgButton(
                    text = "Start",
                    icon = PixelIconKind.HOURGLASS,
                    primary = true,
                    onClick = onStartTimer
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (focusTimerRunning) {
                    "Pozostało: %02d:%02d".format(focusSecondsRemaining / 60, focusSecondsRemaining % 60)
                } else {
                    "Wybierz czas sesji skupienia. Po ukończeniu sesji otrzymasz bonus XP."
                },
                fontSize = 13.sp
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(15, 25, 45).forEach { mins ->
                    PixelRpgChip(
                        label = "$mins min",
                        selected = focusTimerMinutes == mins,
                        onClick = { onSelectMinutes(mins) },
                        leadingIcon = PixelIconKind.HOURGLASS
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FocusToolsSheetSection(
                config = focusConfig,
                showBionicControls = showBionicControls,
                onConfigChange = onFocusConfigChange,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            AmbientSoundscapeControls(
                selectedPreset = ambientPreset,
                isPlaying = ambientActive,
                volume = ambientVolume,
                onSelectPreset = onSelectAmbientPreset,
                onVolumeChange = onUpdateAmbientVolume
            )
        }
    }
}

@Composable
private fun ReaderFootnoteDialog(
    activeFootnote: EpubFootnote?,
    footnoteText: String,
    chapterFootnotes: List<EpubFootnote>,
    showAllChapterFootnotes: Boolean,
    background: Color,
    foreground: Color,
    readerAccent: Color,
    onShowAll: () -> Unit,
    onDismiss: () -> Unit
) {
    ReaderRpgDialog(
        onDismiss = onDismiss,
        title = if (showAllChapterFootnotes) "PRZYPISY ROZDZIAŁU (${chapterFootnotes.size})" else "PRZYPIS",
        icon = PixelIconKind.FOOTNOTE,
        containerColor = background,
        borderColor = readerAccent,
        titleColor = readerAccent,
        subtitleColor = foreground.copy(alpha = 0.78f),
        badge = if (!showAllChapterFootnotes && activeFootnote != null && activeFootnote.label.isNotBlank()) {
            {
                Box(
                    modifier = Modifier
                        .background(readerAccent.copy(alpha = 0.16f))
                        .border(1.dp, readerAccent)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "[${activeFootnote.label}]",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = readerAccent
                    )
                }
            }
        } else null,
        actions = {
            if (!showAllChapterFootnotes && chapterFootnotes.size > 1) {
                PixelRpgButton(
                    text = "Wszystkie (${chapterFootnotes.size})",
                    onClick = onShowAll,
                    primary = false
                )
            }
            PixelRpgButton(
                text = "Zamknij",
                onClick = onDismiss,
                primary = true
            )
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showAllChapterFootnotes && chapterFootnotes.isNotEmpty()) {
                chapterFootnotes.forEachIndexed { idx, item ->
                    if (idx > 0) {
                        HorizontalDivider(color = foreground.copy(alpha = 0.14f))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "[${item.label}]",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = readerAccent
                        )
                        Text(
                            text = item.text,
                            color = foreground,
                            fontFamily = FontFamily.Serif,
                            fontSize = 15.sp,
                            lineHeight = 22.sp
                        )
                    }
                }
            } else {
                SelectionContainer {
                    Text(
                        text = footnoteText.ifBlank { activeFootnote?.text.orEmpty() },
                        color = foreground,
                        fontFamily = FontFamily.Serif,
                        fontSize = 16.sp,
                        lineHeight = 24.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderDictionaryDialog(
    db: LibraryDb,
    flashcardCount: Int,
    word: String,
    definition: String,
    flashcardSaved: Boolean,
    onWordChange: (String) -> Unit,
    onDefinitionChange: (String) -> Unit,
    onSearch: () -> Unit,
    onOpenQuiz: () -> Unit,
    onOpenGrimoire: () -> Unit,
    onSaveFlashcard: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    ReaderRpgDialog(
        onDismiss = onDismiss,
        title = "Słownik i fiszki",
        subtitle = "$flashcardCount fiszek",
        icon = PixelIconKind.DICTIONARY,
        actions = {
            PixelRpgButton(
                text = "Zamknij",
                onClick = onDismiss,
                primary = true
            )
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelRpgTextField(
                value = word,
                onValueChange = { onWordChange(it.take(120)) },
                label = "Słowo / pojęcie",
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PixelRpgButton(
                    text = "Szukaj",
                    icon = PixelIconKind.SEARCH,
                    primary = false,
                    enabled = word.isNotBlank(),
                    onClick = onSearch
                )
                if (flashcardCount > 0) {
                    PixelRpgButton(
                        text = "Quiz fiszek (+5 min XP)",
                        icon = PixelIconKind.SPARK,
                        primary = false,
                        onClick = onOpenQuiz
                    )
                }
                PixelRpgButton(
                    text = "Otwórz Grimuar",
                    icon = PixelIconKind.BOOK,
                    primary = false,
                    onClick = onOpenGrimoire
                )
            }
            PixelRpgTextField(
                value = definition,
                onValueChange = { onDefinitionChange(it.take(800)) },
                label = "Definicja / notatka do fiszki",
                singleLine = false,
                modifier = Modifier.fillMaxWidth()
            )
            if (definition.isBlank()) {
                Text(
                    text = "Brak hasła w słowniku offline — wpisz własną definicję lub sprawdź Wikisłownik.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Leksykon wbudowany: ${BuiltinOfflineLexicon.size} haseł · Słownik własny: ${db.dictionarySize()}",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelRpgButton(
                    text = if (flashcardSaved) "Zapisano fiszkę ✓" else "Dodaj do fiszek",
                    icon = PixelIconKind.PLUS,
                    primary = true,
                    enabled = word.isNotBlank(),
                    onClick = onSaveFlashcard
                )
                PixelRpgButton(
                    text = "Wikisłownik",
                    icon = PixelIconKind.DISCOVER,
                    primary = false,
                    enabled = word.isNotBlank(),
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    ("https://pl.wiktionary.org/wiki/" + Uri.encode(word.take(100))).toUri()
                                )
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ReaderFlashcardQuizDialog(
    quizCards: List<VocabFlashcard>,
    quizIndex: Int,
    quizShowAnswer: Boolean,
    quizReviewedCount: Int,
    onRevealAnswer: () -> Unit,
    onReviewGrade: (VocabFlashcard, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val currentCard = quizCards.getOrNull(quizIndex)
    ReaderRpgDialog(
        onDismiss = onDismiss,
        title = if (currentCard != null) "Quiz fiszek (${quizIndex + 1}/${quizCards.size})"
        else "Quiz fiszek ukończony",
        icon = PixelIconKind.SPARK,
        actions = {
            PixelRpgButton(
                text = "Zamknij",
                onClick = onDismiss,
                primary = false
            )
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (quizCards.isNotEmpty()) {
                val quizFraction = ((quizIndex.coerceAtMost(quizCards.size)).toFloat() / quizCards.size.toFloat())
                PixelSegmentedProgress(
                    fraction = quizFraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp),
                    segments = quizCards.size.coerceIn(4, 14)
                )
            }
            if (currentCard == null) {
                Text(
                    text = if (quizCards.isEmpty()) "Brak zapisanych fiszek. Dodaj słówka ze słownika w czytniku."
                    else "Powtórzono $quizReviewedCount fiszek! Zdobyto +5 min XP."
                )
            } else {
                Text(
                    text = currentCard.term,
                    fontFamily = FontFamily.Serif,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (currentCard.bookTitle.isNotBlank()) {
                    Text(
                        text = "Z: ${currentCard.bookTitle}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (quizShowAnswer) {
                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        borderColor = MaterialTheme.colorScheme.outlineVariant
                    ) {
                        Text(
                            text = currentCard.definition,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelRpgButton(
                            text = "Powtórzę",
                            primary = false,
                            onClick = { onReviewGrade(currentCard, false) }
                        )
                        PixelRpgButton(
                            text = "Pamiętam",
                            icon = PixelIconKind.SPARK,
                            primary = true,
                            onClick = { onReviewGrade(currentCard, true) }
                        )
                    }
                } else {
                    PixelRpgButton(
                        text = "Pokaż definicję",
                        icon = PixelIconKind.DICTIONARY,
                        primary = true,
                        onClick = onRevealAnswer
                    )
                }
            }
        }
    }
}

@Composable
private fun AmbientSoundscapeControls(
    selectedPreset: AmbientSoundPreset,
    isPlaying: Boolean,
    volume: Float,
    onSelectPreset: (AmbientSoundPreset) -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PixelIcon16(
                kind = PixelIconKind.SOUND,
                tint = MaterialTheme.colorScheme.primary,
                secondaryTint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(16.dp)
            )
            Text("Dźwięki tła", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            if (isPlaying && selectedPreset != AmbientSoundPreset.OFF) {
                Text(
                    text = "· ${selectedPreset.label}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AmbientSoundPreset.entries.forEach { preset ->
                val active = (preset == AmbientSoundPreset.OFF && !isPlaying) ||
                    (isPlaying && selectedPreset == preset)
                PixelRpgChip(
                    label = preset.label,
                    selected = active,
                    leadingIcon = if (preset != AmbientSoundPreset.OFF) PixelIconKind.SOUND else null,
                    onClick = { onSelectPreset(preset) }
                )
            }
        }
        if (!isPlaying && selectedPreset != AmbientSoundPreset.OFF) {
            PixelRpgButton(
                text = "Wznów: ${selectedPreset.label}",
                icon = PixelIconKind.SOUND,
                primary = false,
                onClick = { onSelectPreset(selectedPreset) }
            )
        }
        Text(
            text = if (isPlaying) selectedPreset.description else AmbientSoundPreset.OFF.description,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (selectedPreset != AmbientSoundPreset.OFF) {
            Text(
                text = "Głośność tła: ${(volume * 100).roundToInt()}%",
                fontSize = 11.sp
            )
            PixelRpgSlider(
                value = volume.coerceIn(0f, 1f),
                onValueChange = onVolumeChange,
                valueRange = 0f..1f,
                segments = 14,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ReaderRpgDialog(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    icon: PixelIconKind? = null,
    maxWidth: Dp = 560.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitleColor: Color = MaterialTheme.colorScheme.secondary,
    badge: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            PixelPanelSurface(
                modifier = Modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth(),
                containerColor = containerColor,
                borderColor = borderColor
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (icon != null) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .background(borderColor.copy(alpha = 0.16f))
                                    .border(1.5.dp, borderColor),
                                contentAlignment = Alignment.Center
                            ) {
                                PixelIcon16(
                                    kind = icon,
                                    tint = titleColor,
                                    secondaryTint = borderColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontFamily = FontFamily.Serif,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = titleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                    color = subtitleColor
                                )
                            }
                        }
                        if (badge != null) badge()
                    }
                    HorizontalDivider(color = borderColor.copy(alpha = 0.45f))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        content = content
                    )
                    HorizontalDivider(color = borderColor.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions
                    )
                }
            }
        }
    }
}
