package pl.librarium

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

/** Responsive illustrated atlas. Each portrait is an offline cached SVG, not a WebView. */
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
    val wide = LocalConfiguration.current.screenWidthDp >= 720
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Atlas towarzyszy", style = MaterialTheme.typography.headlineMedium,
            fontFamily = FontFamily.Serif)
        Text("Każdy poziom to nowy pupil. Odkrywaj magiczne odmiany i wybierz towarzysza lektury.",
            color = scheme.onSurfaceVariant, fontSize = 12.sp)
        val medals = ReadingRewards.unlockedMilestones(readerLevel)
        val nextMedal = ReadingRewards.nextMilestone(readerLevel)
        if (medals.isNotEmpty()) {
            Text("Odznaki: " + medals.joinToString(" · ") { it.second },
                color = scheme.primary, fontSize = 11.sp,
                fontWeight = FontWeight.Medium)
        }
        if (nextMedal != null) {
            Text("Następna odznaka: " + nextMedal.second + " · poziom " + nextMedal.first,
                color = scheme.onSurfaceVariant, fontSize = 11.sp)
        }
        var showLocked by remember { mutableStateOf(false) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = !showLocked, onClick = { showLocked = false },
                label = { Text("Zdobyte · " + readerLevel.coerceAtLeast(1)) })
            FilterChip(selected = showLocked, onClick = { showLocked = true },
                label = { Text("Do zdobycia") })
        }
        val first = if (showLocked) readerLevel.coerceAtLeast(1) + 1 else 1
        val last = if (showLocked) readerLevel.coerceAtLeast(1) + 16
            else readerLevel.coerceAtLeast(1)
        val visibleLevels = if (first <= last) (first..last).toList() else emptyList()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (wide) 165.dp else 150.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 530.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(visibleLevels, key = { it }) { unlock ->
                val pet = ReadingRewards.petForLevel(unlock)
                val available = unlock <= readerLevel
                val selected = unlock == selectedPetLevel
                val atmosphere = companionAtmospheres[pet.species]
                val edge = if (selected) Color(0xFFF3CD8A)
                    else Color.White.copy(alpha = .20f)
                Surface(
                    onClick = { if (available) onChoose(unlock) },
                    enabled = available,
                    shape = RoundedCornerShape(21.dp),
                    color = Color.Transparent,
                    border = BorderStroke(if (selected) 2.5.dp else 1.dp, edge),
                    shadowElevation = if (selected) 5.dp else 2.dp
                ) {
                    Box(
                        Modifier.fillMaxWidth().background(
                            Brush.linearGradient(listOf(atmosphere.first, atmosphere.second))
                        )
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(if (selected) "✦ WYBRANY" else if (available) "ODKRYTY" else "NIEODKRYTY",
                                    color = if (selected) Color(0xFFF3CD8A) else Color.White.copy(alpha = .80f),
                                    fontSize = 8.sp, letterSpacing = .9.sp, fontWeight = FontWeight.Bold)
                                Text("LVL $unlock", color = Color.White.copy(alpha = .78f),
                                    fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Box(
                                modifier = Modifier.fillMaxWidth().height(if (wide) 141.dp else 126.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(Modifier.fillMaxSize()) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFFE9D5FF).copy(alpha = .34f),
                                                Color.White.copy(alpha = .06f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * .50f, size.height * .51f),
                                            radius = size.minDimension * .62f
                                        ),
                                        radius = size.minDimension * .64f,
                                        center = Offset(size.width * .50f, size.height * .51f)
                                    )
                                    for (i in 0..8) {
                                        val x = size.width * ((i * 17 + 7) % 91) / 100f
                                        val y = size.height * ((i * 29 + 12) % 83) / 100f
                                        drawCircle(
                                            color = if (i % 2 == 0) Color(0xFFFFE9BB)
                                                else Color(0xFFE3D5FF),
                                            radius = if (i % 3 == 0) 2.5.dp.toPx() else 1.4.dp.toPx(),
                                            center = Offset(x, y),
                                            alpha = .75f
                                        )
                                    }
                                }
                                PremiumCompanionPortrait(
                                    pet = pet,
                                    modifier = Modifier.size(if (wide) 135.dp else 121.dp),
                                    animated = false,
                                    reducedMotion = true,
                                    accessoryId = equippedAccessory
                                )
                                if (!available) {
                                    Surface(
                                        color = Color.Black.copy(alpha = .53f),
                                        modifier = Modifier.matchParentSize(),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {}
                                    Icon(Icons.Rounded.Lock, contentDescription = "Zablokowany pupil",
                                        tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                            }
                            Text(pet.name, fontFamily = FontFamily.Serif, color = Color.White,
                                fontSize = 14.sp, fontWeight = FontWeight.Medium,
                                lineHeight = 17.sp, maxLines = 2)
                            Text(when {
                                selected -> "Twój towarzysz"
                                available -> if (pet.evolution > 0) "Ewolucja " + pet.evolution else "Poziom $unlock · zdobyty"
                                else -> "Od poziomu $unlock"
                            }, color = if (selected) Color(0xFFF3D18D) else Color.White.copy(alpha = .73f),
                                fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}
