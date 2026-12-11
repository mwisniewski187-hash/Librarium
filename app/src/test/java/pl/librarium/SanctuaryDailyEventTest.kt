package pl.librarium

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SanctuaryDailyEventTest {
    private lateinit var context: Context

    @Before
    fun reset() {
        context = RuntimeEnvironment.getApplication()
        listOf("sanctuary_events", "reading_rewards", "reading_alchemy").forEach { name ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test
    fun dailyEncounterRotatesThreeArchetypesDeterministicallyByEpochDay() {
        val day0 = SanctuaryDailyEvent.todayEncounter(context, epochDay = 0L)
        val day1 = SanctuaryDailyEvent.todayEncounter(context, epochDay = 1L)
        val day2 = SanctuaryDailyEvent.todayEncounter(context, epochDay = 2L)
        val day3 = SanctuaryDailyEvent.todayEncounter(context, epochDay = 3L)

        assertEquals(SanctuaryEventArchetype.WANDERING_MERCHANT.id, day0.archetypeId)
        assertEquals("Wędrowny Kupiec Zwojów", day0.titlePl)
        assertEquals(SanctuaryEventArchetype.RUNE_CHEST.id, day1.archetypeId)
        assertEquals("Tajemnicza Skrzynia Run", day1.titlePl)
        assertEquals(SanctuaryEventArchetype.SAGE_RIDDLE.id, day2.archetypeId)
        assertEquals("Zagadka Mędrca", day2.titlePl)
        assertEquals(day0.archetypeId, day3.archetypeId)

        assertTrue(day0.choices.size == 3)
        assertTrue(day1.choices.size == 3)
        assertTrue(day2.choices.size == 3)
        assertNull(day0.resolvedChoiceId)
    }

    @Test
    fun dailyEncounterAllowsOnlyOneResolutionPerCalendarDayAndGrantsRewards() {
        val day = 20_400L // 20400 % 3 == 0 -> WANDERING_MERCHANT
        val encounter = SanctuaryDailyEvent.todayEncounter(context, epochDay = day)
        val bladeChoice = encounter.choices.first { it.bossDamageReward > 0 }

        assertNull(SanctuaryDailyEvent.resolveChoice(context, "unknown_choice", epochDay = day))
        assertNull(SanctuaryDailyEvent.todayEncounter(context, epochDay = day).resolvedChoiceId)

        val resolution = SanctuaryDailyEvent.resolveChoice(context, bladeChoice.id, epochDay = day)
        assertNotNull(resolution)
        assertEquals(bladeChoice.id, resolution!!.choice.id)
        assertEquals(bladeChoice.sparksReward, resolution.sparksAwarded)
        assertEquals(bladeChoice.bondXpReward, resolution.bondXpAwarded)
        assertEquals(bladeChoice.bossDamageReward, resolution.bossDamageAwarded)

        assertEquals(bladeChoice.sparksReward, ReadingGame.sparks(context))
        assertEquals(bladeChoice.bondXpReward * 60L, ReadingRewards.bonusXpSeconds(context))
        assertEquals(
            bladeChoice.bossDamageReward,
            ReadingGame.bossDamageMinutes(context)["distraction_golem"]
        )
        assertEquals(bladeChoice.id, SanctuaryDailyEvent.todayEncounter(context, epochDay = day).resolvedChoiceId)

        // Second attempt on the same calendar day is blocked.
        val otherChoice = encounter.choices.first { it.id != bladeChoice.id }
        assertNull(SanctuaryDailyEvent.resolveChoice(context, bladeChoice.id, epochDay = day))
        assertNull(SanctuaryDailyEvent.resolveChoice(context, otherChoice.id, epochDay = day))
        assertEquals(bladeChoice.sparksReward, ReadingGame.sparks(context))

        // Next calendar day opens a fresh encounter.
        val nextDay = day + 1L
        val nextEncounter = SanctuaryDailyEvent.todayEncounter(context, epochDay = nextDay)
        assertNull(nextEncounter.resolvedChoiceId)
        val nextChoice = nextEncounter.choices.first { it.bondXpReward > 0 }
        val nextResolution = SanctuaryDailyEvent.resolveChoice(context, nextChoice.id, epochDay = nextDay)
        assertNotNull(nextResolution)
        assertEquals(bladeChoice.sparksReward + nextChoice.sparksReward, ReadingGame.sparks(context))
        assertEquals(
            (bladeChoice.bondXpReward + nextChoice.bondXpReward) * 60L,
            ReadingRewards.bonusXpSeconds(context)
        )
    }

    @Test
    fun fourBossBestiaryCatalogSpritesAndDefeatCountsWorkCorrectly() {
        assertEquals(4, ReadingGame.bosses.size)
        assertEquals(4, ReadingGame.bossQuests.size)

        val leviathan = ReadingGame.bosses.firstOrNull { it.id == "insomnia_leviathan" }
        assertNotNull(leviathan)
        assertEquals("Lewiatan Bezsenności", leviathan!!.name)
        assertEquals("Pożeracz Niedokończonych Rozdziałów", leviathan.title)

        val catalog = ReadingGame.bestiaryCatalog()
        assertEquals(4, catalog.size)
        assertEquals(ReadingGame.bosses.map { it.id }, catalog.map { it.bossId })
        catalog.forEach { info ->
            assertTrue(info.lorePl.isNotBlank())
            assertTrue(info.weaknessPl.isNotBlank())
            assertTrue(info.trophyNamePl.isNotBlank())
            assertTrue(info.passiveBonusPl.isNotBlank())

            val grid = bossSpriteGrid(info.bossId)
            assertEquals("Sprite ${info.bossId} must have 24 rows", 24, grid.size)
            assertTrue("Sprite ${info.bossId} rows must be 24 wide", grid.all { it.length == 24 })
        }

        val initialCounts = ReadingGame.bossDefeatCounts(context)
        assertEquals(4, initialCounts.size)
        assertTrue(initialCounts.values.all { it == 0 })

        ReadingGame.recordBossReadingProgress(context, 65)
        assertTrue(ReadingGame.claimBossVictory(context, "distraction_golem", 0L))
        val afterVictory = ReadingGame.bossDefeatCounts(context)
        assertEquals(1, afterVictory["distraction_golem"])
        assertEquals(0, afterVictory["insomnia_leviathan"])

        // Legacy fallback: if a boss is already in defeated_bosses without boss_defeat_counts, count falls back to 1.
        context.getSharedPreferences("reading_rewards", Context.MODE_PRIVATE).edit()
            .putStringSet("defeated_bosses", setOf("distraction_golem", "oblivion_archmage"))
            .remove("boss_defeat_counts")
            .commit()
        val fallbackCounts = ReadingGame.bossDefeatCounts(context)
        assertEquals(1, fallbackCounts["distraction_golem"])
        assertEquals(1, fallbackCounts["oblivion_archmage"])
        assertEquals(0, fallbackCounts["insomnia_leviathan"])

        // Backup merge preserves defeated counts for legacy defeated bosses too.
        val backup = JSONObject()
            .put("defeated_bosses", JSONObject().put("kind", "set").put("value", JSONArray(listOf("insomnia_leviathan"))))
        ReadingGame.mergeBackupPreferences(context, backup, 0L)
        assertEquals(1, ReadingGame.bossDefeatCounts(context)["insomnia_leviathan"])
    }

    @Test
    fun sanctuaryBackupRoundTripPreservesResolvedEncountersIdempotently() {
        val day = 20_402L // 20402 % 3 == 2 -> SAGE_RIDDLE
        val encounter = SanctuaryDailyEvent.todayEncounter(context, epochDay = day)
        val choice = encounter.choices.first()
        assertNotNull(SanctuaryDailyEvent.resolveChoice(context, choice.id, epochDay = day))

        val snapshot = SanctuaryDailyEvent.prefsSnapshotJson(context)
        context.getSharedPreferences("sanctuary_events", Context.MODE_PRIVATE).edit().clear().commit()
        assertNull(SanctuaryDailyEvent.todayEncounter(context, epochDay = day).resolvedChoiceId)

        repeat(2) {
            SanctuaryDailyEvent.restoreFromBackup(context, snapshot)
        }

        val restored = SanctuaryDailyEvent.todayEncounter(context, epochDay = day)
        assertEquals(choice.id, restored.resolvedChoiceId)
        assertNull(SanctuaryDailyEvent.resolveChoice(context, choice.id, epochDay = day))
    }
}
