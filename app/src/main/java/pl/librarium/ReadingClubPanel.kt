package pl.librarium

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import kotlinx.coroutines.delay
import java.time.LocalTime

/** Device-local reading club summary card + modal dialog (compatible with existing home & UI tests). */
@Composable
internal fun ReadingClubPanel(
    stats: GameStats,
    selectedPetLevel: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    latestBookTitle: String = ""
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
    val equippedRelics = remember(revision) { ReadingGame.equippedRelics(context) }
    val equippedAccessory = remember(revision) { ReadingGame.equippedAccessory(context) }
    val equippedAura = remember(revision) { ReadingGame.equippedAura(context) }
    val atmosphere = remember(revision) { ReadingGame.roomAtmosphere(context) }
    val careState = remember(revision) { ReadingGame.petCareState(context, stats.calendarDate) }
    val bossState = remember(revision, stats) { ReadingGame.currentBossState(context, stats) }
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val unlocked = ReadingGame.achievements.count { ReadingGame.isAchievementComplete(context, it, stats) }
    val today = stats.calendarDate
    val safePetLevel = if (ReadingRewards.isPetUnlocked(context, selectedPetLevel, stats.level)) {
        selectedPetLevel
    } else {
        selectedPetLevel.coerceIn(1, stats.level)
    }
    val pet = ReadingRewards.petForLevel(safePetLevel)
    val rewardProgress = remember(stats.lifetimeMinutes) { ReadingRewards.progress(stats.lifetimeMinutes * 60L) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 20.dp),
        border = BorderStroke(if (isPixelStyled) 2.dp else 1.5.dp, colors.primary.copy(alpha = if (isPixelStyled) .50f else .24f)),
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
                moodLabel = "${careState.mood}% · ${careState.moodLabel}",
                atmosphere = atmosphere,
                accessoryId = equippedAccessory,
                remainingMinutesToNextLevel = rewardProgress.remainingMinutes,
                latestBookTitle = latestBookTitle,
                equippedRelics = equippedRelics,
                auraId = equippedAura.id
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
            shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 24.dp),
            border = if (isPixelStyled) BorderStroke(2.dp, colors.outline) else null,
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
                    listOf("Pokój & Akcesoria", "Zadania", "Osiągnięcia").forEachIndexed { index, tab ->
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
                                atmosphere = atmosphere,
                                accessoryId = equippedAccessory,
                                remainingMinutesToNextLevel = rewardProgress.remainingMinutes,
                                latestBookTitle = latestBookTitle,
                                equippedRelics = equippedRelics,
                                auraId = equippedAura.id,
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
                            RoomAtmosphereSelector(
                                selected = atmosphere,
                                onSelect = { next ->
                                    ReadingGame.setRoomAtmosphere(context, next)
                                    revision++
                                    toast = "Pora i pogoda pokoiku: ${next.label}"
                                }
                            )
                            PetAccessoriesSection(
                                pet = pet,
                                sparks = sparks,
                                equippedId = equippedAccessory,
                                onSelect = { acc ->
                                    val wasUnlocked = ReadingGame.isAccessoryUnlocked(context, acc.id)
                                    if (!wasUnlocked) {
                                        if (ReadingGame.unlockAccessory(context, acc.id)) {
                                            revision++
                                            toast = "Odblokowano i założono: ${acc.name}"
                                        }
                                    } else {
                                        val nextId = if (equippedAccessory == acc.id) "" else acc.id
                                        if (ReadingGame.selectAccessory(context, nextId)) {
                                            revision++
                                            toast = if (nextId.isBlank()) "Zdjęto: ${acc.name}" else "Założono: ${acc.name}"
                                        }
                                    }
                                }
                            )
                            PetAurasSection(
                                pet = pet,
                                sparks = sparks,
                                equippedAura = equippedAura,
                                onSelect = { aura ->
                                    val wasOwned = aura.id in ReadingGame.ownedAuras(context)
                                    if (ReadingGame.buyOrSelectAura(context, aura)) {
                                        revision++
                                        toast = when {
                                            aura == PetAura.NONE -> "Wyłączono aurę pupila"
                                            !wasOwned -> "Odblokowano i aktywowano aurę: ${aura.label}"
                                            else -> "Aktywowano aurę: ${aura.label}"
                                        }
                                    }
                                }
                            )
                            FocusTimerCard(
                                onSessionCompleted = { minutes, xp, awardedSparks ->
                                    revision++
                                    toast = "Sesja Focus $minutes min: +$xp min XP (1.5x) · +$awardedSparks ✦"
                                }
                            )
                            RoomRelicsSection(
                                sparks = sparks,
                                equippedRelics = equippedRelics,
                                onToggle = { relic ->
                                    val wasOwned = relic.id in ReadingGame.ownedRelics(context)
                                    val ok = if (!wasOwned) {
                                        ReadingGame.buyOrEquipRelic(context, relic.id)
                                    } else {
                                        ReadingGame.toggleRelicEquipped(context, relic.id)
                                    }
                                    if (ok) {
                                        revision++
                                        val nowIn = relic.id in ReadingGame.equippedRelics(context)
                                        toast = when {
                                            !wasOwned -> "Zakupiono i ustawiono relikt: ${relic.name}"
                                            nowIn -> "Ustawiono w sanktuarium: ${relic.name}"
                                            else -> "Schowano relikt: ${relic.name}"
                                        }
                                    }
                                }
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
                            GuildBossChallengesSection(
                                bossState = bossState,
                                onClaimVictory = { boss ->
                                    if (ReadingGame.claimBossVictory(context, boss.id, stats.lifetimeMinutes)) {
                                        revision++
                                        toast = "Pokonano bossa ${boss.name}! +${boss.rewardSparks} ✦ · +${boss.rewardXpMinutes} min XP"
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
    activeThemeId: Int = 0,
    latestBookTitle: String = ""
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
    val equippedRelics = remember(revision) { ReadingGame.equippedRelics(context) }
    val equippedAccessory = remember(revision) { ReadingGame.equippedAccessory(context) }
    val equippedAura = remember(revision) { ReadingGame.equippedAura(context) }
    val atmosphere = remember(revision) { ReadingGame.roomAtmosphere(context) }
    val careState = remember(revision) { ReadingGame.petCareState(context, today) }
    val bossState = remember(revision, stats) { ReadingGame.currentBossState(context, stats) }
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val unlockedCount = ReadingGame.achievements.count { ReadingGame.isAchievementComplete(context, it, stats) }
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
            shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 22.dp),
            color = colors.surface,
            border = BorderStroke(2.dp, colors.primary.copy(alpha = if (isPixelStyled) .48f else .28f)),
            shadowElevation = if (isPixelStyled) 0.dp else 3.dp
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
                    atmosphere = atmosphere,
                    accessoryId = equippedAccessory,
                    remainingMinutesToNextLevel = rewardLevel.remainingMinutes,
                    latestBookTitle = latestBookTitle,
                    equippedRelics = equippedRelics,
                    auraId = equippedAura.id,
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
                RoomAtmosphereSelector(
                    selected = atmosphere,
                    onSelect = { next ->
                        ReadingGame.setRoomAtmosphere(context, next)
                        revision++
                        onStateChanged()
                        toast = "Atmosfera pokoiku: ${next.label}"
                    }
                )
                PetAccessoriesSection(
                    pet = currentPet,
                    sparks = sparks,
                    equippedId = equippedAccessory,
                    onSelect = { acc ->
                        val wasUnlocked = ReadingGame.isAccessoryUnlocked(context, acc.id)
                        if (!wasUnlocked) {
                            if (ReadingGame.unlockAccessory(context, acc.id)) {
                                revision++
                                onStateChanged()
                                toast = "Odblokowano i założono: ${acc.name}"
                            }
                        } else {
                            val nextId = if (equippedAccessory == acc.id) "" else acc.id
                            if (ReadingGame.selectAccessory(context, nextId)) {
                                revision++
                                onStateChanged()
                                toast = if (nextId.isBlank()) "Zdjęto: ${acc.name}" else "Założono: ${acc.name}"
                            }
                        }
                    }
                )
                PetAurasSection(
                    pet = currentPet,
                    sparks = sparks,
                    equippedAura = equippedAura,
                    onSelect = { aura ->
                        val wasOwned = aura.id in ReadingGame.ownedAuras(context)
                        if (ReadingGame.buyOrSelectAura(context, aura)) {
                            revision++
                            onStateChanged()
                            toast = when {
                                aura == PetAura.NONE -> "Wyłączono aurę pupila"
                                !wasOwned -> "Odblokowano i aktywowano aurę: ${aura.label}"
                                else -> "Aktywowano aurę: ${aura.label}"
                            }
                        }
                    }
                )
                FocusTimerCard(
                    onSessionCompleted = { minutes, xp, awardedSparks ->
                        revision++
                        onStateChanged()
                        toast = "Sesja Focus $minutes min: +$xp min XP (1.5x) · +$awardedSparks ✦"
                    }
                )
                RoomRelicsSection(
                    sparks = sparks,
                    equippedRelics = equippedRelics,
                    onToggle = { relic ->
                        val wasOwned = relic.id in ReadingGame.ownedRelics(context)
                        val ok = if (!wasOwned) {
                            ReadingGame.buyOrEquipRelic(context, relic.id)
                        } else {
                            ReadingGame.toggleRelicEquipped(context, relic.id)
                        }
                        if (ok) {
                            revision++
                            onStateChanged()
                            val active = relic.id in ReadingGame.equippedRelics(context)
                            toast = when {
                                !wasOwned -> "Zakupiono relikt: ${relic.name}"
                                active -> "Ustawiono w sanktuarium: ${relic.name}"
                                else -> "Schowano relikt: ${relic.name}"
                            }
                        }
                    }
                )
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
                GuildBossChallengesSection(
                    bossState = bossState,
                    onClaimVictory = { boss ->
                        if (ReadingGame.claimBossVictory(context, boss.id, stats.lifetimeMinutes)) {
                            revision++
                            onStateChanged()
                            toast = "Pokonano bossa ${boss.name}! +${boss.rewardSparks} ✦ oraz +${boss.rewardXpMinutes} min XP!"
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
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val corner = if (isPixelStyled) 0.dp else 16.dp
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            color = Color(0xFF4A2E1E),
            shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 14.dp),
            border = BorderStroke(2.dp, Color(0xFF8C5B38))
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Canvas(Modifier.size(16.dp)) {
                    val u = size.minDimension / 8f
                    drawRect(Color(0xFFE5BC54), Offset(1 * u, 1 * u), Size(6 * u, 6 * u))
                    drawRect(Color(0xFFFFF0B8), Offset(2 * u, 2 * u), Size(2 * u, 2 * u))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        "Drewniana Tablica Zleceń Gildii",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color(0xFFFFE594)
                    )
                    Text(
                        "Małe kroki, regularne czytanie",
                        fontSize = 11.sp,
                        color = Color(0xFFEAD4B4)
                    )
                }
                Canvas(Modifier.size(16.dp)) {
                    val u = size.minDimension / 8f
                    drawRect(Color(0xFFE5BC54), Offset(1 * u, 1 * u), Size(6 * u, 6 * u))
                    drawRect(Color(0xFFFFF0B8), Offset(2 * u, 2 * u), Size(2 * u, 2 * u))
                }
            }
        }
        Surface(
            color = Color(0xFF3A2417).copy(alpha = .14f),
            shape = RoundedCornerShape(corner),
            border = BorderStroke(2.dp, Color(0xFF7B4F30).copy(alpha = .55f))
        ) {
            Column(
                Modifier.fillMaxWidth().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReadingGame.quests.forEach { quest ->
                    val amount = quest.progress(stats)
                    val claimed = ReadingGame.claimedQuest(context, quest, today)
                    val fraction = (amount.toFloat() / quest.target.coerceAtLeast(1)).coerceIn(0f, 1f)
                    Surface(
                        color = colors.surface,
                        shape = RoundedCornerShape(corner),
                        border = BorderStroke(1.5.dp, Color(0xFF9C6B43).copy(alpha = .45f))
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(13.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(10.dp)
                                        .background(
                                            if (claimed) Color(0xFF4CA874)
                                            else if (amount >= quest.target) Color(0xFFE5BC54)
                                            else Color(0xFFC84248)
                                        )
                                )
                                Text(quest.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(
                                    "+${quest.sparks} ✦ · +${quest.xpMinutes} XP",
                                    color = colors.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                if (quest.weekly) "Zlecenie tygodniowe · zwój gildii" else "Zlecenie dzienne · przypięte",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                            PixelSegmentBar(
                                fraction = fraction,
                                activeColor = if (amount >= quest.target) Color(0xFF4CA874) else colors.primary,
                                trackColor = colors.surfaceVariant,
                                borderColor = Color(0xFF7B4F30).copy(alpha = .55f),
                                modifier = Modifier.fillMaxWidth().height(10.dp)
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
    }
}

@Composable
private fun GuildBossChallengesSection(
    bossState: GuildBossState,
    onClaimVictory: (BossQuest) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val corner = if (isPixelStyled) 0.dp else 16.dp
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Wyzwania Bossów", fontSize = 20.sp, fontFamily = FontFamily.Serif)
                Text(
                    "Każda minuta lektury i sesji Focus zadaje obrażenia bossom gildii.",
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant
                )
            }
            Surface(
                color = colors.primaryContainer,
                shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 8.dp),
                border = BorderStroke(1.dp, colors.primary.copy(alpha = .4f))
            ) {
                Text(
                    "${bossState.defeatedCount}/${bossState.bosses.size} pokonanych",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimaryContainer
                )
            }
        }
        bossState.bosses.forEach { entry ->
            val boss = entry.boss
            Surface(
                color = if (entry.defeated) colors.primaryContainer.copy(alpha = .55f) else colors.surfaceVariant,
                shape = RoundedCornerShape(corner),
                border = BorderStroke(
                    if (entry.readyToClaim) 2.dp else 1.dp,
                    if (entry.readyToClaim) Color(0xFFE5BC54) else colors.outline.copy(alpha = .45f)
                )
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PixelBossEmblem(bossId = boss.id, defeated = entry.defeated, modifier = Modifier.size(44.dp))
                        Column(Modifier.weight(1f)) {
                            Text(boss.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                "${boss.title} · min. poz. ${boss.minLevel}",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Text(
                            "+${boss.rewardSparks} ✦\n+${boss.rewardXpMinutes} XP",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary
                        )
                    }
                    PixelSegmentBar(
                        fraction = if (entry.defeated) 0f else entry.hpFraction,
                        activeColor = Color(0xFFD64550),
                        trackColor = Color(0xFF281F36),
                        borderColor = Color(0xFFE5BC54).copy(alpha = .6f),
                        modifier = Modifier.fillMaxWidth().height(12.dp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val clamped = entry.damageMinutes.coerceAtMost(boss.targetMinutes)
                        Text(
                            if (entry.defeated) "Boss pokonany! Łup odebrany."
                            else "Obrażenia: $clamped / ${boss.targetMinutes} min (pozostało ${entry.remainingMinutes} min)",
                            modifier = Modifier.weight(1f),
                            fontSize = 11.sp,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            enabled = entry.readyToClaim,
                            onClick = { onClaimVictory(boss) },
                            shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 10.dp)
                        ) {
                            Text(
                                when {
                                    entry.defeated -> "Pokonany ✓"
                                    entry.readyToClaim -> "Odbierz łup"
                                    !entry.unlocked -> "Poz. ${boss.minLevel}"
                                    else -> "W walce"
                                },
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PetAurasSection(
    pet: ReaderPet,
    sparks: Int,
    equippedAura: PetAura,
    onSelect: (PetAura) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val owned = ReadingGame.ownedAuras(context)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Aury pupila (32×32)", fontSize = 16.sp, fontFamily = FontFamily.Serif)
        Text(
            "Pikselowe cząsteczki i runy otaczające Twojego towarzysza.",
            fontSize = 11.sp,
            color = colors.onSurfaceVariant
        )
        PetAura.entries.forEach { aura ->
            val isOwned = aura == PetAura.NONE || aura.id in owned
            val isActive = aura == equippedAura
            val canAfford = isOwned || sparks >= aura.cost
            Surface(
                shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 14.dp),
                color = if (isActive) colors.primaryContainer else colors.surfaceVariant,
                border = if (isActive) BorderStroke(1.5.dp, colors.primary) else null
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .background(Color(0xFF241D35))
                            .border(1.dp, Color(0xFFE5BC54).copy(alpha = .55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (aura != PetAura.NONE) {
                            PixelAuraCanvas(
                                auraId = aura.id,
                                animated = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        CompanionPortrait(
                            pet = pet,
                            modifier = Modifier.size(40.dp),
                            animated = false,
                            reducedMotion = true
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(aura.label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(aura.description, fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        enabled = !isActive && canAfford,
                        onClick = { onSelect(aura) },
                        shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 10.dp)
                    ) {
                        Text(
                            when {
                                isActive -> "Aktywna ✓"
                                isOwned -> "Wybierz"
                                else -> "✦ ${aura.cost}"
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
private fun RoomRelicsSection(
    sparks: Int,
    equippedRelics: Set<String>,
    onToggle: (RoomRelic) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val owned = ReadingGame.ownedRelics(context)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Meblowanie Sanktuarium (6 Reliktów)", fontSize = 18.sp, fontFamily = FontFamily.Serif)
        Text(
            "Kolekcjonerskie relikty 64×36 widoczne na stałe w pokoiku Twojego pupila.",
            fontSize = 12.sp,
            color = colors.onSurfaceVariant
        )
        ReadingGame.relics.forEach { relic ->
            val isOwned = relic.id in owned
            val isEquipped = relic.id in equippedRelics
            val canClick = isOwned || sparks >= relic.cost
            Surface(
                shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 14.dp),
                color = if (isEquipped) colors.primaryContainer else colors.surfaceVariant,
                border = if (isEquipped) BorderStroke(1.5.dp, colors.primary) else null
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelRelicIcon(relicId = relic.id, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(relic.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(relic.description, fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        enabled = canClick,
                        onClick = { onToggle(relic) },
                        shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 10.dp)
                    ) {
                        Text(
                            when {
                                isEquipped -> "W pokoiku ✓"
                                isOwned -> "Ustaw"
                                else -> "Kup ✦ ${relic.cost}"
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
private fun PixelSegmentBar(
    fraction: Float,
    activeColor: Color,
    trackColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    segments: Int = 14
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Canvas(modifier) {
        val segs = segments.coerceAtLeast(4)
        val borderPx = 1.5.dp.toPx()
        drawRect(color = trackColor)
        val innerW = (size.width - borderPx * 2).coerceAtLeast(1f)
        val innerH = (size.height - borderPx * 2).coerceAtLeast(1f)
        val gap = 1.5.dp.toPx()
        val segW = ((innerW - gap * (segs - 1)) / segs).coerceAtLeast(1f)
        val filledCount = (clamped * segs).toInt().coerceIn(0, segs)
        val partial = (clamped * segs) - filledCount
        for (i in 0 until segs) {
            val left = borderPx + i * (segW + gap)
            val fillRatio = when {
                i < filledCount -> 1f
                i == filledCount && partial > 0.15f -> partial
                else -> 0f
            }
            if (fillRatio > 0f) {
                drawRect(
                    color = activeColor,
                    topLeft = Offset(left, borderPx),
                    size = Size(segW * fillRatio, innerH)
                )
            }
        }
        drawRect(borderColor, Offset.Zero, Size(size.width, borderPx))
        drawRect(borderColor, Offset(0f, size.height - borderPx), Size(size.width, borderPx))
        drawRect(borderColor, Offset.Zero, Size(borderPx, size.height))
        drawRect(borderColor, Offset(size.width - borderPx, 0f), Size(borderPx, size.height))
    }
}

@Composable
private fun PixelAuraCanvas(
    auraId: String,
    animated: Boolean,
    modifier: Modifier = Modifier
) {
    val layer = remember(auraId) { PremiumMascotArt.auraLayer(auraId) } ?: return
    val frame: Int
    if (animated) {
        val transition = rememberInfiniteTransition(label = "aura-twinkle")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
            label = "aura-phase"
        )
        frame = phase.toInt() % 2
    } else {
        frame = 0
    }
    Canvas(modifier) {
        val cell = size.minDimension / 32f
        val ox = (size.width - cell * 32f) / 2f
        val oy = (size.height - cell * 32f) / 2f
        for (y in layer.rows.indices) {
            val row = layer.rows[y]
            for (x in row.indices) {
                val ch = row[x]
                val hex = layer.palette[ch] ?: continue
                val clean = hex.removePrefix("#")
                val rgb = clean.toLongOrNull(16) ?: 0xFFFFFFL
                val alpha = if (animated && (x + y + frame) % 3 == 0) 0.55f else 1f
                val dy = if (animated && frame == 1 && y < 27) -1 else 0
                drawRect(
                    color = Color((0xFF000000L or rgb).toInt()).copy(alpha = alpha),
                    topLeft = Offset(ox + x * cell, oy + (y + dy) * cell),
                    size = Size(cell + 0.5f, cell + 0.5f)
                )
            }
        }
    }
}

@Composable
private fun PixelRelicIcon(
    relicId: String,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier
            .background(Color(0xFF281F36))
            .border(1.dp, Color(0xFFE5BC54).copy(alpha = .5f))
    ) {
        val u = size.minDimension / 12f
        fun p(x: Int, y: Int, w: Int, h: Int, c: Color) {
            drawRect(c, Offset(x * u, y * u), Size(w * u + 0.4f, h * u + 0.4f))
        }
        when (relicId) {
            "alchemist_globe" -> {
                p(3, 2, 6, 6, Color(0xFF44B8CC))
                p(4, 3, 2, 2, Color(0xFFB8FFF4))
                p(6, 5, 2, 2, Color(0xFF66C874))
                p(2, 4, 1, 3, Color(0xFFE5BC54))
                p(9, 4, 1, 3, Color(0xFFE5BC54))
                p(4, 8, 4, 2, Color(0xFFC6963C))
                p(3, 10, 6, 1, Color(0xFF8C5E22))
            }
            "astronomer_telescope" -> {
                p(2, 3, 7, 2, Color(0xFFD6A84C))
                p(2, 3, 2, 2, Color(0xFF8CE4FF))
                p(8, 4, 2, 2, Color(0xFF566EB0))
                p(5, 5, 2, 5, Color(0xFF9C6E38))
                p(3, 8, 2, 3, Color(0xFF7A5226))
                p(7, 8, 2, 3, Color(0xFF7A5226))
            }
            "bonsai_tree" -> {
                p(3, 2, 6, 3, Color(0xFF4CA86C))
                p(2, 3, 3, 2, Color(0xFF7AE092))
                p(7, 4, 3, 2, Color(0xFF7AE092))
                p(4, 2, 1, 1, Color(0xFFF6A8C8))
                p(5, 5, 2, 3, Color(0xFF6A442C))
                p(3, 8, 6, 3, Color(0xFF466C92))
            }
            "pendulum_clock" -> {
                p(3, 1, 6, 10, Color(0xFF6B3E28))
                p(4, 2, 4, 3, Color(0xFFF8EED2))
                p(5, 3, 1, 1, Color(0xFF281F36))
                p(4, 6, 4, 4, Color(0xFF2A1B16))
                p(5, 7, 2, 2, Color(0xFFE5BC54))
            }
            "scroll_rack" -> {
                p(2, 2, 8, 8, Color(0xFF6A4228))
                p(3, 3, 6, 2, Color(0xFFF4E6C2))
                p(5, 3, 2, 2, Color(0xFFC83C4C))
                p(3, 6, 6, 2, Color(0xFFF4E6C2))
                p(6, 6, 2, 2, Color(0xFFC83C4C))
            }
            else -> {
                p(2, 4, 8, 6, Color(0xFF3A3448))
                p(3, 3, 6, 2, Color(0xFF56E898))
                p(4, 2, 1, 1, Color(0xFFAEFFD0))
                p(7, 1, 1, 2, Color(0xFFAEFFD0))
                p(3, 10, 2, 1, Color(0xFFE8602E))
                p(7, 10, 2, 1, Color(0xFFFFCA52))
            }
        }
    }
}

@Composable
private fun PixelBossEmblem(
    bossId: String,
    defeated: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier
            .background(if (defeated) Color(0xFF22362D) else Color(0xFF2B1C28))
            .border(1.5.dp, if (defeated) Color(0xFF58C88C) else Color(0xFFE5BC54).copy(alpha = .75f))
    ) {
        val u = size.minDimension / 12f
        fun p(x: Int, y: Int, w: Int, h: Int, c: Color) {
            drawRect(c, Offset(x * u, y * u), Size(w * u + 0.4f, h * u + 0.4f))
        }
        when (bossId) {
            "distraction_golem" -> {
                p(3, 2, 6, 8, Color(0xFF70788E))
                p(2, 4, 2, 5, Color(0xFF565E72))
                p(8, 4, 2, 5, Color(0xFF565E72))
                p(4, 4, 1, 1, Color(0xFF76E4FF))
                p(7, 4, 1, 1, Color(0xFF76E4FF))
                p(5, 6, 2, 2, Color(0xFF98F0FF))
            }
            "oblivion_archmage" -> {
                p(3, 1, 6, 3, Color(0xFF4A3278))
                p(2, 4, 8, 6, Color(0xFF2A1D48))
                p(4, 5, 1, 1, Color(0xFFE688FF))
                p(7, 5, 1, 1, Color(0xFFE688FF))
                p(9, 2, 1, 8, Color(0xFFE5BC54))
                p(9, 1, 2, 2, Color(0xFF9AE8FF))
            }
            else -> {
                p(2, 2, 2, 2, Color(0xFFE5BC54))
                p(8, 2, 2, 2, Color(0xFFE5BC54))
                p(3, 3, 6, 7, Color(0xFFC83C4C))
                p(4, 5, 1, 1, Color(0xFFFFE678))
                p(7, 5, 1, 1, Color(0xFFFFE678))
                p(4, 7, 4, 2, Color(0xFFF28A3C))
            }
        }
        if (defeated) {
            p(1, 5, 10, 2, Color(0xFF58C88C).copy(alpha = .75f))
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
    val tierSummary = remember(stats, unlockedCount) { ReadingGame.tierProgressSummary(context, stats) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("$unlockedCount / ${ReadingGame.achievements.size} osiągnięć", style = MaterialTheme.typography.titleLarge)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AchievementTier.entries.forEach { tier ->
                val (done, total) = tierSummary[tier] ?: (0 to 0)
                val badgeBg = when (tier) {
                    AchievementTier.BRONZE -> Color(0xFFB87333).copy(alpha = .18f)
                    AchievementTier.SILVER -> Color(0xFFA8B2C2).copy(alpha = .22f)
                    AchievementTier.GOLD -> Color(0xFFE5BC54).copy(alpha = .22f)
                    AchievementTier.DIAMOND -> Color(0xFF76D6F4).copy(alpha = .22f)
                }
                Surface(color = badgeBg, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        "${tier.badgeSymbol} ${tier.label}: $done/$total",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                }
            }
        }
        ReadingGame.achievements.forEach { achievement ->
            val progress = achievement.progress(stats)
            val earned = ReadingGame.isAchievementComplete(context, achievement, stats)
            val claimed = ReadingGame.claimedAchievement(context, achievement.id)
            val hiddenSecret = achievement.secret && !earned
            val tierColor = when (achievement.tier) {
                AchievementTier.BRONZE -> Color(0xFFB87333)
                AchievementTier.SILVER -> Color(0xFF7D899C)
                AchievementTier.GOLD -> Color(0xFFC89624)
                AchievementTier.DIAMOND -> Color(0xFF2896B8)
            }
            Surface(
                color = if (earned) colors.primaryContainer else colors.surfaceVariant,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (hiddenSecret) "?" else if (earned) achievement.tier.badgeSymbol else "◇",
                        fontSize = 22.sp,
                        color = if (hiddenSecret) colors.onSurfaceVariant else tierColor
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                if (hiddenSecret) "Sekretne osiągnięcie · ???" else achievement.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                color = tierColor.copy(alpha = .18f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    if (achievement.secret) "Sekret · ${achievement.tier.label}" else achievement.tier.label,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = tierColor
                                )
                            }
                        }
                        Text(
                            if (hiddenSecret) "Czytaj o nietypowej porze lub odkrywaj nowe formaty, aby je odblokować." else achievement.description,
                            fontSize = 11.sp,
                            color = colors.onSurfaceVariant
                        )
                        if (!hiddenSecret) {
                            Text(
                                "${progress.coerceAtMost(achievement.required)}/${achievement.required}",
                                fontSize = 10.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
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
internal fun RoomAtmosphereSelector(
    selected: RoomAtmosphere,
    onSelect: (RoomAtmosphere) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Pora dnia i pogoda pokoiku", fontSize = 16.sp, fontFamily = FontFamily.Serif)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RoomAtmosphere.entries.forEach { item ->
                FilterChip(
                    selected = selected == item,
                    onClick = { onSelect(item) },
                    label = { Text(item.label, fontSize = 12.sp) }
                )
            }
        }
        Text(
            "Tryb Auto dopasowuje światło pokoiku do lokalnej godziny.",
            fontSize = 11.sp,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
internal fun PetAccessoriesSection(
    pet: ReaderPet,
    sparks: Int,
    equippedId: String,
    onSelect: (PetAccessory) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Akcesoria pupila (32×32)", fontSize = 16.sp, fontFamily = FontFamily.Serif)
        ReadingGame.accessories.forEach { acc ->
            val unlocked = ReadingGame.isAccessoryUnlocked(context, acc.id)
            val equipped = equippedId == acc.id
            val achievementUnlocked = acc.unlockAchievementId != null &&
                (ReadingGame.isSecretUnlocked(context, acc.unlockAchievementId) ||
                    ReadingGame.claimedAchievement(context, acc.unlockAchievementId))
            val canUnlock = !unlocked && (achievementUnlocked || sparks >= acc.cost)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (equipped) colors.primaryContainer else colors.surfaceVariant,
                border = if (equipped) BorderStroke(1.dp, colors.primary.copy(alpha = .45f)) else null
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompanionPortrait(
                        pet = pet,
                        modifier = Modifier.size(44.dp),
                        animated = false,
                        reducedMotion = true,
                        accessoryId = acc.id
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(acc.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(acc.description, fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        enabled = unlocked || canUnlock,
                        onClick = { onSelect(acc) },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            when {
                                equipped -> "Założone ✓"
                                unlocked -> "Załóż"
                                achievementUnlocked -> "Odbierz"
                                else -> "✦ ${acc.cost}"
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
internal fun FocusTimerCard(
    modifier: Modifier = Modifier,
    onSessionCompleted: (minutes: Int, xpMinutes: Int, sparksAwarded: Int) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var selectedMinutes by remember { mutableIntStateOf(ReadingGame.focusMinutesOptions[1]) }
    var remainingSeconds by remember(selectedMinutes) { mutableIntStateOf(selectedMinutes * 60) }
    var running by remember { mutableStateOf(false) }
    var completedText by remember { mutableStateOf("") }

    LaunchedEffect(running, selectedMinutes) {
        if (!running) return@LaunchedEffect
        while (running && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        if (running && remainingSeconds <= 0) {
            running = false
            val xp = ReadingGame.completeFocusSession(context, selectedMinutes)
            val sparks = ReadingGame.focusSparksReward(selectedMinutes)
            completedText = "Ukończono $selectedMinutes min! +$xp min XP · +$sparks ✦"
            onSessionCompleted(selectedMinutes, xp, sparks)
            remainingSeconds = selectedMinutes * 60
        }
    }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val formatted = "%02d:%02d".format(mins, secs)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = .24f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Tryb Focus (Pomodoro)", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(
                        "Premia 1.5× XP: +${ReadingGame.focusXpReward(selectedMinutes)} min XP · +${ReadingGame.focusSparksReward(selectedMinutes)} ✦",
                        fontSize = 11.sp,
                        color = colors.primary
                    )
                }
                Text(
                    formatted,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = colors.onSurface
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadingGame.focusMinutesOptions.forEach { option ->
                    FilterChip(
                        selected = selectedMinutes == option,
                        enabled = !running,
                        onClick = {
                            selectedMinutes = option
                            completedText = ""
                        },
                        label = { Text("$option min", fontSize = 12.sp) }
                    )
                }
            }
            if (completedText.isNotBlank()) {
                Text(completedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.primary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        completedText = ""
                        running = !running
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (running) "Pauza" else "Rozpocznij Focus", fontSize = 12.sp)
                }
                OutlinedButton(
                    enabled = running || remainingSeconds != selectedMinutes * 60,
                    onClick = {
                        running = false
                        remainingSeconds = selectedMinutes * 60
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Resetuj", fontSize = 12.sp)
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
    onPetTap: (() -> Unit)? = null,
    atmosphere: RoomAtmosphere = RoomAtmosphere.AUTO,
    accessoryId: String = "",
    remainingMinutesToNextLevel: Long? = null,
    latestBookTitle: String = "",
    equippedRelics: Set<String> = emptySet(),
    auraId: String = "none"
) {
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val activeSet = remember(equippedDecorations, decorationId) {
        equippedDecorations.ifEmpty { setOf(decorationId) }
    }
    val resolvedAtm = remember(atmosphere) {
        RoomAtmosphere.resolveForHour(atmosphere, LocalTime.now().hour)
    }
    val dusk = when (resolvedAtm) {
        RoomAtmosphere.MORNING, RoomAtmosphere.GOLDEN_HOUR -> false
        RoomAtmosphere.NIGHT, RoomAtmosphere.RAIN, RoomAtmosphere.SNOW -> true
        RoomAtmosphere.AUTO -> "window" in activeSet || "cosmos" in activeSet || "crystals" in activeSet
    }
    var roomDialogue by remember { mutableStateOf("") }

    val frameTick: Int
    if (animated && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "habitat-flicker")
        val step by transition.animateFloat(
            initialValue = 0f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
            label = "habitat-step"
        )
        frameTick = step.toInt() % 4
    } else {
        frameTick = 0
    }
    val fireTick = frameTick % 2

    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(if (isPixelStyled) 0.dp else 16.dp))
            .border(
                2.dp,
                Color(0xFFE5BC54).copy(alpha = if (isPixelStyled) .80f else .55f),
                RoundedCornerShape(if (isPixelStyled) 0.dp else 16.dp)
            ),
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

            // 1. Upper library wall / atmosphere backdrop
            val wallTop = when (resolvedAtm) {
                RoomAtmosphere.GOLDEN_HOUR -> Color(0xFF533344)
                RoomAtmosphere.MORNING -> Color(0xFF47374B)
                RoomAtmosphere.RAIN -> Color(0xFF21293E)
                RoomAtmosphere.SNOW -> Color(0xFF242D45)
                else -> if (dusk) Color(0xFF1D1B34) else Color(0xFF3E2E42)
            }
            val wallMid = when (resolvedAtm) {
                RoomAtmosphere.GOLDEN_HOUR -> Color(0xFF6B414D)
                RoomAtmosphere.MORNING -> Color(0xFF5D4655)
                RoomAtmosphere.RAIN -> Color(0xFF2C3650)
                RoomAtmosphere.SNOW -> Color(0xFF313C58)
                else -> if (dusk) Color(0xFF282546) else Color(0xFF523C4A)
            }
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
                    val bright = (idx + fireTick) % 2 == 0
                    px(sx, sy, 1, 1, if (bright) Color(0xFFFFF3B8) else Color(0xFFB4D8FF))
                }
                px(31, 3, 2, 2, Color(0xFFFFE592))
            }

            // 4. Layer: Window (reflects RoomAtmosphere: Morning / Golden Hour / Night / Rain / Snow)
            if ("window" in activeSet) {
                px(15, 4, 10, 13, Color(0xFF4E3958))
                val skyColor = when (resolvedAtm) {
                    RoomAtmosphere.MORNING -> Color(0xFF73B0E8)
                    RoomAtmosphere.GOLDEN_HOUR -> Color(0xFFE6864E)
                    RoomAtmosphere.RAIN -> Color(0xFF2B4166)
                    RoomAtmosphere.SNOW -> Color(0xFF4B6D9A)
                    else -> Color(0xFF1A2D5A)
                }
                px(16, 5, 8, 11, skyColor)
                when (resolvedAtm) {
                    RoomAtmosphere.MORNING -> {
                        px(21, 6, 2, 2, Color(0xFFFFF1A8))
                        px(17, 8, 3, 1, Color(0xFFFFFFFF).copy(alpha = .8f))
                    }
                    RoomAtmosphere.GOLDEN_HOUR -> {
                        px(16, 12, 8, 4, Color(0xFFF6C26E))
                        px(19, 10, 2, 2, Color(0xFFFFF2B2))
                    }
                    RoomAtmosphere.SNOW -> {
                        px(16, 14, 8, 2, Color(0xFFEBF4FF))
                        px(17, 7, 1, 1, Color(0xFFFFFFFF))
                        px(21, 9, 1, 1, Color(0xFFFFFFFF))
                    }
                    RoomAtmosphere.RAIN -> {
                        px(17, 6, 3, 2, Color(0xFF4D668F))
                        px(20, 9, 1, 2, Color(0xFF9CD4FF))
                        px(17, 12, 1, 2, Color(0xFF9CD4FF))
                    }
                    else -> {
                        px(20, 6, 2, 3, Color(0xFFFBE9A4))
                        px(21, 7, 1, 1, skyColor)
                        px(17, 7, 1, 1, Color(0xFFFFFFFF))
                        px(18, 11, 1, 1, Color(0xFFB8DCFF))
                    }
                }
                // Mullions & sill
                px(19, 5, 1, 11, Color(0xFF5C4568))
                px(16, 10, 8, 1, Color(0xFF5C4568))
                px(14, 17, 12, 1, if (resolvedAtm == RoomAtmosphere.SNOW) Color(0xFFE4F0FF) else Color(0xFF8C6B7C))
                // Floor light patch
                val floorTint = when (resolvedAtm) {
                    RoomAtmosphere.MORNING -> Color(0xFFFFF3BA).copy(alpha = .18f)
                    RoomAtmosphere.GOLDEN_HOUR -> Color(0xFFFFAC54).copy(alpha = .24f)
                    else -> Color(0xFF8AA8E6).copy(alpha = .16f)
                }
                px(16, 27, 7, 3, floorTint)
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
                px(4, 22, 4, 2, Color(0xFFE8D8B2))
                px(9, 22, 2, 2, Color(0xFFE5BC54))
            }

            // 6. Layer: Fireplace (warm stone hearth & flickering pixel fire)
            if ("fireplace" in activeSet) {
                val fx = if ("window" in activeSet) 26 else 15
                px(fx, 15, 11, 11, Color(0xFF584E5C))
                px(fx - 1, 14, 13, 1, Color(0xFF8C7264))
                px(fx + 2, 18, 7, 8, Color(0xFF221A24))
                px(fx + 3, 24, 5, 1, Color(0xFF5A3422))
                px(fx + 3, 21, 5, 3, Color(0xFFE24C28))
                px(fx + 4, 20 + fireTick, 3, 3 - fireTick, Color(0xFFF89C34))
                px(fx + 5, 21 - fireTick, 1, 2, Color(0xFFFFE678))
                px(fx + 1, 26, 9, 3, Color(0xFFFFA844).copy(alpha = if (fireTick == 0) .20f else .14f))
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
                px(43, 9, 10, 8, Color(0xFFFFDC7A).copy(alpha = if (fireTick == 0) .18f else .14f))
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
                px(53, 15, 2, 3, Color(0xFF56D496))
                px(53, 14, 2, 1, Color(0xFFDCEEF8))
                px(56, 16, 2, 2, Color(0xFFE86CA8))
                px(59, 15, 1, 3, Color(0xFFF6EAD0))
                px(59, 13 + fireTick, 1, 2 - fireTick, Color(0xFFFFDE68))
            }

            // 10a. Sanctuary Room Relics (6 collectible 64x36 pixel relics)
            if ("scroll_rack" in equippedRelics) {
                px(14, 19, 7, 7, Color(0xFF4B2D1E))
                px(15, 20, 5, 5, Color(0xFF70452E))
                px(15, 20, 5, 2, Color(0xFFF3E4BF))
                px(17, 20, 1, 2, Color(0xFFC83C4C))
                px(15, 23, 5, 2, Color(0xFFE8D5A8))
                px(18, 23, 1, 2, Color(0xFFC83C4C))
            }
            if ("pendulum_clock" in equippedRelics) {
                px(37, 5, 5, 16, Color(0xFF44261A))
                px(38, 6, 3, 14, Color(0xFF693E2A))
                px(38, 7, 3, 3, Color(0xFFF8EED2))
                px(39, 8, 1, 1, Color(0xFF281F36))
                px(38, 11, 3, 8, Color(0xFF231618))
                val bobX = if (fireTick == 0) 38 else 40
                px(39, 12, 1, 4, Color(0xFFD6A84C))
                px(bobX, 16, 2, 2, Color(0xFFFFE57A))
            }
            if ("alchemist_globe" in equippedRelics) {
                px(5, 32, 4, 1, Color(0xFF8C5E22))
                px(6, 31, 2, 1, Color(0xFFC6963C))
                px(4, 27, 1, 4, Color(0xFFE5BC54))
                px(9, 27, 1, 4, Color(0xFFE5BC54))
                px(5, 26, 4, 5, Color(0xFF3DAEC4))
                px(6, 27, 1, 1, Color(0xFFC8FFF4))
                px(7, 28, 2, 2, Color(0xFF68CE78))
                if (fireTick == 0) px(6, 25, 2, 1, Color(0xFFFFF0A8))
            }
            if ("mystic_cauldron" in equippedRelics) {
                px(13, 32, 4, 1, Color(0xFFE8602E))
                px(14, 32, 2, 1, Color(0xFFFFCF54))
                px(12, 28, 6, 4, Color(0xFF332D42))
                px(13, 27, 4, 2, Color(0xFF56E898))
                px(13 + fireTick, 25 - fireTick, 1, 1, Color(0xFFA8FFD0))
                px(16 - fireTick, 26 - fireTick, 1, 1, Color(0xFFD09CFF))
            }
            if ("astronomer_telescope" in equippedRelics) {
                px(47, 29, 1, 4, Color(0xFF8C6230))
                px(46, 30, 1, 3, Color(0xFF6E4A22))
                px(49, 30, 1, 3, Color(0xFF6E4A22))
                px(45, 25, 2, 2, Color(0xFF96E8FF))
                px(46, 26, 3, 2, Color(0xFFE5BC54))
                px(48, 27, 3, 2, Color(0xFF4B629C))
            }
            if ("bonsai_tree" in equippedRelics) {
                px(57, 31, 5, 2, Color(0xFF3D5E7E))
                px(58, 30, 3, 1, Color(0xFF5A84AA))
                px(59, 28, 1, 3, Color(0xFF613D28))
                px(57, 26, 5, 2, Color(0xFF428856))
                px(56, 27, 3, 1, Color(0xFF6EC882))
                px(59, 25, 3, 2, Color(0xFF7BE08E))
                px(58, 26, 1, 1, Color(0xFFF6A8C8))
                px(60, 26, 1, 1, Color(0xFFF6A8C8))
            }

            // 10b. Atmospheric Sky Tint & Weather (Golden Hour glow, Rain, Snow)
            when (resolvedAtm) {
                RoomAtmosphere.MORNING -> {
                    px(0, 0, 64, 26, Color(0xFFFFF4C8).copy(alpha = .06f))
                }
                RoomAtmosphere.GOLDEN_HOUR -> {
                    px(0, 0, 64, 26, Color(0xFFFF9E44).copy(alpha = .12f))
                }
                RoomAtmosphere.NIGHT -> {
                    px(0, 0, 64, 26, Color(0xFF12183A).copy(alpha = .12f))
                }
                RoomAtmosphere.RAIN -> {
                    px(0, 0, 64, 36, Color(0xFF1A2848).copy(alpha = .14f))
                    val drops = listOf(7 to 3, 14 to 7, 19 to 1, 25 to 9, 34 to 4, 42 to 8, 51 to 2, 58 to 6)
                    drops.forEachIndexed { idx, (dx, baseY) ->
                        val ry = (baseY + frameTick * 6 + idx * 3) % 30
                        px(dx, ry, 1, 2, Color(0xFF9AD4FF).copy(alpha = .72f))
                    }
                }
                RoomAtmosphere.SNOW -> {
                    px(0, 0, 64, 36, Color(0xFFDCEBFF).copy(alpha = .06f))
                    val flakes = listOf(5 to 2, 12 to 6, 18 to 11, 27 to 4, 35 to 9, 44 to 3, 52 to 8, 59 to 5)
                    flakes.forEachIndexed { idx, (fx, baseY) ->
                        val sy = (baseY + frameTick * 5 + idx * 2) % 32
                        val sx = (fx + (if (frameTick % 2 == 0) 0 else 1)) % 63
                        px(sx, sy, 1, 1, Color(0xFFFFFFFF).copy(alpha = .85f))
                    }
                }
                RoomAtmosphere.AUTO -> Unit
            }

            // 11. Retro-RPG corner brackets & stepped pixel frame
            val gold = Color(0xFFE5BC54)
            px(1, 1, 3, 1, gold); px(1, 1, 1, 3, gold)
            px(60, 1, 3, 1, gold); px(62, 1, 1, 3, gold)
            px(1, 34, 3, 1, gold); px(1, 32, 1, 3, gold)
            px(60, 34, 3, 1, gold); px(62, 32, 1, 3, gold)
            if (isPixelStyled) {
                val trimDark = Color(0xFF1F182C)
                px(0, 0, 2, 1, trimDark); px(0, 0, 1, 2, trimDark)
                px(62, 0, 2, 1, trimDark); px(63, 0, 1, 2, trimDark)
                px(0, 35, 2, 1, trimDark); px(0, 34, 1, 2, trimDark)
                px(62, 35, 2, 1, trimDark); px(63, 34, 1, 2, trimDark)
            }
        }

        // Interactive room zones (bookshelf & fireplace)
        Row(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .weight(0.24f)
                    .fillMaxHeight()
                    .then(
                        if ("bookshelf" in activeSet) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClickLabel = "Półka z książkami"
                            ) {
                                roomDialogue = if (latestBookTitle.isNotBlank()) {
                                    "Półka: Ostatnie lektury · $latestBookTitle"
                                } else {
                                    "Półka: Ostatnie lektury"
                                }
                            }
                        } else Modifier
                    )
            )
            Box(
                Modifier
                    .weight(0.22f)
                    .fillMaxHeight()
                    .then(
                        if ("fireplace" in activeSet) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClickLabel = "Kominek"
                            ) {
                                roomDialogue = "Kominek: Trzaskające płomienie · +nastrój"
                            }
                        } else Modifier
                    )
            )
            Spacer(Modifier.weight(0.54f))
        }

        // Centered pixel mascot + 32x32 pixel aura
        Box(
            modifier = Modifier
                .size(portraitSize)
                .align(Alignment.Center)
                .offset(y = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (auraId.isNotBlank() && auraId != "none") {
                PixelAuraCanvas(
                    auraId = auraId,
                    animated = animated && !reducedMotion,
                    modifier = Modifier.fillMaxSize()
                )
            }
            PremiumCompanionPortrait(
                pet = pet,
                modifier = Modifier.fillMaxSize(),
                animated = animated,
                reducedMotion = reducedMotion,
                reactionKey = reactionKey,
                sleeping = sleeping,
                accessoryId = accessoryId,
                onTap = if (onPetTap != null) {
                    {
                        val rem = remainingMinutesToNextLevel ?: 15L
                        roomDialogue = "${pet.name}: Jeszcze $rem min do poziomu!"
                        onPetTap()
                    }
                } else {
                    {
                        val rem = remainingMinutesToNextLevel ?: 15L
                        roomDialogue = "${pet.name}: Jeszcze $rem min do poziomu!"
                    }
                }
            )
        }

        if (roomDialogue.isNotBlank()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { roomDialogue = "" },
                color = Color(0xFF1F182C).copy(alpha = .90f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFFE5BC54).copy(alpha = .75f))
            ) {
                Text(
                    roomDialogue,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFFFEEBD),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Bottom-left RPG habitat badge
        val badgeShape = RoundedCornerShape(if (isPixelStyled) 0.dp else 6.dp)
        Surface(
            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
            color = Color(0xFF1F182C).copy(alpha = .78f),
            shape = badgeShape,
            border = BorderStroke(1.dp, Color(0xFFE5BC54).copy(alpha = .5f))
        ) {
            val totalProps = activeSet.size + equippedRelics.size
            val baseLabel = if (totalProps > 1) {
                if (equippedRelics.isNotEmpty()) {
                    "POKÓJ RPG · ${activeSet.size} DEK. · ${equippedRelics.size} REL."
                } else {
                    "POKÓJ RPG · ${activeSet.size} DEKORACJI"
                }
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
            val atmTag = if (atmosphere != RoomAtmosphere.AUTO) " · ${atmosphere.label.uppercase()}" else ""
            Text(
                baseLabel + atmTag,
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
