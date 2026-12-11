package pl.librarium

import android.content.Context
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONArray
import org.json.JSONObject
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReadingGameTest {
    private lateinit var context: Context

    @Before fun reset() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("reading_rewards", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun stats(
        minutes: Long = 15L,
        daily: List<Long> = listOf(0, 0, 0, 60, 90, 180, 600).map { it.toLong() },
        books: Int = 2, completed: Int = 1, notes: Int = 0, level: Int = 2,
        chaptersCompleted: Int = 0, todayChapters: Int = 0,
        dictionaryLookups: Int = 0, formatsCount: Int = 1
    ) = GameStats(
        minutes, daily, books, completed, notes, level, LocalDate.of(2026, 11, 15),
        chaptersCompleted = chaptersCompleted,
        todayChapters = todayChapters,
        dictionaryLookups = dictionaryLookups,
        formatsCount = formatsCount
    )

    @Test fun dailyAndWeeklyMinutesAreDerivedFromRealHistory() {
        val s = stats(daily = listOf(600L, 1200L, 1800L, 2400L, 600L, 1200L, 3000L))
        assertEquals(50L, s.todayMinutes)
        assertEquals(180L, s.weekMinutes)
        assertEquals(7, s.streak)
        assertEquals(2, stats(daily = listOf(0L, 0L, 0L, 0L, 120L, 60L, 0L)).streak)
    }

    @Test fun achievementRewardsCannotBeClaimedTwiceOrBeforeUnlock() {
        assertFalse(ReadingGame.claimAchievement(context, "marathon", stats()))
        assertTrue(ReadingGame.claimAchievement(context, "first_read", stats()))
        assertEquals(10, ReadingGame.sparks(context))
        val xpAfterFirst = ReadingRewards.bonusXpSeconds(context)
        assertTrue(xpAfterFirst > 0L)
        assertFalse(ReadingGame.claimAchievement(context, "first_read", stats()))
        assertEquals(10, ReadingGame.sparks(context))
        assertEquals(xpAfterFirst, ReadingRewards.bonusXpSeconds(context))
    }

    @Test fun questClaimIsIdempotentAndCalendarDayScoped() {
        val day = LocalDate.of(2026, 11, 10)
        val enough = stats(daily = listOf(0L, 0L, 0L, 0L, 0L, 0L, 1500L))
        assertTrue(ReadingGame.claimQuest(context, "daily_10", day, enough))
        val xpDay1 = ReadingRewards.bonusXpSeconds(context)
        assertFalse(ReadingGame.claimQuest(context, "daily_10", day, enough))
        assertEquals(xpDay1, ReadingRewards.bonusXpSeconds(context))
        assertTrue(ReadingGame.claimQuest(context, "daily_10", day.plusDays(1), enough))
        assertEquals(8, ReadingGame.sparks(context))
        assertTrue(ReadingRewards.bonusXpSeconds(context) > xpDay1)
    }

    @Test fun weeklyQuestsResetAtIsoWeekBoundary() {
        val quest = ReadingGame.quests.first { it.id == "weekly_150" }
        assertEquals("2027-W1", ReadingGame.questPeriod(quest, LocalDate.of(2027, 1, 4)))
        assertEquals("2026-W53", ReadingGame.questPeriod(quest, LocalDate.of(2027, 1, 3)))
    }

    @Test fun readingTimeEarnsSparksOnlyOncePerCompletedFiveMinutes() {
        ReadingGame.earnForReading(context, 0L, 299L)
        assertEquals(0, ReadingGame.sparks(context))
        ReadingGame.earnForReading(context, 299L, 310L)
        assertEquals(1, ReadingGame.sparks(context))
        ReadingGame.earnForReading(context, 310L, 310L)
        assertEquals(1, ReadingGame.sparks(context))
    }

    @Test fun habitatPurchasesRespectLevelAndBalance() {
        assertTrue(ReadingGame.owned(context, "bookshelf"))
        assertFalse(ReadingGame.acquireOrEquip(context, "crystals", 1))
        assertFalse(ReadingGame.acquireOrEquip(context, "plant", 4))
        // Earn 20 sparks via 100 minutes of reading.
        ReadingGame.earnForReading(context, 0L, 6000L)
        assertTrue(ReadingGame.acquireOrEquip(context, "plant", 4))
        assertEquals("plant", ReadingGame.equipped(context))
        assertEquals(4, ReadingGame.sparks(context))
        assertTrue(ReadingGame.acquireOrEquip(context, "bookshelf", 4))
        assertEquals(4, ReadingGame.sparks(context))
        assertTrue(ReadingGame.owned(context, "plant"))
    }

    @Test fun multipleDecorationsCanBeEquippedSimultaneously() {
        // Earn 100 sparks
        ReadingGame.earnForReading(context, 0L, 500L * 60L)
        assertEquals(setOf("bookshelf"), ReadingGame.equippedSet(context))

        assertTrue(ReadingGame.toggleDecoration(context, "lamp", level = 6))
        assertTrue(ReadingGame.toggleDecoration(context, "fireplace", level = 6))
        assertEquals(setOf("bookshelf", "lamp", "fireplace"), ReadingGame.equippedSet(context))

        // Toggling an equipped item removes only that item
        assertTrue(ReadingGame.toggleDecoration(context, "lamp", level = 6))
        assertEquals(setOf("bookshelf", "fireplace"), ReadingGame.equippedSet(context))
        assertTrue(ReadingGame.owned(context, "lamp"))
    }

    @Test fun petCareAwardsMoodAndXpSafely() {
        val day = LocalDate.of(2026, 11, 13)
        val initial = ReadingGame.petCareState(context, day)
        assertTrue(initial.freeTreatAvailable)

        // Daily free treat awards mood + 5 min XP without spending Sparks
        val freeFeed = ReadingGame.feedPet(context, day)
        assertTrue(freeFeed.success)
        assertTrue(freeFeed.usedFreeTreat)
        assertEquals(5, freeFeed.xpMinutesAwarded)
        assertFalse(freeFeed.state.freeTreatAvailable)
        assertTrue(freeFeed.state.mood > initial.mood)
        assertEquals(300L, ReadingRewards.bonusXpSeconds(context))

        // Second feed same day requires 5 Sparks
        val noSparks = ReadingGame.feedPet(context, day)
        assertFalse(noSparks.success)

        ReadingGame.earnForReading(context, 0L, 25L * 60L) // 5 sparks
        val paidFeed = ReadingGame.feedPet(context, day)
        assertTrue(paidFeed.success)
        assertFalse(paidFeed.usedFreeTreat)
        assertEquals(4, paidFeed.xpMinutesAwarded)
        assertEquals(0, ReadingGame.sparks(context))

        // Petting grants XP up to 3 times per day
        repeat(3) {
            val r = ReadingGame.petPet(context, day)
            assertEquals(2, r.xpMinutesAwarded)
        }
        val fourthPet = ReadingGame.petPet(context, day)
        assertEquals(0, fourthPet.xpMinutesAwarded)
    }

    @Test fun chapterBookAndStreakXpAwardsAreIdempotent() {
        val day = LocalDate.of(2026, 11, 13)
        assertTrue(ReadingGame.recordChapterCompleted(context, "b1", 0, day))
        assertFalse(ReadingGame.recordChapterCompleted(context, "b1", 0, day))
        assertEquals(1, ReadingGame.chaptersCompletedTotal(context))
        assertEquals(1, ReadingGame.todayChaptersCount(context, day))
        assertEquals(180L, ReadingRewards.bonusXpSeconds(context))

        assertTrue(ReadingGame.recordBookFinished(context, "b1"))
        assertFalse(ReadingGame.recordBookFinished(context, "b1"))
        assertEquals(5, ReadingGame.sparks(context))
        assertEquals(180L + 15L * 60L, ReadingRewards.bonusXpSeconds(context))

        assertTrue(ReadingGame.claimStreakXp(context, 4, day))
        assertFalse(ReadingGame.claimStreakXp(context, 4, day))
        assertEquals(180L + 15L * 60L + 8L * 60L, ReadingRewards.bonusXpSeconds(context))
    }

    @Test fun achievementsUseRealCompletedBooksAndNotes() {
        val a = ReadingGame.achievements.first { it.id == "first_book" }
        assertFalse(a.complete(stats(completed = 0)))
        assertTrue(a.complete(stats(completed = 1)))
        val note = ReadingGame.achievements.first { it.id == "ten_notes" }
        assertFalse(note.complete(stats(notes = 9)))
        assertTrue(note.complete(stats(notes = 10)))
        val ch = ReadingGame.achievements.first { it.id == "chapter_5" }
        assertFalse(ch.complete(stats(chaptersCompleted = 4)))
        assertTrue(ch.complete(stats(chaptersCompleted = 5)))
        val fmt = ReadingGame.achievements.first { it.id == "polyglot_formats" }
        assertFalse(fmt.complete(stats(formatsCount = 1)))
        assertTrue(fmt.complete(stats(formatsCount = 2)))
    }

    @Test fun petAccessoriesSupportDefaultPurchaseEquipAndSecretUnlock() {
        assertTrue(ReadingGame.isAccessoryUnlocked(context, "cozy_scarf"))
        assertEquals("", ReadingGame.equippedAccessory(context))
        assertTrue(ReadingGame.selectAccessory(context, "cozy_scarf"))
        assertEquals("cozy_scarf", ReadingGame.equippedAccessory(context))

        // Cannot equip locked accessory or buy without Sparks
        assertFalse(ReadingGame.selectAccessory(context, "wizard_hat"))
        assertFalse(ReadingGame.unlockAccessory(context, "wizard_hat"))

        // Earn 25 Sparks (125 min reading) and buy wizard_hat (cost 20)
        ReadingGame.earnForReading(context, 0L, 125L * 60L)
        assertTrue(ReadingGame.unlockAccessory(context, "wizard_hat"))
        assertEquals(5, ReadingGame.sparks(context))
        assertEquals("wizard_hat", ReadingGame.equippedAccessory(context))

        // Unequip works cleanly
        assertTrue(ReadingGame.selectAccessory(context, ""))
        assertEquals("", ReadingGame.equippedAccessory(context))

        // Secret badge unlocks floating_lantern automatically
        assertFalse(ReadingGame.isAccessoryUnlocked(context, "floating_lantern"))
        assertEquals(listOf("secret_night_owl"), ReadingGame.recordReadingHour(context, 23))
        assertTrue(ReadingGame.isAccessoryUnlocked(context, "floating_lantern"))
    }

    @Test fun roomAtmospherePersistsAndAutoResolvesFromHour() {
        assertEquals(RoomAtmosphere.AUTO, ReadingGame.roomAtmosphere(context))
        assertEquals(RoomAtmosphere.MORNING, RoomAtmosphere.resolveForHour(RoomAtmosphere.AUTO, 9))
        assertEquals(RoomAtmosphere.GOLDEN_HOUR, RoomAtmosphere.resolveForHour(RoomAtmosphere.AUTO, 18))
        assertEquals(RoomAtmosphere.NIGHT, RoomAtmosphere.resolveForHour(RoomAtmosphere.AUTO, 23))
        assertEquals(RoomAtmosphere.NIGHT, RoomAtmosphere.resolveForHour(RoomAtmosphere.AUTO, 3))

        ReadingGame.setRoomAtmosphere(context, RoomAtmosphere.SNOW)
        assertEquals(RoomAtmosphere.SNOW, ReadingGame.roomAtmosphere(context))
        assertEquals(RoomAtmosphere.SNOW, ReadingGame.resolvedRoomAtmosphere(context, 12))
    }

    @Test fun fourTierAndFiveSecretAchievementsWorkAndRewardCorrectly() {
        for (tier in AchievementTier.entries) {
            assertTrue("Tier $tier must have achievements", ReadingGame.achievementsByTier(tier).isNotEmpty())
        }
        assertEquals(
            AchievementTier.GOLD,
            ReadingGame.highestCompletedTier("reading_time", stats(minutes = 650))
        )
        assertEquals(
            AchievementTier.DIAMOND,
            ReadingGame.highestCompletedTier("reading_time", stats(minutes = 6000))
        )

        val secretIds = ReadingGame.secretAchievements.map { it.id }.toSet()
        assertEquals(
            setOf(
                "secret_night_owl",
                "secret_early_scribe",
                "secret_format_master",
                "secret_sprinter",
                "secret_lexicon"
            ),
            secretIds
        )

        val newly = ReadingGame.checkAndUnlockSecret(
            context = context,
            stats = stats(notes = 12, dictionaryLookups = 8, formatsCount = 4),
            hourOfDay = 6,
            fastBookCompleted = true
        )
        assertTrue("secret_early_scribe" in newly)
        assertTrue("secret_sprinter" in newly)
        assertTrue("secret_format_master" in newly)
        assertTrue("secret_lexicon" in newly)

        assertTrue(ReadingGame.claimAchievement(context, "secret_early_scribe", stats()))
        assertFalse(ReadingGame.claimAchievement(context, "secret_early_scribe", stats()))
        assertEquals(25, ReadingGame.sparks(context))
        assertEquals(30L * 60L, ReadingRewards.bonusXpSeconds(context))
    }

    @Test fun focusSessionGrantsOnePointFiveXBonusXpAndSparks() {
        assertEquals(listOf(15, 25, 45), ReadingGame.focusMinutesOptions)
        assertEquals(23, ReadingGame.completeFocusSession(context, 15))
        assertEquals(6, ReadingGame.sparks(context))
        assertEquals(38, ReadingGame.completeFocusSession(context, 25))
        assertEquals(16, ReadingGame.sparks(context))
        assertEquals(68, ReadingGame.completeFocusSession(context, 45))
        assertEquals(34, ReadingGame.sparks(context))
        assertEquals(3, ReadingGame.focusSessionsCompleted(context))
        assertEquals(85, ReadingGame.focusMinutesTotal(context))
        assertEquals((23L + 38L + 68L) * 60L, ReadingRewards.bonusXpSeconds(context))
    }

    @Test fun roomRelicsSupportPurchaseToggleAndMultipleEquipped() {
        assertEquals(6, ReadingGame.relics.size)
        assertTrue(ReadingGame.ownedRelics(context).isEmpty())
        assertTrue(ReadingGame.equippedRelics(context).isEmpty())

        assertFalse(ReadingGame.buyOrEquipRelic(context, "bonsai_tree"))
        assertFalse(ReadingGame.toggleRelicEquipped(context, "bonsai_tree"))
        assertFalse(ReadingGame.buyOrEquipRelic(context, "unknown_relic"))

        ReadingGame.earnForReading(context, 0L, 250L * 60L)
        assertEquals(50, ReadingGame.sparks(context))
        assertTrue(ReadingGame.buyOrEquipRelic(context, "bonsai_tree"))
        assertEquals(28, ReadingGame.sparks(context))
        assertTrue(ReadingGame.buyOrEquipRelic(context, "alchemist_globe"))
        assertEquals(4, ReadingGame.sparks(context))
        assertEquals(setOf("bonsai_tree", "alchemist_globe"), ReadingGame.ownedRelics(context))
        assertEquals(setOf("bonsai_tree", "alchemist_globe"), ReadingGame.equippedRelics(context))

        assertTrue(ReadingGame.toggleRelicEquipped(context, "bonsai_tree"))
        assertEquals(setOf("alchemist_globe"), ReadingGame.equippedRelics(context))
        assertTrue("bonsai_tree" in ReadingGame.ownedRelics(context))
        assertTrue(ReadingGame.toggleRelicEquipped(context, "bonsai_tree"))
        assertEquals(setOf("bonsai_tree", "alchemist_globe"), ReadingGame.equippedRelics(context))
        assertEquals(4, ReadingGame.sparks(context))
    }

    @Test fun petAurasSupportOwnershipSelectionAndDefaultNone() {
        assertEquals(5, PetAura.entries.size)
        assertEquals(PetAura.NONE, ReadingGame.equippedAura(context))
        assertEquals(setOf("none"), ReadingGame.ownedAuras(context))
        assertFalse(ReadingGame.buyOrSelectAura(context, PetAura.STARDUST))

        ReadingGame.earnForReading(context, 0L, 225L * 60L)
        assertEquals(45, ReadingGame.sparks(context))
        assertTrue(ReadingGame.buyOrSelectAura(context, PetAura.STARDUST))
        assertEquals(30, ReadingGame.sparks(context))
        assertEquals(PetAura.STARDUST, ReadingGame.equippedAura(context))

        assertTrue(ReadingGame.buyOrSelectAura(context, PetAura.AUTUMN_LEAVES))
        assertEquals(10, ReadingGame.sparks(context))
        assertEquals(PetAura.AUTUMN_LEAVES, ReadingGame.equippedAura(context))
        assertEquals(setOf("none", "stardust", "autumn_leaves"), ReadingGame.ownedAuras(context))

        assertTrue(ReadingGame.buyOrSelectAura(context, PetAura.NONE))
        assertEquals(PetAura.NONE, ReadingGame.equippedAura(context))
        assertTrue(ReadingGame.buyOrSelectAura(context, PetAura.STARDUST))
        assertEquals(PetAura.STARDUST, ReadingGame.equippedAura(context))
        assertEquals(10, ReadingGame.sparks(context))
    }

    @Test fun guildBossQuestsTrackDamageAndPreventDoubleVictoryClaims() {
        assertEquals(4, ReadingGame.bosses.size)
        assertFalse(ReadingGame.isBossDefeated(context, "distraction_golem"))
        assertFalse(ReadingGame.claimBossVictory(context, "distraction_golem", 15L))

        val initialState = ReadingGame.currentBossState(context, stats(minutes = 15L, level = 2))
        assertEquals(0, initialState.defeatedCount)
        assertEquals("distraction_golem", initialState.activeBoss?.boss?.id)
        assertFalse(initialState.activeBoss?.readyToClaim ?: true)

        ReadingGame.completeFocusSession(context, 45)
        ReadingGame.recordBossReadingProgress(context, 20)
        val dmgMap = ReadingGame.bossDamageMinutes(context)
        assertEquals(65, dmgMap["distraction_golem"])
        assertEquals(65, dmgMap["procrastination_dragon"])

        val sparksBeforeClaim = ReadingGame.sparks(context)
        val xpBeforeClaim = ReadingRewards.bonusXpSeconds(context)
        assertTrue(ReadingGame.claimBossVictory(context, "distraction_golem", 15L))
        assertTrue(ReadingGame.isBossDefeated(context, "distraction_golem"))
        assertEquals(sparksBeforeClaim + 25, ReadingGame.sparks(context))
        assertEquals(xpBeforeClaim + 20L * 60L, ReadingRewards.bonusXpSeconds(context))

        assertFalse(ReadingGame.claimBossVictory(context, "distraction_golem", 999L))
        assertEquals(sparksBeforeClaim + 25, ReadingGame.sparks(context))

        val afterState = ReadingGame.currentBossState(context, stats(minutes = 15L, level = 2))
        assertEquals(1, afterState.defeatedCount)
        assertEquals("procrastination_dragon", afterState.activeBoss?.boss?.id)
    }

    @Test fun dailyPetGiftIsClaimableOncePerCalendarDay() {
        val day = LocalDate.of(2026, 11, 16)
        assertTrue(ReadingGame.canClaimDailyPetGift(context, day))
        val first = ReadingGame.claimDailyPetGift(context, day)
        assertTrue(first.claimed)
        assertEquals(10, first.sparksAwarded)
        assertEquals(10, first.xpMinutesAwarded)
        assertEquals(10, ReadingGame.sparks(context))
        assertEquals(600L, ReadingRewards.bonusXpSeconds(context))
        assertFalse(ReadingGame.canClaimDailyPetGift(context, day))

        val repeat = ReadingGame.claimDailyPetGift(context, day)
        assertFalse(repeat.claimed)
        assertEquals(0, repeat.sparksAwarded)
        assertEquals(10, ReadingGame.sparks(context))
        assertEquals(600L, ReadingRewards.bonusXpSeconds(context))

        assertTrue(ReadingGame.canClaimDailyPetGift(context, day.plusDays(1)))
        assertTrue(ReadingGame.claimDailyPetGift(context, day.plusDays(1)).claimed)
        assertEquals(20, ReadingGame.sparks(context))
    }

    @Test fun petEvolutionStagesAndTitlesFollowLevelRanks() {
        assertEquals(1, ReadingGame.petEvolutionStage(1))
        assertEquals(1, ReadingGame.petEvolutionStage(5))
        assertEquals(2, ReadingGame.petEvolutionStage(6))
        assertEquals(2, ReadingGame.petEvolutionStage(11))
        assertEquals(3, ReadingGame.petEvolutionStage(12))
        assertEquals(3, ReadingGame.petEvolutionStage(99))
        assertEquals("I · Młody Chowaniec", ReadingGame.petEvolutionTitle(3))
        assertEquals("II · Strażnik Ksiąg", ReadingGame.petEvolutionTitle(8))
        assertEquals("III · Astralny Mistrz", ReadingGame.petEvolutionTitle(20))
    }

    @Test fun petDialogueLineReferencesBookMoodStreakAndTimeOfDay() {
        val night = ReadingGame.petDialogueLine("Kot Koko", "Lalka", mood = 80, streak = 1, hourOfDay = 23)
        assertTrue(night.contains("Lalka") && night.contains("Kot Koko") && night.contains("Noc"))
        val morning = ReadingGame.petDialogueLine("Kot Koko", "Lalka", 80, 1, hourOfDay = 8)
        assertTrue(morning.contains("Lalka") && morning.contains("Poranny"))
        val sleepy = ReadingGame.petDialogueLine("Kot Koko", "Lalka", mood = 30, streak = 9, hourOfDay = 14)
        assertTrue(sleepy.contains("Przysmak"))
        val streak = ReadingGame.petDialogueLine("Sowa Luna", "", 90, streak = 8, hourOfDay = 14)
        assertTrue(streak.contains("8 dni"))
        val book = ReadingGame.petDialogueLine("Sowa Luna", "Hobbit", 90, streak = 0, hourOfDay = 14)
        assertTrue(book.contains("Hobbit"))
        val idle = ReadingGame.petDialogueLine("Sowa Luna", "", 90, 0, hourOfDay = 14)
        assertTrue(idle.contains("Sowa Luna"))
        assertNotEquals(night, morning)
    }

    @Test fun cyclingAccessoriesAndAurasWalksOwnedItemsOnly() {
        // Only the free scarf is owned: cycling keeps it equipped.
        assertEquals("cozy_scarf", ReadingGame.cycleEquippedAccessory(context).id)
        assertEquals("cozy_scarf", ReadingGame.equippedAccessory(context))
        ReadingGame.earnForReading(context, 0L, 125L * 60L) // 25 Sparks
        assertTrue(ReadingGame.unlockAccessory(context, "wizard_hat"))
        assertEquals("wizard_hat", ReadingGame.equippedAccessory(context))
        assertEquals("cozy_scarf", ReadingGame.cycleEquippedAccessory(context).id)
        assertEquals("wizard_hat", ReadingGame.cycleEquippedAccessory(context).id)

        assertEquals(PetAura.NONE, ReadingGame.cycleEquippedAura(context))
        ReadingGame.earnForReading(context, 0L, 225L * 60L)
        assertTrue(ReadingGame.buyOrSelectAura(context, PetAura.STARDUST))
        assertEquals(PetAura.STARDUST, ReadingGame.equippedAura(context))
        assertEquals(PetAura.NONE, ReadingGame.cycleEquippedAura(context))
        assertEquals(PetAura.STARDUST, ReadingGame.cycleEquippedAura(context))
        assertEquals(PetAura.STARDUST, ReadingGame.equippedAura(context))
    }

    @Test fun worldRegionsUnlockAndChestsClaimOnlyOnce() {
        assertEquals(6, ReadingGame.worldRegions.size)
        assertEquals(
            listOf("novice_haven", "whispering_woods", "mist_library",
                "alchemist_tower", "grimoire_citadel", "astral_archive"),
            ReadingGame.worldRegions.map { it.id }
        )
        assertEquals(listOf(10, 15, 20, 30, 40, 60), ReadingGame.worldRegions.map { it.chestSparks })

        val novice = stats(minutes = 0L)
        assertEquals("novice_haven", ReadingGame.currentWorldRegion(novice).id)
        assertEquals(10, ReadingGame.claimWorldMapChest(context, "novice_haven", novice))
        assertEquals(0, ReadingGame.claimWorldMapChest(context, "novice_haven", novice))
        assertEquals(0, ReadingGame.claimWorldMapChest(context, "whispering_woods", novice))
        assertEquals(0, ReadingGame.claimWorldMapChest(context, "unknown", novice))
        assertEquals(10, ReadingGame.sparks(context))

        val reader = stats(minutes = 200L, chaptersCompleted = 3)
        assertEquals("mist_library", ReadingGame.currentWorldRegion(reader).id)
        assertEquals(15, ReadingGame.claimWorldMapChest(context, "whispering_woods", reader))
        assertEquals(20, ReadingGame.claimWorldMapChest(context, "mist_library", reader))
        assertEquals(0, ReadingGame.claimWorldMapChest(context, "alchemist_tower", reader))
        assertEquals(
            setOf("novice_haven", "whispering_woods", "mist_library"),
            ReadingGame.claimedWorldChests(context)
        )
        assertEquals(45, ReadingGame.sparks(context))

        val chapterReader = stats(minutes = 10L, chaptersCompleted = 120)
        assertEquals("astral_archive", ReadingGame.currentWorldRegion(chapterReader).id)
    }

    @Test fun heroAttributesStayWithinOneToNinetyNineAndGrowWithHistory() {
        val fresh = ReadingGame.computeHeroAttributes(
            stats(minutes = 0L, daily = listOf(0L, 0L, 0L, 0L, 0L, 0L, 0L),
                books = 0, completed = 0, formatsCount = 0)
        )
        assertEquals(1, fresh.wisdom)
        assertEquals(1, fresh.stamina)
        assertEquals(1, fresh.focus)
        assertEquals(1, fresh.erudition)
        assertEquals(0, fresh.sparkBonusPercent)

        val seasoned = ReadingGame.computeHeroAttributes(
            stats(minutes = 450L, daily = listOf(600L, 1200L, 1800L, 2400L, 600L, 1200L, 3000L),
                books = 10, completed = 4, notes = 12, chaptersCompleted = 20,
                dictionaryLookups = 8, formatsCount = 2),
            focusSessions = 3
        )
        assertEquals(21, seasoned.wisdom)            // 12 + 8 + 1
        assertEquals(39, seasoned.stamina)           // 7 * 4 + 450 / 45 + 1
        assertEquals(26, seasoned.focus)             // 3 * 5 + 20 / 2 + 1
        assertEquals(51, seasoned.erudition)         // 4 * 8 + 10 + 2 * 4 + 1
        assertEquals(8, seasoned.sparkBonusPercent)  // (21 + 39 + 26 + 51 - 4) / 16

        val maxed = ReadingGame.computeHeroAttributes(
            stats(minutes = 500_000L, books = 1000, completed = 900, notes = 5000,
                chaptersCompleted = 9000, dictionaryLookups = 9000, formatsCount = 9),
            focusSessions = 5000
        )
        assertEquals(99, maxed.wisdom)
        assertEquals(99, maxed.stamina)
        assertEquals(99, maxed.focus)
        assertEquals(99, maxed.erudition)
        assertEquals(24, maxed.sparkBonusPercent)
        assertEquals(0, ReadingGame.focusSessionsTotal(context))
        ReadingGame.completeFocusSession(context, 25)
        assertEquals(1, ReadingGame.focusSessionsTotal(context))
    }

    @Test fun backupMergeRestoresGiftDateAndWorldChestsIdempotently() {
        val day = LocalDate.of(2026, 11, 16)
        val novice = stats(minutes = 0L)
        assertTrue(ReadingGame.claimDailyPetGift(context, day).claimed)
        assertEquals(10, ReadingGame.claimWorldMapChest(context, "novice_haven", novice))
        val sparksBefore = ReadingGame.sparks(context)

        val backup = JSONObject()
            .put("daily_pet_gift_date", JSONObject().put("kind", "string").put("value", "2026-11-17"))
            .put("claimed_world_chests", JSONObject().put("kind", "set").put("value",
                JSONArray(listOf("whispering_woods", "not_a_region"))))
        repeat(2) { ReadingGame.mergeBackupPreferences(context, backup, 0L) }

        assertFalse(ReadingGame.canClaimDailyPetGift(context, LocalDate.of(2026, 11, 17)))
        assertTrue(ReadingGame.canClaimDailyPetGift(context, LocalDate.of(2026, 11, 18)))
        assertEquals(
            setOf("novice_haven", "whispering_woods"),
            ReadingGame.claimedWorldChests(context)
        )
        assertEquals(sparksBefore, ReadingGame.sparks(context))
        assertEquals(0, ReadingGame.claimWorldMapChest(context, "whispering_woods", stats(minutes = 100L)))
    }

    @Test fun auraLayerAndSvgForPetStayBackwardCompatible() {
        val pet = ReadingRewards.petForLevel(1)
        val baseSvg = PremiumMascotArt.svgForPet(pet)
        assertTrue(baseSvg.startsWith("<svg"))
        assertTrue(baseSvg.endsWith("</svg>"))

        for (aura in PetAura.entries) {
            val layer = PremiumMascotArt.auraLayer(aura.id)
            if (aura == PetAura.NONE) {
                assertNull(layer)
            } else {
                assertNotNull("Aura ${aura.id} should produce a 32x32 pixel layer", layer)
                assertEquals(32, layer!!.rows.size)
                assertTrue(layer.rows.all { it.length == 32 })
                val withAuraSvg = PremiumMascotArt.svgForPet(pet, gear = "wizard_hat", auraId = aura.id)
                assertTrue(withAuraSvg.contains("mascot-custom-aura"))
                assertTrue(withAuraSvg.contains("mascot-gear"))
            }
        }
    }
}
