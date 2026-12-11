package pl.librarium.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import pl.librarium.LocalUiSkin
import pl.librarium.PixelIcon16
import pl.librarium.PixelIconKind
import pl.librarium.PixelPanelSurface
import pl.librarium.PixelRpgButton

/**
 * Tablet: floating, non-dimming margin panel to keep the other page readable.
 * Phone: full-screen accessible dialog. Both support dismissal on system Back
 * and use the 16-bit Pixel-Art RPG panel chrome.
 */
@Composable
fun ReaderSidePanel(
    title: String,
    background: Color,
    foreground: Color,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val skin = LocalUiSkin.current
    val scheme = MaterialTheme.colorScheme
    val configuration = LocalConfiguration.current
    val tablet = configuration.screenWidthDp >= 840
    val panelWidth = (configuration.screenWidthDp * .40f).coerceIn(350f, 540f).dp
    val panelHeight = (configuration.screenHeightDp - 16).coerceAtLeast(300).dp
    val borderColor = foreground.copy(alpha = 0.55f)
    val shadowColor = Color(0xFF140D06).copy(alpha = 0.45f)

    val panel: @Composable () -> Unit = {
        PixelPanelSurface(
            modifier = if (tablet) {
                Modifier
                    .padding(end = 8.dp)
                    .width(panelWidth)
                    .height(panelHeight)
            } else {
                Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            },
            skin = skin,
            containerColor = background,
            borderColor = borderColor,
            shadowColor = shadowColor
        ) {
            CompositionLocalProvider(LocalContentColor provides foreground) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(foreground.copy(alpha = 0.10f))
                                .border(1.5.dp, borderColor),
                            contentAlignment = Alignment.Center
                        ) {
                            PixelIcon16(
                                kind = PixelIconKind.SCROLL,
                                tint = foreground,
                                secondaryTint = scheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = title,
                            color = foreground,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        PixelRpgButton(
                            text = "Zamknij",
                            onClick = onDismiss,
                            icon = PixelIconKind.CLOSE,
                            primary = false
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(thickness = 2.dp, color = foreground.copy(alpha = 0.24f))
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        content = content
                    )
                }
            }
        }
    }
    if (tablet) {
        Popup(
            alignment = Alignment.CenterEnd,
            onDismissRequest = onDismiss,
            properties = PopupProperties(
                focusable = true,
                dismissOnBackPress = true,
                dismissOnClickOutside = true
            )
        ) {
            panel()
        }
    } else {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            panel()
        }
    }
}
