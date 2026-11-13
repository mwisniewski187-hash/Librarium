package pl.librarium

import android.content.Context
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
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
}
