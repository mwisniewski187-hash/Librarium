package pl.librarium.reader

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Touch-accessible whole-book scrubber. Navigation is committed on release,
 * avoiding expensive EPUB reloads and PDF rendering while a thumb is dragged.
 */
@Composable
fun ReadingTimeline(
    progress: Float,
    subtitle: String,
    foreground: Color,
    accent: Color,
    onSeek: (Float) -> Unit
) {
    val committed = progress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(committed) }
    val displayed = if (dragging) dragValue else committed
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 2.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("POSTĘP KSIĄŻKI", color = foreground.copy(alpha = .67f),
                fontSize = 9.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text((displayed * 100f).roundToInt().toString() + "%",
                color = foreground, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
        Slider(
            value = displayed,
            onValueChange = {
                dragging = true
                dragValue = it.coerceIn(0f, 1f)
            },
            onValueChangeFinished = {
                if (dragging) {
                    val target = dragValue
                    dragging = false
                    onSeek(target)
                }
            },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth().height(29.dp).testTag("reading-timeline-slider"),
            colors = SliderDefaults.colors(
                thumbColor = accent, activeTrackColor = accent,
                inactiveTrackColor = foreground.copy(alpha = .16f)
            )
        )
        Text(subtitle, color = foreground.copy(alpha = .60f),
            fontSize = 10.sp, maxLines = 1, modifier = Modifier.padding(bottom = 2.dp))
    }
}
