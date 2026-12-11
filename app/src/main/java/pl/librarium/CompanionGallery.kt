package pl.librarium

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** One atmosphere per species, reused by its evolutionary variants. */
private val companionAtmospheres = listOf(
    Pair(Color(0xFF64517C), Color(0xFF242138)), // Cat / violet library
    Pair(Color(0xFFAF6C50), Color(0xFF3B2537)), // Fox / warm autumn
    Pair(Color(0xFF607196), Color(0xFF25263E)), // Owl / starlight
    Pair(Color(0xFF9676AD), Color(0xFF382B57)), // Rabbit / lavender
    Pair(Color(0xFF8D7859), Color(0xFF353139)), // Bear / amber woodland
    Pair(Color(0xFF6867AB), Color(0xFF28254D)), // Dragon / crystal magic
    Pair(Color(0xFF65927F), Color(0xFF243E3E)), // Panda / moonlit bamboo
    Pair(Color(0xFF9A6D9F), Color(0xFF283A5D))  // Axolotl / underwater
)

private val bestiaryBayer4x4 = arrayOf(
    intArrayOf(0, 8, 2, 10),
    intArrayOf(12, 4, 14, 6),
    intArrayOf(3, 11, 1, 9),
    intArrayOf(15, 7, 13, 5)
)

/** Responsive 16-bit Pixel-Art Bestiary atlas. Portraits render offline without WebView network access. */
@Composable
internal fun CompanionGallery(
    readerLevel: Int,
    selectedPetLevel: Int,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val equippedAccessory = remember(readerLevel, selectedPetLevel) {
        ReadingGame.equippedAccessory(context)
    }
    var evoRevision by remember { mutableIntStateOf(0) }
    val wide = LocalConfiguration.current.screenWidthDp >= 720
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            containerColor = scheme.surfaceVariant.copy(alpha = 0.72f),
            borderColor = scheme.outline
        ) {
            Column(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.COMPANION,
                        tint = scheme.primary,
                        secondaryTint = Color(0xFFF3CD8A),
                        modifier = Modifier.size(18.dp)
                    )
                    PixelBitmapText(
                        text = "BESTIARIUSZ 16-BIT",
                        color = scheme.primary,
                        pixelSize = 2.dp
                    )
                }
                Text(
                    "Atlas towarzyszy",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = scheme.onSurface
                )
                Text(
                    "Każdy poziom to nowy pupil. Odkrywaj magiczne odmiany i wybierz towarzysza lektury.",
                    color = scheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                val medals = ReadingRewards.unlockedMilestones(readerLevel)
                val nextMedal = ReadingRewards.nextMilestone(readerLevel)
                if (medals.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PixelIcon16(
                            kind = PixelIconKind.CROWN,
                            tint = Color(0xFFE5BC54),
                            secondaryTint = scheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "Odznaki: " + medals.joinToString(" · ") { it.second },
                            color = scheme.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (nextMedal != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PixelIcon16(
                            kind = PixelIconKind.SCROLL,
                            tint = scheme.onSurfaceVariant,
                            secondaryTint = scheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "Następna odznaka: " + nextMedal.second + " · poziom " + nextMedal.first,
                            color = scheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        var showLocked by remember { mutableStateOf(false) }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixelRpgChip(
                label = "Zdobyte · " + readerLevel.coerceAtLeast(1),
                selected = !showLocked,
                onClick = { showLocked = false },
                leadingIcon = PixelIconKind.COMPANION
            )
            PixelRpgChip(
                label = "Do zdobycia",
                selected = showLocked,
                onClick = { showLocked = true },
                leadingIcon = PixelIconKind.LOCK
            )
        }

        val first = if (showLocked) readerLevel.coerceAtLeast(1) + 1 else 1
        val last = if (showLocked) readerLevel.coerceAtLeast(1) + 16 else readerLevel.coerceAtLeast(1)
        val visibleLevels = if (first <= last) (first..last).toList() else emptyList()

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (wide) 168.dp else 152.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 530.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(visibleLevels, key = { it }) { unlock ->
                val pet = ReadingRewards.petForLevel(unlock)
                val available = unlock <= readerLevel
                val selected = unlock == selectedPetLevel
                val evoState = remember(unlock, evoRevision) {
                    CompanionEvolution.stateFor(context, unlock)
                }
                val atmosphere = companionAtmospheres[pet.species]
                val edge = when {
                    selected -> Color(0xFFF3CD8A)
                    available -> atmosphere.first
                    else -> Color(0xFF5D5475)
                }
                val cardBg = if (available) atmosphere.second else Color(0xFF1B1726)

                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = cardBg,
                    borderColor = edge,
                    shadowColor = if (selected) Color(0xFF47300A) else Color(0xFF0D0A14),
                    enabled = available,
                    onClick = { if (available) onChoose(unlock) }
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PixelIcon16(
                                    kind = when {
                                        selected -> PixelIconKind.CROWN
                                        available -> PixelIconKind.SPARK
                                        else -> PixelIconKind.LOCK
                                    },
                                    tint = if (selected) Color(0xFFF3CD8A) else Color(0xFFDCD3EE),
                                    secondaryTint = Color(0xFFFFF2C4),
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    if (selected) "WYBRANY" else if (available) "ODKRYTY" else "NIEODKRYTY",
                                    color = if (selected) Color(0xFFF3CD8A) else Color.White.copy(alpha = 0.84f),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.sp,
                                    letterSpacing = 0.6.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                "LVL $unlock",
                                color = if (selected) Color(0xFFF3CD8A) else Color.White.copy(alpha = 0.82f),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (wide) 141.dp else 126.dp)
                                .background(atmosphere.second)
                                .border(
                                    1.5.dp,
                                    if (selected) Color(0xFFF3CD8A) else atmosphere.first.copy(alpha = 0.85f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                val cell = 3.dp.toPx().roundToInt().toFloat().coerceAtLeast(3f)
                                val cols = (size.width / cell).toInt().coerceAtLeast(1)
                                val rows = (size.height / cell).toInt().coerceAtLeast(1)
                                for (ry in 0 until rows) {
                                    val ratio = 1f - (ry.toFloat() / rows.coerceAtLeast(1).toFloat())
                                    val threshold = (ratio * 12f).toInt()
                                    for (rx in 0 until cols) {
                                        if (bestiaryBayer4x4[ry and 3][rx and 3] < threshold) {
                                            drawRect(
                                                color = atmosphere.first.copy(alpha = 0.68f),
                                                topLeft = Offset(rx * cell, ry * cell),
                                                size = Size(cell, cell)
                                            )
                                        }
                                    }
                                }
                                // Crisp pixel floor shadow pedestal
                                val padW = size.width * 0.56f
                                drawRect(
                                    color = Color(0xFF100C18).copy(alpha = 0.55f),
                                    topLeft = Offset((size.width - padW) / 2f, size.height - cell * 3f),
                                    size = Size(padW, cell * 1.5f)
                                )
                                // Crisp pixel starlight squares (zero smooth circles)
                                for (i in 0..8) {
                                    val rawX = size.width * ((i * 17 + 7) % 91) / 100f
                                    val rawY = size.height * ((i * 29 + 12) % 83) / 100f
                                    val sx = (rawX / cell).toInt() * cell
                                    val sy = (rawY / cell).toInt() * cell
                                    val starColor = if (i % 2 == 0) Color(0xFFFFE9BB) else Color(0xFFE3D5FF)
                                    val pSize = if (i % 3 == 0) cell else (cell * 0.75f).coerceAtLeast(2f)
                                    drawRect(
                                        color = starColor.copy(alpha = 0.82f),
                                        topLeft = Offset(sx, sy),
                                        size = Size(pSize, pSize)
                                    )
                                    if (i % 4 == 0) {
                                        drawRect(
                                            color = starColor.copy(alpha = 0.48f),
                                            topLeft = Offset((sx - pSize).coerceAtLeast(0f), sy),
                                            size = Size(pSize, pSize)
                                        )
                                        drawRect(
                                            color = starColor.copy(alpha = 0.48f),
                                            topLeft = Offset(sx + pSize, sy),
                                            size = Size(pSize, pSize)
                                        )
                                    }
                                }
                            }

                            val portraitSize = if (wide) 135.dp else 121.dp
                            PremiumCompanionPortrait(
                                pet = pet,
                                modifier = Modifier.size(portraitSize),
                                animated = false,
                                reducedMotion = true,
                                accessoryId = equippedAccessory
                            )
                            if (available) {
                                CompanionEvolutionStageOverlay(
                                    stage = evoState.displayStage.stage,
                                    modifier = Modifier.size(portraitSize)
                                )
                            }

                            if (!available) {
                                Canvas(Modifier.matchParentSize()) {
                                    drawRect(Color(0xFF0E0A16).copy(alpha = 0.50f))
                                    val cell = 4.dp.toPx().roundToInt().toFloat().coerceAtLeast(3f)
                                    val cols = (size.width / cell).toInt().coerceAtLeast(1)
                                    val rows = (size.height / cell).toInt().coerceAtLeast(1)
                                    for (ry in 0 until rows) {
                                        for (rx in 0 until cols) {
                                            if ((rx + ry) % 2 == 0) {
                                                drawRect(
                                                    color = Color(0xFF0A0710).copy(alpha = 0.56f),
                                                    topLeft = Offset(rx * cell, ry * cell),
                                                    size = Size(cell, cell)
                                                )
                                            }
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFF1D162B))
                                        .border(2.dp, Color(0xFFE5BC54))
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PixelIcon16(
                                        kind = PixelIconKind.LOCK,
                                        tint = Color(0xFFF3CD8A),
                                        secondaryTint = Color(0xFFFFF4D6),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            pet.name,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFFFF5E0),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 16.sp,
                            maxLines = 2
                        )
                        Text(
                            when {
                                selected -> "Twój towarzysz"
                                available -> if (pet.evolution > 0) "Ewolucja " + pet.evolution else "Poziom $unlock · zdobyty"
                                else -> "Od poziomu $unlock"
                            },
                            color = if (selected) Color(0xFFF3D18D) else Color.White.copy(alpha = 0.78f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(Color(0xFF281F3A))
                                    .border(1.dp, Color(0xFFE5BC54))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    evoState.displayStage.numeral,
                                    color = Color(0xFFFFE594),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.width(5.dp))
                            Text(
                                evoState.displayStage.titlePl,
                                color = Color(0xFFE7DAF8),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        PixelSegmentedProgress(
                            fraction = evoState.progressToNext,
                            segments = 8,
                            activeColor = Color(0xFFE5BC54),
                            trackColor = Color(0xFF151020),
                            borderColor = edge.copy(alpha = 0.8f),
                            modifier = Modifier.fillMaxWidth().height(10.dp)
                        )
                        Text(
                            evoState.nextStage?.let { next ->
                                "Więź ${evoState.bondXp}/${next.requiredBondXp} XP"
                            } ?: "Więź ${evoState.bondXp} XP · MAX",
                            color = Color.White.copy(alpha = 0.72f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 8.sp,
                            maxLines = 1
                        )
                        if (available && evoState.unlockedStage.stage >= 2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                EvolutionStage.entries.forEach { stageOption ->
                                    val stageUnlocked = stageOption.stage <= evoState.unlockedStage.stage
                                    val activeForm = evoState.displayStage == stageOption
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(
                                                when {
                                                    activeForm -> Color(0xFF473412)
                                                    stageUnlocked -> Color(0xFF281F3A)
                                                    else -> Color(0xFF171322)
                                                }
                                            )
                                            .border(
                                                1.dp,
                                                when {
                                                    activeForm -> Color(0xFFF3CD8A)
                                                    stageUnlocked -> Color(0xFF8C74B3)
                                                    else -> Color(0xFF3E3552)
                                                }
                                            )
                                            .semantics { role = Role.Button }
                                            .clickable {
                                                if (stageUnlocked && CompanionEvolution.setDisplayStage(context, unlock, stageOption.stage)) {
                                                    evoRevision++
                                                }
                                            }
                                            .padding(vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            stageOption.numeral,
                                            color = when {
                                                activeForm -> Color(0xFFFFEEBD)
                                                stageUnlocked -> Color(0xFFE7DAF8)
                                                else -> Color.White.copy(alpha = 0.35f)
                                            },
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
