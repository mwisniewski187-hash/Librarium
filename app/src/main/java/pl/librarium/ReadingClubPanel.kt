package pl.librarium

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate

/** Device-local reading club: actual achievements, claimable quests and pet habitat. */
@Composable
internal fun ReadingClubPanel(
    stats: GameStats,
    selectedPetLevel: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var revision by remember { mutableIntStateOf(0) }
    var toast by remember { mutableStateOf("") }
    val sparks = remember(revision) { ReadingGame.sparks(context) }
    val equipped = remember(revision) { ReadingGame.equipped(context) }
    val unlocked = ReadingGame.achievements.count { it.complete(stats) }
    val today = stats.calendarDate

    Surface(modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = .16f)),
        color = colors.surface
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("KLUB CZYTELNIKA", fontWeight = FontWeight.Bold, fontSize = 10.sp,
                        letterSpacing = 1.2.sp, color = colors.primary)
                    Text("Twój mały czytelniczy świat", fontFamily = FontFamily.Serif,
                        fontSize = 19.sp, color = colors.onSurface)
                    Text("$unlocked osiągnięć · ${ReadingGame.quests.count { it.progress(stats) >= it.target }} ukończonych zadań",
                        color = colors.onSurfaceVariant, fontSize = 11.sp)
                }
                Surface(color = colors.primaryContainer, shape = RoundedCornerShape(12.dp)) {
                    Text("✦ $sparks iskier", modifier = Modifier.padding(11.dp),
                        color = colors.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            ReadingHabitatPreview(ReadingRewards.petForLevel(selectedPetLevel.coerceIn(1, stats.level)),
                equipped, reducedMotion, Modifier.fillMaxWidth().height(145.dp))
            Button(onClick = { open = true }, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)) {
                Text("Otwórz pokoik, zadania i osiągnięcia")
            }
        }
    }

    if (open) Dialog(
        onDismissRequest = { open = false },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(.94f)
                .widthIn(max = 940.dp)
                .fillMaxHeight(.90f),
            shape = RoundedCornerShape(24.dp),
            color = colors.surface
        ) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Klub czytelnika", fontSize = 25.sp,
                            fontFamily = FontFamily.Serif, color = colors.onSurface)
                        Text("Poziom ${stats.level}  ·  ✦ $sparks iskier",
                            fontSize = 12.sp, color = colors.onSurfaceVariant)
                    }
                    TextButton(onClick = { open = false }) { Text("Zamknij") }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Pokoik", "Zadania", "Osiągnięcia").forEachIndexed { index, tab ->
                        FilterChip(selected = selectedTab == index,
                            onClick = { selectedTab = index }, label = { Text(tab) })
                    }
                }
                if (toast.isNotBlank()) {
                    Text(toast, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        color = colors.primary)
                }
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .padding(top = 9.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (selectedTab) {
                        0 -> {
                            ReadingHabitatPreview(
                                ReadingRewards.petForLevel(selectedPetLevel.coerceIn(1, stats.level)),
                                equipped, reducedMotion,
                                Modifier.fillMaxWidth().height(if (LocalConfiguration.current.screenWidthDp >= 720) 285.dp else 205.dp)
                            )
                            Text("Udekoruj pokoik", fontSize = 20.sp, fontFamily = FontFamily.Serif)
                            Text("Iskry zdobywasz za rzeczywiste minuty czytania oraz odbieranie nagród.",
                                color = colors.onSurfaceVariant, fontSize = 12.sp)
                            ReadingGame.decorations.forEach { decor ->
                                val owned = ReadingGame.owned(context, decor.id)
                                val isEquipped = decor.id == equipped
                                val available = stats.level >= decor.unlockLevel
                                Surface(shape = RoundedCornerShape(15.dp),
                                    color = if (isEquipped) colors.primaryContainer else colors.surfaceVariant) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(decor.name, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                            Text(decor.description, fontSize = 11.sp,
                                                color = colors.onSurfaceVariant)
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        OutlinedButton(
                                            enabled = available && !isEquipped && (owned || sparks >= decor.cost),
                                            onClick = {
                                                if (ReadingGame.acquireOrEquip(context, decor.id, stats.level)) {
                                                    revision++
                                                    toast = if (owned) "Wybrano dekorację" else "Odblokowano: ${decor.name}"
                                                }
                                            }, shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text(when {
                                                isEquipped -> "Wybrane"
                                                !available -> "Lv. ${decor.unlockLevel}"
                                                owned -> "Wybierz"
                                                else -> "✦ ${decor.cost}"
                                            }, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                        1 -> {
                            Text("Małe kroki, regularne czytanie", style = MaterialTheme.typography.titleLarge)
                            ReadingGame.quests.forEach { quest ->
                                val amount = quest.progress(stats)
                                val claimed = ReadingGame.claimedQuest(context, quest, today)
                                Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(quest.title, fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f))
                                            Text("+${quest.sparks} ✦", color = colors.primary, fontSize = 12.sp)
                                        }
                                        Text(if (quest.weekly) "W tym tygodniu" else "Dzisiaj",
                                            color = colors.onSurfaceVariant, fontSize = 11.sp)
                                        LinearProgressIndicator(
                                            progress = { (amount.toFloat() / quest.target.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth().height(7.dp)
                                                .clip(RoundedCornerShape(9.dp)))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("${amount.coerceAtMost(quest.target)}/${quest.target} min",
                                                modifier = Modifier.weight(1f), fontSize = 12.sp,
                                                color = colors.onSurfaceVariant)
                                            TextButton(
                                                enabled = amount >= quest.target && !claimed,
                                                onClick = {
                                                    if (ReadingGame.claimQuest(context, quest.id, today, stats)) {
                                                        revision++
                                                        toast = "Zadanie ukończone: +${quest.sparks} iskier"
                                                    }
                                                }
                                            ) { Text(if (claimed) "Odebrano" else "Odbierz") }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            Text("$unlocked / ${ReadingGame.achievements.size} osiągnięć",
                                style = MaterialTheme.typography.titleLarge)
                            ReadingGame.achievements.forEach { achievement ->
                                val progress = achievement.progress(stats)
                                val earned = achievement.complete(stats)
                                val claimed = ReadingGame.claimedAchievement(context, achievement.id)
                                Surface(color = if (earned) colors.primaryContainer
                                    else colors.surfaceVariant,
                                    shape = RoundedCornerShape(16.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Text(if (earned) "✦" else "◇", fontSize = 24.sp,
                                            color = colors.primary)
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(achievement.title, fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold)
                                            Text(achievement.description, fontSize = 11.sp,
                                                color = colors.onSurfaceVariant)
                                            Text("${progress.coerceAtMost(achievement.required)}/${achievement.required}",
                                                fontSize = 10.sp, color = colors.onSurfaceVariant)
                                        }
                                        TextButton(enabled = earned && !claimed, onClick = {
                                            if (ReadingGame.claimAchievement(context, achievement.id, stats)) {
                                                revision++
                                                toast = "Odznaka zdobyta: +${achievement.reward} iskier"
                                            }
                                        }) {
                                            Text(if (claimed) "Odebrano" else "+${achievement.reward} ✦",
                                                fontSize = 11.sp)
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
}

/** A real Compose scene, not a static imported illustration; decor is tied to player selection. */
@Composable
internal fun ReadingHabitatPreview(
    pet: ReaderPet, decorationId: String, reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    animated: Boolean = false
) {
    val dusk = decorationId in setOf("window", "cosmos", "crystals")
    val room = if (dusk) listOf(Color(0xFF263452), Color(0xFF6A5885))
        else listOf(Color(0xFFE5D6BD), Color(0xFFB7C7B8))
    BoxWithConstraints(modifier.clip(RoundedCornerShape(18.dp))
        .background(Brush.verticalGradient(room)), contentAlignment = Alignment.Center) {
        val portraitSize = when {
            maxHeight < 180.dp -> 103.dp
            maxHeight < 240.dp -> 145.dp
            else -> 190.dp
        }
        // The floor and small environment objects anchor the pet in a readable scene.
        Box(Modifier.fillMaxWidth().fillMaxHeight(.23f).align(Alignment.BottomCenter)
            .background(if (dusk) Color(0xFF45435C) else Color(0xFFCBB293)))
        Text(when(decorationId) {
            "lamp" -> "✧    ✦    ✧"
            "plant" -> "❧          ❧"
            "window" -> "✦    ☾    ✦"
            "crystals" -> "◆   ✧   ◆"
            "cosmos" -> "✦  ✧  ✦  ✧  ✦"
            else -> "▤        ▤"
        }, modifier = Modifier.align(Alignment.TopCenter).padding(top = 9.dp),
            fontSize = 24.sp, color = if (dusk) Color(0xFFF8DCA6) else Color(0xFF8B7162))
        PremiumCompanionPortrait(pet, Modifier.size(portraitSize).align(Alignment.Center),
            animated = animated, reducedMotion = reducedMotion)
        Text(when(decorationId) {
            "cosmos" -> "KOSMICZNA BIBLIOTEKA"
            "crystals" -> "KRYSZTAŁOWA GROTA"
            "window" -> "NOCNY POKÓJ"
            "plant" -> "ZIELONY KĄCIK"
            "lamp" -> "WIECZORNE ŚWIATŁO"
            else -> "DOMOWA BIBLIOTECZKA"
        }, modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
            letterSpacing = 1.sp, fontSize = 9.sp, fontWeight = FontWeight.Bold,
            color = if (dusk) Color.White else Color(0xFF433D3D))
    }
}
