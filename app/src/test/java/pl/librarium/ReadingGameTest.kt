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
}
