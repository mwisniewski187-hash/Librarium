package pl.librarium.reader

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.content.Intent
import android.net.Uri
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.selection.SelectionContainer
import pl.librarium.data.Bookmark
import pl.librarium.data.LibraryDb
import pl.librarium.data.LocalBook
import pl.librarium.data.ReaderNote
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URLDecoder
import kotlin.math.roundToInt

private val Gold = Color(0xFFC4A46D)

@Composable
fun ReaderScreen(
    book: LocalBook, db: LibraryDb, onClose: () -> Unit,
    onReadingLogged: (Int) -> Unit = {},
    onChapterCompleted: () -> Unit = {},
    liveRpgBanner: String = ""
) {
    val context = LocalContext.current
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
    var showDictionary by remember(book.id) { mutableStateOf(false) }
    var dictionaryWord by remember(book.id) { mutableStateOf("") }
    var dictionaryDefinition by remember(book.id) { mutableStateOf("") }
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
    val cbzColumns = PageLayout.spreadColumns(availableWidthDp, cbzSpread)
    val displayedCbzPage = PdfSpread.start(cbzPage, cbzCount, cbzColumns == 2)
    val completedChapters = remember(book.id) { mutableSetOf<Int>() }
    fun markChapterCompleted(doneChapter: Int) {
        if (completedChapters.add(doneChapter)) onChapterCompleted()
    }
    val chapterWords = remember(archive) { archive?.chapterWordCounts.orEmpty() }
    LaunchedEffect(archive, chapter) {
        val source = archive ?: return@LaunchedEffect
        withContext(Dispatchers.IO) { source.prefetchNearby(chapter) }
    }

    // Android system back should preserve the current reading location.
    BackHandler {
        if (focusMode) focusMode = false
        else {
            when (book.format) {
                "epub" -> {
                    prefs.edit {
                        putFloat("fraction_${book.id}", chapterFraction)
                        putInt("fraction_chapter_${book.id}", chapter)
                    }
                    db.updateEpubPosition(book.id, chapter, webView?.scrollY ?: scroll)
                }
                "cbz" -> db.updatePdfPage(book.id, cbzPage)
                else -> db.updatePdfPage(book.id, pdfPage)
            }
            onClose()
        }
    }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var speaking by remember { mutableStateOf(false) }
    var ttsSpeed by remember(book.id) {
        mutableFloatStateOf(prefs.getFloat("ttsSpeed", 1f).coerceIn(.6f, 1.8f))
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
        onDispose { engine.stop(); engine.shutdown(); tts = null }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val foregroundReading = remember(book.id) { ForegroundReadingSession() }
    DisposableEffect(book.id, lifecycleOwner) {
        val lifecycle = lifecycleOwner.lifecycle
        fun recordForegroundInterval() {
            val seconds = foregroundReading.stop(android.os.SystemClock.elapsedRealtime())
            if (seconds >= 5) {
                db.logReadingSession(book.id, seconds)
                onReadingLogged(seconds)
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    foregroundReading.start(android.os.SystemClock.elapsedRealtime())
                    webView?.onResume()
                }
                Lifecycle.Event.ON_STOP -> {
                    recordForegroundInterval()
                    webView?.onPause()
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            foregroundReading.start(android.os.SystemClock.elapsedRealtime())
        }
        onDispose {
            recordForegroundInterval()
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
    }
    fun changeChapter(newChapter: Int, position: Int = 0, lastPage: Boolean = false) {
        if (chapter == newChapter) return
        tts?.stop()
        speaking = false
        save()
        chapter = newChapter; restoreScroll = position; scroll = position
        pageIndex = 0; pageCount = 1; jumpToEnd = lastPage; animatedTarget = -1
        chapterFraction = if (lastPage) 1f else 0f
        persistFraction()
        prefs.edit { putInt("page_${book.id}", 0) }
        db.updateEpubPosition(book.id, chapter, position)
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
        if (book.format == "pdf") {
            if (pdfCount <= 0) return
            val fraction = destination.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
            val next = (fraction * (pdfCount - 1).coerceAtLeast(0)).roundToInt()
            pdfPage = PdfSpread.start(next, pdfCount, pdfColumns == 2)
            db.updatePdfPage(book.id, pdfPage)
            return
        }
        if (book.format == "cbz") {
            if (cbzCount <= 0) return
            val fraction = destination.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
            val next = (fraction * (cbzCount - 1).coerceAtLeast(0)).roundToInt()
            cbzPage = PdfSpread.start(next, cbzCount, cbzColumns == 2)
            db.updatePdfPage(book.id, cbzPage)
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
        if (speaking) { tts?.stop(); speaking = false; return }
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
        val twoUp = pdfColumns == 2
        val target = if (direction > 0) {
            PdfSpread.next(pdfPage, pdfCount, twoUp)
        } else {
            PdfSpread.previous(pdfPage, pdfCount, twoUp)
        }
        if (target != pdfPage) {
            pdfPage = target
            db.updatePdfPage(book.id, target)
        }
    }

    fun toggleCbzSpread() {
        cbzSpread = !cbzSpread
        if (cbzSpread) cbzPage = PdfSpread.start(cbzPage, cbzCount, true)
        prefs.edit { putBoolean("cbzSpread", cbzSpread) }
    }

    fun turnCbz(direction: Int) {
        if (cbzCount <= 0) return
        val twoUp = cbzColumns == 2
        val target = if (direction > 0) {
            PdfSpread.next(cbzPage, cbzCount, twoUp)
        } else {
            PdfSpread.previous(cbzPage, cbzCount, twoUp)
        }
        if (target != cbzPage) {
            cbzPage = target
            db.updatePdfPage(book.id, target)
        }
    }

    Column(Modifier.fillMaxSize().background(background)) {
        if (liveRpgBanner.isNotBlank()) {
            Surface(
                color = readerAccent.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = liveRpgBanner,
                    color = readerAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }
        if (!focusMode) Row(
            Modifier.fillMaxWidth().height(64.dp)
                .padding(horizontal = if (availableWidthDp >= 980) 12.dp else 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { save(); onClose() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Zamknij książkę", tint = foreground)
            }
            Box(Modifier.width(3.dp).height(25.dp).background(readerAccent))
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text("LIBRARIUM  /  " + book.format.uppercase(),
                    fontSize = 9.sp, letterSpacing = 1.3.sp,
                    color = readerAccent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(book.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontFamily = FontFamily.Serif, fontSize = 17.sp, color = foreground)
            }
            if (book.format == "epub") {
                if (availableWidthDp >= 980) {
                    IconButton(onClick = { readAloud() }) {
                        Icon(if (speaking) Icons.Rounded.StopCircle else Icons.Rounded.RecordVoiceOver,
                            "Czytaj na głos", tint = foreground)
                    }
                    IconButton(onClick = { addCurrentBookmark() }) {
                        Icon(Icons.Rounded.BookmarkAdd, "Dodaj zakładkę", tint = foreground)
                    }
                    IconButton(onClick = { showSearch = true }) {
                        Icon(Icons.Rounded.Search, "Wyszukaj", tint = foreground)
                    }
                    IconButton(onClick = { showToc = true }) {
                        Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, "Spis treści", tint = foreground)
                    }
                    IconButton(onClick = { showNotes = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Notes, "Notatki", tint = foreground)
                    }
                    IconButton(onClick = { showBookmarks = true }) {
                        Icon(Icons.Rounded.Bookmarks, "Zakładki", tint = foreground)
                    }
                }
                IconButton(onClick = { showAppearance = true }) {
                    Icon(Icons.Rounded.TextFields, "Typografia i motyw", tint = foreground)
                }
            } else if (book.format == "pdf") {
                IconButton(onClick = { showPdfThumbnails = true }) {
                    Icon(Icons.Rounded.GridView, "Miniatury PDF", tint = foreground)
                }
                if (availableWidthDp >= 980) {
                    TextButton(onClick = { showPdfCrop = true }) {
                        Text("Marginesy", fontSize = 12.sp, color = foreground)
                    }
                    IconButton(onClick = { requestPdfOcr() }, enabled = !pdfOcrBusy) {
                        Icon(Icons.Rounded.DocumentScanner, "OCR offline", tint = foreground)
                    }
                    IconButton(onClick = { showPdfJump = true }) {
                        Icon(Icons.Rounded.FindInPage, "Przejdź do strony", tint = foreground)
                    }
                    IconButton(onClick = { togglePdfSpread() }) {
                        Icon(Icons.Rounded.AutoStories, "Rozkładówka PDF", tint = foreground)
                    }
                }
            } else if (book.format == "cbz") {
                if (availableWidthDp >= 980) {
                    IconButton(onClick = { showCbzJump = true }) {
                        Icon(Icons.Rounded.FindInPage, "Przejdź do strony", tint = foreground)
                    }
                    IconButton(onClick = { toggleCbzSpread() }) {
                        Icon(Icons.Rounded.AutoStories, "Rozkładówka CBZ", tint = foreground)
                    }
                }
            }
            if (availableWidthDp < 980) {
                Box {
                    IconButton(onClick = { showReaderMenu = true }) {
                        Icon(Icons.Rounded.MoreVert, "Więcej narzędzi", tint = foreground)
                    }
                    DropdownMenu(
                        expanded = showReaderMenu,
                        onDismissRequest = { showReaderMenu = false }
                    ) {
                        if (book.format == "epub") {
                            DropdownMenuItem(text = { Text(if (speaking) "Zatrzymaj czytanie" else "Czytaj na głos") },
                                onClick = { showReaderMenu = false; readAloud() })
                            DropdownMenuItem(text = { Text("Dodaj zakładkę") },
                                onClick = { showReaderMenu = false; addCurrentBookmark() })
                            DropdownMenuItem(text = { Text("Wyszukaj w książce") },
                                onClick = { showReaderMenu = false; showSearch = true })
                            DropdownMenuItem(text = { Text("Spis treści") },
                                onClick = { showReaderMenu = false; showToc = true })
                            DropdownMenuItem(text = { Text("Zakładki") },
                                onClick = { showReaderMenu = false; showBookmarks = true })
                            DropdownMenuItem(text = { Text("Notatki i zaznaczenia") },
                                onClick = { showReaderMenu = false; showNotes = true })
                        } else if (book.format == "cbz") {
                            DropdownMenuItem(text = { Text("Przejdź do strony") },
                                onClick = { showReaderMenu = false; showCbzJump = true })
                            DropdownMenuItem(text = { Text("Jedna / dwie strony") },
                                onClick = { showReaderMenu = false; toggleCbzSpread() })
                        } else {
                            DropdownMenuItem(text = { Text("Przytnij marginesy") },
                                onClick = { showReaderMenu = false; showPdfCrop = true })
                            DropdownMenuItem(text = { Text("Rozpoznaj tekst (OCR)") },
                                enabled = !pdfOcrBusy,
                                onClick = { showReaderMenu = false; requestPdfOcr() })
                            DropdownMenuItem(text = { Text("Przejdź do strony") },
                                onClick = { showReaderMenu = false; showPdfJump = true })
                            DropdownMenuItem(text = { Text("Jedna / dwie strony") },
                                onClick = { showReaderMenu = false; togglePdfSpread() })
                        }
                        DropdownMenuItem(text = { Text(if (showTimeline) "Ukryj postęp" else "Pokaż postęp") },
                            onClick = {
                                showReaderMenu = false
                                showTimeline = !showTimeline
                                prefs.edit { putBoolean("timeline", showTimeline) }
                            })
                    }
                }
            } else {
                IconButton(onClick = {
                    showTimeline = !showTimeline
                    prefs.edit { putBoolean("timeline", showTimeline) }
                }) {
                    Icon(Icons.Rounded.Timeline,
                        if (showTimeline) "Ukryj postęp" else "Pokaż postęp", tint = foreground)
                }
            }
            IconButton(onClick = { focusMode = true }) {
                Icon(Icons.Rounded.Fullscreen, "Tryb skupienia", tint = foreground)
            }
        }
        if (focusMode) Row(
            Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = { focusMode = false }) {
                Icon(Icons.Rounded.FullscreenExit, "Pokaż sterowanie", tint = foreground)
                Text("Pokaż menu", fontSize = 11.sp, color = foreground)
            }
        }
        if (!focusMode) HorizontalDivider(color = foreground.copy(alpha = .09f))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (book.format) {
                "epub" -> if (archive != null) {
                    if (chapter >= archive.chapters.size) chapter = 0
                    val chapterPath = archive.chapters[chapter]
                    val marker = "$chapter:$fontSize:$mode:$restoreScroll:$textWidth:$innerPadding:$lineHeight:$fontChoice:$pageMode:$columnCount:$availableWidthDp:${palette.background}:${palette.foreground}:${palette.accent}"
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
                                // Built-in page turning for tablets with a keyboard.
                                setOnKeyListener { _, code, event ->
                                    if (event.action == KeyEvent.ACTION_DOWN && pageMode &&
                                        code in listOf(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_PAGE_UP)) {
                                        turnPage(if (code == KeyEvent.KEYCODE_DPAD_RIGHT || code == KeyEvent.KEYCODE_PAGE_DOWN) 1 else -1)
                                        true
                                    } else false
                                }
                                var downX = 0f
                                var downY = 0f
                                var downTime = 0L
                                setOnTouchListener { view, event ->
                                    when (event.actionMasked) {
                                        MotionEvent.ACTION_DOWN -> {
                                            downX = event.x; downY = event.y; downTime = android.os.SystemClock.uptimeMillis()
                                        }
                                        MotionEvent.ACTION_UP -> {
                                            // Book-owned XHTML stays script-free. Host JS may inspect same-chapter
                                            // EPUB note anchors without a JavascriptInterface or external requests.
                                            postDelayed({
                                                evaluateJavascript("(function(){var v=window.__librariumFootnoteText||'';window.__librariumFootnoteText='';return v;})()") { raw ->
                                                    val note = runCatching { org.json.JSONArray("[$raw]").optString(0) }.getOrDefault("").trim()
                                                    if (note.isNotEmpty()) {
                                                        footnoteText = note
                                                        showFootnote = true
                                                    }
                                                }
                                            }, 120)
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
                                            // Tap edges to turn, swipe horizontally to turn. Preserve long-press
                                            // selection and scroll gestures; never consume the WebView event.
                                            if (pageMode && elapsed < 480 && kotlin.math.abs(dy) < maxDy) {
                                                if (kotlin.math.abs(dx) > minSwipeDx) turnPage(if (dx < 0) 1 else -1)
                                                else if (tapZonePercent > 0 && kotlin.math.abs(dx) < maxTapSlop &&
                                                    event.x > view.width * (1f - tapZonePercent / 100f)) turnPage(1)
                                                else if (tapZonePercent > 0 && kotlin.math.abs(dx) < maxTapSlop &&
                                                    event.x < view.width * tapZonePercent / 100f) turnPage(-1)
                                            }
                                        }
                                    }
                                    false
                                }
                                var lastSaved = 0L
                                setOnScrollChangeListener { _, newX, newY, _, _ ->
                                    scroll = newY
                                    // Programmatic animation must not overwrite the chosen target
                                    // with an intermediate page while frames are still moving.
                                    if (pageMode && animatedTarget < 0 && width > 0 && pageCount > 1) {
                                        val newPage = PageLayout.clampPage((newX.toFloat() / width).roundToInt(), pageCount)
                                        if (newPage != pageIndex) {
                                            pageIndex = newPage
                                            chapterFraction = ReadingPosition.fraction(newPage, pageCount)
                                            persistFraction()
                                        }
                                    }
                                    val now = android.os.SystemClock.elapsedRealtime()
                                    if (now - lastSaved >= 1200L) {
                                        lastSaved = now
                                        val expectedChapter = chapter
                                        if (!pageMode) {
                                            // WebView's scroll range is not a public, stable API.
                                            // Use the actual DOM dimensions to store a reflow-safe fraction.
                                            evaluateJavascript("(function(){var d=document.scrollingElement||document.documentElement;return Math.max(0,Math.min(1,window.scrollY/Math.max(1,d.scrollHeight-window.innerHeight)));})()") { result ->
                                                if (expectedChapter == chapter) {
                                                    chapterFraction = result.trim('\"').toFloatOrNull()?.coerceIn(0f, 1f) ?: chapterFraction
                                                    persistFraction()
                                                }
                                            }
                                        }
                                        captureAnchor()
                                        db.updateEpubPosition(book.id, expectedChapter, newY)
                                    }
                                }
                                setFindListener { active, total, _ ->
                                    searchCurrent = active + 1
                                    searchMatches = total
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
                                            archive.footnoteEntryText(path, id)?.let { text ->
                                                footnoteText = text
                                                showFootnote = true
                                            }
                                        }
                                        // No outbound browsing or executable links from untrusted EPUB XHTML.
                                        return true
                                    }
                                    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                        val url = request?.url ?: return null
                                        if (url.scheme != "https" || url.host != "librarium.local")
                                            return WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                                        val path = URLDecoder.decode(url.encodedPath.orEmpty().removePrefix("/"), "UTF-8")
                                        if (path.isBlank()) return null
                                        return try {
                                            val bytes = archive.readEntry(path)
                                            WebResourceResponse(archive.mime(path), null, ByteArrayInputStream(bytes))
                                        } catch (_: Exception) {
                                            WebResourceResponse("text/plain", "UTF-8", 404, "Not found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                                        }
                                    }
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        val chapterAtLoad = chapter
                                        view?.postDelayed({
                                            if (chapter == chapterAtLoad)
                                                view.evaluateJavascript(
                                                    ReadingHighlights.script(db.readerNotes(book.id), chapterAtLoad), null)
                                        }, 650L)
                                        // Intercept only same-document note references with an existing local ID.
                                        // Cross-chapter footnotes stay ordinary links until a full EPUB locator is implemented.
                                        view?.evaluateJavascript(
                                            """(function(){
                                                if(window.__librariumFootnoteHook)return;
                                                window.__librariumFootnoteHook=true;
                                                document.addEventListener('click',function(e){
                                                    var a=e.target.closest&&e.target.closest('a[href]');
                                                    if(!a)return;
                                                    var href=a.getAttribute('href')||'';
                                                    if(href.charAt(0)!=='#')return;
                                                    var id;try{id=decodeURIComponent(href.slice(1))}catch(err){return}
                                                    var target=document.getElementById(id);
                                                    if(!target)return;
                                                    var marker=(a.getAttribute('epub:type')||'')+' '+(a.getAttribute('role')||'')+' '+(a.className||'')+' '+id;
                                                    if(!/noteref|footnote|endnote|doc-noteref|przypis|fn[0-9]/i.test(marker))return;
                                                    var value=(target.innerText||target.textContent||'').trim();
                                                    if(!value)return;
                                                    window.__librariumFootnoteText=value.slice(0,4000);
                                                    e.preventDefault();e.stopPropagation();
                                                },true);
                                            })();""".trimIndent(), null
                                        )
                                        if (pageMode) {
                                            view?.postDelayed({
                                                if (chapter != chapterAtLoad) return@postDelayed
                                                view.evaluateJavascript("(function(){return Math.max(1, Math.ceil(document.documentElement.scrollWidth / window.innerWidth));})()") { result ->
                                                    if (chapter != chapterAtLoad) return@evaluateJavascript
                                                    val jump = pendingReadingJump?.takeIf { it.overridesSavedAnchor(chapterAtLoad) }
                                                    pageCount = result.trim('"').toIntOrNull()?.coerceIn(1, 100000) ?: 1
                                                    val toEnd = jumpToEnd
                                                    jumpToEnd = false
                                                    val fallback = when {
                                                        jump != null -> jump.pageIndex(pageCount)
                                                        toEnd -> pageCount - 1
                                                        else -> ReadingPosition.page(chapterFraction, pageCount)
                                                    }
                                                    val saved = if (toEnd || jump != null) null else EpubAnchors.parse(
                                                        prefs.getString("anchor_" + book.id, null), chapter)
                                                    fun showPage(index: Int, alreadyScrolled: Boolean) {
                                                        pageIndex = index.coerceIn(0, pageCount - 1)
                                                        chapterFraction = ReadingPosition.fraction(pageIndex, pageCount)
                                                        persistFraction()
                                                        if (!alreadyScrolled) view.evaluateJavascript(
                                                            "window.scrollTo($pageIndex * window.innerWidth, 0);", null)
                                                        prefs.edit { putInt("page_" + book.id, pageIndex) }
                                                        if (jump != null) {
                                                            pendingReadingJump = null
                                                            jump.highlightQuery?.let { phrase ->
                                                                view.postDelayed({
                                                                    if (chapter == chapterAtLoad) view.findAllAsync(phrase)
                                                                }, 250L)
                                                            }
                                                            view.postDelayed({
                                                                if (chapter == chapterAtLoad) captureAnchor()
                                                            }, 300L)
                                                        }
                                                    }
                                                    if (saved == null) showPage(fallback, false)
                                                    else view.evaluateJavascript(EpubAnchors.restoreScript(saved, true)) { raw ->
                                                        val found = raw.trim('"').toIntOrNull()
                                                        if (found != null && found in 0 until pageCount)
                                                            showPage(found, true)
                                                        else showPage(fallback, false)
                                                    }
                                                }
                                            }, 200)
                                        } else view?.postDelayed({
                                            if (chapter != chapterAtLoad) return@postDelayed
                                            val jump = pendingReadingJump?.takeIf {
                                                it.overridesSavedAnchor(chapterAtLoad)
                                            }
                                            fun fallbackScroll() {
                                                if (jump?.scrollY != null) {
                                                    view.scrollTo(0, jump.scrollY)
                                                } else if (chapterFraction > 0f || restoreScroll == 0 || jump != null) {
                                                    val fraction = (jump?.fraction ?: chapterFraction).coerceIn(0f, 1f)
                                                    view.evaluateJavascript("(function(){var d=document.scrollingElement||document.documentElement;window.scrollTo(0,Math.round($fraction*Math.max(0,d.scrollHeight-window.innerHeight)));})()", null)
                                                } else view.scrollTo(0, restoreScroll)
                                            }
                                            val saved = if (jump == null) EpubAnchors.parse(
                                                prefs.getString("anchor_" + book.id, null), chapter) else null
                                            if (saved == null) fallbackScroll()
                                            else view.evaluateJavascript(EpubAnchors.restoreScript(saved, false)) { raw ->
                                                if (raw.trim('"') != "ok") fallbackScroll()
                                            }
                                            if (jump != null) {
                                                pendingReadingJump = null
                                                jump.highlightQuery?.let { phrase ->
                                                    view.postDelayed({
                                                        if (chapter == chapterAtLoad) view.findAllAsync(phrase)
                                                    }, 260L)
                                                }
                                                view.postDelayed({
                                                    if (chapter == chapterAtLoad) captureAnchor()
                                                }, 350L)
                                            }
                                        }, 180)
                                    }
                                }
                            }.also { webView = it }
                        },
                        update = { view ->
                            if (view.tag != marker) {
                                view.tag = marker
                                val content = archive.html(
                                    chapter, fontSize.toInt(), mode == 1, mode == 2,
                                    textWidth.toInt(), innerPadding.toInt(), lineHeight, fontChoice,
                                    pageMode, columnCount, mode, if (mode == 6) palette else null
                                )
                                view.loadDataWithBaseURL(
                                    "https://librarium.local/${chapterPath}", content,
                                    "text/html", "UTF-8", null
                                )
                            }
                        },
                        onRelease = { view ->
                            if (webView === view) webView = null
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
                    Box(
                        Modifier.fillMaxSize()
                            .focusRequester(pdfFocusRequester)
                            .focusable()
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyDown) {
                                    when (keyEvent.key) {
                                        Key.DirectionRight, Key.PageDown -> { turnPdf(1); true }
                                        Key.DirectionLeft, Key.PageUp -> { turnPdf(-1); true }
                                        else -> false
                                    }
                                } else false
                            }
                    ) {
                        if (pdfColumns == 2) {
                            // In landscape the cover is a single right-hand page.
                            // Later pairs read as physical left/right facing pages.
                            val (left, right) = PdfSpread.pages(pdfPage, pdfCount, true)
                            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    if (left != null) PdfCanvas(book, left, background, 1350, pdfCrop, tapZonePercent, ::turnPdf)
                                }
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    if (right != null) PdfCanvas(book, right, background, 1350, pdfCrop, tapZonePercent, ::turnPdf)
                                }
                            }
                        } else PdfCanvas(book, pdfPage, background, 2000, pdfCrop, tapZonePercent, ::turnPdf)
                    }
                } else Text("PDF jest uszkodzony lub zabezpieczony.", modifier = Modifier.padding(24.dp), color = foreground)
                "cbz" -> if (cbzArchive != null && cbzCount > 0) {
                    val cbzFocusRequester = remember { FocusRequester() }
                    LaunchedEffect(book.id, cbzCount) {
                        runCatching { cbzFocusRequester.requestFocus() }
                    }
                    Box(
                        Modifier.fillMaxSize()
                            .focusRequester(cbzFocusRequester)
                            .focusable()
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyDown) {
                                    when (keyEvent.key) {
                                        Key.DirectionRight, Key.PageDown -> { turnCbz(1); true }
                                        Key.DirectionLeft, Key.PageUp -> { turnCbz(-1); true }
                                        else -> false
                                    }
                                } else false
                            }
                    ) {
                        if (cbzColumns == 2) {
                            val (left, right) = PdfSpread.pages(cbzPage, cbzCount, true)
                            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    if (left != null) CbzCanvas(cbzArchive, book.id, left, background, 1350, 2200, tapZonePercent, ::turnCbz)
                                }
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    if (right != null) CbzCanvas(cbzArchive, book.id, right, background, 1350, 2200, tapZonePercent, ::turnCbz)
                                }
                            }
                        } else {
                            CbzCanvas(cbzArchive, book.id, cbzPage, background, 2000, 2600, tapZonePercent, ::turnCbz)
                        }
                    }
                } else Text("Nie udało się otworzyć archiwum CBZ.", modifier = Modifier.padding(24.dp), color = foreground)
            }
        }
        HorizontalDivider(color = foreground.copy(alpha = .09f))
        if (!focusMode && showTimeline && book.format == "epub" && archive != null) {
            ReadingTimeline(
                progress = ReadingTimelinePosition.progress(chapter, chapterFraction, chapterWords),
                subtitle = "Rozdział " + (chapter + 1) + " z " + archive.chapters.size +
                    "  ·  " + (if (pageMode) "Strona " + (pageIndex + 1) + " z " + pageCount else "Przewijanie"),
                foreground = foreground, accent = readerAccent,
                onSeek = { seekWholeBook(it) }
            )
            HorizontalDivider(color = foreground.copy(alpha = .08f))
        }
        if (!focusMode && showTimeline && book.format == "pdf" && pdfCount > 0) {
            ReadingTimeline(
                progress = if (pdfCount <= 1) 0f else displayedPdfPage.toFloat() / (pdfCount - 1),
                subtitle = "PDF  ·  Strona " + (displayedPdfPage + 1) + " z " + pdfCount,
                foreground = foreground, accent = readerAccent,
                onSeek = { seekWholeBook(it) }
            )
            HorizontalDivider(color = foreground.copy(alpha = .08f))
        }
        if (!focusMode && showTimeline && book.format == "cbz" && cbzCount > 0) {
            ReadingTimeline(
                progress = if (cbzCount <= 1) 0f else displayedCbzPage.toFloat() / (cbzCount - 1),
                subtitle = "CBZ  ·  Strona " + (displayedCbzPage + 1) + " z " + cbzCount,
                foreground = foreground, accent = readerAccent,
                onSeek = { seekWholeBook(it) }
            )
            HorizontalDivider(color = foreground.copy(alpha = .08f))
        }
        if (!focusMode && book.format == "epub" && archive != null) {
            Row(
                Modifier.fillMaxWidth().height(61.dp).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { turnPage(-1) }, enabled = chapter > 0 || (pageMode && pageIndex > 0)) {
                    Icon(Icons.Rounded.ChevronLeft, null, tint = readerAccent)
                    Text(if (pageMode) "Strona" else "Poprzedni", color = readerAccent, fontSize = 12.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (pageMode) "${pageIndex + 1} / $pageCount · ${(ReadingTimelinePosition.progress(chapter, chapterFraction, chapterWords) * 100).roundToInt()}%" else "${chapter + 1} / ${archive.chapters.size}",
                        color = foreground.copy(alpha = .65f), fontSize = 12.sp)
                    val minutes = ReadingTime.remainingMinutes(chapterWords, chapter, chapterFraction)
                    if (minutes > 0) Text("~${minutes} min do końca", color = foreground.copy(alpha = .5f), fontSize = 10.sp)
                }
                TextButton(onClick = {
                    turnPage(1)
                }, enabled = chapter < archive.chapters.lastIndex || (pageMode && pageIndex < pageCount - 1)) {
                    Text(if (pageMode) "Strona" else "Następny", color = readerAccent, fontSize = 12.sp)
                    Icon(Icons.Rounded.ChevronRight, null, tint = readerAccent)
                }
            }
        }
        if (!focusMode && book.format == "pdf") {
            SpreadPageFooter(
                displayedPage = displayedPdfPage,
                totalCount = pdfCount,
                twoUp = pdfColumns == 2,
                foreground = foreground,
                onPrevious = { turnPdf(-1) },
                onNext = { turnPdf(1) },
                onOpenJump = { showPdfJump = true }
            )
        }
        if (!focusMode && book.format == "cbz" && cbzCount > 0) {
            SpreadPageFooter(
                displayedPage = displayedCbzPage,
                totalCount = cbzCount,
                twoUp = cbzColumns == 2,
                foreground = foreground,
                onPrevious = { turnCbz(-1) },
                onNext = { turnCbz(1) },
                onOpenJump = { showCbzJump = true }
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
    if (showPdfCrop && book.format == "pdf") AlertDialog(
        onDismissRequest = { showPdfCrop = false },
        title = { Text("Przycinanie marginesów PDF") },
        text = {
            Column {
                Text("Odetnij puste brzegi stron — przydatne na tablecie 13″. Wartość jest zapisywana tylko dla tej książki.")
                Spacer(Modifier.height(14.dp))
                Text("Przycięcie: ${pdfCrop.roundToInt()}% z każdej strony")
                Slider(value = pdfCrop, onValueChange = {
                    pdfCrop = it
                    storeInt("pdfCrop", it.roundToInt())
                }, valueRange = 0f..12f)
                OutlinedButton(
                    enabled = !pdfCropBusy,
                    onClick = {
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
                    }
                ) { Text(if (pdfCropBusy) "Analizuję stronę…" else "Automatycznie dobierz margines") }
                Text("W przypadku ilustracji przy brzegu strony zmniejsz przycięcie.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(onClick = { showPdfCrop = false }) { Text("Gotowe") } },
        dismissButton = { TextButton(onClick = { pdfCrop = 0f; storeInt("pdfCrop", 0) }) { Text("Reset") } }
    )

    if (showPdfOcr && book.format == "pdf") ReaderSidePanel(
        title = "Tekst ze strony PDF (OCR offline)",
        background = background, foreground = foreground, onDismiss = { showPdfOcr = false }
    ) {
        Text("Strona " + (displayedPdfPage + 1) +
            ". Rozpoznawanie łacińskiego alfabetu działa bez internetu.",
            color = foreground.copy(alpha = .7f), fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        SelectionContainer {
            Text(pdfOcrText, color = foreground, fontSize = 15.sp, lineHeight = 23.sp)
        }
        Spacer(Modifier.height(15.dp))
        OutlinedButton(onClick = {
            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Librarium OCR", pdfOcrText))
        }) { Text("Kopiuj rozpoznany tekst") }
    }
    if (showDictionary) ReaderSidePanel(
        title = "Słownik offline", background = background, foreground = foreground,
        onDismiss = { showDictionary = false }
    ) {
        Text(dictionaryWord, fontFamily = FontFamily.Serif, fontSize = 22.sp,
            color = foreground, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        SelectionContainer {
            Text(dictionaryDefinition.ifBlank {
                "Brak hasła w słowniku. Dodaj plik TSV w Ustawienia → Biblioteka → Słownik offline."
            }, fontSize = 16.sp, color = foreground, lineHeight = 24.sp)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW,
                    ("https://pl.wiktionary.org/wiki/" + Uri.encode(dictionaryWord.take(100))).toUri()))
            }
        }) { Text("Sprawdź również w Wikisłowniku") }
    }
    if (showFootnote) ReaderSidePanel(
        title = "Przypis", background = background, foreground = foreground,
        onDismiss = { showFootnote = false }
    ) {
        Text(footnoteText, color = foreground, fontSize = 17.sp, lineHeight = 26.sp)
    }
    if (showNotes && archive != null) ReaderSidePanel(
        title = "Notatki na marginesie", background = background, foreground = foreground,
        onDismiss = { showNotes = false }
    ) {
        Button(onClick = {
            showNotes = false
            selectedQuote = ""
            noteDraft = ""
            noteColor = "yellow"
            editingNoteId = null
            showNoteEditor = true
            webView?.evaluateJavascript("window.getSelection().toString().slice(0,2000)") { raw ->
                selectedQuote = runCatching { org.json.JSONArray("[$raw]").optString(0) }.getOrDefault("").trim()
            }
        }) { Text("Dodaj notatkę z zaznaczenia") }
        Spacer(Modifier.height(12.dp))
        if (notes.isEmpty()) Text("Brak notatek. Zaznacz tekst w EPUB i dodaj pierwszy komentarz.",
            color = foreground.copy(alpha = .7f), fontSize = 13.sp)
        notes.forEach { note ->
            HorizontalDivider(color = foreground.copy(alpha = .12f))
            Spacer(Modifier.height(8.dp))
            Text("Rozdział ${note.chapter + 1}", color = readerAccent, fontSize = 12.sp)
            if (note.quote.isNotBlank()) Text("„${note.quote}”", color = foreground,
                fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 22.sp)
            if (note.comment.isNotBlank()) Text(note.comment, color = foreground, fontSize = 14.sp)
            Row {
                TextButton(onClick = {
                    showNotes = false
                    if (note.chapter != chapter) changeChapter(note.chapter)
                    chapterFraction = note.fraction.coerceIn(0f, 1f)
                    persistFraction()
                    if (pageMode) {
                        pageIndex = ReadingPosition.page(chapterFraction, pageCount)
                        webView?.postDelayed({
                            webView?.evaluateJavascript("window.scrollTo($pageIndex * window.innerWidth,0)",null)
                        }, 220)
                    } else {
                        val f = chapterFraction
                        webView?.postDelayed({
                            webView?.evaluateJavascript("(function(){var d=document.scrollingElement||document.documentElement;window.scrollTo(0,Math.round($f*Math.max(0,d.scrollHeight-window.innerHeight)));})()",null)
                        }, 220)
                    }
                }) { Text("Przejdź") }
                TextButton(onClick = {
                    showNotes = false
                    editingNoteId = note.id
                    selectedQuote = note.quote
                    noteDraft = note.comment
                    noteColor = note.highlightColor
                    showNoteEditor = true
                }) { Text("Edytuj") }
                TextButton(onClick = {
                    db.deleteReaderNote(note.id)
                    notes = db.readerNotes(book.id)
                    webView?.evaluateJavascript(ReadingHighlights.script(notes, chapter), null)
                }) { Text("Usuń") }
            }
            Spacer(Modifier.height(9.dp))
        }
    }
    if (showNoteEditor && archive != null) AlertDialog(
        onDismissRequest = { showNoteEditor = false },
        title = { Text(if (editingNoteId == null) "Zaznaczenie i komentarz" else "Edytuj notatkę") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (selectedQuote.isBlank()) Text(
                    "Zaznacz fragment w książce przed otwarciem panelu lub dodaj notatkę do bieżącej strony.",
                    fontSize = 12.sp
                ) else Text("„$selectedQuote”", fontFamily = FontFamily.Serif, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                Text("Kolor podkreślenia", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("yellow" to "Żółty", "mint" to "Miętowy",
                        "rose" to "Różowy", "blue" to "Niebieski").forEach { (code, label) ->
                        FilterChip(selected = noteColor == code, onClick = { noteColor = code },
                            label = { Text(label, fontSize = 10.sp) })
                    }
                }
                OutlinedTextField(value = noteDraft, onValueChange = { noteDraft = it.take(4000) },
                    label = { Text("Twoja notatka") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                if (selectedQuote.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Zewnętrzne źródła — otwierają przeglądarkę", fontSize = 11.sp)
                    Row {
                        TextButton(onClick = {
                            val word = selectedQuote.split(Regex("\\s+")).firstOrNull().orEmpty()
                                .trim { !it.isLetter() && !it.isDigit() }.take(120)
                            dictionaryWord = word
                            dictionaryDefinition = db.defineOffline(word).orEmpty()
                            showDictionary = true
                        }) { Text("Słownik offline") }
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW,
                                    ("https://translate.google.com/?sl=auto&tl=pl&text=" +
                                        Uri.encode(selectedQuote.take(1200)) + "&op=translate").toUri()))
                            }
                        }) { Text("Tłumacz") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = noteDraft.isNotBlank() || selectedQuote.isNotBlank(), onClick = {
                val toUpdate = editingNoteId
                if (toUpdate == null) db.addReaderNote(book.id, chapter, chapterFraction,
                    selectedQuote, noteDraft, noteColor)
                else {
                    db.updateReaderNote(toUpdate, book.id, noteDraft)
                    db.setNoteColor(toUpdate, book.id, noteColor)
                }
                editingNoteId = null
                notes = db.readerNotes(book.id)
                webView?.evaluateJavascript(ReadingHighlights.script(notes, chapter), null)
                showNoteEditor = false
                showNotes = true
            }) { Text("Zapisz") }
        },
        dismissButton = { TextButton(onClick = { showNoteEditor = false; showNotes = true }) { Text("Anuluj") } }
    )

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
    if (showAppearance) AlertDialog(
        onDismissRequest = { showAppearance = false },
        title = {
            Column {
                Text("Twoja idealna strona", fontFamily = FontFamily.Serif,
                    fontSize = 25.sp, color = MaterialTheme.colorScheme.onSurface)
                Text("TYPOGRAFIA I UKŁAD", fontSize = 10.sp, color = Gold, letterSpacing = 1.5.sp)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState())) {
                Text("Szybkie profile czytania", fontWeight = FontWeight.SemiBold)
                Text("Dopasowane do 13-calowego tabletu; zmiany zapisują się osobno dla książki.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ReadingPresets.presets.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { preset ->
                            OutlinedButton(
                                onClick = {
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
                                }, modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                            ) { Text(preset.title, fontSize = 10.sp, maxLines = 2) }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        prefs.edit {
                            putInt("custom.font", fontSize.roundToInt())
                                .putInt("custom.width", textWidth.roundToInt())
                                .putInt("custom.margin", innerPadding.roundToInt())
                                .putInt("custom.line", (lineHeight * 100).roundToInt())
                                .putInt("custom.family", fontChoice)
                                .putInt("custom.theme", mode)
                        }
                        savedPersonalProfile = true
                    }) { Text("Zapisz mój profil", fontSize = 11.sp) }
                    if (savedPersonalProfile) OutlinedButton(onClick = {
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
                    }) { Text("Wczytaj profil", fontSize = 11.sp) }
                }
                Spacer(Modifier.height(12.dp))
                Text("Tryb czytania", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = pageMode, onClick = {
                        pageMode = true
                        prefs.edit { putBoolean("pageMode", true) }
                    }, label = { Text("Strony") })
                    FilterChip(selected = !pageMode, onClick = {
                        pageMode = false; prefs.edit { putBoolean("pageMode", false) }
                    }, label = { Text("Przewijanie") })
                }
                if (pageMode) {
                    Text("Układ książki: ${if (columnCount == 2) "dwie strony" else "jedna strona"}", fontSize = 13.sp)
                    FilterChip(selected = adaptiveSpread, onClick = {
                        adaptiveSpread = true
                        prefs.edit { putBoolean("adaptiveSpread", true) }
                    }, label = { Text("Automatyczny · szerokość okna") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = !adaptiveSpread && requestedSpread, onClick = {
                            adaptiveSpread = false; requestedSpread = true
                            prefs.edit {
                                putBoolean("adaptiveSpread", false)
                                    .putBoolean("twoPages", true)
                            }
                        }, label = { Text("Dwie strony") })
                        FilterChip(selected = !adaptiveSpread && !requestedSpread, onClick = {
                            adaptiveSpread = false; requestedSpread = false
                            prefs.edit {
                                putBoolean("adaptiveSpread", false)
                                    .putBoolean("twoPages", false)
                            }
                        }, label = { Text("Jedna strona") })
                    }
                    if (availableWidthDp < 840) Text("Przy wąskim oknie czytnik chroni czytelność i pokazuje jedną stronę.", fontSize = 11.sp)
                }
                Spacer(Modifier.height(12.dp))
                Text("Rozmiar czcionki: ${fontSize.roundToInt()}%")
                Slider(value = fontSize, onValueChange = {
                    restoreScroll = webView?.scrollY ?: scroll
                    fontSize = it
                    storeInt("font", fontSize.toInt())
                }, valueRange = 80f..180f)
                Spacer(Modifier.height(12.dp))
                Text("Szerokość tekstu: ${textWidth.roundToInt()} dp", fontSize = 13.sp)
                Slider(value = textWidth, onValueChange = {
                    restoreScroll = webView?.scrollY ?: scroll
                    textWidth = it
                    storeInt("textWidth", it.toInt())
                }, valueRange = 480f..1000f)
                Text("Marginesy wewnętrzne: ${innerPadding.roundToInt()} dp", fontSize = 13.sp)
                Slider(value = innerPadding, onValueChange = {
                    restoreScroll = webView?.scrollY ?: scroll
                    innerPadding = it
                    storeInt("innerPadding", it.toInt())
                }, valueRange = 12f..64f)
                Text("Interlinia: ${(lineHeight * 100).roundToInt()}%", fontSize = 13.sp)
                Slider(value = lineHeight, onValueChange = {
                    restoreScroll = webView?.scrollY ?: scroll
                    lineHeight = it
                    storeInt("lineHeight", (it * 100).roundToInt())
                }, valueRange = 1.3f..2.1f)
                Spacer(Modifier.height(8.dp))
                Text("Krój czcionki", fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Georgia", "Serif", "Sans").forEachIndexed { index, label ->
                        FilterChip(selected = fontChoice == index, onClick = {
                            restoreScroll = webView?.scrollY ?: scroll
                            fontChoice = index
                            storeInt("fontChoice", index)
                        }, label = { Text(label, fontSize = 11.sp) })
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Jasność ekranu tabletu", fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Własna jasność w czytniku", fontSize = 12.sp,
                        modifier = Modifier.weight(1f))
                    Switch(checked = brightnessPercent >= 0f, onCheckedChange = { enabled ->
                        brightnessPercent = if (enabled) 45f else -1f
                        storeInt("brightness", brightnessPercent.toInt())
                    })
                }
                if (brightnessPercent >= 0f) {
                    Text("${brightnessPercent.roundToInt()}%", fontSize = 11.sp)
                    Slider(value = brightnessPercent.coerceIn(5f, 100f),
                        onValueChange = { brightnessPercent = it; storeInt("brightness", it.roundToInt()) },
                        valueRange = 5f..100f)
                } else Text("Jasność sterowana przez system Android", fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Text("Kolor papieru i tekstu")
                ReadingPalettes.choices.chunked(3).forEachIndexed { rowIndex, choices ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        choices.forEachIndexed { column, p ->
                            val index = rowIndex * 3 + column
                            FilterChip(
                                selected = mode == index,
                                onClick = { mode = index; storeInt("mode", mode) },
                                label = { Text(p.name, fontSize = 10.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                FilterChip(selected = mode == 6,
                    onClick = { mode = 6; storeInt("mode", 6) },
                    label = { Text("Mój papier", fontSize = 11.sp) })
                Text("Kolory własnego papieru edytujesz w Reader Studio → Wygląd. Tekst zawsze zachowuje wysoki kontrast.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Kontrast tekstu automatycznie dopasowany do wybranego tła.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Oś postępu całej książki", modifier = Modifier.weight(1f), fontSize = 12.sp)
                    Switch(checked = showTimeline, onCheckedChange = {
                        showTimeline = it
                        prefs.edit { putBoolean("timeline", it) }
                    })
                }
                Text("Przesuń suwak i puść, aby przejść do wybranego miejsca. " +
                    "Rozdziały EPUB są ważone długością tekstu.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Text("Strefy dotykowe zmiany strony", fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(0 to "Wyłączone", 13 to "Standardowe", 22 to "Duże").forEach { (percent, label) ->
                        FilterChip(selected = tapZonePercent == percent,
                            onClick = { tapZonePercent = percent; storeInt("tapZone", percent) },
                            label = { Text(label, fontSize = 10.sp) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ogranicz animacje", modifier = Modifier.weight(1f), fontSize = 12.sp)
                    Switch(checked = reducedMotion, onCheckedChange = {
                        reducedMotion = it
                        prefs.edit { putBoolean("reduceMotion", it) }
                    })
                }
                Spacer(Modifier.height(10.dp))
                Text("Czytanie na głos — tempo: " +
                    ((ttsSpeed * 100).roundToInt()) + "%", fontWeight = FontWeight.SemiBold)
                Slider(
                    value = ttsSpeed, onValueChange = {
                        ttsSpeed = it
                        prefs.edit { putFloat("ttsSpeed", it) }
                        tts?.setSpeechRate(it)
                    }, valueRange = .6f..1.8f
                )
                Text("Odtwarzanie tekstu używa zainstalowanego silnika Android TTS.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Animacja przewracania stron", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Bez animacji", "Przesuwanie", "Kartka").forEachIndexed { index, label ->
                        FilterChip(selected = turnAnimation == index,
                            onClick = { turnAnimation = index; storeInt("turnAnimation", index) },
                            label = { Text(label, fontSize = 10.sp) })
                    }
                }
                if (!reducedMotion && turnAnimation != 0) {
                    Text("Czas przewracania: " + turnDuration.roundToInt() + " ms",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(value = turnDuration,
                        onValueChange = {
                            turnDuration = it
                            storeInt("turnDuration", it.roundToInt())
                        }, valueRange = 120f..850f)
                }
            }
        },
        confirmButton = { TextButton(onClick = { showAppearance = false }) { Text("Gotowe") } }
    )
    if (showSearch && archive != null) {
        val hits by produceState(initialValue = emptyList<EpubSearchHit>(), searchText, archive) {
            value = if (searchText.trim().length < 2) emptyList()
                else withContext(Dispatchers.IO) { archive.searchText(searchText) }
        }
        AlertDialog(
            onDismissRequest = { showSearch = false; webView?.clearMatches() },
            title = { Text("Szukaj w całej książce") },
            text = {
                Column {
                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it; webView?.findAllAsync(it) },
                        label = { Text("Słowo lub fragment") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Text("${hits.size} wyników (maks. 60)", fontSize = 11.sp,
                        modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                    Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                        hits.forEach { hit ->
                            TextButton(onClick = {
                                navigateToJump(ReaderJump.search(
                                    hit.chapterIndex, hit.approximateFraction, searchText
                                ))
                                showSearch = false
                            }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text("Rozdział ${hit.chapterIndex + 1}", fontSize = 11.sp, color = Gold)
                                    Text(hit.excerpt, fontSize = 12.sp, lineHeight = 17.sp)
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSearch = false; webView?.clearMatches() }) { Text("Zamknij") } }
        )
    }
    if (showToc && archive != null) AlertDialog(
        onDismissRequest = { showToc = false },
        title = { Text("Spis treści") },
        text = {
            Column(Modifier.heightIn(max = 490.dp).verticalScroll(rememberScrollState())) {
                archive.tableOfContents().forEach { entry ->
                    TextButton(onClick = {
                        if (entry.chapterIndex != chapter) changeChapter(entry.chapterIndex)
                        else {
                            pageIndex = 0; restoreScroll = 0
                            webView?.evaluateJavascript("window.scrollTo(0,0)", null)
                        }
                        showToc = false
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(entry.title, modifier = Modifier.fillMaxWidth(), color = if (entry.chapterIndex == chapter) Gold else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showToc = false }) { Text("Zamknij") } }
    )
    if (showBookmarks) AlertDialog(
        onDismissRequest = { showBookmarks = false },
        title = { Text("Twoje zakładki") },
        text = {
            Column(Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Wróć do zapisanego miejsca albo uporządkuj zakładki.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(5.dp))
                if (bookmarks.isEmpty()) Text("Brak zapisanych zakładek", fontSize = 13.sp)
                bookmarks.forEach { mark ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = {
                                val paged = mark.scrollY < 0
                                val modeChange = pageMode != paged
                                if (modeChange) {
                                    pageMode = paged
                                    prefs.edit { putBoolean("pageMode", paged) }
                                }
                                navigateToJump(ReaderJump.bookmark(mark), reloadLayout = modeChange)
                                showBookmarks = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(mark.label, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                                Text("Rozdział " + (mark.chapter + 1),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                            }
                        }
                        IconButton(onClick = {
                            bookmarkToRename = mark
                            bookmarkLabelDraft = mark.label
                        }) {
                            Icon(Icons.Rounded.Edit, "Zmień nazwę zakładki",
                                modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = { bookmarkToDelete = mark }) {
                            Icon(Icons.Rounded.DeleteOutline, "Usuń zakładkę",
                                modifier = Modifier.size(19.dp))
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                TextButton(onClick = { addCurrentBookmark() }) {
                    Text("Dodaj bieżącą")
                }
                TextButton(onClick = { showBookmarks = false }) { Text("Gotowe") }
            }
        }
    )
    val renameTarget = bookmarkToRename
    if (renameTarget != null) AlertDialog(
        onDismissRequest = { bookmarkToRename = null },
        title = { Text("Zmień nazwę zakładki") },
        text = {
            OutlinedTextField(
                value = bookmarkLabelDraft,
                onValueChange = { bookmarkLabelDraft = it.take(120) },
                label = { Text("Nazwa zakładki") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                supportingText = { Text("Maksymalnie 120 znaków") }
            )
        },
        confirmButton = {
            TextButton(
                enabled = bookmarkLabelDraft.trim().isNotEmpty(),
                onClick = {
                    if (db.renameBookmark(renameTarget.id, book.id, bookmarkLabelDraft)) {
                        bookmarks = db.bookmarks(book.id)
                        bookmarkToRename = null
                    }
                }
            ) { Text("Zapisz") }
        },
        dismissButton = {
            TextButton(onClick = { bookmarkToRename = null }) { Text("Anuluj") }
        }
    )
    val deleteTarget = bookmarkToDelete
    if (deleteTarget != null) AlertDialog(
        onDismissRequest = { bookmarkToDelete = null },
        title = { Text("Usunąć zakładkę?") },
        text = { Text("„" + deleteTarget.label + "” zostanie usunięta. Tekst książki pozostanie bez zmian.") },
        confirmButton = {
            TextButton(onClick = {
                db.deleteBookmark(deleteTarget.id, book.id)
                bookmarks = db.bookmarks(book.id)
                bookmarkToDelete = null
            }) { Text("Usuń", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(onClick = { bookmarkToDelete = null }) { Text("Anuluj") }
        }
    )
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
    foreground: Color,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenJump: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(61.dp).padding(horizontal = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onPrevious, enabled = displayedPage > 0) {
            Icon(Icons.Rounded.ChevronLeft, null); Text("Poprzednia")
        }
        TextButton(onClick = onOpenJump) {
            Text(
                if (twoUp && displayedPage == 0) "Okładka · 1 / $totalCount"
                else if (twoUp && displayedPage + 1 < totalCount)
                    "${displayedPage + 1}–${displayedPage + 2} / $totalCount"
                else "${displayedPage + 1} / $totalCount",
                color = foreground, fontSize = 12.sp
            )
        }
        TextButton(onClick = onNext, enabled = PdfSpread.next(displayedPage, totalCount, twoUp) > displayedPage) {
            Text("Następna"); Icon(Icons.Rounded.ChevronRight, null)
        }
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Dokument ma $count stron. Możesz wpisać dokładny numer.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { raw ->
                        if (raw.length <= 9) pageInput = raw.filter { it in '0'..'9' }
                    },
                    label = { Text("Numer strony (1–$count)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = validPage == null,
                    supportingText = {
                        if (validPage == null) Text("Wpisz numer od 1 do $count")
                        else Text("Przejdziesz na stronę ${validPage + 1}")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (count > 1) {
                    Slider(
                        value = (validPage?.plus(1) ?: (currentPage + 1)).toFloat()
                            .coerceIn(1f, count.toFloat()),
                        onValueChange = { pageInput = it.roundToInt().toString() },
                        valueRange = 1f..count.toFloat()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = validPage != null, onClick = {
                validPage?.let(onSelect)
            }) { Text("Przejdź") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        }
    )
}

@Composable
private fun PdfCanvas(
    book: LocalBook,
    page: Int,
    background: Color,
    renderWidth: Int,
    cropPercent: Float,
    tapZonePercent: Int = 13,
    onTurnPage: (Int) -> Unit = {}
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
    ZoomablePageCanvas(bitmap, page, background, tapZonePercent, onTurnPage)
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
    onTurnPage: (Int) -> Unit = {}
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, bookId, page, maxWidth, maxHeight) {
        value = withContext(Dispatchers.IO) {
            runCatching { archive.renderPage(page, maxWidth, maxHeight) }.getOrNull()
        }
    }
    ZoomablePageCanvas(bitmap, page, background, tapZonePercent, onTurnPage)
}

@Composable
private fun ZoomablePageCanvas(
    bitmap: Bitmap?,
    page: Int,
    background: Color,
    tapZonePercent: Int,
    onTurnPage: (Int) -> Unit
) {
    var scale by remember(page) { mutableFloatStateOf(1f) }
    var offset by remember(page) { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.Center) {
        if (bitmap == null) CircularProgressIndicator()
        else {
            DisposableEffect(bitmap) {
                onDispose {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
            Image(
                bitmap = bitmap.asImageBitmap(), contentDescription = "Strona ${page + 1}",
                modifier = Modifier.fillMaxSize()
                    .pointerInput(page, tapZonePercent, onTurnPage) {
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
                                if (scale <= 1.05f && tapZonePercent > 0 && size.width > 0) {
                                    val zone = tapZonePercent / 100f
                                    if (tapPos.x > size.width * (1f - zone)) onTurnPage(1)
                                    else if (tapPos.x < size.width * zone) onTurnPage(-1)
                                }
                            }
                        )
                    }
                    .pointerInput(page, onTurnPage) {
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
                                onTurnPage(if (totalDx < 0) 1 else -1)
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
