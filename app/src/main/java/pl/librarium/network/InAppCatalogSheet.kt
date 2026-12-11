package pl.librarium.network

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import pl.librarium.LocalUiSkin
import pl.librarium.PixelIcon16
import pl.librarium.PixelIconKind
import pl.librarium.PixelPanelSurface
import pl.librarium.PixelRpgButton
import pl.librarium.PixelRpgIconButton
import pl.librarium.PixelSegmentedProgress
import java.io.File
import java.net.URI
import java.util.Locale

internal object InAppCatalogHelpers {
    private val DIRECT_EBOOK_EXTENSIONS = listOf(
        ".fb2.zip", ".epub", ".pdf", ".fb2", ".azw3", ".azw", ".mobi", ".cbz", ".txt"
    )
    private val EBOOK_MIME_TYPES = setOf(
        "application/epub+zip",
        "application/pdf",
        "application/x-mobipocket-ebook",
        "application/vnd.amazon.ebook",
        "application/x-fictionbook+xml",
        "application/fictionbook+xml",
        "application/vnd.comicbook+zip",
        "application/x-cbz"
    )

    fun isDownloadableEbookUrl(url: String): Boolean {
        val path = runCatching { URI(url).path }.getOrNull()?.lowercase(Locale.ROOT) ?: return false
        return DIRECT_EBOOK_EXTENSIONS.any { ext -> path.endsWith(ext) }
    }

    fun isDownloadableEbookRequest(
        url: String,
        contentDisposition: String?,
        mimeType: String?
    ): Boolean {
        if (isDownloadableEbookUrl(url)) return true
        val filename = RemoteCatalog.parseFilenameFromDisposition(contentDisposition)
        if (!filename.isNullOrBlank()) {
            val lowerName = filename.lowercase(Locale.ROOT)
            if (DIRECT_EBOOK_EXTENSIONS.any { lowerName.endsWith(it) }) return true
        }
        val cleanMime = mimeType.orEmpty().substringBefore(';').trim().lowercase(Locale.ROOT)
        if (cleanMime in EBOOK_MIME_TYPES) return true
        if (contentDisposition.orEmpty().contains("attachment", ignoreCase = true) &&
            (cleanMime.isBlank() || cleanMime == "application/octet-stream" || cleanMime == "binary/octet-stream")
        ) {
            return true
        }
        return false
    }

    fun parseZLibrarySessionFromCookies(rawCookie: String?, pageUrl: String): ZLibrarySession? {
        if (rawCookie.isNullOrBlank()) return null
        val host = runCatching { URI(pageUrl).host }.getOrNull()
            ?.let { SafeSourceUrl.normalizeDomainOrNull(it) }
            ?: return null
        val parsed = runCatching { ShadowCatalogClient().sessionFromCookies(host, rawCookie) }.getOrNull()
            ?: return null
        return if (parsed.hasTokens()) parsed else null
    }

    fun deriveTitle(expectedTitle: String, contentDisposition: String?, url: String, pageTitle: String): String {
        if (expectedTitle.isNotBlank()) return expectedTitle.take(200)
        val fileName = RemoteCatalog.parseFilenameFromDisposition(contentDisposition)
            ?.substringBeforeLast('.')
            ?.replace('_', ' ')
            ?.trim()
        if (!fileName.isNullOrBlank()) return fileName.take(200)
        val pathLast = runCatching { URI(url).path }.getOrNull()
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.replace('_', ' ')
            ?.trim()
        if (!pathLast.isNullOrBlank() && pathLast.length > 2) return pathLast.take(200)
        return pageTitle.ifBlank { "Ebook" }.take(200)
    }
}

/**
 * Embedded HTTPS-only in-app catalog browser sheet.
 * Allows users to complete Z-Library login (capturing session cookies automatically)
 * or pass human verification / mirror selection on Anna's Archive without leaving Librarium,
 * intercepting ebook downloads straight into the library importer.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppCatalogSheet(
    initialUrl: String,
    title: String = "Przeglądarka katalogu",
    expectedTitle: String = "",
    onDismiss: () -> Unit,
    onDownloadedFile: suspend (file: File, suggestedTitle: String, ext: String) -> Unit,
    onZLibraryCookiesCaptured: (ZLibrarySession) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val remote = remember(context) { RemoteCatalog(context) }

    val latestOnDownloaded by rememberUpdatedState(onDownloadedFile)
    val latestOnCookies by rememberUpdatedState(onZLibraryCookiesCaptured)
    val latestExpectedTitle by rememberUpdatedState(expectedTitle)

    val safeInitialUrl = remember(initialUrl) {
        if (SafeSourceUrl.isSafeHttps(initialUrl)) initialUrl else ""
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(safeInitialUrl) }
    var pageTitle by remember { mutableStateOf(title) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var pageProgress by remember { mutableIntStateOf(0) }

    var downloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var bannerText by remember {
        mutableStateOf(
            if (safeInitialUrl.isBlank()) "Nieprawidłowy lub niezabezpieczony adres HTTPS."
            else "Pobierz do biblioteki — kliknij plik EPUB/PDF/FB2/MOBI/AZW3/CBZ, aby zaimportować bezpośrednio."
        )
    }
    var bannerIsError by remember { mutableStateOf(safeInitialUrl.isBlank()) }
    var importedSuccess by remember { mutableStateOf(false) }
    var lastCapturedCookieKey by remember { mutableStateOf("") }

    fun handleCapturedCookies(url: String) {
        val rawCookies = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
        val session = InAppCatalogHelpers.parseZLibrarySessionFromCookies(rawCookies, url) ?: return
        val signature = "${session.host}:${session.userId}:${session.userKey}"
        if (signature != lastCapturedCookieKey) {
            lastCapturedCookieKey = signature
            latestOnCookies(session)
        }
    }

    fun startInterceptedDownload(
        downloadUrl: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?
    ) {
        if (downloading) return
        if (!SafeSourceUrl.isSafeHttps(downloadUrl)) {
            bannerIsError = true
            bannerText = "Zablokowano pobieranie z niezaufanego lub nie-HTTPS adresu."
            return
        }
        downloading = true
        importedSuccess = false
        bannerIsError = false
        downloadProgress = 0f
        bannerText = "Pobieram książkę do biblioteki…"

        val cookieManager = CookieManager.getInstance()
        val cookieForDownload = runCatching { cookieManager.getCookie(downloadUrl) }.getOrNull().orEmpty()
        val cookieForPage = runCatching {
            if (currentUrl.isNotBlank()) cookieManager.getCookie(currentUrl) else null
        }.getOrNull().orEmpty()
        val mergedCookie = cookieForDownload.ifBlank { cookieForPage }
        val headers = buildMap {
            if (mergedCookie.isNotBlank()) put("Cookie", mergedCookie)
            if (!userAgent.isNullOrBlank()) put("User-Agent", userAgent)
            if (currentUrl.isNotBlank() && SafeSourceUrl.isSafeHttps(currentUrl)) {
                put("Referer", currentUrl)
            }
        }
        val fallbackExt = RemoteCatalog.resolveExtension(
            url = downloadUrl,
            contentDisposition = contentDisposition,
            contentType = mimeType,
            fallbackExt = "epub"
        )

        scope.launch {
            var tempFile: File? = null
            try {
                val downloaded = remote.downloadToTemp(
                    url = downloadUrl,
                    fallbackExt = fallbackExt,
                    headers = headers
                ) { fraction ->
                    downloadProgress = fraction
                }
                tempFile = downloaded
                val finalExt = downloaded.name.let { name ->
                    if (name.endsWith(".fb2.zip", ignoreCase = true)) "fb2.zip"
                    else downloaded.extension.lowercase(Locale.ROOT).ifBlank { fallbackExt }
                }
                val suggested = InAppCatalogHelpers.deriveTitle(
                    expectedTitle = latestExpectedTitle,
                    contentDisposition = contentDisposition,
                    url = downloadUrl,
                    pageTitle = pageTitle
                )
                bannerText = "Importuję do biblioteki: $suggested…"
                latestOnDownloaded(downloaded, suggested, finalExt)
                importedSuccess = true
                bannerIsError = false
                bannerText = "Zaimportowano do biblioteki: $suggested"
            } catch (e: Exception) {
                bannerIsError = true
                bannerText = e.message ?: "Nie udało się pobrać pliku"
            } finally {
                tempFile?.delete()
                downloading = false
            }
        }
    }

    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
                Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webViewRef?.let { wv ->
                wv.stopLoading()
                wv.setDownloadListener(null)
                wv.destroy()
            }
            webViewRef = null
        }
    }

    val skin = LocalUiSkin.current
    val scheme = MaterialTheme.colorScheme

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        PixelPanelSurface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f),
            skin = skin,
            containerColor = scheme.surface,
            borderColor = scheme.outline,
            shadowColor = scheme.onBackground.copy(alpha = 0.36f)
        ) {
            Column(Modifier.fillMaxSize()) {
                // Top navigation & URL bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { webViewRef?.goBack() },
                        enabled = canGoBack,
                        modifier = Modifier
                            .size(36.dp)
                            .background(scheme.surfaceVariant.copy(alpha = if (canGoBack) 1f else 0.50f))
                            .border(
                                1.5.dp,
                                if (canGoBack) scheme.outline else scheme.outline.copy(alpha = 0.45f)
                            )
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Wstecz",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { webViewRef?.goForward() },
                        enabled = canGoForward,
                        modifier = Modifier
                            .size(36.dp)
                            .background(scheme.surfaceVariant.copy(alpha = if (canGoForward) 1f else 0.50f))
                            .border(
                                1.5.dp,
                                if (canGoForward) scheme.outline else scheme.outline.copy(alpha = 0.45f)
                            )
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Dalej",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    val refreshEnabled = safeInitialUrl.isNotBlank()
                    IconButton(
                        onClick = { webViewRef?.reload() },
                        enabled = refreshEnabled,
                        modifier = Modifier
                            .size(36.dp)
                            .background(scheme.surfaceVariant.copy(alpha = if (refreshEnabled) 1f else 0.50f))
                            .border(
                                1.5.dp,
                                if (refreshEnabled) scheme.outline else scheme.outline.copy(alpha = 0.45f)
                            )
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Odśwież",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = pageTitle.ifBlank { title },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PixelIcon16(
                                kind = PixelIconKind.LOCK,
                                tint = scheme.primary,
                                secondaryTint = scheme.tertiary,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = currentUrl.ifBlank { "HTTPS" },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (importedSuccess) {
                        PixelRpgButton(
                            text = "Gotowe",
                            onClick = onDismiss,
                            icon = PixelIconKind.CHECKLIST,
                            primary = true,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                    PixelRpgIconButton(
                        icon = PixelIconKind.CLOSE,
                        contentDescription = "Zamknij",
                        onClick = onDismiss
                    )
                }

                // "Pobierz do biblioteki" status banner
                val bannerColor = when {
                    bannerIsError -> scheme.errorContainer
                    importedSuccess -> scheme.primaryContainer
                    else -> scheme.secondaryContainer
                }
                val bannerContentColor = when {
                    bannerIsError -> scheme.onErrorContainer
                    importedSuccess -> scheme.onPrimaryContainer
                    else -> scheme.onSecondaryContainer
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bannerColor)
                        .border(1.dp, scheme.outlineVariant)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = bannerText,
                        color = bannerContentColor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (downloading) {
                        PixelSegmentedProgress(
                            fraction = downloadProgress.coerceIn(0f, 1f),
                            segments = 16,
                            activeColor = scheme.primary,
                            trackColor = scheme.surfaceVariant,
                            borderColor = scheme.outline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                        )
                    } else if (pageProgress in 1..99) {
                        PixelSegmentedProgress(
                            fraction = pageProgress / 100f,
                            segments = 16,
                            activeColor = scheme.primary,
                            trackColor = scheme.surfaceVariant,
                            borderColor = scheme.outline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                        )
                    }
                }

                HorizontalDivider(thickness = 2.dp, color = scheme.outlineVariant)

                if (safeInitialUrl.isBlank()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Adres katalogu musi być publicznym adresem HTTPS.",
                            fontFamily = FontFamily.Monospace,
                            color = scheme.error,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                val webView = this
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    setSupportZoom(true)
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                }
                                CookieManager.getInstance().apply {
                                    setAcceptCookie(true)
                                    setAcceptThirdPartyCookies(webView, true)
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        pageProgress = newProgress
                                    }

                                    override fun onReceivedTitle(view: WebView?, newTitle: String?) {
                                        if (!newTitle.isNullOrBlank()) pageTitle = newTitle
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val target = request?.url?.toString().orEmpty()
                                        if (!SafeSourceUrl.isSafeHttps(target)) {
                                            bannerIsError = true
                                            bannerText = "Zablokowano nawigację poza publiczne HTTPS."
                                            return true
                                        }
                                        if (request?.isForMainFrame != false &&
                                            InAppCatalogHelpers.isDownloadableEbookUrl(target)
                                        ) {
                                            startInterceptedDownload(
                                                downloadUrl = target,
                                                userAgent = settings.userAgentString,
                                                contentDisposition = null,
                                                mimeType = null
                                            )
                                            return true
                                        }
                                        return false
                                    }

                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        if (!url.isNullOrBlank()) {
                                            currentUrl = url
                                            canGoBack = view?.canGoBack() == true
                                            canGoForward = view?.canGoForward() == true
                                        }
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        if (!url.isNullOrBlank()) {
                                            currentUrl = url
                                            canGoBack = view?.canGoBack() == true
                                            canGoForward = view?.canGoForward() == true
                                            handleCapturedCookies(url)
                                        }
                                    }
                                }
                                setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                                    if (InAppCatalogHelpers.isDownloadableEbookRequest(url, contentDisposition, mimetype)) {
                                        startInterceptedDownload(url, userAgent, contentDisposition, mimetype)
                                    } else if (SafeSourceUrl.isSafeHttps(url)) {
                                        startInterceptedDownload(url, userAgent, contentDisposition, mimetype)
                                    } else {
                                        bannerIsError = true
                                        bannerText = "Nieobsługiwany adres pobierania."
                                    }
                                })
                                webViewRef = this
                                loadUrl(safeInitialUrl)
                            }
                        }
                    )
                }
            }
        }
    }
}
