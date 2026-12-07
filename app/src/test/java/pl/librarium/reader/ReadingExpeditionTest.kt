package pl.librarium.reader

import android.content.Context
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReadingExpeditionTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("reading_expeditions", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun allFourPresetsExposeExpectedIdsLabelsAndBaseRewards() {
        assertEquals(4, ExpeditionPreset.entries.size)

        assertEquals("quick_15", ExpeditionPreset.QUICK_15.id)
        assertEquals("15 min · Zwiad", ExpeditionPreset.QUICK_15.labelPl)
        assertEquals(15, ExpeditionPreset.QUICK_15.durationMinutes)
        assertEquals(10, ExpeditionPreset.QUICK_15.baseSparks)
        assertEquals(20, ExpeditionPreset.QUICK_15.baseBondXp)
        assertEquals(15, ExpeditionPreset.QUICK_15.baseBossDamage)

        assertEquals("standard_25", ExpeditionPreset.STANDARD_25.id)
        assertEquals("25 min · Wyprawa", ExpeditionPreset.STANDARD_25.labelPl)
        assertEquals(25, ExpeditionPreset.STANDARD_25.durationMinutes)
        assertEquals(18, ExpeditionPreset.STANDARD_25.baseSparks)
        assertEquals(35, ExpeditionPreset.STANDARD_25.baseBondXp)
        assertEquals(30, ExpeditionPreset.STANDARD_25.baseBossDamage)

        assertEquals("deep_45", ExpeditionPreset.DEEP_45.id)
        assertEquals("45 min · Głęboki Loch", ExpeditionPreset.DEEP_45.labelPl)
        assertEquals(45, ExpeditionPreset.DEEP_45.durationMinutes)
        assertEquals(35, ExpeditionPreset.DEEP_45.baseSparks)
        assertEquals(65, ExpeditionPreset.DEEP_45.baseBondXp)
        assertEquals(55, ExpeditionPreset.DEEP_45.baseBossDamage)

        assertEquals("until_chapter", ExpeditionPreset.UNTIL_CHAPTER.id)
        assertEquals("Do końca rozdziału", ExpeditionPreset.UNTIL_CHAPTER.labelPl)
        assertEquals(0, ExpeditionPreset.UNTIL_CHAPTER.durationMinutes)
        assertEquals(15, ExpeditionPreset.UNTIL_CHAPTER.baseSparks)
        assertEquals(30, ExpeditionPreset.UNTIL_CHAPTER.baseBondXp)
        assertEquals(25, ExpeditionPreset.UNTIL_CHAPTER.baseBossDamage)

        assertEquals(ExpeditionPreset.DEEP_45, ExpeditionPreset.fromId("deep_45"))
        assertEquals(ExpeditionPreset.UNTIL_CHAPTER, ExpeditionPreset.fromId("UNTIL_CHAPTER"))
        assertEquals(ExpeditionPreset.STANDARD_25, ExpeditionPreset.fromId("unknown_preset"))
        assertEquals(ExpeditionPreset.STANDARD_25, ExpeditionPreset.fromId(null))
    }

    @Test
    fun activeExpeditionHelpersAndIsReadyToClaimBehaveProperlyForTimedAndChapterModes() {
        val quickStart = ActiveExpedition(
            preset = ExpeditionPreset.QUICK_15,
            startedAtMs = 1_000L,
            elapsedSeconds = 0
        )
        assertEquals(900, quickStart.targetSeconds)
        assertEquals(0f, quickStart.fraction, 0.0001f)
        assertEquals(900, quickStart.remainingSeconds)
        assertFalse(quickStart.isReadyToClaim(chapterCompleted = false))
        assertFalse(quickStart.isReadyToClaim(chapterCompleted = true))

        val quickHalf = quickStart.copy(elapsedSeconds = 450)
        assertEquals(0.5f, quickHalf.fraction, 0.0001f)
        assertEquals(450, quickHalf.remainingSeconds)
        assertFalse(quickHalf.isReadyToClaim(chapterCompleted = true))

        val quickDone = quickStart.copy(elapsedSeconds = 900)
        assertEquals(1f, quickDone.fraction, 0.0001f)
        assertEquals(0, quickDone.remainingSeconds)
        assertTrue(quickDone.isReadyToClaim(chapterCompleted = false))

        val deepOvertime = ActiveExpedition(
            preset = ExpeditionPreset.DEEP_45,
            startedAtMs = 2_000L,
            elapsedSeconds = 3_000
        )
        assertEquals(2700, deepOvertime.targetSeconds)
        assertEquals(1f, deepOvertime.fraction, 0.0001f)
        assertEquals(0, deepOvertime.remainingSeconds)
        assertTrue(deepOvertime.isReadyToClaim(chapterCompleted = false))

        val chapterRun = ActiveExpedition(
            preset = ExpeditionPreset.UNTIL_CHAPTER,
            startedAtMs = 3_000L,
            elapsedSeconds = 1_500
        )
        assertEquals(0, chapterRun.targetSeconds)
        assertEquals(0f, chapterRun.fraction, 0.0001f)
        assertEquals(0, chapterRun.remainingSeconds)
        assertFalse(chapterRun.isReadyToClaim(chapterCompleted = false))
        assertTrue(chapterRun.isReadyToClaim(chapterCompleted = true))
    }

    @Test
    fun calculateLootScalesByStageBonusPercentAndClampsNegativeBonus() {
        val base = ReadingExpeditionStore.calculateLoot(ExpeditionPreset.STANDARD_25, stageBonusPercent = 0)
        assertEquals(18, base.sparks)
        assertEquals(35, base.bondXp)
        assertEquals(30, base.bossDamage)

        val bonus20 = ReadingExpeditionStore.calculateLoot(ExpeditionPreset.QUICK_15, stageBonusPercent = 20)
        assertEquals(12, bonus20.sparks)
        assertEquals(24, bonus20.bondXp)
        assertEquals(18, bonus20.bossDamage)

        val bonus50 = ReadingExpeditionStore.calculateLoot(ExpeditionPreset.UNTIL_CHAPTER, stageBonusPercent = 50)
        assertEquals(23, bonus50.sparks)
        assertEquals(45, bonus50.bondXp)
        assertEquals(38, bonus50.bossDamage)

        val negativeClamp = ReadingExpeditionStore.calculateLoot(ExpeditionPreset.DEEP_45, stageBonusPercent = -25)
        assertEquals(35, negativeClamp.sparks)
        assertEquals(65, negativeClamp.bondXp)
        assertEquals(55, negativeClamp.bossDamage)
    }

    @Test
    fun storePersistsPresetAndAccumulatesCompletedCountAndFocusMinutes() {
        assertEquals(0, ReadingExpeditionStore.completedCount(context))
        assertEquals(0L, ReadingExpeditionStore.totalFocusMinutes(context))
        assertEquals(ExpeditionPreset.STANDARD_25, ReadingExpeditionStore.lastPreset(context))

        ReadingExpeditionStore.saveLastPreset(context, ExpeditionPreset.DEEP_45)
        assertEquals(ExpeditionPreset.DEEP_45, ReadingExpeditionStore.lastPreset(context))

        val firstLoot = ReadingExpeditionStore.recordCompletion(
            context = context,
            preset = ExpeditionPreset.QUICK_15,
            elapsedSeconds = 15 * 60,
            stageBonusPercent = 20
        )
        assertEquals(1, firstLoot.completedCount)
        assertEquals(12, firstLoot.sparks)
        assertEquals(24, firstLoot.bondXp)
        assertEquals(18, firstLoot.bossDamage)
        assertEquals(1, ReadingExpeditionStore.completedCount(context))
        assertEquals(15L, ReadingExpeditionStore.totalFocusMinutes(context))
        assertEquals(ExpeditionPreset.QUICK_15, ReadingExpeditionStore.lastPreset(context))

        val secondLoot = ReadingExpeditionStore.recordCompletion(
            context = context,
            preset = ExpeditionPreset.UNTIL_CHAPTER,
            elapsedSeconds = 12 * 60 + 45,
            stageBonusPercent = 0
        )
        assertEquals(2, secondLoot.completedCount)
        assertEquals(15, secondLoot.sparks)
        assertEquals(30, secondLoot.bondXp)
        assertEquals(25, secondLoot.bossDamage)
        assertEquals(2, ReadingExpeditionStore.completedCount(context))
        assertEquals(27L, ReadingExpeditionStore.totalFocusMinutes(context))
        assertEquals(ExpeditionPreset.UNTIL_CHAPTER, ReadingExpeditionStore.lastPreset(context))
    }

    @Test
    fun backupSnapshotRoundTripAndMaxMergePreserveHighestProgress() {
        ReadingExpeditionStore.recordCompletion(context, ExpeditionPreset.STANDARD_25, 25 * 60)
        ReadingExpeditionStore.recordCompletion(context, ExpeditionPreset.DEEP_45, 45 * 60)

        val snapshot = ReadingExpeditionStore.prefsSnapshotJson(context)
        assertEquals(2, snapshot.getInt("completed_count"))
        assertEquals(70L, snapshot.getLong("total_focus_minutes"))
        assertEquals("deep_45", snapshot.getString("last_preset"))

        // Clear local state and restore from snapshot
        context.getSharedPreferences("reading_expeditions", Context.MODE_PRIVATE)
            .edit().clear().commit()
        assertEquals(0, ReadingExpeditionStore.completedCount(context))
        assertEquals(0L, ReadingExpeditionStore.totalFocusMinutes(context))

        ReadingExpeditionStore.restoreFromBackup(context, snapshot)
        assertEquals(2, ReadingExpeditionStore.completedCount(context))
        assertEquals(70L, ReadingExpeditionStore.totalFocusMinutes(context))
        assertEquals(ExpeditionPreset.DEEP_45, ReadingExpeditionStore.lastPreset(context))

        // Merging a backup with higher minutes but lower count keeps max of each
        val olderPartialBackup = JSONObject()
            .put("completed_count", 1)
            .put("total_focus_minutes", 120L)
            .put("last_preset", "quick_15")
        ReadingExpeditionStore.restoreFromBackup(context, olderPartialBackup)
        assertEquals(2, ReadingExpeditionStore.completedCount(context))
        assertEquals(120L, ReadingExpeditionStore.totalFocusMinutes(context))
        assertEquals(ExpeditionPreset.DEEP_45, ReadingExpeditionStore.lastPreset(context))

        // Wrapped JSON format {"kind": ..., "value": ...} is also supported
        val wrappedBackup = JSONObject()
            .put("completed_count", JSONObject().put("kind", "int").put("value", 5))
            .put("total_focus_minutes", JSONObject().put("kind", "long").put("value", 180L))
        ReadingExpeditionStore.restoreFromBackup(context, wrappedBackup)
        assertEquals(5, ReadingExpeditionStore.completedCount(context))
        assertEquals(180L, ReadingExpeditionStore.totalFocusMinutes(context))
    }

    @Test
    fun formatExpeditionTimePadsMinutesAndSeconds() {
        assertEquals("00:00", formatExpeditionTime(-10))
        assertEquals("00:00", formatExpeditionTime(0))
        assertEquals("01:05", formatExpeditionTime(65))
        assertEquals("15:00", formatExpeditionTime(900))
        assertEquals("45:00", formatExpeditionTime(2700))
    }
}
