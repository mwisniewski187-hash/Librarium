package pl.librarium

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Native celebration; respects reduced motion, remains fully offline. */
@Composable
internal fun ReadingLevelCelebration(
    level: Int, reducedMotion: Boolean, onClose: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motion: Float
    if (reducedMotion) motion = 0f else {
        val transition = rememberInfiniteTransition(label = "level-up")
        val float by transition.animateFloat(
            0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing)),
            label = "confetti"
        )
        motion = float
    }
    val latestTheme = ReadingRewards.themes.filter { it.requiredLevel == level }
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()) {
                Text("NOWY POZIOM", fontSize = 12.sp, letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold, color = colors.primary)
                Text("Poziom $level!", fontFamily = FontFamily.Serif, fontSize = 29.sp)
            }
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val particles = 20
                        for (i in 0 until particles) {
                            val x = ((i * 37 + 13) % 101) / 101f
                            val y = ((i * 23 + 17) / 97f + motion) % 1f
                            drawCircle(
                                color = if (i % 3 == 0) Color(0xFFEFC476)
                                    else if (i % 3 == 1) Color(0xFFB89CE3)
                                    else Color(0xFF8EC7B7),
                                radius = (2f + i % 3) * density,
                                center = Offset(size.width * x, size.height * y)
                            )
                        }
                    }
                    PremiumCompanionPortrait(ReadingRewards.petForLevel(level),
                        Modifier.size(145.dp), animated = !reducedMotion,
                        reducedMotion = reducedMotion)
                }
                Text("Odblokowano nowego towarzysza: ${ReadingRewards.petForLevel(level).name}",
                    fontWeight = FontWeight.Medium, fontSize = 13.sp)
                if (latestTheme.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Nowy motyw: ${latestTheme.joinToString { it.name }}",
                        color = colors.primary, fontSize = 12.sp)
                }
                Spacer(Modifier.height(6.dp))
                Text("Odkryj pupila i kolejne nagrody w Klubie czytelnika.",
                    color = colors.onSurfaceVariant, fontSize = 11.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("Świetnie!") }
        }
    )
}
