package pl.librarium

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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

/** Device-local reading club summary card + modal dialog (compatible with existing home & UI tests). */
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
    val equippedSet = remember(revision) { ReadingGame.equippedSet(context) }
    val careState = remember(revision) { ReadingGame.petCareState(context, stats.calendarDate) }
    val unlocked = ReadingGame.achievements.count { it.complete(stats) }
    val today = stats.calendarDate
    val safePetLevel = if (ReadingRewards.isPetUnlocked(context, selectedPetLevel, stats.level)) {
        selectedPetLevel
    } else {
        selectedPetLevel.coerceIn(1, stats.level)
    }
    val pet = ReadingRewards.petForLevel(safePetLevel)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, colors.primary.copy(alpha = .24f)),
        color = colors.surface
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "KLUB CZYTELNIKA",
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        color = colors.primary
                    )
                    Text(
                        "Twój mały czytelniczy świat",
                        fontFamily = FontFamily.Serif,
                        fontSize = 19.sp,
                        color = colors.onSurface
                    )
                    Text(
                        "$unlocked osiągnięć · ${ReadingGame.quests.count { it.progress(stats) >= it.target }} ukończonych zadań",
                        color = colors.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
                Surface(color = colors.primaryContainer, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        "✦ $sparks iskier",
                        modifier = Modifier.padding(11.dp),
                        color = colors.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
            ReadingHabitatPreview(
                pet = pet,
                decorationId = equipped,
                reducedMotion = reducedMotion,
                modifier = Modifier.fillMaxWidth().height(152.dp),
                equippedDecorations = equippedSet,
                moodLabel = "${careState.mood}% · ${careState.moodLabel}"
            )
            Button(
                onClick = { open = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Otwórz pokoik, zadania i osiągnięcia")
            }
        }
    }

    if (open) Dialog(
        onDismissRequest = { open = false },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(.94f)
                .widthIn(max = 940.dp)
                .fillMaxHeight(.90f),
            shape = RoundedCornerShape(24.dp),
            color = colors.surface
        ) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Klub czytelnika",
                            fontSize = 25.sp,
                            fontFamily = FontFamily.Serif,
                            color = colors.onSurface
                        )
                        Text(
                            "Poziom ${stats.level}  ·  ✦ $sparks iskier  ·  Humor ${careState.mood}%",
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { open = false }) { Text("Zamknij") }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Pokoik", "Zadania", "Osiągnięcia").forEachIndexed { index, tab ->
                        FilterChip(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            label = { Text(tab) }
                        )
                    }
                }
                if (toast.isNotBlank()) {
                    Text(
                        toast,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary
                    )
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            var petReaction by remember { mutableIntStateOf(0) }
                            var sleeping by remember { mutableStateOf(false) }
                            ReadingHabitatPreview(
                                pet = pet,
                                decorationId = equipped,
                                reducedMotion = reducedMotion,
                                modifier = Modifier.fillMaxWidth().height(
                                    if (LocalConfiguration.current.screenWidthDp >= 720) 285.dp else 205.dp
                                ),
                                animated = !reducedMotion,
                                equippedDecorations = equippedSet,
                                moodLabel = "${careState.mood}% · ${careState.moodLabel}",
                                reactionKey = petReaction,
                                sleeping = sleeping,
                                onPetTap = {
                                    sleeping = false
                                    petReaction++
                                    val res = ReadingGame.petPet(context, today)
                                    revision++
                                    toast = if (res.xpMinutesAwarded > 0) {
                                        "Pogłaskano pupila! +${res.xpMinutesAwarded} min XP"
                                    } else {
                                        "Pupil mruczy z radości!"
                                    }
                                }
                            )
                            PetCareActionRow(
                                careState = careState,
                                sparks = sparks,
                                sleeping = sleeping,
                                onPet = {
                                    sleeping = false
                                    petReaction++
                                    val res = ReadingGame.petPet(context, today)
                                    revision++
                                    toast = if (res.xpMinutesAwarded > 0) {
                                        "Pogłaskano pupila! +${res.xpMinutesAwarded} min XP"
                                    } else {
                                        "Pupil się cieszy! Humor ${res.state.mood}%"
                                    }
                                },
                                onFeed = {
                                    sleeping = false
                                    petReaction++
                                    val res = ReadingGame.feedPet(context, today)
                                    revision++
                                    toast = if (res.success) {
                                        val kind = if (res.usedFreeTreat) "Darmowy przysmak" else "Przysmak (-5 ✦)"
                                        "$kind: +${res.xpMinutesAwarded} min XP · Humor ${res.state.mood}%"
                                    } else {
                                        "Potrzebujesz 5 ✦ na przysmak"
                                    }
                                },
                                onToggleSleep = { sleeping = !sleeping }
                            )
                            Text("Udekoruj pokoik RPG", fontSize = 20.sp, fontFamily = FontFamily.Serif)
                            Text(
                                "Łącz wiele dekoracji jednocześnie w pikselowej bibliotece. Iskry zdobywasz za czytanie i zadania.",
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                            DecorationsList(
                                level = stats.level,
                                sparks = sparks,
                                equippedSet = equippedSet,
                                onToggle = { decor ->
                                    val wasOwned = ReadingGame.owned(context, decor.id)
                                    if (ReadingGame.toggleDecoration(context, decor.id, stats.level)) {
                                        revision++
                                        val nowIn = decor.id in ReadingGame.equippedSet(context)
                                        toast = when {
                                            !wasOwned -> "Odblokowano i ustawiono: ${decor.name}"
                                            nowIn -> "Ustawiono w pokoiku: ${decor.name}"
                                            else -> "Schowano: ${decor.name}"
                                        }
                                    }
                                }
                            )
                        }
                        1 -> {
                            QuestsList(
                                stats = stats,
                                today = today,
                                onClaim = { quest ->
                                    if (ReadingGame.claimQuest(context, quest.id, today, stats)) {
                                        revision++
                                        toast = "Zadanie ukończone: +${quest.sparks} ✦ i +${quest.xpMinutes} min XP"
                                    }
                                }
                            )
                        }
                        else -> {
                            AchievementsList(
                                stats = stats,
                                unlockedCount = unlocked,
                                onClaim = { achievement ->
                                    if (ReadingGame.claimAchievement(context, achievement.id, stats)) {
                                        revision++
                                        toast = "Odznaka zdobyta: +${achievement.reward} ✦ i +${achievement.xpMinutes} min XP"
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Dedicated full-screen Retro-RPG Club tab ("Klub RPG"). */
@Composable
internal fun ReadingClubScreen(
    stats: GameStats,
    rewardLevel: ReaderLevel,
    selectedPetLevel: Int,
    onChoosePet: (Int) -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    onStateChanged: () -> Unit = {},
    onUnlockOrSelectTheme: ((Int) -> Unit)? = null,
    activeThemeId: Int = 0
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val wide = LocalConfiguration.current.screenWidthDp >= 880
    var selectedTab by remember { mutableIntStateOf(0) }
    var revision by remember { mutableIntStateOf(0) }
    var petReaction by remember { mutableIntStateOf(0) }
    var sleeping by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf("") }

    val today = stats.calendarDate
    val sparks = remember(revision) { ReadingGame.sparks(context) }
    val equipped = remember(revision) { ReadingGame.equipped(context) }
    val equippedSet = remember(revision) { ReadingGame.equippedSet(context) }
    val careState = remember(revision) { ReadingGame.petCareState(context, today) }
    val unlockedCount = ReadingGame.achievements.count { it.complete(stats) }
    val safePetLevel = if (ReadingRewards.isPetUnlocked(context, selectedPetLevel, rewardLevel.level)) {
        selectedPetLevel
    } else {
        selectedPetLevel.coerceIn(1, rewardLevel.level)
    }
    val currentPet = ReadingRewards.petForLevel(safePetLevel)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (wide) 32.dp else 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Retro-RPG Hero Banner & Habitat Stage
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = colors.surface,
            border = BorderStroke(2.dp, colors.primary.copy(alpha = .28f)),
            shadowElevation = 3.dp
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp), tint = colors.primary)
                            Text(
                                "KLUB RPG · BIBLIOTEKA TOWARZYSZA",
                                fontSize = 10.sp,
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            currentPet.name,
                            fontFamily = FontFamily.Serif,
                            fontSize = if (wide) 28.sp else 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            "Poziom ${rewardLevel.level}  ·  ${rewardLevel.currentMinutes}/${rewardLevel.minutesToNextLevel} min XP do nast. poziomu  ·  Seria ${stats.streak} dni",
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = colors.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = .30f))
                    ) {
                        Column(
                            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                "✦ $sparks",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = colors.onPrimaryContainer
                            )
                            Text(
                                "Iskry RPG",
                                fontSize = 10.sp,
                                color = colors.onPrimaryContainer.copy(alpha = .75f)
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { rewardLevel.fraction },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(6.dp)),
                    color = colors.primary,
                    trackColor = colors.surfaceVariant
                )

                ReadingHabitatPreview(
                    pet = currentPet,
                    decorationId = equipped,
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (wide) 295.dp else 220.dp),
                    animated = !reducedMotion,
                    equippedDecorations = equippedSet,
                    moodLabel = "${careState.mood}% · ${careState.moodLabel}",
                    reactionKey = petReaction,
                    sleeping = sleeping,
                    onPetTap = {
                        sleeping = false
                        petReaction++
                        val res = ReadingGame.petPet(context, today)
                        revision++
                        onStateChanged()
                        toast = if (res.xpMinutesAwarded > 0) {
                            "Pogłaskano ${currentPet.name}! +${res.xpMinutesAwarded} min XP · Humor ${res.state.mood}%"
                        } else {
                            "${currentPet.name} merda z radości! Humor ${res.state.mood}%"
                        }
                    }
                )

                PetCareActionRow(
                    careState = careState,
                    sparks = sparks,
                    sleeping = sleeping,
                    onPet = {
                        sleeping = false
                        petReaction++
                        val res = ReadingGame.petPet(context, today)
                        revision++
                        onStateChanged()
                        toast = if (res.xpMinutesAwarded > 0) {
                            "Pogłaskano ${currentPet.name}! +${res.xpMinutesAwarded} min XP · Humor ${res.state.mood}%"
                        } else {
                            "${currentPet.name} cieszy się z Twojej uwagi! Humor ${res.state.mood}%"
                        }
                    },
                    onFeed = {
                        sleeping = false
                        petReaction++
                        val res = ReadingGame.feedPet(context, today)
                        revision++
                        onStateChanged()
                        toast = if (res.success) {
                            val label = if (res.usedFreeTreat) "Darmowy przysmak dnia" else "Smakołyk (-5 ✦)"
                            "$label: +${res.xpMinutesAwarded} min XP · Humor ${res.state.mood}%"
                        } else {
                            "Brakuje Iskier (potrzeba 5 ✦) na dodatkowy smakołyk"
                        }
                    },
                    onToggleSleep = { sleeping = !sleeping }
                )

                if (toast.isNotBlank()) {
                    Surface(
                        color = colors.primaryContainer.copy(alpha = .65f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            toast,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // RPG Sub-navigation
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Pokoik", "Zadania", "Osiągnięcia", "Sklep i pupile").forEachIndexed { index, label ->
                FilterChip(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    label = { Text(label) }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                Text("Dekoracje pokoiku (${equippedSet.size} aktywnych)", fontSize = 20.sp, fontFamily = FontFamily.Serif)
                Text(
                    "Włączaj i łącz dowolne elementy wystroju w swojej pikselowej bibliotece.",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant
                )
                DecorationsList(
                    level = rewardLevel.level,
                    sparks = sparks,
                    equippedSet = equippedSet,
                    onToggle = { decor ->
                        val wasOwned = ReadingGame.owned(context, decor.id)
                        if (ReadingGame.toggleDecoration(context, decor.id, rewardLevel.level)) {
                            revision++
                            onStateChanged()
                            val active = decor.id in ReadingGame.equippedSet(context)
                            toast = when {
                                !wasOwned -> "Odblokowano dekorację: ${decor.name}"
                                active -> "Dodano do pokoiku: ${decor.name}"
                                else -> "Schowano dekorację: ${decor.name}"
                            }
                        }
                    }
                )
            }
            1 -> {
                QuestsList(
                    stats = stats,
                    today = today,
                    onClaim = { quest ->
                        if (ReadingGame.claimQuest(context, quest.id, today, stats)) {
                            revision++
                            onStateChanged()
                            toast = "Nagroda odebrana: +${quest.sparks} ✦ oraz +${quest.xpMinutes} min XP!"
                        }
                    }
                )
            }
            2 -> {
                AchievementsList(
                    stats = stats,
                    unlockedCount = unlockedCount,
                    onClaim = { achievement ->
                        if (ReadingGame.claimAchievement(context, achievement.id, stats)) {
                            revision++
                            onStateChanged()
                            toast = "Osiągnięcie odebrane: +${achievement.reward} ✦ oraz +${achievement.xpMinutes} min XP!"
                        }
                    }
                )
            }
            else -> {
                SparksShopSection(
                    readerLevel = rewardLevel.level,
                    selectedPetLevel = safePetLevel,
                    sparks = sparks,
                    activeThemeId = activeThemeId,
                    onChoosePet = { unlockLevel ->
                        if (ReadingRewards.choosePet(context, unlockLevel, rewardLevel.level)) {
                            onChoosePet(unlockLevel)
                            revision++
                            onStateChanged()
                            toast = "Aktywny towarzysz: ${ReadingRewards.petForLevel(unlockLevel).name}"
                        }
                    },
                    onUnlockPet = { unlockLevel ->
                        if (ReadingRewards.unlockPetWithSparks(context, unlockLevel, rewardLevel.level)) {
                            ReadingRewards.choosePet(context, unlockLevel, rewardLevel.level)
                            onChoosePet(unlockLevel)
                            revision++
                            onStateChanged()
                            toast = "Odblokowano pupila za Iskry: ${ReadingRewards.petForLevel(unlockLevel).name}!"
                        }
                    },
                    onUnlockOrSelectTheme = { themeId ->
                        val unlocked = ReadingRewards.isThemeUnlocked(context, themeId, rewardLevel.level)
                        if (unlocked) {
                            onUnlockOrSelectTheme?.invoke(themeId)
                            toast = "Wybrano motyw: ${ReadingRewards.themes.first { it.id == themeId }.name}"
                        } else if (ReadingRewards.unlockThemeWithSparks(context, themeId, rewardLevel.level)) {
                            revision++
                            onStateChanged()
                            onUnlockOrSelectTheme?.invoke(themeId)
                            toast = "Odblokowano motyw za Iskry: ${ReadingRewards.themes.first { it.id == themeId }.name}!"
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PetCareActionRow(
    careState: PetCareState,
    sparks: Int,
    sleeping: Boolean,
    onPet: () -> Unit,
    onFeed: () -> Unit,
    onToggleSleep: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalButton(
            onClick = onPet,
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.Favorite, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (careState.petsToday < 3) "Pogłaszcz (+2 XP)" else "Pogłaszcz",
                fontSize = 12.sp
            )
        }
        Button(
            onClick = onFeed,
            enabled = careState.freeTreatAvailable || sparks >= ReadingGame.PAID_TREAT_COST,
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.Restaurant, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (careState.freeTreatAvailable) "Przysmak (Darmowy +5 XP)"
                else "Przysmak (${ReadingGame.PAID_TREAT_COST} ✦ · +4 XP)",
                fontSize = 12.sp
            )
        }
        OutlinedButton(
            onClick = onToggleSleep,
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(if (sleeping) "Obudź" else "Uśpij", fontSize = 12.sp)
        }
    }
}

@Composable
private fun DecorationsList(
    level: Int,
    sparks: Int,
    equippedSet: Set<String>,
    onToggle: (RoomDecoration) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        ReadingGame.decorations.forEach { decor ->
            val owned = ReadingGame.owned(context, decor.id)
            val isEquipped = decor.id in equippedSet
            val available = level >= decor.unlockLevel
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = if (isEquipped) colors.primaryContainer else colors.surfaceVariant,
                border = if (isEquipped) BorderStroke(1.dp, colors.primary.copy(alpha = .4f)) else null
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(decor.name, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Text(decor.description, fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        enabled = available && (owned || sparks >= decor.cost),
                        onClick = { onToggle(decor) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            when {
                                isEquipped -> "W pokoiku ✓"
                                !available -> "Lv. ${decor.unlockLevel}"
                                owned -> "Ustaw"
                                else -> "✦ ${decor.cost}"
                            },
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestsList(
    stats: GameStats,
    today: java.time.LocalDate,
    onClaim: (ReadingQuest) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Małe kroki, regularne czytanie", style = MaterialTheme.typography.titleLarge)
        ReadingGame.quests.forEach { quest ->
            val amount = quest.progress(stats)
            val claimed = ReadingGame.claimedQuest(context, quest, today)
            Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(quest.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(
                            "+${quest.sparks} ✦ · +${quest.xpMinutes} XP",
                            color = colors.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        if (quest.weekly) "Zadanie tygodniowe" else "Zadanie dzienne",
                        color = colors.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                    LinearProgressIndicator(
                        progress = { (amount.toFloat() / quest.target.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(9.dp))
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${amount.coerceAtMost(quest.target)}/${quest.target} ${quest.unitLabel}",
                            modifier = Modifier.weight(1f),
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                        TextButton(
                            enabled = amount >= quest.target && !claimed,
                            onClick = { onClaim(quest) }
                        ) {
                            Text(if (claimed) "Odebrano" else "Odbierz")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementsList(
    stats: GameStats,
    unlockedCount: Int,
    onClaim: (GameAchievement) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("$unlockedCount / ${ReadingGame.achievements.size} osiągnięć", style = MaterialTheme.typography.titleLarge)
        ReadingGame.achievements.forEach { achievement ->
            val progress = achievement.progress(stats)
            val earned = achievement.complete(stats)
            val claimed = ReadingGame.claimedAchievement(context, achievement.id)
            Surface(
                color = if (earned) colors.primaryContainer else colors.surfaceVariant,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (earned) "✦" else "◇",
                        fontSize = 24.sp,
                        color = colors.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(achievement.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(achievement.description, fontSize = 11.sp, color = colors.onSurfaceVariant)
                        Text(
                            "${progress.coerceAtMost(achievement.required)}/${achievement.required}",
                            fontSize = 10.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                    TextButton(
                        enabled = earned && !claimed,
                        onClick = { onClaim(achievement) }
                    ) {
                        Text(
                            if (claimed) "Odebrano" else "+${achievement.reward} ✦\n+${achievement.xpMinutes} XP",
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SparksShopSection(
    readerLevel: Int,
    selectedPetLevel: Int,
    sparks: Int,
    activeThemeId: Int,
    onChoosePet: (Int) -> Unit,
    onUnlockPet: (Int) -> Unit,
    onUnlockOrSelectTheme: (Int) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Pupile towarzysze", fontSize = 20.sp, fontFamily = FontFamily.Serif)
        Text(
            "Zdobywaj towarzyszy poziomem czytelnika albo odblokuj kolejnego pupila wcześniej za Iskry.",
            fontSize = 12.sp,
            color = colors.onSurfaceVariant
        )
        val previewRange = 1..(readerLevel + 8).coerceAtLeast(8)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            previewRange.forEach { unlockLevel ->
                val pet = ReadingRewards.petForLevel(unlockLevel)
                val unlocked = ReadingRewards.isPetUnlocked(context, unlockLevel, readerLevel)
                val selected = unlockLevel == selectedPetLevel
                val cost = ReadingRewards.petSparkCost(unlockLevel)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) colors.primaryContainer else colors.surfaceVariant,
                    border = if (selected) BorderStroke(1.5.dp, colors.primary) else null
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompanionPortrait(
                            pet = pet,
                            modifier = Modifier.size(46.dp),
                            animated = false,
                            reducedMotion = true
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pet.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                if (unlocked) "Odblokowany · Poziom $unlockLevel" else "Od poziomu $unlockLevel lub $cost ✦",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                        if (unlocked) {
                            OutlinedButton(
                                enabled = !selected,
                                onClick = { onChoosePet(unlockLevel) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(if (selected) "Wybrany" else "Wybierz", fontSize = 11.sp)
                            }
                        } else {
                            Button(
                                enabled = sparks >= cost,
                                onClick = { onUnlockPet(unlockLevel) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Odblokuj ✦ $cost", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()
        Text("Motywy interfejsu", fontSize = 20.sp, fontFamily = FontFamily.Serif)
        Text(
            "Odblokuj nowe palety kolorów aplikacji poziomem albo Iskrami.",
            fontSize = 12.sp,
            color = colors.onSurfaceVariant
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ReadingRewards.themes.forEach { theme ->
                val unlocked = ReadingRewards.isThemeUnlocked(context, theme.id, readerLevel)
                val cost = ReadingRewards.themeSparkCost(theme.id)
                val active = theme.id == activeThemeId
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) colors.primaryContainer else colors.surfaceVariant
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(theme.swatchStart))
                                .border(2.dp, Color(theme.swatchEnd), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!unlocked) {
                                Icon(Icons.Rounded.Lock, null, Modifier.size(15.dp), tint = Color.White)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(theme.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                if (unlocked) "Dostępny" else "Poziom ${theme.requiredLevel} lub $cost ✦",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                        if (unlocked) {
                            OutlinedButton(
                                enabled = !active,
                                onClick = { onUnlockOrSelectTheme(theme.id) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(if (active) "Aktywny" else "Użyj", fontSize = 11.sp)
                            }
                        } else {
                            Button(
                                enabled = sparks >= cost,
                                onClick = { onUnlockOrSelectTheme(theme.id) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Odblokuj ✦ $cost", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Multi-layered Pixel-Art RPG Library Habitat.
 * Draws a crisp retro-RPG pixel library room (wainscot wall, oak plank floor, hearth glow, woven rug)
 * AND renders all equipped decorations simultaneously as distinct pixel layers.
 */
@Composable
internal fun ReadingHabitatPreview(
    pet: ReaderPet,
    decorationId: String,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    animated: Boolean = false,
    equippedDecorations: Set<String> = setOf(decorationId),
    moodLabel: String = "",
    reactionKey: Int = 0,
    sleeping: Boolean = false,
    onPetTap: (() -> Unit)? = null
) {
    val activeSet = remember(equippedDecorations, decorationId) {
        equippedDecorations.ifEmpty { setOf(decorationId) }
    }
    val dusk = "window" in activeSet || "cosmos" in activeSet || "crystals" in activeSet

    val frameTick: Int
    if (animated && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "habitat-flicker")
        val step by transition.animateFloat(
            initialValue = 0f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
            label = "habitat-step"
        )
        frameTick = step.toInt() % 2
    } else {
        frameTick = 0
    }

    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .border(2.dp, Color(0xFFE5BC54).copy(alpha = .55f), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        val portraitSize = when {
            maxHeight < 180.dp -> 108.dp
            maxHeight < 240.dp -> 150.dp
            else -> 196.dp
        }

        // Crisp 64x36 virtual pixel-art library scene
        Canvas(Modifier.fillMaxSize()) {
            val cols = 64f
            val rows = 36f
            val pw = size.width / cols
            val ph = size.height / rows

            fun px(x: Int, y: Int, w: Int, h: Int, color: Color) {
                drawRect(
                    color = color,
                    topLeft = Offset(x * pw, y * ph),
                    size = Size(w * pw + 0.6f, h * ph + 0.6f)
                )
            }

            // 1. Upper library wall / cosmos night backdrop
            val wallTop = if (dusk) Color(0xFF1D1B34) else Color(0xFF3E2E42)
            val wallMid = if (dusk) Color(0xFF282546) else Color(0xFF523C4A)
            val wainscot = if (dusk) Color(0xFF2E233A) else Color(0xFF47312B)
            val trim = if (dusk) Color(0xFF4C3C62) else Color(0xFF704E3D)
            px(0, 0, 64, 14, wallTop)
            px(0, 14, 64, 6, wallMid)
            px(0, 20, 64, 1, trim)
            px(0, 21, 64, 5, wainscot)
            for (panelX in 2 until 62 step 8) {
                px(panelX, 22, 6, 3, if (dusk) Color(0xFF231B30) else Color(0xFF3B2722))
            }

            // 2. Wooden plank floor + woven rug
            px(0, 26, 64, 10, Color(0xFF6A4732))
            px(0, 26, 64, 1, Color(0xFF8A6046))
            for (y in 28..34 step 3) {
                px(0, y, 64, 1, Color(0xFF4B3022))
            }
            for (x in 6..58 step 12) {
                px(x, 27, 1, 2, Color(0xFF4B3022))
                px(x + 5, 30, 1, 2, Color(0xFF4B3022))
                px(x + 2, 33, 1, 3, Color(0xFF4B3022))
            }
            // Cozy pixel rug under pet
            px(21, 28, 22, 6, Color(0xFF7D3448))
            px(22, 29, 20, 4, Color(0xFF9C475A))
            px(23, 30, 18, 2, Color(0xFFD6A856))
            px(20, 29, 1, 4, Color(0xFFF2DEB0))
            px(43, 29, 1, 4, Color(0xFFF2DEB0))

            // 3. Layer: Cosmos (starry nebula & floating glowing runes)
            if ("cosmos" in activeSet) {
                px(18, 2, 28, 8, Color(0xFF382D6B).copy(alpha = .45f))
                px(24, 4, 16, 4, Color(0xFF56449E).copy(alpha = .45f))
                val starOffsets = listOf(4 to 3, 11 to 6, 20 to 2, 29 to 5, 37 to 2, 46 to 6, 55 to 3, 60 to 8)
                starOffsets.forEachIndexed { idx, (sx, sy) ->
                    val bright = (idx + frameTick) % 2 == 0
                    px(sx, sy, 1, 1, if (bright) Color(0xFFFFF3B8) else Color(0xFFB4D8FF))
                }
                px(31, 3, 2, 2, Color(0xFFFFE592))
            }

            // 4. Layer: Night Window (left-center arched mullioned window)
            if ("window" in activeSet) {
                px(15, 4, 10, 13, Color(0xFF4E3958))
                px(16, 5, 8, 11, Color(0xFF1A2D5A))
                // Crescent moon & stars
                px(20, 6, 2, 3, Color(0xFFFBE9A4))
                px(21, 7, 1, 1, Color(0xFF1A2D5A))
                px(17, 7, 1, 1, Color(0xFFFFFFFF))
                px(18, 11, 1, 1, Color(0xFFB8DCFF))
                // Mullions & sill
                px(19, 5, 1, 11, Color(0xFF5C4568))
                px(16, 10, 8, 1, Color(0xFF5C4568))
                px(14, 17, 12, 1, Color(0xFF8C6B7C))
                // Subtle moonlight patch on floor
                px(16, 27, 7, 3, Color(0xFF8AA8E6).copy(alpha = .16f))
            }

            // 5. Layer: Bookshelf (left oak bookcase with colorful pixel spines)
            if ("bookshelf" in activeSet) {
                px(2, 5, 11, 21, Color(0xFF42281C))
                px(3, 6, 9, 19, Color(0xFF6B4632))
                for (shelfY in listOf(10, 15, 20, 25)) {
                    px(3, shelfY, 9, 1, Color(0xFF4A2E20))
                }
                val bookColors = listOf(
                    Color(0xFFC24C4C), Color(0xFF4C886C), Color(0xFF566EB0),
                    Color(0xFFD8A446), Color(0xFF8E58A0), Color(0xFFC86E48)
                )
                for (rowIdx in 0..2) {
                    val baseY = 7 + rowIdx * 5
                    for (b in 0..6) {
                        val c = bookColors[(rowIdx * 3 + b) % bookColors.size]
                        val h = if ((b + rowIdx) % 2 == 0) 3 else 2
                        px(4 + b, baseY + (3 - h), 1, h, c)
                    }
                }
                // Little brass plaque / scroll on bottom shelf
                px(4, 22, 4, 2, Color(0xFFE8D8B2))
                px(9, 22, 2, 2, Color(0xFFE5BC54))
            }

            // 6. Layer: Fireplace (warm stone hearth & flickering pixel fire)
            if ("fireplace" in activeSet) {
                val fx = if ("window" in activeSet) 26 else 15
                px(fx, 15, 11, 11, Color(0xFF584E5C))
                px(fx - 1, 14, 13, 1, Color(0xFF8C7264))
                px(fx + 2, 18, 7, 8, Color(0xFF221A24))
                // Logs
                px(fx + 3, 24, 5, 1, Color(0xFF5A3422))
                // Animated flames
                px(fx + 3, 21, 5, 3, Color(0xFFE24C28))
                px(fx + 4, 20 + frameTick, 3, 3 - frameTick, Color(0xFFF89C34))
                px(fx + 5, 21 - frameTick, 1, 2, Color(0xFFFFE678))
                // Warm floor glow
                px(fx + 1, 26, 9, 3, Color(0xFFFFA844).copy(alpha = if (frameTick == 0) .20f else .14f))
            }

            // 7. Layer: Plant (lush pixel fern/monstera on right-mid)
            if ("plant" in activeSet) {
                px(41, 21, 4, 5, Color(0xFFB46042))
                px(40, 20, 6, 1, Color(0xFFC87454))
                px(42, 16, 2, 4, Color(0xFF3E7850))
                px(39, 17, 3, 2, Color(0xFF58A26E))
                px(44, 17, 3, 2, Color(0xFF58A26E))
                px(40, 14, 2, 2, Color(0xFF7CD08E))
                px(44, 14, 2, 2, Color(0xFF7CD08E))
                px(42, 13, 2, 2, Color(0xFF9CE4A4))
            }

            // 8. Layer: Golden Lamp (warm brass floor lamp)
            if ("lamp" in activeSet) {
                px(47, 15, 2, 10, Color(0xFF9C7634))
                px(46, 25, 4, 1, Color(0xFFC69C4A))
                px(45, 11, 6, 4, Color(0xFFF2C864))
                px(46, 12, 4, 2, Color(0xFFFFF2B2))
                // Soft warm glow halo
                px(43, 9, 10, 8, Color(0xFFFFDC7A).copy(alpha = if (frameTick == 0) .18f else .14f))
            }

            // 9. Layer: Crystals (glowing amethyst & cyan crystal cluster)
            if ("crystals" in activeSet) {
                px(51, 22, 6, 4, Color(0xFF4C4A62))
                px(52, 18, 2, 4, Color(0xFF6CC8F2))
                px(54, 16, 2, 6, Color(0xFFB486F4))
                px(56, 19, 1, 3, Color(0xFF8CE0FC))
                px(54, 16, 1, 2, Color(0xFFFFFFFF))
            }

            // 10. Layer: Alchemy Desk (oak table with potion vials & candle)
            if ("alchemy_desk" in activeSet) {
                px(52, 18, 10, 2, Color(0xFF6A4630))
                px(53, 20, 1, 6, Color(0xFF4C3020))
                px(60, 20, 1, 6, Color(0xFF4C3020))
                // Glowing emerald & rose potions + candle
                px(53, 15, 2, 3, Color(0xFF56D496))
                px(53, 14, 2, 1, Color(0xFFDCEEF8))
                px(56, 16, 2, 2, Color(0xFFE86CA8))
                px(59, 15, 1, 3, Color(0xFFF6EAD0))
                px(59, 13 + frameTick, 1, 2 - frameTick, Color(0xFFFFDE68))
            }

            // 11. Retro-RPG corner brackets
            val gold = Color(0xFFE5BC54)
            px(1, 1, 3, 1, gold); px(1, 1, 1, 3, gold)
            px(60, 1, 3, 1, gold); px(62, 1, 1, 3, gold)
            px(1, 34, 3, 1, gold); px(1, 32, 1, 3, gold)
            px(60, 34, 3, 1, gold); px(62, 32, 1, 3, gold)
        }

        // Centered pixel mascot
        PremiumCompanionPortrait(
            pet = pet,
            modifier = Modifier
                .size(portraitSize)
                .align(Alignment.Center)
                .offset(y = 6.dp),
            animated = animated,
            reducedMotion = reducedMotion,
            reactionKey = reactionKey,
            sleeping = sleeping,
            onTap = onPetTap
        )

        // Bottom-left RPG habitat badge
        Surface(
            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
            color = Color(0xFF1F182C).copy(alpha = .78f),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, Color(0xFFE5BC54).copy(alpha = .5f))
        ) {
            val label = if (activeSet.size > 1) {
                "POKÓJ RPG · ${activeSet.size} DEKORACJI"
            } else when (activeSet.firstOrNull()) {
                "cosmos" -> "KOSMICZNA BIBLIOTEKA"
                "crystals" -> "KRYSZTAŁOWA GROTA"
                "window" -> "NOCNY POKÓJ"
                "plant" -> "ZIELONY KĄCIK"
                "lamp" -> "WIECZORNE ŚWIATŁO"
                "fireplace" -> "CIEPŁY KOMINEK"
                "alchemy_desk" -> "PRACOWNIA ALCHEMIKA"
                else -> "DOMOWA BIBLIOTECZKA"
            }
            Text(
                label,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                letterSpacing = 1.sp,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFEEBD),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (moodLabel.isNotBlank()) {
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                color = Color(0xFF1F182C).copy(alpha = .78f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, Color(0xFFEF88B7).copy(alpha = .55f))
            ) {
                Text(
                    "♥ $moodLabel",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFD8E6)
                )
            }
        }
    }
}
