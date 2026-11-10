package pl.librarium

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The same native Compose portraits used in the home card, available as a full collection. */
@Composable
internal fun CompanionGallery(
    readerLevel: Int,
    selectedPetLevel: Int,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Atlas towarzyszy", style = MaterialTheme.typography.headlineMedium,
            fontFamily = FontFamily.Serif)
        Text("Każdy poziom to nowy pupil. Dotknij odblokowanego, aby zamieszkał na Twojej półce.",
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
            columns = GridCells.Adaptive(minSize = 158.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 510.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(visibleLevels, key = { it }) { unlock ->
                val pet = ReadingRewards.petForLevel(unlock)
                val available = unlock <= readerLevel
                val selected = unlock == selectedPetLevel
                Surface(
                    onClick = { if (available) onChoose(unlock) },
                    enabled = available,
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) scheme.primaryContainer else scheme.surfaceVariant,
                    border = BorderStroke(if (selected) 2.dp else 1.dp,
                        if (selected) scheme.primary else scheme.outlineVariant)
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(124.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (available) scheme.surface else scheme.surface.copy(alpha = .5f)),
                            contentAlignment = Alignment.Center) {
                            PremiumCompanionPortrait(pet, Modifier.size(120.dp), animated = false,
                                reducedMotion = true)
                            if (!available) Surface(
                                color = scheme.scrim.copy(alpha = .48f),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.matchParentSize()
                            ) {}
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(pet.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 2, lineHeight = 15.sp, color = scheme.onSurface)
                        Text(when {
                            selected -> "Twój towarzysz"
                            available -> "Poziom $unlock · zdobyty"
                            else -> "Od poziomu $unlock"
                        }, fontSize = 10.sp,
                            color = if (selected) scheme.primary else scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
