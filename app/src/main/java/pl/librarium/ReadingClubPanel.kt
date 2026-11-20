package pl.librarium

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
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
import pl.librarium.reader.PixelSfxEngine
import pl.librarium.reader.SfxTone
import java.time.LocalTime

/** Device-local reading club summary card + 16-bit RPG modal dialog (compatible with existing home & UI tests). */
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
    val unlocked = ReadingGame.achievements.count { ReadingGame.isAchievementComplete(context, it, stats) }
    val today = stats.calendarDate
    val safePetLevel = if (ReadingRewards.isPetUnlocked(context, selectedPetLevel, stats.level)) {
        selectedPetLevel
    } else {
        selectedPetLevel.coerceIn(1, stats.level)
    }
    val pet = ReadingRewards.petForLevel(safePetLevel)
    val rewardProgress = remember(stats.lifetimeMinutes) { ReadingRewards.progress(stats.lifetimeMinutes * 60L) }
    val giftReady = remember(revision) { ReadingGame.canClaimDailyPetGift(context, today) }
    val claimedChests = remember(revision) { ReadingGame.claimedWorldChests(context) }
    val focusSessions = remember(revision) { ReadingGame.focusSessionsTotal(context) }
    val activeBuffs = remember(revision) { ReadingAlchemy.activeBuffs(context) }
    val shieldCount = remember(revision) { ReadingAlchemy.streakShieldCount(context) }
    val boostCharges = remember(revision) { ReadingAlchemy.sparksBoostCharges(context) }
    val claimGift: () -> Unit = {
        val gift = ReadingGame.claimDailyPetGift(context, today)
        revision++
        if (gift.claimed) {
            PixelSfxEngine.play(context, SfxTone.GIFT_CHIME)
            toast = "Dar Chowańca: +${gift.sparksAwarded} ✦ i +${gift.xpMinutesAwarded} min XP!"
        }
    }

    PixelPanelSurface(
        modifier = modifier.fillMaxWidth(),
        containerColor = colors.surface,
        borderColor = Color(0xFFE5BC54),
        shadowColor = colors.onBackground.copy(alpha = 0.34f)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PixelIcon16(
                            kind = PixelIconKind.SHIELD,
                            tint = colors.primary,
                            secondaryTint = Color(0xFFE5BC54),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "KLUB CZYTELNIKA",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.2.sp,
                            color = colors.primary
                        )
                    }
                    Text(
                        "Twój mały czytelniczy świat",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = colors.onSurface
                    )
                    Text(
                        "$unlocked osiągnięć · ${ReadingGame.quests.count { it.progress(stats) >= it.target }} ukończonych zadań",
                        color = colors.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
                PixelPanelSurface(
                    containerColor = colors.primaryContainer,
                    borderColor = Color(0xFFE5BC54),
                    shadowColor = colors.onBackground.copy(alpha = 0.25f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        PixelIcon16(
                            kind = PixelIconKind.SPARK,
                            tint = colors.primary,
                            secondaryTint = Color(0xFFFFE594),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "$sparks iskier",
                            color = colors.onPrimaryContainer,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            ReadingHabitatPreview(
                pet = pet,
                decorationId = equipped,
                reducedMotion = reducedMotion,
                modifier = Modifier.fillMaxWidth().height(215.dp),
                equippedDecorations = equippedSet,
                moodLabel = "${careState.mood}% · ${careState.moodLabel}",
                atmosphere = atmosphere,
                accessoryId = equippedAccessory,
                remainingMinutesToNextLevel = rewardProgress.remainingMinutes,
                latestBookTitle = latestBookTitle,
                equippedRelics = equippedRelics,
                auraId = equippedAura.id,
                rewardLevel = stats.level,
                mood = careState.mood,
                streak = stats.streak,
                giftAvailable = giftReady,
                onClaimGift = claimGift
            )
            PixelRpgButton(
                text = "Otwórz pokoik, zadania i osiągnięcia",
                onClick = { open = true },
                icon = PixelIconKind.SCROLL,
                primary = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (open) Dialog(
        onDismissRequest = { open = false },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        PixelPanelSurface(
            modifier = Modifier
                .fillMaxWidth(.94f)
                .widthIn(max = 940.dp)
                .fillMaxHeight(.90f),
            containerColor = colors.surface,
            borderColor = Color(0xFFE5BC54),
            shadowColor = Color(0xFF140D06)
        ) {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelIcon16(
                                kind = PixelIconKind.CROWN,
                                tint = Color(0xFFE5BC54),
                                secondaryTint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                "Klub czytelnika",
                                fontSize = 22.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                        }
                        Text(
                            "Poziom ${stats.level}  ·  ✦ $sparks iskier  ·  Humor ${careState.mood}%",
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                    PixelRpgButton(
                        text = "Zamknij",
                        onClick = { open = false },
                        icon = PixelIconKind.CLOSE,
                        primary = false
                    )
                }
                val dialogTabs = listOf(
                    "Pokój & Akcesoria" to PixelIconKind.COMPANION,
                    "Zadania" to PixelIconKind.SCROLL,
                    "Osiągnięcia" to PixelIconKind.CROWN
                )
                if (LocalConfiguration.current.screenWidthDp >= 560) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        dialogTabs.forEachIndexed { index, (tabLabel, icon) ->
                            PixelRpgChip(
                                label = tabLabel,
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                leadingIcon = icon
                            )
                        }
                    }
                } else {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            dialogTabs.take(2).forEachIndexed { index, (tabLabel, icon) ->
                                PixelRpgChip(
                                    label = tabLabel,
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    leadingIcon = icon
                                )
                            }
                        }
                        PixelRpgChip(
                            label = dialogTabs[2].first,
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            leadingIcon = dialogTabs[2].second
                        )
                    }
                }
                if (toast.isNotBlank()) {
                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.primaryContainer,
                        borderColor = colors.primary
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelIcon16(
                                kind = PixelIconKind.SPARK,
                                tint = colors.primary,
                                secondaryTint = Color(0xFFE5BC54),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                toast,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onPrimaryContainer
                            )
                        }
                    }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            var petReaction by remember { mutableIntStateOf(0) }
                            var sleeping by remember { mutableStateOf(false) }
                            var zoomed by remember { mutableStateOf(false) }
                            ReadingHabitatPreview(
                                pet = pet,
                                decorationId = equipped,
                                reducedMotion = reducedMotion,
                                modifier = Modifier.fillMaxWidth().height(
                                    if (LocalConfiguration.current.screenWidthDp >= 720) 320.dp else 240.dp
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
                                rewardLevel = stats.level,
                                mood = careState.mood,
                                streak = stats.streak,
                                zoomed = zoomed,
                                giftAvailable = giftReady,
                                onClaimGift = claimGift,
                                onPetTap = {
                                    sleeping = false
                                    petReaction++
                                    PixelSfxEngine.play(context, SfxTone.PET_PURR)
                                    val res = ReadingGame.petPet(context, today)
                                    revision++
                                    toast = if (res.xpMinutesAwarded > 0) {
                                        "Pogłaskano pupila! +${res.xpMinutesAwarded} min XP"
                                    } else {
                                        "Pupil mruczy z radości!"
                                    }
                                }
                            )
                            PetTryOnStrip(
                                zoomed = zoomed,
                                onChangeAccessory = {
                                    val next = ReadingGame.cycleEquippedAccessory(context)
                                    revision++
                                    toast = "Założono: ${next.name}"
                                },
                                onChangeAura = {
                                    val next = ReadingGame.cycleEquippedAura(context)
                                    revision++
                                    toast = if (next == PetAura.NONE) "Wyłączono aurę pupila" else "Aktywowano aurę: ${next.label}"
                                },
                                onToggleZoom = { zoomed = !zoomed }
                            )
                            PetCareActionRow(
                                careState = careState,
                                sparks = sparks,
                                sleeping = sleeping,
                                onPet = {
                                    sleeping = false
                                    petReaction++
                                    PixelSfxEngine.play(context, SfxTone.PET_PURR)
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
                            AlchemyLabSection(
                                sparks = sparks,
                                activeBuffs = activeBuffs,
                                shieldCount = shieldCount,
                                boostCharges = boostCharges,
                                onBrew = { elixir ->
                                    val (ok, msg) = brewElixirAction(context, elixir)
                                    if (ok) revision++
                                    toast = msg
                                }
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
                            Text(
                                "Udekoruj pokoik RPG",
                                fontSize = 18.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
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
                            ReadingWorldMapCard(
                                stats = stats,
                                pet = pet,
                                accessoryId = equippedAccessory,
                                auraId = equippedAura.id,
                                claimedChests = claimedChests,
                                onClaimChest = { region ->
                                    val awarded = ReadingGame.claimWorldMapChest(context, region.id, stats)
                                    if (awarded > 0) {
                                        PixelSfxEngine.play(context, SfxTone.CHEST_OPEN)
                                        revision++
                                        toast = "Skrzynia: ${region.name} · +$awarded ✦"
                                    }
                                }
                            )
                            HeroAttributesCard(stats = stats, focusSessions = focusSessions)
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

/** Dedicated full-screen 16-bit Retro-RPG Club tab ("Klub RPG"). */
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
    val unlockedCount = ReadingGame.achievements.count { ReadingGame.isAchievementComplete(context, it, stats) }
    val safePetLevel = if (ReadingRewards.isPetUnlocked(context, selectedPetLevel, rewardLevel.level)) {
        selectedPetLevel
    } else {
        selectedPetLevel.coerceIn(1, rewardLevel.level)
    }
    val currentPet = ReadingRewards.petForLevel(safePetLevel)
    var zoomed by remember { mutableStateOf(false) }
    val giftReady = remember(revision) { ReadingGame.canClaimDailyPetGift(context, today) }
    val claimedChests = remember(revision) { ReadingGame.claimedWorldChests(context) }
    val focusSessions = remember(revision) { ReadingGame.focusSessionsTotal(context) }
    val activeBuffs = remember(revision) { ReadingAlchemy.activeBuffs(context) }
    val shieldCount = remember(revision) { ReadingAlchemy.streakShieldCount(context) }
    val boostCharges = remember(revision) { ReadingAlchemy.sparksBoostCharges(context) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (wide) 32.dp else 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Retro-RPG Hero Banner & Habitat Stage framed in double gold/oak 9-slice RPG border
        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            containerColor = colors.surface,
            borderColor = Color(0xFFE5BC54),
            shadowColor = colors.onBackground.copy(alpha = 0.34f)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelIcon16(
                                kind = PixelIconKind.SPARK,
                                tint = colors.primary,
                                secondaryTint = Color(0xFFE5BC54),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "KLUB RPG · BIBLIOTEKA TOWARZYSZA",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            currentPet.name,
                            fontFamily = FontFamily.Monospace,
                            fontSize = if (wide) 26.sp else 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            "Poziom ${rewardLevel.level}  ·  ${rewardLevel.currentMinutes}/${rewardLevel.minutesToNextLevel} min XP do nast. poziomu  ·  Seria ${stats.streak} dni",
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                    PixelPanelSurface(
                        containerColor = colors.primaryContainer,
                        borderColor = Color(0xFFE5BC54),
                        shadowColor = colors.onBackground.copy(alpha = 0.25f)
                    ) {
                        Column(
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PixelIcon16(
                                    kind = PixelIconKind.SPARK,
                                    tint = colors.primary,
                                    secondaryTint = Color(0xFFFFE594),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    "✦ $sparks",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = colors.onPrimaryContainer
                                )
                            }
                            Text(
                                "Iskry RPG",
                                fontSize = 10.sp,
                                color = colors.onPrimaryContainer.copy(alpha = 0.78f)
                            )
                        }
                    }
                }

                PixelSegmentedProgress(
                    fraction = rewardLevel.fraction,
                    segments = 16,
                    activeColor = colors.primary,
                    trackColor = colors.surfaceVariant,
                    borderColor = Color(0xFFE5BC54),
                    modifier = Modifier.fillMaxWidth().height(15.dp)
                )

                ReadingHabitatPreview(
                    pet = currentPet,
                    decorationId = equipped,
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (wide) 330.dp else 250.dp),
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
                    rewardLevel = rewardLevel.level,
                    mood = careState.mood,
                    streak = stats.streak,
                    zoomed = zoomed,
                    giftAvailable = giftReady,
                    onClaimGift = {
                        val gift = ReadingGame.claimDailyPetGift(context, today)
                        revision++
                        onStateChanged()
                        if (gift.claimed) {
                            PixelSfxEngine.play(context, SfxTone.GIFT_CHIME)
                            toast = "Dar Chowańca: +${gift.sparksAwarded} ✦ i +${gift.xpMinutesAwarded} min XP!"
                        }
                    },
                    onPetTap = {
                        sleeping = false
                        petReaction++
                        PixelSfxEngine.play(context, SfxTone.PET_PURR)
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

                PetTryOnStrip(
                    zoomed = zoomed,
                    onChangeAccessory = {
                        val next = ReadingGame.cycleEquippedAccessory(context)
                        revision++
                        onStateChanged()
                        toast = "Założono: ${next.name}"
                    },
                    onChangeAura = {
                        val next = ReadingGame.cycleEquippedAura(context)
                        revision++
                        onStateChanged()
                        toast = if (next == PetAura.NONE) "Wyłączono aurę pupila" else "Aktywowano aurę: ${next.label}"
                    },
                    onToggleZoom = { zoomed = !zoomed }
                )

                PetCareActionRow(
                    careState = careState,
                    sparks = sparks,
                    sleeping = sleeping,
                    onPet = {
                        sleeping = false
                        petReaction++
                        PixelSfxEngine.play(context, SfxTone.PET_PURR)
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
                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.primaryContainer,
                        borderColor = colors.primary
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelIcon16(
                                kind = PixelIconKind.SPARK,
                                tint = colors.primary,
                                secondaryTint = Color(0xFFE5BC54),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                toast,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // RPG Sub-navigation
        val clubTabs = listOf(
            "Pokoik" to PixelIconKind.CANDLE,
            "Zadania" to PixelIconKind.SCROLL,
            "Osiągnięcia" to PixelIconKind.CROWN,
            "Sklep i pupile" to PixelIconKind.POTION
        )
        if (LocalConfiguration.current.screenWidthDp >= 560) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                clubTabs.forEachIndexed { index, (label, icon) ->
                    PixelRpgChip(
                        label = label,
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        leadingIcon = icon
                    )
                }
            }
        } else {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    clubTabs.subList(0, 2).forEachIndexed { index, (label, icon) ->
                        PixelRpgChip(
                            label = label,
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            leadingIcon = icon,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    clubTabs.subList(2, 4).forEachIndexed { offset, (label, icon) ->
                        val index = offset + 2
                        PixelRpgChip(
                            label = label,
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            leadingIcon = icon,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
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
                Text(
                    "Dekoracje pokoiku (${equippedSet.size} aktywnych)",
                    fontSize = 18.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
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
                ReadingWorldMapCard(
                    stats = stats,
                    pet = currentPet,
                    accessoryId = equippedAccessory,
                    auraId = equippedAura.id,
                    claimedChests = claimedChests,
                    onClaimChest = { region ->
                        val awarded = ReadingGame.claimWorldMapChest(context, region.id, stats)
                        if (awarded > 0) {
                            PixelSfxEngine.play(context, SfxTone.CHEST_OPEN)
                            revision++
                            onStateChanged()
                            toast = "Skrzynia: ${region.name} · +$awarded ✦"
                        }
                    }
                )
                HeroAttributesCard(stats = stats, focusSessions = focusSessions)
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
                AlchemyLabSection(
                    sparks = sparks,
                    activeBuffs = activeBuffs,
                    shieldCount = shieldCount,
                    boostCharges = boostCharges,
                    onBrew = { elixir ->
                        val (ok, msg) = brewElixirAction(context, elixir)
                        if (ok) {
                            revision++
                            onStateChanged()
                        }
                        toast = msg
                    }
                )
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
        PixelRpgButton(
            text = if (careState.petsToday < 3) "Pogłaszcz (+2 XP)" else "Pogłaszcz",
            onClick = onPet,
            icon = PixelIconKind.HEART,
            primary = false
        )
        PixelRpgButton(
            text = if (careState.freeTreatAvailable) {
                "Przysmak (Darmowy +5 XP)"
            } else {
                "Przysmak (${ReadingGame.PAID_TREAT_COST} ✦ · +4 XP)"
            },
            onClick = onFeed,
            icon = PixelIconKind.POTION,
            primary = true,
            enabled = careState.freeTreatAvailable || sparks >= ReadingGame.PAID_TREAT_COST
        )
        PixelRpgButton(
            text = if (sleeping) "Obudź" else "Uśpij",
            onClick = onToggleSleep,
            icon = PixelIconKind.CANDLE,
            primary = false
        )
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
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (isEquipped) colors.primaryContainer else colors.surfaceVariant,
                borderColor = if (isEquipped) Color(0xFFE5BC54) else colors.outline
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelIcon16(
                        kind = if (isEquipped) PixelIconKind.CHECKLIST else if (!available) PixelIconKind.LOCK else PixelIconKind.CANDLE,
                        tint = if (isEquipped) Color(0xFFE5BC54) else colors.primary,
                        secondaryTint = colors.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(decor.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(decor.description, fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    PixelRpgButton(
                        text = when {
                            isEquipped -> "W pokoiku ✓"
                            !available -> "Lv. ${decor.unlockLevel}"
                            owned -> "Ustaw"
                            else -> "✦ ${decor.cost}"
                        },
                        onClick = { onToggle(decor) },
                        icon = when {
                            isEquipped -> PixelIconKind.CHECKLIST
                            !available -> PixelIconKind.LOCK
                            owned -> null
                            else -> PixelIconKind.SPARK
                        },
                        primary = owned && !isEquipped,
                        enabled = available && (owned || sparks >= decor.cost)
                    )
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
        // Oak-and-gold Guild Quest Board Header
        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            containerColor = Color(0xFF4A2E1E),
            borderColor = Color(0xFFE5BC54),
            shadowColor = Color(0xFF1F120A)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PixelIcon16(
                    kind = PixelIconKind.SCROLL,
                    tint = Color(0xFFFFE594),
                    secondaryTint = Color(0xFFE5BC54),
                    modifier = Modifier.size(20.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        "Drewniana Tablica Zleceń Gildii",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color(0xFFFFE594)
                    )
                    Text(
                        "Małe kroki, regularne czytanie · przypięte zwoje",
                        fontSize = 11.sp,
                        color = Color(0xFFEAD4B4)
                    )
                }
                PixelIcon16(
                    kind = PixelIconKind.SWORD,
                    tint = Color(0xFFFFE594),
                    secondaryTint = Color(0xFFC8504B),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Cork/oak notice board frame containing quest parchment cards
        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            containerColor = Color(0xFF563722).copy(alpha = 0.24f),
            borderColor = Color(0xFF7B4F30),
            shadowColor = Color(0xFF28160C).copy(alpha = 0.35f)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReadingGame.quests.forEach { quest ->
                    val amount = quest.progress(stats)
                    val claimed = ReadingGame.claimedQuest(context, quest, today)
                    val ready = amount >= quest.target && !claimed
                    val fraction = (amount.toFloat() / quest.target.coerceAtLeast(1)).coerceIn(0f, 1f)
                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.surface,
                        borderColor = if (ready) Color(0xFFE5BC54) else Color(0xFF8C5B38)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Wax pin + quest pixel icon
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(
                                            when {
                                                claimed -> Color(0xFF274A36)
                                                ready -> Color(0xFF584014)
                                                else -> Color(0xFF4A2024)
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            when {
                                                claimed -> Color(0xFF58C88C)
                                                ready -> Color(0xFFE5BC54)
                                                else -> Color(0xFFC84248)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PixelIcon16(
                                        kind = when {
                                            claimed -> PixelIconKind.CHECKLIST
                                            ready -> PixelIconKind.SPARK
                                            else -> PixelIconKind.SCROLL
                                        },
                                        tint = when {
                                            claimed -> Color(0xFF6FE4A2)
                                            ready -> Color(0xFFFFE594)
                                            else -> Color(0xFFF3D5C0)
                                        },
                                        secondaryTint = Color(0xFFE5BC54),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    quest.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "+${quest.sparks} ✦ · +${quest.xpMinutes} XP",
                                    fontFamily = FontFamily.Monospace,
                                    color = colors.primary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                if (quest.weekly) "Zlecenie tygodniowe · zwój gildii" else "Zlecenie dzienne · przypięte",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                            PixelSegmentedProgress(
                                fraction = fraction,
                                segments = 14,
                                activeColor = if (amount >= quest.target) Color(0xFF4CA874) else colors.primary,
                                trackColor = colors.surfaceVariant,
                                borderColor = Color(0xFF7B4F30),
                                modifier = Modifier.fillMaxWidth().height(14.dp)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${amount.coerceAtMost(quest.target)}/${quest.target} ${quest.unitLabel}",
                                    modifier = Modifier.weight(1f),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = colors.onSurfaceVariant
                                )
                                PixelRpgButton(
                                    text = if (claimed) "Odebrano" else "Odbierz",
                                    onClick = { onClaim(quest) },
                                    icon = if (claimed) PixelIconKind.CHECKLIST else PixelIconKind.SPARK,
                                    primary = ready,
                                    enabled = ready
                                )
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelIcon16(
                kind = PixelIconKind.BOSS_SKULL,
                tint = Color(0xFFD64550),
                secondaryTint = Color(0xFFE5BC54),
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Wyzwania Bossów",
                    fontSize = 18.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Każda minuta lektury i sesji Focus zadaje obrażenia bossom gildii.",
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant
                )
            }
            PixelPanelSurface(
                containerColor = colors.primaryContainer,
                borderColor = Color(0xFFE5BC54)
            ) {
                Text(
                    "${bossState.defeatedCount}/${bossState.bosses.size} pokonanych",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimaryContainer
                )
            }
        }
        bossState.bosses.forEach { entry ->
            val boss = entry.boss
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (entry.defeated) colors.primaryContainer.copy(alpha = 0.65f) else colors.surfaceVariant,
                borderColor = when {
                    entry.readyToClaim -> Color(0xFFE5BC54)
                    entry.defeated -> Color(0xFF4CA874)
                    else -> Color(0xFF9C3E4A)
                },
                shadowColor = Color(0xFF1A0E16).copy(alpha = 0.35f)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PixelBossPortrait(
                            bossId = boss.id,
                            defeated = entry.defeated,
                            modifier = Modifier.size(56.dp)
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PixelIcon16(
                                    kind = if (entry.defeated) PixelIconKind.CROWN else PixelIconKind.BOSS_SKULL,
                                    tint = if (entry.defeated) Color(0xFF4CA874) else Color(0xFFD64550),
                                    secondaryTint = Color(0xFFE5BC54),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    boss.name,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Text(
                                "${boss.title} · min. poz. ${boss.minLevel}",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                        PixelPanelSurface(
                            containerColor = Color(0xFF281F36),
                            borderColor = Color(0xFFE5BC54)
                        ) {
                            Column(
                                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    "+${boss.rewardSparks} ✦",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFE594)
                                )
                                Text(
                                    "+${boss.rewardXpMinutes} XP",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF9CD9C9)
                                )
                            }
                        }
                    }
                    PixelSegmentedProgress(
                        fraction = if (entry.defeated) 0f else entry.hpFraction,
                        segments = 16,
                        activeColor = Color(0xFFD64550),
                        trackColor = Color(0xFF281F36),
                        borderColor = Color(0xFFE5BC54),
                        modifier = Modifier.fillMaxWidth().height(16.dp)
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
                        PixelRpgButton(
                            text = when {
                                entry.defeated -> "Pokonany ✓"
                                entry.readyToClaim -> "Odbierz łup"
                                !entry.unlocked -> "Poz. ${boss.minLevel}"
                                else -> "W walce"
                            },
                            onClick = { onClaimVictory(boss) },
                            icon = when {
                                entry.defeated -> PixelIconKind.CROWN
                                entry.readyToClaim -> PixelIconKind.SWORD
                                !entry.unlocked -> PixelIconKind.LOCK
                                else -> PixelIconKind.SHIELD
                            },
                            primary = entry.readyToClaim,
                            enabled = entry.readyToClaim
                        )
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
    val owned = ReadingGame.ownedAuras(context)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Aury pupila (32×32)",
            fontSize = 16.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Pikselowe cząsteczki i runy otaczające Twojego towarzysza.",
            fontSize = 11.sp,
            color = colors.onSurfaceVariant
        )
        PetAura.entries.forEach { aura ->
            val isOwned = aura == PetAura.NONE || aura.id in owned
            val isActive = aura == equippedAura
            val canAfford = isOwned || sparks >= aura.cost
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (isActive) colors.primaryContainer else colors.surfaceVariant,
                borderColor = if (isActive) Color(0xFFE5BC54) else colors.outline
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .background(Color(0xFF241D35))
                            .border(1.5.dp, Color(0xFFE5BC54)),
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
                        Text(aura.label, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(aura.description, fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    PixelRpgButton(
                        text = when {
                            isActive -> "Aktywna ✓"
                            isOwned -> "Wybierz"
                            else -> "✦ ${aura.cost}"
                        },
                        onClick = { onSelect(aura) },
                        icon = when {
                            isActive -> PixelIconKind.CHECKLIST
                            isOwned -> PixelIconKind.SPARK
                            else -> PixelIconKind.POTION
                        },
                        primary = !isActive && isOwned,
                        enabled = !isActive && canAfford
                    )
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
    val owned = ReadingGame.ownedRelics(context)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Meblowanie Sanktuarium (6 Reliktów)",
            fontSize = 17.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Kolekcjonerskie relikty 64×36 widoczne na stałe w pokoiku Twojego pupila.",
            fontSize = 12.sp,
            color = colors.onSurfaceVariant
        )
        ReadingGame.relics.forEach { relic ->
            val isOwned = relic.id in owned
            val isEquipped = relic.id in equippedRelics
            val canClick = isOwned || sparks >= relic.cost
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (isEquipped) colors.primaryContainer else colors.surfaceVariant,
                borderColor = if (isEquipped) Color(0xFFE5BC54) else colors.outline
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelRelicIcon(relicId = relic.id, modifier = Modifier.size(42.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(relic.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(relic.description, fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    PixelRpgButton(
                        text = when {
                            isEquipped -> "W pokoiku ✓"
                            isOwned -> "Ustaw"
                            else -> "Kup ✦ ${relic.cost}"
                        },
                        onClick = { onToggle(relic) },
                        icon = when {
                            isEquipped -> PixelIconKind.CHECKLIST
                            isOwned -> null
                            else -> PixelIconKind.SPARK
                        },
                        primary = !isEquipped && isOwned,
                        enabled = canClick
                    )
                }
            }
        }
    }
}

@Composable
internal fun PixelAuraCanvas(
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
            .border(1.5.dp, Color(0xFFE5BC54))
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

private val BOSS_GOLEM_GRID = listOf(
    "....11111111....",
    "...1222222221...",
    "..122332233221..",
    "..122442244221..",
    "..122222222221..",
    ".11222555522211.",
    "1221225665221221",
    "1231225555221321",
    "1221222222221221",
    "111.12233221.111",
    "....12222221....",
    "....12211221....",
    "...1221..1221...",
    "...1221..1221...",
    "..11111..11111..",
    "................"
)

private val BOSS_DRAGON_GRID = listOf(
    "..5..........5..",
    "..55..1111..55..",
    "...5122222215...",
    "..112232232211..",
    ".12224422442221.",
    ".12222222222221.",
    "1221226666221221",
    "12.1266556621.21",
    "1..1226666221..1",
    "...1222552221...",
    "....12255221....",
    "...1221..1221...",
    "...1221..1221...",
    "..1551....1551..",
    "................",
    "................"
)

private val BOSS_ARCHMAGE_GRID = listOf(
    "......1111......",
    ".....122221.....",
    "....12233221..5.",
    "...1222222221565",
    "..11111111111.5.",
    "...177777771..4.",
    "..17744774471.4.",
    "..17777777771.4.",
    "..12225555221.4.",
    ".12222255222214.",
    ".12212222221214.",
    ".12.12255221.14.",
    "....12222221..4.",
    "...1222222221.4.",
    "...1111111111...",
    "................"
)

@Composable
private fun PixelBossPortrait(
    bossId: String,
    defeated: Boolean,
    modifier: Modifier = Modifier
) {
    val grid = when (bossId) {
        "distraction_golem" -> BOSS_GOLEM_GRID
        "oblivion_archmage" -> BOSS_ARCHMAGE_GRID
        else -> BOSS_DRAGON_GRID
    }
    val palette = when (bossId) {
        "distraction_golem" -> mapOf(
            '1' to Color(0xFF1A1E2B),
            '2' to Color(0xFF68728C),
            '3' to Color(0xFF94A0BE),
            '4' to Color(0xFF5CE8FF),
            '5' to Color(0xFF39A6C8),
            '6' to Color(0xFFD6FFFF)
        )
        "oblivion_archmage" -> mapOf(
            '1' to Color(0xFF161028),
            '2' to Color(0xFF472C75),
            '3' to Color(0xFF6B48A8),
            '4' to Color(0xFFE5BC54),
            '5' to Color(0xFFE67AFF),
            '6' to Color(0xFF8CE8FF),
            '7' to Color(0xFF1F1638)
        )
        else -> mapOf(
            '1' to Color(0xFF280D16),
            '2' to Color(0xFFC83546),
            '3' to Color(0xFFEA5B64),
            '4' to Color(0xFFFFEA78),
            '5' to Color(0xFFE5BC54),
            '6' to Color(0xFFF08A3C)
        )
    }
    Canvas(
        modifier
            .background(if (defeated) Color(0xFF1C3028) else Color(0xFF241722))
            .border(2.dp, if (defeated) Color(0xFF58C88C) else Color(0xFFE5BC54))
    ) {
        val unit = size.minDimension / 16f
        val ox = (size.width - unit * 16f) / 2f
        val oy = (size.height - unit * 16f) / 2f

        // Subtle pixel checkerboard dungeon backdrop
        for (y in 0 until 16) {
            for (x in 0 until 16) {
                if ((x + y) % 2 == 0) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.04f),
                        topLeft = Offset(ox + x * unit, oy + y * unit),
                        size = Size(unit, unit)
                    )
                }
            }
        }

        for (y in grid.indices) {
            val row = grid[y]
            for (x in row.indices) {
                val baseColor = palette[row[x]] ?: continue
                val drawColor = if (defeated) baseColor.copy(alpha = 0.55f) else baseColor
                drawRect(
                    color = drawColor,
                    topLeft = Offset(ox + x * unit, oy + y * unit),
                    size = Size(unit + 0.4f, unit + 0.4f)
                )
            }
        }
        if (defeated) {
            // Crisp diagonal pixel victory slash
            for (i in 2..13) {
                drawRect(
                    color = Color(0xFF58C88C),
                    topLeft = Offset(ox + i * unit, oy + (15 - i) * unit),
                    size = Size(unit * 1.4f, unit * 1.4f)
                )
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
    val tierSummary = remember(stats, unlockedCount) { ReadingGame.tierProgressSummary(context, stats) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelIcon16(
                kind = PixelIconKind.CROWN,
                tint = Color(0xFFE5BC54),
                secondaryTint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                "$unlockedCount / ${ReadingGame.achievements.size} osiągnięć",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AchievementTier.entries.forEach { tier ->
                val (done, total) = tierSummary[tier] ?: (0 to 0)
                val tierColor = when (tier) {
                    AchievementTier.BRONZE -> Color(0xFFB87333)
                    AchievementTier.SILVER -> Color(0xFF8C97A8)
                    AchievementTier.GOLD -> Color(0xFFE5BC54)
                    AchievementTier.DIAMOND -> Color(0xFF5CC4E6)
                }
                PixelPanelSurface(
                    containerColor = tierColor.copy(alpha = 0.16f),
                    borderColor = tierColor
                ) {
                    Text(
                        "${tier.badgeSymbol} ${tier.label}: $done/$total",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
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
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (earned) colors.primaryContainer else colors.surfaceVariant,
                borderColor = if (earned) tierColor else colors.outline
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(if (hiddenSecret) colors.surface else tierColor.copy(alpha = 0.22f))
                            .border(1.5.dp, if (hiddenSecret) colors.outline else tierColor),
                        contentAlignment = Alignment.Center
                    ) {
                        PixelIcon16(
                            kind = when {
                                hiddenSecret -> PixelIconKind.LOCK
                                earned -> PixelIconKind.CROWN
                                else -> PixelIconKind.SHIELD
                            },
                            tint = if (hiddenSecret) colors.onSurfaceVariant else tierColor,
                            secondaryTint = Color(0xFFFFE594),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                if (hiddenSecret) "Sekretne osiągnięcie · ???" else achievement.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Box(
                                modifier = Modifier
                                    .background(tierColor.copy(alpha = 0.18f))
                                    .border(1.dp, tierColor)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    if (achievement.secret) "Sekret · ${achievement.tier.label}" else achievement.tier.label,
                                    fontFamily = FontFamily.Monospace,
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
                                "${progress.coerceAtMost(achievement.required)}/${achievement.required} · +${achievement.xpMinutes} XP",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    PixelRpgButton(
                        text = if (claimed) "Odebrano" else "+${achievement.reward} ✦",
                        onClick = { onClaim(achievement) },
                        icon = if (claimed) PixelIconKind.CHECKLIST else PixelIconKind.SPARK,
                        primary = earned && !claimed,
                        enabled = earned && !claimed
                    )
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
        Text(
            "Pora dnia i pogoda pokoiku",
            fontSize = 16.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RoomAtmosphere.entries.forEach { item ->
                val icon = when (item) {
                    RoomAtmosphere.AUTO -> PixelIconKind.HOURGLASS
                    RoomAtmosphere.MORNING -> PixelIconKind.SPARK
                    RoomAtmosphere.GOLDEN_HOUR -> PixelIconKind.CANDLE
                    RoomAtmosphere.NIGHT -> PixelIconKind.FIRE
                    RoomAtmosphere.RAIN -> PixelIconKind.POTION
                    RoomAtmosphere.SNOW -> PixelIconKind.CROWN
                }
                PixelRpgChip(
                    label = item.label,
                    selected = selected == item,
                    onClick = { onSelect(item) },
                    leadingIcon = icon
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
        Text(
            "Akcesoria pupila (32×32)",
            fontSize = 16.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
        ReadingGame.accessories.forEach { acc ->
            val unlocked = ReadingGame.isAccessoryUnlocked(context, acc.id)
            val equipped = equippedId == acc.id
            val achievementUnlocked = acc.unlockAchievementId != null &&
                (ReadingGame.isSecretUnlocked(context, acc.unlockAchievementId) ||
                    ReadingGame.claimedAchievement(context, acc.unlockAchievementId))
            val canUnlock = !unlocked && (achievementUnlocked || sparks >= acc.cost)
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (equipped) colors.primaryContainer else colors.surfaceVariant,
                borderColor = if (equipped) Color(0xFFE5BC54) else colors.outline
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .background(Color(0xFF241D35))
                            .border(1.5.dp, Color(0xFFE5BC54)),
                        contentAlignment = Alignment.Center
                    ) {
                        CompanionPortrait(
                            pet = pet,
                            modifier = Modifier.size(42.dp),
                            animated = false,
                            reducedMotion = true,
                            accessoryId = acc.id
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(acc.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(acc.description, fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    PixelRpgButton(
                        text = when {
                            equipped -> "Założone ✓"
                            unlocked -> "Załóż"
                            achievementUnlocked -> "Odbierz"
                            else -> "✦ ${acc.cost}"
                        },
                        onClick = { onSelect(acc) },
                        icon = when {
                            equipped -> PixelIconKind.CHECKLIST
                            unlocked -> null
                            achievementUnlocked -> PixelIconKind.CROWN
                            else -> PixelIconKind.SPARK
                        },
                        primary = unlocked && !equipped,
                        enabled = unlocked || canUnlock
                    )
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

    PixelPanelSurface(
        modifier = modifier.fillMaxWidth(),
        containerColor = colors.surfaceVariant,
        borderColor = Color(0xFFE5BC54)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelIcon16(
                    kind = PixelIconKind.HOURGLASS,
                    tint = colors.primary,
                    secondaryTint = Color(0xFFE5BC54),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Tryb Focus (Pomodoro)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "Premia 1.5× XP: +${ReadingGame.focusXpReward(selectedMinutes)} min XP · +${ReadingGame.focusSparksReward(selectedMinutes)} ✦",
                        fontSize = 11.sp,
                        color = colors.primary
                    )
                }
                Box(
                    Modifier
                        .background(Color(0xFF1F182C))
                        .border(1.5.dp, Color(0xFFE5BC54))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        formatted,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color(0xFFFFE594)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadingGame.focusMinutesOptions.forEach { option ->
                    PixelRpgButton(
                        text = "$option min",
                        onClick = {
                            selectedMinutes = option
                            completedText = ""
                        },
                        primary = selectedMinutes == option,
                        enabled = !running
                    )
                }
            }
            if (completedText.isNotBlank()) {
                Text(completedText, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.primary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelRpgButton(
                    text = if (running) "Pauza" else "Rozpocznij Focus",
                    onClick = {
                        completedText = ""
                        running = !running
                    },
                    icon = PixelIconKind.HOURGLASS,
                    primary = true
                )
                PixelRpgButton(
                    text = "Resetuj",
                    onClick = {
                        running = false
                        remainingSeconds = selectedMinutes * 60
                    },
                    icon = PixelIconKind.CLOSE,
                    primary = false,
                    enabled = running || remainingSeconds != selectedMinutes * 60
                )
            }
        }
    }
}

private fun brewElixirAction(
    context: Context,
    elixir: AlchemyElixir
): Pair<Boolean, String> = if (ReadingAlchemy.brew(context, elixir)) {
    PixelSfxEngine.play(context, SfxTone.BREW_POTION)
    true to "Uwarzono: ${elixir.namePl} (-${elixir.cost} ✦)!"
} else {
    false to "Brakuje Iskier (potrzeba ${elixir.cost} ✦)"
}

/** 16-bit Alchemy Lab panel ("Pracownia Alchemii") showing the 4 RPG elixirs, active buffs, and Brew action. */
@Composable
internal fun AlchemyLabSection(
    sparks: Int,
    activeBuffs: List<ActiveBuff>,
    shieldCount: Int,
    boostCharges: Int,
    onBrew: (AlchemyElixir) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val columns = if (LocalConfiguration.current.screenWidthDp >= 560) 2 else 1
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            containerColor = Color(0xFF2B1C34),
            borderColor = Color(0xFFE5BC54),
            shadowColor = Color(0xFF140D1C)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PixelIcon16(
                    kind = PixelIconKind.POTION,
                    tint = Color(0xFF6FE4A2),
                    secondaryTint = Color(0xFFFFE594),
                    modifier = Modifier.size(22.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Pracownia Alchemii",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color(0xFFFFE594)
                    )
                    Text(
                        text = "Warz eliksiry XP, tarcze serii i zwoje za Iskry RPG.",
                        fontSize = 11.sp,
                        color = Color(0xFFEAD4B4)
                    )
                }
                Text(
                    text = "✦ $sparks",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color(0xFFFFE594)
                )
            }
        }
        ReadingAlchemy.elixirs.chunked(columns).forEach { rowElixirs ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowElixirs.forEach { elixir ->
                    val buff = activeBuffs.firstOrNull { it.elixir == elixir }
                    val statusBadge = when {
                        buff != null -> buff.remainingLabel.ifBlank { elixir.badgeLabel }
                        elixir == AlchemyElixir.STREAK_SHIELD && shieldCount > 0 -> "×$shieldCount"
                        elixir == AlchemyElixir.SPARKS_BOOST && boostCharges > 0 -> "×$boostCharges"
                        else -> null
                    }
                    val active = statusBadge != null
                    val canAfford = sparks >= elixir.cost
                    val elixirAccent = when (elixir) {
                        AlchemyElixir.STREAK_SHIELD -> Color(0xFF58C88C)
                        AlchemyElixir.XP_DOUBLE -> Color(0xFF53B6DF)
                        AlchemyElixir.SPARKS_BOOST -> Color(0xFFE5BC54)
                        AlchemyElixir.BOSS_BLADE -> Color(0xFFD64550)
                    }
                    PixelPanelSurface(
                        modifier = Modifier.weight(1f),
                        containerColor = if (active) colors.primaryContainer else colors.surfaceVariant,
                        borderColor = if (active) Color(0xFFE5BC54) else colors.outline
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(Color(0xFF241D35))
                                        .border(1.5.dp, elixirAccent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PixelIcon16(
                                        kind = PixelIconKind.POTION,
                                        tint = elixirAccent,
                                        secondaryTint = Color(0xFFFFF3BE),
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = elixir.namePl,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .background(elixirAccent.copy(alpha = 0.16f))
                                                .border(1.dp, elixirAccent)
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = elixir.badgeLabel,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = colors.onSurface
                                            )
                                        }
                                        if (statusBadge != null) {
                                            Box(
                                                modifier = Modifier
                                                    .background(Color(0xFF1F182C))
                                                    .border(1.dp, Color(0xFFE5BC54))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = "Aktywne: $statusBadge",
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 9.sp,
                                                    color = Color(0xFFFFE594)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Text(
                                text = elixir.description,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = colors.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    PixelIcon16(
                                        kind = PixelIconKind.SPARK,
                                        tint = Color(0xFFE5BC54),
                                        secondaryTint = Color(0xFFFFF3BE),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${elixir.cost} ✦",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (canAfford) colors.primary else colors.onSurfaceVariant
                                    )
                                }
                                PixelRpgButton(
                                    text = "Warz",
                                    onClick = { onBrew(elixir) },
                                    icon = PixelIconKind.POTION,
                                    primary = canAfford,
                                    enabled = canAfford
                                )
                            }
                        }
                    }
                }
                repeat(columns - rowElixirs.size) {
                    Spacer(Modifier.weight(1f))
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
        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            containerColor = Color(0xFF3E2618),
            borderColor = Color(0xFFE5BC54),
            shadowColor = Color(0xFF190E08)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PixelIcon16(
                    kind = PixelIconKind.POTION,
                    tint = Color(0xFFFFE594),
                    secondaryTint = Color(0xFF56E898),
                    modifier = Modifier.size(22.dp)
                )
                Column(Modifier.weight(1f)) {
                    PixelBitmapText(
                        text = "BAZAR GILDII",
                        color = Color(0xFFFFE594),
                        pixelSize = 2.dp
                    )
                    Text(
                        "Pupile towarzysze i barwy ksiąg",
                        fontSize = 12.sp,
                        color = Color(0xFFEAD4B4)
                    )
                }
                Text(
                    "✦ $sparks",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color(0xFFFFE594)
                )
            }
        }

        Text(
            "Pupile towarzysze",
            fontSize = 18.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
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
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (selected) colors.primaryContainer else colors.surfaceVariant,
                    borderColor = if (selected) Color(0xFFE5BC54) else colors.outline
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .background(Color(0xFF241D35))
                                .border(1.5.dp, if (selected) Color(0xFFE5BC54) else Color(0xFF6B5394)),
                            contentAlignment = Alignment.Center
                        ) {
                            CompanionPortrait(
                                pet = pet,
                                modifier = Modifier.size(44.dp),
                                animated = false,
                                reducedMotion = true
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pet.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                if (unlocked) "Odblokowany · Poziom $unlockLevel" else "Od poziomu $unlockLevel lub $cost ✦",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                        if (unlocked) {
                            PixelRpgButton(
                                text = if (selected) "Wybrany" else "Wybierz",
                                onClick = { onChoosePet(unlockLevel) },
                                icon = if (selected) PixelIconKind.CHECKLIST else PixelIconKind.COMPANION,
                                primary = !selected,
                                enabled = !selected
                            )
                        } else {
                            PixelRpgButton(
                                text = "Odblokuj ✦ $cost",
                                onClick = { onUnlockPet(unlockLevel) },
                                icon = PixelIconKind.SPARK,
                                primary = true,
                                enabled = sparks >= cost
                            )
                        }
                    }
                }
            }
        }

        // Crisp 2dp pixel divider
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
            Box(Modifier.width(42.dp).height(2.dp).background(Color(0xFFE5BC54)))
            Box(Modifier.weight(1f).height(2.dp).background(colors.outlineVariant))
        }

        Text(
            "Motywy interfejsu",
            fontSize = 18.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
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
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (active) colors.primaryContainer else colors.surfaceVariant,
                    borderColor = if (active) Color(0xFFE5BC54) else colors.outline
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(36.dp)
                                .background(Color(theme.swatchStart))
                                .border(2.dp, Color(theme.swatchEnd)),
                            contentAlignment = Alignment.Center
                        ) {
                            PixelIcon16(
                                kind = if (!unlocked) PixelIconKind.LOCK else PixelIconKind.PALETTE,
                                tint = Color.White,
                                secondaryTint = Color(theme.swatchEnd),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(theme.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                if (unlocked) "Dostępny" else "Poziom ${theme.requiredLevel} lub $cost ✦",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                        if (unlocked) {
                            PixelRpgButton(
                                text = if (active) "Aktywny" else "Użyj",
                                onClick = { onUnlockOrSelectTheme(theme.id) },
                                icon = if (active) PixelIconKind.CHECKLIST else PixelIconKind.PALETTE,
                                primary = !active,
                                enabled = !active
                            )
                        } else {
                            PixelRpgButton(
                                text = "Odblokuj ✦ $cost",
                                onClick = { onUnlockOrSelectTheme(theme.id) },
                                icon = PixelIconKind.SPARK,
                                primary = true,
                                enabled = sparks >= cost
                            )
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
    auraId: String = "none",
    rewardLevel: Int = pet.unlockLevel,
    mood: Int = 72,
    streak: Int = 0,
    zoomed: Boolean = false,
    giftAvailable: Boolean = false,
    onClaimGift: (() -> Unit)? = null
) {
    val activeSet = remember(equippedDecorations, decorationId) {
        equippedDecorations.ifEmpty { setOf(decorationId) }
    }
    val stage = ReadingGame.petEvolutionStage(rewardLevel)
    val speech = remember(pet.name, latestBookTitle, mood, streak) {
        ReadingGame.petDialogueLine(pet.name, latestBookTitle, mood, streak)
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
            .border(2.dp, Color(0xFF1F182C))
            .padding(2.dp)
            .border(2.dp, Color(0xFFE5BC54))
            .clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        val baseSize = when {
            maxHeight < 180.dp -> 108.dp
            maxHeight < 240.dp -> 150.dp
            else -> 196.dp
        }
        // ~1.65x enlarged companion, or a 2x close-up that may crop the room edges.
        val portraitSize = if (zoomed) {
            (baseSize * 2f).coerceAtMost(maxHeight * 1.1f)
        } else {
            (baseSize * 1.65f).coerceAtMost(maxHeight * 0.84f)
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
            val trimDark = Color(0xFF1F182C)
            px(0, 0, 2, 1, trimDark); px(0, 0, 1, 2, trimDark)
            px(62, 0, 2, 1, trimDark); px(63, 0, 1, 2, trimDark)
            px(0, 35, 2, 1, trimDark); px(0, 34, 1, 2, trimDark)
            px(62, 35, 2, 1, trimDark); px(63, 34, 1, 2, trimDark)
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
            PixelPetActivityProps(
                showCrystal = stage >= 2,
                modifier = Modifier.fillMaxSize(),
                steamFrame = frameTick
            )
        }

        if (roomDialogue.isBlank()) {
            val sideRoom = (maxWidth - portraitSize) / 2 - 14.dp
            val bubbleWidth = if (sideRoom >= 150.dp) sideRoom.coerceAtMost(230.dp) else maxWidth * 0.46f
            PixelSpeechBubble(
                speech,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 10.dp)
                    .width(bubbleWidth)
            )
        }

        if (roomDialogue.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .background(Color(0xFF1F182C).copy(alpha = 0.92f))
                    .border(1.5.dp, Color(0xFFE5BC54))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { roomDialogue = "" }
            ) {
                Text(
                    roomDialogue,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFEEBD),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Bottom row: RPG habitat badge + daily familiar gift button
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .background(Color(0xFF1F182C).copy(alpha = 0.84f))
                .border(1.5.dp, Color(0xFFE5BC54).copy(alpha = 0.72f))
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
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.8.sp,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFEEBD),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (giftAvailable && onClaimGift != null) {
            Spacer(Modifier.width(8.dp))
            PixelRpgButton(
                text = "[!] Dar Chowańca",
                onClick = onClaimGift,
                icon = PixelIconKind.SPARK,
                primary = true
            )
        }
        }

        if (moodLabel.isNotBlank()) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .background(Color(0xFF1F182C).copy(alpha = 0.84f))
                    .border(1.5.dp, Color(0xFFEF88B7).copy(alpha = 0.75f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PixelIcon16(
                    kind = PixelIconKind.HEART,
                    tint = Color(0xFFEF88B7),
                    secondaryTint = Color(0xFFFFD8E6),
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    moodLabel,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFD8E6)
                )
            }
        }
    }
}

/** Quick accessory & aura try-on strip placed directly under the enlarged companion portrait. */
@Composable
internal fun PetTryOnStrip(
    zoomed: Boolean,
    onChangeAccessory: () -> Unit,
    onChangeAura: () -> Unit,
    onToggleZoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelRpgButton(
            text = "Zmień kapelusz",
            onClick = onChangeAccessory,
            icon = PixelIconKind.CROWN,
            primary = false
        )
        PixelRpgButton(
            text = "Zmień aurę",
            onClick = onChangeAura,
            icon = PixelIconKind.SPARK,
            primary = false
        )
        PixelRpgChip(
            label = "Zbliżenie 2×",
            selected = zoomed,
            onClick = onToggleZoom,
            leadingIcon = PixelIconKind.SEARCH
        )
    }
}

/** Four 1..99 RPG hero attribute bars derived from the reader's real history. */
@Composable
internal fun HeroAttributesCard(
    stats: GameStats,
    focusSessions: Int,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val attrs = remember(stats, focusSessions) { ReadingGame.computeHeroAttributes(stats, focusSessions) }
    val rows = listOf(
        Triple("Mądrość (WIS)", attrs.wisdom, Color(0xFF7AB8F5)),
        Triple("Wytrwałość (STA)", attrs.stamina, Color(0xFFE87038)),
        Triple("Skupienie (FOC)", attrs.focus, Color(0xFFB486F4)),
        Triple("Erudycja (ERU)", attrs.erudition, Color(0xFF58C88C))
    )
    PixelPanelSurface(
        modifier = modifier.fillMaxWidth(),
        containerColor = colors.surface,
        borderColor = Color(0xFFE5BC54),
        shadowColor = colors.onBackground.copy(alpha = 0.30f)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelIcon16(
                    kind = PixelIconKind.SWORD,
                    tint = Color(0xFFE5BC54),
                    secondaryTint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        "Atrybuty bohatera",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        "Rosną razem z Twoją historią czytania.",
                        fontSize = 11.sp,
                        color = colors.onSurfaceVariant
                    )
                }
                PixelPanelSurface(containerColor = colors.primaryContainer, borderColor = Color(0xFFE5BC54)) {
                    Text(
                        "+${attrs.sparkBonusPercent}% Iskier",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = colors.onPrimaryContainer
                    )
                }
            }
            rows.forEach { (label, value, tint) ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            label,
                            modifier = Modifier.weight(1f),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            "Lv $value",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = tint
                        )
                    }
                    PixelSegmentedProgress(
                        fraction = value / 99f,
                        segments = 20,
                        activeColor = tint,
                        trackColor = colors.surfaceVariant,
                        borderColor = Color(0xFF7B4F30),
                        modifier = Modifier.fillMaxWidth().height(12.dp)
                    )
                }
            }
        }
    }
}

private val WORLD_MAP_NODES = listOf(
    0.09f to 0.70f,
    0.27f to 0.36f,
    0.45f to 0.68f,
    0.63f to 0.34f,
    0.80f to 0.66f,
    0.92f to 0.30f
)

/**
 * Pixel-art map of six reader-world regions. Regions open with lifetime minutes or chapters,
 * each hides a chest, and the user's companion stands at the current frontier.
 */
@Composable
internal fun ReadingWorldMapCard(
    stats: GameStats,
    pet: CompanionPet,
    accessoryId: String,
    auraId: String,
    claimedChests: Set<String>,
    onClaimChest: (WorldMapRegion) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val regions = ReadingGame.worldRegions
    val current = ReadingGame.currentWorldRegion(stats)
    val currentIndex = regions.indexOf(current).coerceAtLeast(0)
    PixelPanelSurface(
        modifier = modifier.fillMaxWidth(),
        containerColor = colors.surface,
        borderColor = Color(0xFFE5BC54),
        shadowColor = colors.onBackground.copy(alpha = 0.30f)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelIcon16(
                    kind = PixelIconKind.DISCOVER,
                    tint = Color(0xFFE5BC54),
                    secondaryTint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        "Mapa Świata Czytelnika",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        "Jesteś w: ${current.name} · ${currentIndex + 1}/${regions.size}",
                        fontSize = 11.sp,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(Color(0xFF1E2A3A))
                    .border(2.dp, Color(0xFFE5BC54))
                    .clipToBounds()
            ) {
                PixelDitherBackdrop(
                    modifier = Modifier.matchParentSize(),
                    tint = Color(0xFF58A26E).copy(alpha = 0.22f)
                )
                Canvas(Modifier.matchParentSize()) {
                    val u = 4.dp.toPx()
                    fun px(x: Float, y: Float, w: Float, h: Float, c: Color) {
                        val sx = (x / u).toInt() * u
                        val sy = (y / u).toInt() * u
                        drawRect(c, Offset(sx, sy), Size(w * u, h * u))
                    }
                    val points = WORLD_MAP_NODES.map { (fx, fy) -> Offset(fx * size.width, fy * size.height) }
                    // Winding pixel road between regions
                    for (i in 0 until points.lastIndex) {
                        val a = points[i]
                        val b = points[i + 1]
                        val open = ReadingGame.isWorldRegionUnlocked(regions[i + 1], stats)
                        val steps = (maxOf(kotlin.math.abs(b.x - a.x), kotlin.math.abs(b.y - a.y)) / u).toInt().coerceAtLeast(1)
                        for (s in 0..steps) {
                            val t = s / steps.toFloat()
                            val x = a.x + (b.x - a.x) * t
                            val y = a.y + (b.y - a.y) * t
                            px(x, y, 1f, 1f, if (open) Color(0xFFD6A856) else Color(0xFF5A5470))
                            if (s % 2 == 0) px(x, y + u, 1f, 1f, if (open) Color(0xFF8C5E22) else Color(0xFF3A3650))
                        }
                    }
                    points.forEachIndexed { i, p ->
                        val open = ReadingGame.isWorldRegionUnlocked(regions[i], stats)
                        val isCurrent = i == currentIndex
                        // Region landmark: stepped pixel hill/tower with gold or stone fill
                        px(p.x - 2 * u, p.y - u, 5f, 3f, if (open) Color(0xFF8C5E22) else Color(0xFF3A3650))
                        px(p.x - u, p.y - 2 * u, 3f, 1f, if (open) Color(0xFFE5BC54) else Color(0xFF5A5470))
                        if (isCurrent) {
                            px(p.x - 3 * u, p.y - 3 * u, 1f, 1f, Color(0xFFFFF3BE))
                            px(p.x + 3 * u, p.y - 3 * u, 1f, 1f, Color(0xFFFFF3BE))
                        }
                        // Chest sprite just below the landmark
                        val claimed = regions[i].id in claimedChests
                        val cx = p.x - 2 * u
                        val cy = p.y + 2 * u
                        val body = when {
                            claimed -> Color(0xFF4A6A52)
                            open -> Color(0xFFC8864A)
                            else -> Color(0xFF3A3650)
                        }
                        px(cx, cy, 5f, 3f, body)
                        px(cx, cy - (if (claimed) 2 * u else u), 5f, 1f, if (open) Color(0xFFE5BC54) else Color(0xFF5A5470))
                        px(cx + 2 * u, cy + u, 1f, 1f, if (open) Color(0xFFFFF3BE) else Color(0xFF1E1A2C))
                        if (open && !claimed) px(cx + 4 * u, cy - 2 * u, 1f, 1f, Color(0xFFFFF3BE))
                    }
                }
                // The companion stands at the highest unlocked region
                val petSize = 64.dp
                val node = WORLD_MAP_NODES[currentIndex]
                Box(
                    Modifier
                        .offset(
                            x = maxWidth * node.first - petSize / 2,
                            y = (maxHeight * node.second - petSize - 4.dp).coerceAtLeast(0.dp)
                        )
                        .size(petSize),
                    contentAlignment = Alignment.Center
                ) {
                    if (auraId.isNotBlank() && auraId != "none") {
                        PixelAuraCanvas(auraId = auraId, animated = false, modifier = Modifier.fillMaxSize())
                    }
                    CompanionPortrait(
                        pet = pet,
                        modifier = Modifier.fillMaxSize(),
                        animated = false,
                        reducedMotion = true,
                        accessoryId = accessoryId
                    )
                }
            }
            regions.forEachIndexed { index, region ->
                val open = ReadingGame.isWorldRegionUnlocked(region, stats)
                val claimed = region.id in claimedChests
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (open) colors.primaryContainer else colors.surfaceVariant,
                    borderColor = if (open && !claimed) Color(0xFFE5BC54) else colors.outline
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelIcon16(
                            kind = if (open) PixelIconKind.SHIELD else PixelIconKind.LOCK,
                            tint = if (open) Color(0xFFE5BC54) else colors.onSurfaceVariant,
                            secondaryTint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text("${index + 1}. ${region.name}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                if (open) region.subtitle
                                else "${region.requiredMinutes} min lub ${region.requiredChapters} rozdz.",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                        PixelRpgButton(
                            text = when {
                                claimed -> "[Skrzynia] ✓"
                                open -> "[Skrzynia] +${region.chestSparks} ✦"
                                else -> "[Skrzynia]"
                            },
                            onClick = { onClaimChest(region) },
                            icon = if (open && !claimed) PixelIconKind.SPARK else if (claimed) PixelIconKind.CHECKLIST else PixelIconKind.LOCK,
                            primary = open && !claimed,
                            enabled = open && !claimed
                        )
                    }
                }
            }
        }
    }
}
