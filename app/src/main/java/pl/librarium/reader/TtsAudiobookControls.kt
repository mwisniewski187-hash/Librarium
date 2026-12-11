package pl.librarium.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import pl.librarium.AppUiSkin
import pl.librarium.LocalUiSkin
import pl.librarium.PixelIcon16
import pl.librarium.PixelIconKind
import pl.librarium.PixelPanelSurface
import pl.librarium.PixelRpgButton
import pl.librarium.PixelRpgChip
import pl.librarium.PixelRpgIconButton
import kotlin.math.abs
import kotlin.math.roundToInt

private val TTS_ACCENT_GOLD = Color(0xFFE5BC54)

internal val TTS_AUDIOBOOK_SPEED_STEPS: List<Float> = listOf(0.8f, 1.0f, 1.2f, 1.5f)

internal fun nextTtsAudiobookSpeed(current: Float): Float {
    val epsilon = 0.02f
    return TTS_AUDIOBOOK_SPEED_STEPS.firstOrNull { it > current + epsilon }
        ?: TTS_AUDIOBOOK_SPEED_STEPS.first()
}

internal fun formatTtsSpeedLabel(speed: Float): String {
    val tenths = (speed.coerceIn(0.5f, 3.0f) * 10f).roundToInt()
    return "${tenths / 10}.${tenths % 10}×"
}

private fun ttsAccentForSkin(skin: AppUiSkin): Color = when (skin) {
    AppUiSkin.RETRO_EINK_DITHER -> Color(0xFFD97C6E)
    AppUiSkin.CLASSIC_EDITORIAL -> Color(0xFF8BC79E)
    AppUiSkin.COZY_PIXEL_WOOD, AppUiSkin.PIXEL_GRIMOIRE -> TTS_ACCENT_GOLD
}

internal enum class SleepTimerPreset(
    val id: String,
    val labelPl: String,
    val minutes: Int
) {
    OFF("off", "Wyłączony", 0),
    MIN_15("min_15", "15 min", 15),
    MIN_30("min_30", "30 min", 30),
    MIN_45("min_45", "45 min", 45),
    MIN_60("min_60", "60 min", 60),
    END_OF_CHAPTER("end_chapter", "Koniec rozdziału", -1);

    companion object {
        fun fromId(raw: String?): SleepTimerPreset {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.id.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            } ?: OFF
        }
    }
}

internal data class ActiveSleepTimer(
    val preset: SleepTimerPreset,
    val remainingSeconds: Int
) {
    fun tick(): ActiveSleepTimer = when (preset) {
        SleepTimerPreset.OFF, SleepTimerPreset.END_OF_CHAPTER -> this
        else -> copy(remainingSeconds = (remainingSeconds - 1).coerceAtLeast(0))
    }

    fun isExpired(chapterCompleted: Boolean = false): Boolean = when (preset) {
        SleepTimerPreset.OFF -> false
        SleepTimerPreset.END_OF_CHAPTER -> chapterCompleted
        else -> remainingSeconds <= 0
    }

    fun formatLabel(): String = when (preset) {
        SleepTimerPreset.OFF -> "Wył."
        SleepTimerPreset.END_OF_CHAPTER -> "Rozdz."
        else -> {
            val safe = remainingSeconds.coerceAtLeast(0)
            val mins = safe / 60
            val secs = safe % 60
            "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
        }
    }

    companion object {
        fun fromPreset(preset: SleepTimerPreset): ActiveSleepTimer? = when (preset) {
            SleepTimerPreset.OFF -> null
            SleepTimerPreset.END_OF_CHAPTER -> ActiveSleepTimer(preset, remainingSeconds = 0)
            else -> ActiveSleepTimer(preset, remainingSeconds = preset.minutes * 60)
        }
    }
}

/**
 * Compact 16-bit RPG audiobook mini-player bar for the reader:
 * Play/Pause & Stop controls, cyclic speed selector (`0.8× / 1.0× / 1.2× / 1.5×`),
 * Sleep Timer pill (`⏱ ...`), and live `Ambient -40%` auto-ducking badge.
 */
@Composable
internal fun TtsAudiobookMiniBar(
    speaking: Boolean,
    ttsSpeed: Float,
    sleepTimer: ActiveSleepTimer?,
    ambientPlaying: Boolean,
    ambientDucked: Boolean,
    onTogglePlayPause: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = LocalUiSkin.current
    val colors = MaterialTheme.colorScheme
    val accentGold = ttsAccentForSkin(skin)
    val speedLabel = formatTtsSpeedLabel(ttsSpeed)
    val timerLabel = if (sleepTimer != null) "⏱ ${sleepTimer.formatLabel()}" else "⏱ Sen"

    PixelPanelSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tts-audiobook-minibar"),
        skin = skin,
        containerColor = colors.surface.copy(alpha = 0.97f),
        borderColor = if (speaking) accentGold else colors.outline
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PixelRpgButton(
                    text = if (speaking) "Pauza" else "Graj",
                    onClick = onTogglePlayPause,
                    icon = PixelIconKind.SOUND,
                    primary = speaking,
                    modifier = Modifier.testTag("tts-mini-play-pause")
                )

                PixelRpgChip(
                    label = speedLabel,
                    selected = abs(ttsSpeed - 1.0f) > 0.05f,
                    onClick = { onSpeedChange(nextTtsAudiobookSpeed(ttsSpeed)) },
                    modifier = Modifier
                        .testTag("tts-mini-speed")
                        .semantics {
                            contentDescription = "Zmień tempo czytania: $speedLabel"
                        }
                )

                PixelRpgChip(
                    label = timerLabel,
                    selected = sleepTimer != null,
                    onClick = onOpenSleepTimer,
                    modifier = Modifier
                        .testTag("tts-mini-sleep-timer")
                        .semantics {
                            contentDescription = if (sleepTimer != null) {
                                "Timer snu: ${sleepTimer.preset.labelPl}"
                            } else {
                                "Ustaw timer snu"
                            }
                        }
                )

                Spacer(Modifier.weight(1f))

                PixelRpgIconButton(
                    icon = PixelIconKind.CLOSE,
                    contentDescription = "Zatrzymaj słuchowisko",
                    onClick = onStop,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("tts-mini-stop")
                )
            }

            if (ambientPlaying && ambientDucked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceVariant.copy(alpha = 0.72f))
                        .border(1.dp, accentGold.copy(alpha = 0.85f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("tts-mini-ambient-ducked"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.SOUND,
                        tint = accentGold,
                        secondaryTint = colors.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Ambient -40%",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = colors.onSurface,
                        maxLines = 1
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "Wyciszenie tła",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 16-bit RPG dialog for choosing a TTS Sleep Timer preset.
 */
@Composable
internal fun SleepTimerPickerDialog(
    activeTimer: ActiveSleepTimer?,
    onSelectPreset: (SleepTimerPreset) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = LocalUiSkin.current
    val colors = MaterialTheme.colorScheme
    val accentGold = ttsAccentForSkin(skin)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            PixelPanelSurface(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .testTag("sleep-timer-dialog"),
                skin = skin,
                containerColor = colors.surface,
                borderColor = accentGold
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(accentGold.copy(alpha = 0.16f))
                                .border(1.5.dp, accentGold),
                            contentAlignment = Alignment.Center
                        ) {
                            PixelIcon16(
                                kind = PixelIconKind.HOURGLASS,
                                tint = accentGold,
                                secondaryTint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Timer snu",
                                fontFamily = FontFamily.Serif,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "TRYB SŁUCHOWISKA TTS",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = colors.secondary
                            )
                        }
                        if (activeTimer != null) {
                            Box(
                                modifier = Modifier
                                    .background(colors.surfaceVariant)
                                    .border(1.5.dp, accentGold)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "⏱ ${activeTimer.formatLabel()}",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = colors.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))

                    Text(
                        text = "Zatrzyma lektora i wyciszy dźwięk tła po wybranym czasie:",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SleepTimerPreset.entries.forEach { preset ->
                            val isSelected = (activeTimer == null && preset == SleepTimerPreset.OFF) ||
                                activeTimer?.preset == preset
                            SleepTimerPresetCard(
                                preset = preset,
                                isSelected = isSelected,
                                accentGold = accentGold,
                                onSelect = { onSelectPreset(preset) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sleep-timer-preset-${preset.id}")
                            )
                        }
                    }

                    HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        PixelRpgButton(
                            text = "Zamknij",
                            onClick = onDismiss,
                            primary = false,
                            modifier = Modifier.testTag("sleep-timer-dismiss")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepTimerPresetCard(
    preset: SleepTimerPreset,
    isSelected: Boolean,
    accentGold: Color,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = LocalUiSkin.current
    val colors = MaterialTheme.colorScheme
    val iconKind = when (preset) {
        SleepTimerPreset.OFF -> PixelIconKind.CLOSE
        SleepTimerPreset.END_OF_CHAPTER -> PixelIconKind.BOOK
        else -> PixelIconKind.HOURGLASS
    }
    val subtitle = when (preset) {
        SleepTimerPreset.OFF -> "Brak automatycznego zatrzymania"
        SleepTimerPreset.END_OF_CHAPTER -> "Zatrzyma po zakończeniu bieżącego rozdziału"
        else -> "Wyciszy lektora za ${preset.minutes} minut"
    }

    PixelPanelSurface(
        modifier = modifier,
        skin = skin,
        containerColor = if (isSelected) colors.primaryContainer.copy(alpha = 0.55f) else colors.surfaceVariant,
        borderColor = if (isSelected) accentGold else colors.outline,
        onClick = onSelect
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PixelIcon16(
                kind = iconKind,
                tint = if (isSelected) accentGold else colors.primary,
                secondaryTint = colors.tertiary,
                modifier = Modifier.size(18.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = preset.labelPl,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .background(if (isSelected) accentGold else colors.surface)
                    .border(1.dp, colors.outline)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isSelected) "Aktywny" else "Wybierz",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = if (isSelected) Color(0xFF23150B) else colors.onSurface
                )
            }
        }
    }
}
