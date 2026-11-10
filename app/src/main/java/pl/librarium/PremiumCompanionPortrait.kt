package pl.librarium

import android.graphics.Color as AndroidColor
import android.os.Build
import android.webkit.WebView
import android.webkit.WebViewClient
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
@Composable
internal fun PremiumCompanionPortrait(
    pet: ReaderPet,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    reducedMotion: Boolean = false,
    reactionKey: Int = 0,
    onTap: (() -> Unit)? = null
) {
    val robolectric = Build.FINGERPRINT.lowercase().contains("robolectric")
    var lastReaction by remember(pet.unlockLevel) { mutableIntStateOf(0) }
    var lastLevel by remember { mutableIntStateOf(-1) }
    var lastReduced by remember { mutableStateOf<Boolean?>(null) }

    Box(modifier) {
        // Reliable fully local preview while the SVG runtime initializes; also a
        // fallback for Robolectric which does not render hardware WebView surfaces.
        CompanionPortrait(
            pet = pet,
            modifier = Modifier.fillMaxSize(),
            animated = false,
            reducedMotion = true
        )
        if (!robolectric) {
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
                                "#level=${pet.unlockLevel}&reduced=${if (newReduced) 1 else 0}"
                        )
                        lastLevel = pet.unlockLevel
                        lastReduced = newReduced
                        lastReaction = reactionKey
                    } else if (reactionKey != lastReaction && reactionKey > 0) {
                        web.evaluateJavascript("window.reactPet && window.reactPet();", null)
                        lastReaction = reactionKey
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
