package pl.librarium.reader

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import pl.librarium.PixelRpgIconButton
import pl.librarium.PixelSegmentedProgress
import kotlin.math.roundToInt

private val EXPEDITION_GOLD = Color(0xFFE5BC54)
private val EXPEDITION_GOLD_BRIGHT = Color(0xFFFFF2B0)
private val EXPEDITION_STONE_DARK = Color(0xFF1D1A29)
private val EXPEDITION_STONE_LIGHT = Color(0xFF342E47)
private val EXPEDITION_STONE_LIT = Color(0xFF4F4469)

@Composable
private fun rememberEffectiveReducedMotion(explicitReducedMotion: Boolean): Boolean {
    val context = LocalContext.current
    val prefReduced = remember(context) {
        context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE)
            .getBoolean("reduceMotion", false)
    }
    return explicitReducedMotion || prefReduced
}

private fun expeditionAccentForSkin(skin: AppUiSkin): Color = when (skin) {
    AppUiSkin.RETRO_EINK_DITHER -> Color(0xFFD97C6E)
    AppUiSkin.CLASSIC_EDITORIAL -> Color(0xFF8BC79E)
    AppUiSkin.COZY_PIXEL_WOOD, AppUiSkin.PIXEL_GRIMOIRE -> EXPEDITION_GOLD
}

/**
 * Compact 16-bit dungeon march bar pinned to the bottom of the reader.
 * Collapses to a single-tap timer pill (`⚔ MM:SS` or `⚔ Rozdz.`) and expands to show
 * stone path tiles, the marching companion token, segmented progress, and controls.
 */
@Composable
internal fun ReaderExpeditionStrip(
    expedition: ActiveExpedition,
    petName: String,
    onToggleCollapse: () -> Unit,
    onOpenControls: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false
) {
    val skin = LocalUiSkin.current
    val colors = MaterialTheme.colorScheme
    val accentGold = expeditionAccentForSkin(skin)
    val safePetName = petName.ifBlank { "Chowaniec" }
    val isChapterMode = expedition.preset == ExpeditionPreset.UNTIL_CHAPTER
    val effectiveReducedMotion = rememberEffectiveReducedMotion(reducedMotion)

    if (expedition.collapsed) {
        val pillText = if (isChapterMode) {
            "⚔ Rozdz."
        } else {
            "⚔ ${formatExpeditionTime(expedition.remainingSeconds)}"
        }
        PixelPanelSurface(
            modifier = modifier
                .testTag("expedition-collapsed-pill")
                .semantics { contentDescription = "Rozwiń wyprawę: $pillText" },
            skin = skin,
            containerColor = colors.surface.copy(alpha = 0.96f),
            borderColor = accentGold,
            onClick = onToggleCollapse
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PixelIcon16(
                    kind = PixelIconKind.SWORD,
                    tint = accentGold,
                    secondaryTint = colors.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = pillText,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = colors.onSurface,
                    maxLines = 1
                )
            }
        }
        return
    }

    val stepBob: Int = if (effectiveReducedMotion) {
        0
    } else {
        val transition = rememberInfiniteTransition(label = "expedition-march")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "march-bob"
        )
        if (phase >= 0.5f) -1 else 0
    }

    val marchFraction = if (isChapterMode) {
        if (effectiveReducedMotion && expedition.elapsedSeconds <= 0) {
            0.35f
        } else {
            ((expedition.elapsedSeconds.coerceAtLeast(0) % 120) / 120f).coerceIn(0.10f, 0.90f)
        }
    } else {
        expedition.fraction
    }

    val remainingLabel = if (isChapterMode) {
        "Do rozdziału"
    } else {
        formatExpeditionTime(expedition.remainingSeconds)
    }

    PixelPanelSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("expedition-expanded-strip"),
        skin = skin,
        containerColor = colors.surface.copy(alpha = 0.97f),
        borderColor = colors.outline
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(colors.surfaceVariant)
                        .border(1.5.dp, accentGold),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.SWORD,
                        tint = accentGold,
                        secondaryTint = colors.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = expedition.preset.labelPl,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$safePetName maszeruje",
                        fontSize = 10.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .background(colors.surfaceVariant)
                        .border(1.5.dp, accentGold.copy(alpha = 0.85f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = remainingLabel,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = colors.onSurface,
                        maxLines = 1
                    )
                }

                PixelStripCollapseButton(
                    onClick = onToggleCollapse,
                    borderColor = colors.outline
                )

                PixelRpgIconButton(
                    icon = PixelIconKind.SETTINGS,
                    contentDescription = "Opcje wyprawy",
                    onClick = onOpenControls,
                    modifier = Modifier.size(34.dp)
                )
            }

            DungeonStonePathCanvas(
                progressFraction = marchFraction,
                isChapterMode = isChapterMode,
                stepBob = stepBob,
                borderColor = colors.outline,
                accentGold = accentGold,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
            )

            PixelSegmentedProgress(
                fraction = marchFraction,
                segments = 14,
                activeColor = if (isChapterMode) colors.secondary else accentGold,
                trackColor = colors.surfaceVariant,
                borderColor = colors.outline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
            )
        }
    }
}

@Composable
private fun PixelStripCollapseButton(
    onClick: () -> Unit,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val unit = with(density) { 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f) }
    val container = scheme.surfaceVariant
    val tint = scheme.onSurface

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 34.dp, minHeight = 34.dp)
            .semantics {
                role = Role.Button
                contentDescription = "Zwiń wyprawę"
            }
            .clickable(role = Role.Button, onClick = onClick)
            .drawBehind {
                val bw = size.width - unit
                val bh = size.height - unit
                drawRect(scheme.onBackground.copy(alpha = 0.28f), Offset(unit, unit), Size(bw, bh))
                drawRect(container, Offset.Zero, Size(bw, bh))
                drawRect(borderColor, Offset(0f, 0f), Size(bw, unit))
                drawRect(borderColor, Offset(0f, bh - unit), Size(bw, unit))
                drawRect(borderColor, Offset(0f, 0f), Size(unit, bh))
                drawRect(borderColor, Offset(bw - unit, 0f), Size(unit, bh))
            }
            .padding(end = 2.dp, bottom = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(14.dp)) {
            val u = size.minDimension / 7f
            fun px(gx: Int, gy: Int, w: Int = 1) {
                drawRect(tint, Offset(gx * u, gy * u), Size(w * u + 0.3f, u + 0.3f))
            }
            px(1, 2, 5)
            px(2, 3, 3)
            px(3, 4, 1)
        }
    }
}

@Composable
private fun DungeonStonePathCanvas(
    progressFraction: Float,
    isChapterMode: Boolean,
    stepBob: Int,
    borderColor: Color,
    accentGold: Color,
    modifier: Modifier = Modifier
) {
    val clamped = progressFraction.coerceIn(0f, 1f)
    Canvas(modifier) {
        val u = 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f)
        if (size.width <= u * 6f || size.height <= u * 4f) return@Canvas

        // Outer border and dark dungeon trench
        drawRect(borderColor)
        drawRect(
            color = EXPEDITION_STONE_DARK,
            topLeft = Offset(u, u),
            size = Size(size.width - 2f * u, size.height - 2f * u)
        )

        val innerLeft = u * 1.5f
        val innerWidth = (size.width - 3f * u).coerceAtLeast(u)
        val tileCount = 12
        val tileGap = u * 0.6f
        val tileW = ((innerWidth - tileGap * (tileCount - 1)) / tileCount).coerceAtLeast(u * 2f)
        val tileTop = size.height - u * 4.5f
        val tileH = u * 2.5f
        val litLimit = (clamped * tileCount).roundToInt().coerceIn(0, tileCount)

        for (i in 0 until tileCount) {
            val tx = innerLeft + i * (tileW + tileGap)
            val isLit = i < litLimit
            val baseStone = if (isLit) EXPEDITION_STONE_LIT else EXPEDITION_STONE_LIGHT
            drawRect(baseStone, Offset(tx, tileTop), Size(tileW, tileH))
            // Top stone highlight & subtle mortar crack
            drawRect(
                color = if (isLit) accentGold.copy(alpha = 0.55f) else Color(0xFF5D5378).copy(alpha = 0.45f),
                topLeft = Offset(tx, tileTop),
                size = Size(tileW, u * 0.6f)
            )
            if (i % 3 == 1) {
                drawRect(
                    color = Color(0xFF4D7B59).copy(alpha = 0.7f),
                    topLeft = Offset(tx + u * 0.5f, tileTop),
                    size = Size(u * 1.2f, u * 0.6f)
                )
            }
        }

        // Destination chest / banner marker at right edge
        val goalX = size.width - u * 6f
        val goalY = tileTop - u * 5.2f
        val goalColor = if (isChapterMode) Color(0xFF6BC09A) else accentGold
        drawRect(Color(0xFF3E2618), Offset(goalX, goalY), Size(u * 4.5f, u * 4.5f))
        drawRect(goalColor, Offset(goalX + u * 0.5f, goalY + u * 0.5f), Size(u * 3.5f, u * 1.5f))
        drawRect(EXPEDITION_GOLD_BRIGHT, Offset(goalX + u * 1.7f, goalY + u * 1.8f), Size(u, u))

        // Marching pixel companion token
        val travelStart = innerLeft + u
        val travelEnd = (goalX - u * 6f).coerceAtLeast(travelStart)
        val heroX = travelStart + (travelEnd - travelStart) * clamped
        val heroY = tileTop - u * 5.5f + stepBob * u * 0.5f
        val p = u * 0.9f
        fun heroPx(gx: Int, gy: Int, w: Int, h: Int, color: Color) {
            drawRect(color, Offset(heroX + gx * p, heroY + gy * p), Size(w * p + 0.3f, h * p + 0.3f))
        }
        // Compact 6x6 pixel companion crest
        heroPx(1, 0, 1, 1, accentGold)
        heroPx(4, 0, 1, 1, accentGold)
        heroPx(1, 1, 4, 3, Color(0xFFF3E6CE))
        heroPx(2, 2, 1, 1, Color(0xFF1F1629))
        heroPx(4, 2, 1, 1, Color(0xFF1F1629))
        heroPx(0, 3, 1, 2, Color(0xFFE27C68))
        heroPx(1, 4, 4, 2, Color(0xFF6BC09A))
    }
}

/**
 * 16-bit RPG dialog allowing the reader to start one of the four dungeon focus presets
 * or abandon an active expedition.
 */
@Composable
internal fun ExpeditionPickerDialog(
    activeExpedition: ActiveExpedition?,
    completedCount: Int,
    onStart: (ExpeditionPreset) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = LocalUiSkin.current
    val colors = MaterialTheme.colorScheme
    val accentGold = expeditionAccentForSkin(skin)
    val context = LocalContext.current
    val lastPreset = remember(context) { ReadingExpeditionStore.lastPreset(context) }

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
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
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
                                kind = PixelIconKind.SWORD,
                                tint = accentGold,
                                secondaryTint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Wyprawa Czytelnicza",
                                fontFamily = FontFamily.Serif,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "UKOŃCZONE WYPRAWY: $completedCount",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = colors.secondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .background(colors.surfaceVariant)
                                .border(1.5.dp, accentGold)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "✦ $completedCount",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = colors.onSurface
                            )
                        }
                    }

                    HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))

                    if (activeExpedition != null) {
                        PixelPanelSurface(
                            skin = skin,
                            containerColor = colors.primaryContainer.copy(alpha = 0.45f),
                            borderColor = accentGold,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Trwa: ${activeExpedition.preset.labelPl}",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = if (activeExpedition.preset == ExpeditionPreset.UNTIL_CHAPTER) {
                                            "Do rozdziału"
                                        } else {
                                            formatExpeditionTime(activeExpedition.remainingSeconds)
                                        },
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = colors.primary
                                    )
                                }
                                if (activeExpedition.preset != ExpeditionPreset.UNTIL_CHAPTER) {
                                    PixelSegmentedProgress(
                                        fraction = activeExpedition.fraction,
                                        segments = 14,
                                        activeColor = accentGold,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(12.dp)
                                    )
                                }
                                PixelRpgButton(
                                    text = "Porzuć wyprawę",
                                    onClick = onCancel,
                                    icon = PixelIconKind.CLOSE,
                                    primary = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    Text(
                        text = "Wybierz trasę skupienia i zdobądź skrzynię nagród:",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpeditionPreset.entries.forEach { preset ->
                            ExpeditionPresetCard(
                                preset = preset,
                                isActive = activeExpedition?.preset == preset,
                                isLastUsed = activeExpedition == null && lastPreset == preset,
                                onSelect = { onStart(preset) },
                                modifier = Modifier.fillMaxWidth()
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
                            primary = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpeditionPresetCard(
    preset: ExpeditionPreset,
    isActive: Boolean,
    isLastUsed: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = LocalUiSkin.current
    val colors = MaterialTheme.colorScheme
    val accentGold = expeditionAccentForSkin(skin)
    val highlighted = isActive || isLastUsed

    PixelPanelSurface(
        modifier = modifier,
        skin = skin,
        containerColor = if (isActive) colors.primaryContainer.copy(alpha = 0.55f) else colors.surfaceVariant,
        borderColor = if (highlighted) accentGold else colors.outline,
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
                kind = if (preset == ExpeditionPreset.UNTIL_CHAPTER) PixelIconKind.BOOK else PixelIconKind.HOURGLASS,
                tint = if (highlighted) accentGold else colors.primary,
                secondaryTint = colors.tertiary,
                modifier = Modifier.size(18.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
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
                    text = "+${preset.baseSparks} Iskier · +${preset.baseBondXp} XP Więzi · ${preset.baseBossDamage} dmg",
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .background(if (isActive) accentGold else colors.primary)
                    .border(1.dp, colors.outline)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (isActive) "Aktywna" else "Start",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (isActive) Color(0xFF23150B) else colors.onPrimary
                )
            }
        }
    }
}

/**
 * 8-bit treasure chest reward modal shown when an expedition finishes.
 * Renders a Canvas pixel chest and lists Sparks, Bond XP, Boss damage, and total completed count.
 */
@Composable
internal fun ExpeditionChestDialog(
    loot: ExpeditionLoot,
    petName: String,
    onCollect: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false
) {
    val skin = LocalUiSkin.current
    val colors = MaterialTheme.colorScheme
    val safePetName = petName.ifBlank { "Twój chowaniec" }
    val effectiveReducedMotion = rememberEffectiveReducedMotion(reducedMotion)

    val glintFrame: Int = if (effectiveReducedMotion) {
        0
    } else {
        val transition = rememberInfiniteTransition(label = "expedition-chest")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "chest-glint"
        )
        if (phase >= 0.5f) 1 else 0
    }

    Dialog(
        onDismissRequest = onCollect,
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
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                skin = skin,
                containerColor = colors.surface,
                borderColor = EXPEDITION_GOLD,
                shadowColor = Color(0xFF140D06)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        skin = skin,
                        containerColor = Color(0xFF3E2618),
                        borderColor = EXPEDITION_GOLD,
                        shadowColor = Color(0xFF190E08)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            PixelIcon16(
                                kind = PixelIconKind.CROWN,
                                tint = EXPEDITION_GOLD,
                                secondaryTint = EXPEDITION_GOLD_BRIGHT,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "SKRZYNIA WYPRAWY!",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 15.sp,
                                letterSpacing = 1.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFF6DE),
                                maxLines = 1
                            )
                            PixelIcon16(
                                kind = PixelIconKind.SPARK,
                                tint = EXPEDITION_GOLD,
                                secondaryTint = EXPEDITION_GOLD_BRIGHT,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .background(Color(0xFF1C172B))
                            .border(2.dp, EXPEDITION_GOLD),
                        contentAlignment = Alignment.Center
                    ) {
                        PixelTreasureChestCanvas(
                            glintFrame = glintFrame,
                            modifier = Modifier.size(124.dp)
                        )
                    }

                    Text(
                        text = "$safePetName otwiera łup z trasy: ${loot.preset.labelPl}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center
                    )

                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        skin = skin,
                        containerColor = colors.surfaceVariant,
                        borderColor = colors.outline
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LootRewardRow(
                                icon = PixelIconKind.SPARK,
                                label = "Zdobyte Iskry",
                                value = "+${loot.sparks}",
                                accent = EXPEDITION_GOLD
                            )
                            LootRewardRow(
                                icon = PixelIconKind.HEART,
                                label = "Więź z towarzyszem",
                                value = "+${loot.bondXp} XP",
                                accent = Color(0xFFE27C68)
                            )
                            LootRewardRow(
                                icon = PixelIconKind.SWORD,
                                label = "Obrażenia Bossa",
                                value = "${loot.bossDamage} dmg",
                                accent = Color(0xFF6BC09A)
                            )
                            HorizontalDivider(color = colors.outline.copy(alpha = 0.35f))
                            LootRewardRow(
                                icon = PixelIconKind.CROWN,
                                label = "Ukończone wyprawy",
                                value = "${loot.completedCount}",
                                accent = colors.primary
                            )
                        }
                    }

                    PixelRpgButton(
                        text = "Odbierz łupy!",
                        onClick = onCollect,
                        icon = PixelIconKind.CROWN,
                        primary = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun LootRewardRow(
    icon: PixelIconKind,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PixelIcon16(
            kind = icon,
            tint = accent,
            secondaryTint = EXPEDITION_GOLD_BRIGHT,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = colors.onSurface
        )
    }
}

@Composable
private fun PixelTreasureChestCanvas(
    glintFrame: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val u = size.minDimension / 20f
        fun px(gx: Int, gy: Int, w: Int, h: Int, color: Color) {
            drawRect(color, Offset(gx * u, gy * u), Size(w * u + 0.35f, h * u + 0.35f))
        }

        val outline = Color(0xFF1F120A)
        val woodDark = Color(0xFF6B3C1C)
        val woodMid = Color(0xFF915329)
        val woodLight = Color(0xFFB36C38)
        val brass = EXPEDITION_GOLD
        val brassLight = EXPEDITION_GOLD_BRIGHT
        val cavity = Color(0xFF281726)
        val gemCyan = Color(0xFF7BE8E0)
        val gemRuby = Color(0xFFEF6C7E)

        // Floor shadow
        px(3, 17, 14, 1, Color(0xFF0E0B18))

        // Open chest lid (top)
        px(3, 3, 14, 1, outline)
        px(2, 4, 16, 4, outline)
        px(3, 4, 14, 1, brass)
        px(3, 5, 14, 2, woodMid)
        px(4, 5, 12, 1, woodLight)
        px(5, 4, 2, 3, brass)
        px(13, 4, 2, 3, brass)

        // Treasure cavity & overflowing coins/gems
        px(3, 8, 14, 3, cavity)
        px(4, 8, 12, 2, brass)
        px(5, 7, 3, 2, brassLight)
        px(11, 7, 4, 2, brassLight)
        px(8, 8, 2, 2, gemCyan)
        px(13, 8, 2, 1, gemRuby)

        // Chest base body
        px(2, 10, 16, 7, outline)
        px(3, 10, 14, 6, woodDark)
        px(3, 11, 14, 4, woodMid)
        px(4, 11, 12, 1, woodLight)

        // Brass vertical straps & center lockplate
        px(3, 10, 14, 1, brass)
        px(5, 10, 2, 6, brass)
        px(13, 10, 2, 6, brass)
        px(9, 10, 2, 3, brassLight)
        px(9, 12, 2, 1, outline)

        // Pixel sparkles (deterministic at glintFrame == 0)
        val s1 = if (glintFrame == 0) brassLight else gemCyan
        val s2 = if (glintFrame == 0) gemCyan else brassLight
        px(2, 2, 1, 1, s1)
        px(1, 3, 1, 1, s1)
        px(17, 2, 1, 1, s2)
        px(18, 4, 1, 1, s2)
        px(10, 1, 1, 1, brassLight)
    }
}
