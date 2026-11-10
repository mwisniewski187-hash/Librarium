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
        books: Int = 2, completed: Int = 1, notes: Int = 0, level: Int = 2
    ) = GameStats(minutes, daily, books, completed, notes, level, LocalDate.of(2026, 11, 15))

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
        assertFalse(ReadingGame.claimAchievement(context, "first_read", stats()))
        assertEquals(10, ReadingGame.sparks(context))
    }

    @Test fun questClaimIsIdempotentAndCalendarDayScoped() {
        val day = LocalDate.of(2026, 11, 10)
        val enough = stats(daily = listOf(0L, 0L, 0L, 0L, 0L, 0L, 1500L))
        assertTrue(ReadingGame.claimQuest(context, "daily_10", day, enough))
        assertFalse(ReadingGame.claimQuest(context, "daily_10", day, enough))
        assertTrue(ReadingGame.claimQuest(context, "daily_10", day.plusDays(1), enough))
        assertEquals(8, ReadingGame.sparks(context))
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

    @Test fun achievementsUseRealCompletedBooksAndNotes() {
        val a = ReadingGame.achievements.first { it.id == "first_book" }
        assertFalse(a.complete(stats(completed = 0)))
        assertTrue(a.complete(stats(completed = 1)))
        val note = ReadingGame.achievements.first { it.id == "ten_notes" }
        assertFalse(note.complete(stats(notes = 9)))
        assertTrue(note.complete(stats(notes = 10)))
    }
}
