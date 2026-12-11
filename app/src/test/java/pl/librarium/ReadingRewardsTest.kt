package pl.librarium

import android.content.Context
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReadingRewardsTest {
    private lateinit var context: Context

    @Before fun reset() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("reading_rewards", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test fun levelThresholdsAdvanceWithoutCountingBookOpens() {
        val first = ReadingRewards.progress(0L)
        assertEquals(1, first.level)
        assertEquals(15L, first.minutesToNextLevel)
        assertEquals(0f, first.fraction, 0.0001f)
        assertEquals(1, ReadingRewards.progress(14 * 60L).level)
        val second = ReadingRewards.progress(15 * 60L)
        assertEquals(2, second.level)
        assertEquals(20L, second.minutesToNextLevel)
        assertEquals(0L, second.currentMinutes)
        assertEquals(3, ReadingRewards.progress(35 * 60L).level)
        assertEquals(5, ReadingRewards.progress(90 * 60L).level)
    }

    @Test fun thresholdsStayMonotoneAcrossLongReadingHistories() {
        val thresholds = (1..150).map(ReadingRewards::minutesForLevel)
        assertEquals(0L, thresholds.first())
        assertTrue(thresholds.zipWithNext().all { (a, b) -> b > a })
        assertEquals(150, ReadingRewards.progress(thresholds.last() * 60L).level)
        assertEquals(1, ReadingRewards.progress(-999L).level)
    }

    @Test fun themeUnlocksIncludeExistingFreePalettes() {
        assertTrue((0..2).all { ReadingRewards.isThemeUnlocked(it, 1) })
        assertFalse(ReadingRewards.isThemeUnlocked(3, 2))
        assertTrue(ReadingRewards.isThemeUnlocked(3, 3))
        assertFalse(ReadingRewards.isThemeUnlocked(7, 15))
        assertTrue(ReadingRewards.isThemeUnlocked(7, 16))
        assertFalse(ReadingRewards.isThemeUnlocked(8, 21))
        assertTrue(ReadingRewards.isThemeUnlocked(8, 22))
        assertFalse(ReadingRewards.isThemeUnlocked(9, 29))
        assertTrue(ReadingRewards.isThemeUnlocked(9, 30))
        assertFalse(ReadingRewards.isThemeUnlocked(10, 39))
        assertTrue(ReadingRewards.isThemeUnlocked(10, 40))
        assertFalse(ReadingRewards.isThemeUnlocked(11, 49))
        assertTrue(ReadingRewards.isThemeUnlocked(11, 50))
        assertFalse(ReadingRewards.isThemeUnlocked(999, 999))
    }

    @Test fun everyLevelGivesDistinctCompanionIncludingEvolutions() {
        val pets = (1..100).map(ReadingRewards::petForLevel)
        assertEquals(100, pets.map { it.name }.distinct().size)
        assertEquals(8, pets.take(8).map { it.species }.distinct().size)
        assertEquals("Kot Koko", pets.first().name)
        assertEquals(0, pets[8].species)
        assertEquals(1, pets[8].evolution)
        assertEquals(100, pets.last().unlockLevel)
    }

    @Test fun milestoneMedalsUnlockAtExactLevels() {
        assertTrue(ReadingRewards.unlockedMilestones(1).isEmpty())
        assertEquals("Pierwsze rozdziały", ReadingRewards.nextMilestone(1)?.second)
        assertEquals(1, ReadingRewards.unlockedMilestones(2).size)
        assertEquals(2, ReadingRewards.unlockedMilestones(5).size)
        assertEquals(100, ReadingRewards.milestones.last().first)
        assertEquals(null, ReadingRewards.nextMilestone(100))
    }

    @Test fun levelProgressNeverExceedsOne() {
        val result = ReadingRewards.progress(5_000_000L)
        assertTrue(result.fraction in 0f..1f)
        assertTrue(result.remainingMinutes >= 0L)
        assertEquals(result.minutesToNextLevel,
            result.currentMinutes + result.remainingMinutes)
    }

    @Test fun bonusXpSecondsCombineWithReadingSecondsToAdvanceLevel() {
        assertEquals(0L, ReadingRewards.bonusXpSeconds(context))
        ReadingRewards.addBonusXpMinutes(context, 15)
        assertEquals(900L, ReadingRewards.bonusXpSeconds(context))
        val effective = ReadingRewards.totalEffectiveSeconds(context, 0L)
        assertEquals(900L, effective)
        assertEquals(2, ReadingRewards.progress(effective).level)
    }

    @Test fun themesAndPetsCanBeUnlockedEarlyWithSparks() {
        assertFalse(ReadingRewards.isThemeUnlocked(context, 3, level = 1))
        assertFalse(ReadingRewards.unlockThemeWithSparks(context, 3, currentLevel = 1))

        // Earn 30 sparks (150 minutes of reading)
        ReadingGame.earnForReading(context, 0L, 150L * 60L)
        assertEquals(30, ReadingGame.sparks(context))

        // Unlock theme 3 (cost 15)
        assertTrue(ReadingRewards.unlockThemeWithSparks(context, 3, currentLevel = 1))
        assertTrue(ReadingRewards.isThemeUnlocked(context, 3, level = 1))
        assertEquals(15, ReadingGame.sparks(context))
        // Cannot unlock same theme twice
        assertFalse(ReadingRewards.unlockThemeWithSparks(context, 3, currentLevel = 1))

        // Unlock pet level 2 (cost 12)
        assertFalse(ReadingRewards.isPetUnlocked(context, 2, readerLevel = 1))
        assertTrue(ReadingRewards.unlockPetWithSparks(context, 2, readerLevel = 1))
        assertTrue(ReadingRewards.isPetUnlocked(context, 2, readerLevel = 1))
        assertEquals(3, ReadingGame.sparks(context))
        assertTrue(ReadingRewards.choosePet(context, 2, currentLevel = 1))
        assertEquals(2, ReadingRewards.selectedPet(context, level = 1))
    }

    @Test fun focusSessionOnePointFiveXpAdvancesReaderLevel() {
        val awardedXp = ReadingGame.completeFocusSession(context, 25)
        assertEquals(38, awardedXp)
        val effective = ReadingRewards.totalEffectiveSeconds(context, 0L)
        assertEquals(38L * 60L, effective)
        val lvl = ReadingRewards.progress(effective)
        assertTrue("38 bonus XP minutes must advance past level 1", lvl.level >= 3)
    }
}
