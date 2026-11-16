package pl.librarium

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

/** Native 16-bit RPG level-up celebration fanfare; respects reduced motion, remains fully offline. */
@Composable
internal fun ReadingLevelCelebration(
    level: Int,
    reducedMotion: Boolean,
    onClose: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motion: Float
    if (reducedMotion) {
        motion = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "level-up")
        val float by transition.animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(2200, easing = LinearEasing)),
            label = "confetti"
        )
        motion = float
    }
    val latestTheme = ReadingRewards.themes.filter { it.requiredLevel == level }
    val unlockedPet = ReadingRewards.petForLevel(level)

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        PixelPanelSurface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp),
            containerColor = colors.surface,
            borderColor = Color(0xFFE5BC54),
            shadowColor = Color(0xFF140D06)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Golden-rimmed RPG fanfare banner
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Color(0xFF3E2618),
                    borderColor = Color(0xFFE5BC54),
                    shadowColor = Color(0xFF190E08)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelIcon16(
                                kind = PixelIconKind.CROWN,
                                tint = Color(0xFFE5BC54),
                                secondaryTint = Color(0xFFFFF2BD),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "NOWY POZIOM",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                letterSpacing = 2.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFE594)
                            )
                            PixelIcon16(
                                kind = PixelIconKind.SPARK,
                                tint = Color(0xFFE5BC54),
                                secondaryTint = Color(0xFFFFF2BD),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            "Poziom $level!",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 27.sp,
                            color = Color(0xFFFFF6DE)
                        )
                    }
                }

                // Pixel confetti stage
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(Color(0xFF1C172B))
                        .border(2.dp, Color(0xFFE5BC54)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val unit = 3.dp.toPx().roundToInt().toFloat().coerceAtLeast(3f)
                        val cols = (size.width / unit).toInt().coerceAtLeast(1)
                        val rows = (size.height / unit).toInt().coerceAtLeast(1)
                        for (ry in 0 until rows) {
                            for (rx in 0 until cols) {
                                if ((rx + ry) % 4 == 0) {
                                    drawRect(
                                        color = Color(0xFF2D2448).copy(alpha = 0.52f),
                                        topLeft = Offset(rx * unit, ry * unit),
                                        size = Size(unit, unit)
                                    )
                                }
                            }
                        }
                        val particles = 24
                        for (i in 0 until particles) {
                            val xRatio = ((i * 37 + 13) % 101) / 101f
                            val yRatio = ((i * 23 + 17) / 97f + motion) % 1f
                            val px = ((size.width * xRatio) / unit).toInt() * unit
                            val py = ((size.height * yRatio) / unit).toInt() * unit
                            val side = if (i % 3 == 0) unit * 2f else unit * 1.4f
                            val confettiColor = when (i % 4) {
                                0 -> Color(0xFFEFC476)
                                1 -> Color(0xFFB89CE3)
                                2 -> Color(0xFF8EC7B7)
                                else -> Color(0xFFEF88B7)
                            }
                            drawRect(
                                color = confettiColor,
                                topLeft = Offset(px, py),
                                size = Size(side, side)
                            )
                        }
                        // Pixel pedestal under the pet
                        val pedW = size.width * 0.44f
                        drawRect(
                            color = Color(0xFF100C1A).copy(alpha = 0.7f),
                            topLeft = Offset((size.width - pedW) / 2f, size.height - unit * 3.5f),
                            size = Size(pedW, unit * 2f)
                        )
                    }
                    PremiumCompanionPortrait(
                        pet = unlockedPet,
                        modifier = Modifier.size(148.dp),
                        animated = !reducedMotion,
                        reducedMotion = reducedMotion
                    )
                }

                // Reward details plaque
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.surfaceVariant,
                    borderColor = colors.outline
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Odblokowano nowego towarzysza: ${unlockedPet.name}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = colors.onSurface,
                            textAlign = TextAlign.Center
                        )
                        if (latestTheme.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PixelIcon16(
                                    kind = PixelIconKind.PALETTE,
                                    tint = colors.primary,
                                    secondaryTint = Color(0xFFE5BC54),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    "Nowy motyw: ${latestTheme.joinToString { it.name }}",
                                    color = colors.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Text(
                            "Odkryj pupila i kolejne nagrody w Klubie czytelnika.",
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                PixelRpgButton(
                    text = "Świetnie!",
                    onClick = onClose,
                    icon = PixelIconKind.CROWN,
                    primary = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
