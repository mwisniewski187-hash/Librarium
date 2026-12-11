package pl.librarium.reader

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

/**
 * Tablet: floating, non-dimming margin panel to keep the other page readable.
 * Phone: full-screen accessible dialog. Both support dismissal on system Back.
 */
@Composable
fun ReaderSidePanel(
    title: String,
    background: Color,
    foreground: Color,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val configuration = LocalConfiguration.current
    val tablet = configuration.screenWidthDp >= 840
    val panelWidth = (configuration.screenWidthDp * .40f).coerceIn(350f, 540f).dp
    val panelHeight = (configuration.screenHeightDp - 16).coerceAtLeast(300).dp
    val panel: @Composable () -> Unit = {
        Surface(
            modifier = if (tablet) Modifier.width(panelWidth).height(panelHeight)
                else Modifier.fillMaxSize(),
            shape = if (tablet) RoundedCornerShape(
                topStart = 23.dp, bottomStart = 23.dp
            ) else RoundedCornerShape(0.dp),
            color = background,
            shadowElevation = if (tablet) 18.dp else 0.dp,
            tonalElevation = 4.dp
        ) {
            Column(Modifier.fillMaxSize().padding(20.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = foreground, fontFamily = FontFamily.Serif,
                        fontSize = 23.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Zamknij") }
                }
                HorizontalDivider(color = foreground.copy(alpha = .14f))
                Spacer(Modifier.height(12.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), content = content)
            }
        }
    }
    if (tablet) {
        Popup(alignment = Alignment.CenterEnd, onDismissRequest = onDismiss,
            properties = PopupProperties(focusable = true, dismissOnBackPress = true,
                dismissOnClickOutside = true)) {
            panel()
        }
    } else {
        Dialog(onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)) {
            panel()
        }
    }
}
