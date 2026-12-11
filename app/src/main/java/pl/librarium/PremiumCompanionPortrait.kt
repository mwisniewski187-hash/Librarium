package pl.librarium

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.graphics.Canvas as AndroidCanvas
import android.net.Uri
import android.util.LruCache
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.caverock.androidsvg.SVG
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.os.Build
import android.webkit.WebView
import android.webkit.WebViewClient
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

/**
 * High-fidelity mascot stage.
 *
 * Eight layered SVG creatures share exactly the artwork used by the offline preview.
 * Body, head, wings, ears, eyes, tails and particles have independent CSS keyframes
 * rather than moving the entire portrait as a single flat bitmap.
 *
 * WebView loads an app-bundled, offline-only HTML document. No remote requests, storage,
 * injected Android bridge or external scripting. Reduced-motion is respected.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun PremiumCompanionPortrait(
    pet: ReaderPet,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    reducedMotion: Boolean = false,
    reactionKey: Int = 0,
    sleeping: Boolean = false,
    accessoryId: String = ReadingGame.equippedAccessory(LocalContext.current),
    onTap: (() -> Unit)? = null
) {
    val robolectric = Build.FINGERPRINT.lowercase().contains("robolectric")
    val useWebView = !robolectric && animated && !reducedMotion
    val cleanGear = accessoryId.trim().lowercase()
    val still = remember(pet.species, pet.evolution, cleanGear) {
        PremiumMascotBitmapCache.still(pet, cleanGear)
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webReady by remember(useWebView) { mutableStateOf(false) }
    var lastReaction by remember(pet.unlockLevel) { mutableIntStateOf(0) }
    var lastLevel by remember { mutableIntStateOf(-1) }
    var lastReduced by remember { mutableStateOf<Boolean?>(null) }
    var lastSleeping by remember { mutableStateOf<Boolean?>(null) }
    var lastGear by remember(pet.unlockLevel) { mutableStateOf<String?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, webViewRef) {
        val view = webViewRef
        if (view == null) {
            onDispose {}
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> view.onResume()
                    Lifecycle.Event.ON_PAUSE -> view.onPause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    Box(modifier) {
        if (useWebView) {
            AndroidView(
                factory = { context ->
                    WebView(context).apply {
                        setBackgroundColor(AndroidColor.TRANSPARENT)
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        isClickable = false
                        isFocusable = false
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        // Local bundled asset HTML only; external URLs and DOM storage remain blocked.
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = false
                        settings.allowFileAccess = true
                        settings.allowContentAccess = false
                        settings.blockNetworkLoads = true
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.setSupportMultipleWindows(false)
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                webReady = true
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?, request: android.webkit.WebResourceRequest?
                            ): Boolean = request?.url?.toString()
                                ?.startsWith("file:///android_asset/companions/") != true
                        }
                        webViewRef = this
                    }
                },
                update = { web ->
                    val newReduced = reducedMotion || !animated
                    if (lastLevel != pet.unlockLevel || lastReduced != newReduced) {
                        webReady = false
                        web.loadUrl(
                            "file:///android_asset/companions/librarium_mascot_runtime.html" +
                                "#level=${pet.unlockLevel}&reduced=${if (newReduced) 1 else 0}&pose=${if (sleeping) "sleep" else "idle"}&gear=${Uri.encode(cleanGear)}"
                        )
                        lastLevel = pet.unlockLevel
                        lastReduced = newReduced
                        lastSleeping = sleeping
                        lastGear = cleanGear
                        lastReaction = reactionKey
                    } else {
                        if (lastSleeping != sleeping) {
                            web.evaluateJavascript(
                                "window.setPose && window.setPose('${if (sleeping) "sleep" else "idle"}');",
                                null
                            )
                            lastSleeping = sleeping
                        }
                        if (lastGear != cleanGear) {
                            val safeGear = cleanGear.replace(Regex("[^a-z0-9_]"), "")
                            web.evaluateJavascript(
                                "window.setGear && window.setGear('$safeGear');",
                                null
                            )
                            lastGear = cleanGear
                        }
                        if (reactionKey != lastReaction && reactionKey > 0) {
                            web.evaluateJavascript("window.reactPet && window.reactPet();", null)
                            lastReaction = reactionKey
                        }
                    }
                },
                onRelease = { view ->
                    webViewRef = null
                    webReady = false
                    view.stopLoading()
                    view.loadUrl("about:blank")
                    view.onPause()
                    view.removeAllViews()
                    view.destroy()
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        // Render static vector bitmap only until WebView finishes rendering (or in static mode)
        // so two semi-transparent layers never overlap.
        if (!useWebView || !webReady) {
            if (still != null) {
                Image(
                    bitmap = still,
                    contentDescription = pet.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            } else {
                CompanionPortrait(
                    pet = pet,
                    modifier = Modifier.fillMaxSize(),
                    animated = false,
                    reducedMotion = true,
                    accessoryId = cleanGear
                )
            }
        }
        if (onTap != null) {
            Box(
                Modifier.fillMaxSize().clickable(
                    onClickLabel = "Pogłaszcz pupila", onClick = onTap
                )
            )
        }
    }
}


/** Bounded species + evolution + accessory LRU cache so static portraits and fallbacks rasterize once. */
private object PremiumMascotBitmapCache {
    private val images = LruCache<String, ImageBitmap>(48)

    @Synchronized
    fun still(pet: ReaderPet, gear: String = ""): ImageBitmap? {
        val speciesKey = pet.species.coerceIn(0, PremiumMascotArt.speciesSvg.lastIndex)
        val evoKey = pet.evolution.coerceIn(0, 15)
        val cleanGear = gear.trim().lowercase()
        val key = "${speciesKey}_${evoKey}_$cleanGear"
        images.get(key)?.let { return it }
        val bitmap = runCatching {
            val source = SVG.getFromString(PremiumMascotArt.svgForPet(pet, cleanGear))
            val output = createBitmap(288, 288)
            source.renderToCanvas(AndroidCanvas(output))
            output.asImageBitmap()
        }.getOrNull()
        if (bitmap != null) images.put(key, bitmap)
        return bitmap
    }
}
