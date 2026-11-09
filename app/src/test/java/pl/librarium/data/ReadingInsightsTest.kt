package pl.librarium.data

import org.junit.Assert.*
import org.junit.Test

class ReadingInsightsTest {
    @Test fun noActivityIsZeroAndAlwaysShowsSevenDays() {
        val value = ReadingInsights.from(emptyList(), 30)
        assertEquals(List(7) { 0L }, value.week)
        assertEquals(0, value.currentStreakDays)
        assertEquals(0, value.activeDaysLast7)
        assertEquals(0L, value.weeklySeconds)
    }

    @Test fun calculatesWeeklyTotalGoalAndStreak() {
        val days = listOf(60L, 0L, 1800L, 2100L, 2000L, 0L, 1900L)
        val value = ReadingInsights.from(days, 30)
        assertEquals(5, value.activeDaysLast7)
        assertEquals(4, value.goalDaysLast7)
        assertEquals(1800L + 2100L + 2000L + 1900L + 60L, value.weeklySeconds)
        assertEquals(1, value.currentStreakDays)
        assertEquals(3, value.bestStreakInWindowDays)
        assertEquals(1900L, value.todaySeconds)
    }

    @Test fun streakRemainsUntilEndOfCurrentDayButNotTwoIdleDays() {
        val still = ReadingInsights.from(listOf(100L, 100L, 100L, 0L), 30)
        assertEquals(3, still.currentStreakDays)
        assertEquals(3, still.bestStreakInWindowDays)
        val expired = ReadingInsights.from(listOf(100L, 100L, 0L, 0L), 30)
        assertEquals(0, expired.currentStreakDays)
        assertEquals(2, expired.bestStreakInWindowDays)
    }

    @Test fun clampsInvalidAndOversizedValuesAndKeepsLatestThirtyOneDays() {
        val value = ReadingInsights.from(List(35) { 100L }, 1)
        assertEquals(31, value.currentStreakDays)
        assertEquals(100L, value.todaySeconds)
        assertEquals(7, value.activeDaysLast7)
        val negative = ReadingInsights.from(listOf(-1000L, 0L, 120L), 240)
        assertEquals(0L, negative.week[4])
        assertEquals(120L, negative.todaySeconds)
        assertEquals(0, negative.goalDaysLast7)
    }

    @Test fun shortHistoryDoesNotBackfillFictitiousActivity() {
        val value = ReadingInsights.from(listOf(20L), 15)
        assertEquals(listOf(0L,0L,0L,0L,0L,0L,20L), value.week)
        assertEquals(1, value.activeDaysLast7)
        assertEquals(0, value.goalDaysLast7)
    }
}
