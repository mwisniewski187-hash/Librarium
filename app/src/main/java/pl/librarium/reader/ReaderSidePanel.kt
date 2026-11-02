package pl.librarium.reader

import androidx.compose.foundation.background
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

/**
 * Edge-mounted reading panel. On landscape tablets it occupies the right-hand
 * side without stretching short footnotes to the width of two book pages.
 */
@Composable
fun ReaderSidePanel(
    title: String,
    background: Color,
    foreground: Color,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val tablet = LocalConfiguration.current.screenWidthDp >= 700
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            Surface(
                modifier = Modifier.fillMaxHeight().fillMaxWidth(if (tablet) .46f else 1f),
                shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp),
                color = background,
                tonalElevation = 4.dp
            ) {
                Column(Modifier.fillMaxSize().padding(20.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, color = foreground, fontFamily = FontFamily.Serif,
                            fontSize = 24.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = onDismiss) { Text("Zamknij") }
                    }
                    HorizontalDivider(color = foreground.copy(alpha = .14f))
                    Spacer(Modifier.height(12.dp))
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), content = content)
                }
            }
        }
    }
}
