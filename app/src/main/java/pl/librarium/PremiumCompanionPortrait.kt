package pl.librarium

import android.graphics.Color as AndroidColor
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.util.LruCache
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
@Composable
internal fun PremiumCompanionPortrait(
    pet: ReaderPet,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    reducedMotion: Boolean = false,
    reactionKey: Int = 0,
    sleeping: Boolean = false,
    onTap: (() -> Unit)? = null
) {
    val robolectric = Build.FINGERPRINT.lowercase().contains("robolectric")
    val still = remember(pet.species) { PremiumMascotBitmapCache.still(pet.species) }
    var lastReaction by remember(pet.unlockLevel) { mutableIntStateOf(0) }
    var lastLevel by remember { mutableIntStateOf(-1) }
    var lastReduced by remember { mutableStateOf<Boolean?>(null) }
    var lastSleeping by remember { mutableStateOf<Boolean?>(null) }

    Box(modifier) {
        // Cached bitmap is also the fully detailed no-motion fallback and the
        // gallery rendering; no per-tile WebView is created for static portraits.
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
                reducedMotion = true
            )
        }
        if (!robolectric && animated && !reducedMotion) {
            AndroidView(
                factory = { context ->
                    WebView(context).apply {
                        setBackgroundColor(AndroidColor.TRANSPARENT)
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        isClickable = false
                        isFocusable = false
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = false
                        settings.allowFileAccess = true
                        settings.allowContentAccess = false
                        settings.blockNetworkLoads = true
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.setSupportMultipleWindows(false)
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?, request: android.webkit.WebResourceRequest?
                            ): Boolean = request?.url?.toString()
                                ?.startsWith("file:///android_asset/companions/") != true
                        }
                    }
                },
                update = { web ->
                    val newReduced = reducedMotion || !animated
                    if (lastLevel != pet.unlockLevel || lastReduced != newReduced) {
                        web.loadUrl(
                            "file:///android_asset/companions/librarium_mascot_runtime.html" +
                                "#level=${pet.unlockLevel}&reduced=${if (newReduced) 1 else 0}&pose=${if (sleeping) "sleep" else "idle"}"
                        )
                        lastLevel = pet.unlockLevel
                        lastReduced = newReduced
                        lastSleeping = sleeping
                        lastReaction = reactionKey
                    } else {
                        if (lastSleeping != sleeping) {
                            web.evaluateJavascript(
                                "window.setPose && window.setPose('${if (sleeping) "sleep" else "idle"}');",
                                null
                            )
                            lastSleeping = sleeping
                        }
                        if (reactionKey != lastReaction && reactionKey > 0) {
                            web.evaluateJavascript("window.reactPet && window.reactPet();", null)
                            lastReaction = reactionKey
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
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


/** A bounded 8-species LRU cache. Rasterization happens once, not per lazy-grid cell. */
private object PremiumMascotBitmapCache {
    private val images = LruCache<Int, ImageBitmap>(8)

    @Synchronized
    fun still(species: Int): ImageBitmap? {
        val key = species.coerceIn(0, PremiumMascotArt.speciesSvg.lastIndex)
        images.get(key)?.let { return it }
        val bitmap = runCatching {
            val source = SVG.getFromString(PremiumMascotArt.speciesSvg[key])
            val output = Bitmap.createBitmap(288, 288, Bitmap.Config.ARGB_8888)
            source.renderToCanvas(AndroidCanvas(output))
            output.asImageBitmap()
        }.getOrNull()
        if (bitmap != null) images.put(key, bitmap)
        return bitmap
    }
}
