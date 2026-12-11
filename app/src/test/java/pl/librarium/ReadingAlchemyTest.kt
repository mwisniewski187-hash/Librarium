package pl.librarium

import android.content.Context
import org.json.JSONObject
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
class ReadingAlchemyTest {
    private lateinit var context: Context

    @Before
    fun reset() {
        context = RuntimeEnvironment.getApplication()
        listOf("reading_alchemy", "reading_rewards").forEach { name ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    private fun grantSparks(amount: Int) {
        // earnForReading awards 1 Spark per 5 minutes (up to 90 per call).
        var remaining = amount
        while (remaining > 0) {
            val chunk = minOf(remaining, 90)
            ReadingGame.earnForReading(context, 0L, chunk.toLong() * 300L)
            remaining -= chunk
        }
    }

    @Test
    fun elixirsExposeExactCatalogMetadata() {
        assertEquals(4, ReadingAlchemy.elixirs.size)
        assertEquals(
            listOf("streak_shield", "xp_double", "sparks_boost", "boss_blade"),
            ReadingAlchemy.elixirs.map { it.id }
        )
        assertEquals(listOf(25, 30, 20, 25), ReadingAlchemy.elixirs.map { it.cost })
        assertEquals(listOf("Tarcza", "2×XP", "+50%✦", "2×Boss"), ReadingAlchemy.elixirs.map { it.badgeLabel })
    }

    @Test
    fun brewRequiresEnoughSparksAndStacksShieldsSafely() {
        assertFalse(ReadingAlchemy.brew(context, AlchemyElixir.STREAK_SHIELD, nowMs = 1_000L))
        assertEquals(0, ReadingAlchemy.streakShieldCount(context))
        assertFalse(ReadingAlchemy.consumeStreakShield(context))

        grantSparks(55)
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.STREAK_SHIELD, nowMs = 1_000L))
        assertEquals(30, ReadingGame.sparks(context))
        assertEquals(1, ReadingAlchemy.streakShieldCount(context))

        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.STREAK_SHIELD, nowMs = 2_000L))
        assertEquals(5, ReadingGame.sparks(context))
        assertEquals(2, ReadingAlchemy.streakShieldCount(context))
        assertEquals("×2", ReadingAlchemy.activeBuffs(context, 2_000L).single().remainingLabel)

        assertTrue(ReadingAlchemy.consumeStreakShield(context))
        assertEquals(1, ReadingAlchemy.streakShieldCount(context))
        assertTrue(ReadingAlchemy.consumeStreakShield(context))
        assertEquals(0, ReadingAlchemy.streakShieldCount(context))
        assertFalse(ReadingAlchemy.consumeStreakShield(context))
        assertTrue(ReadingAlchemy.activeBuffs(context, 2_000L).isEmpty())
    }

    @Test
    fun xpDoubleLastsSixtyMinutesExtendsAndExpiresCleanly() {
        val start = 1_000_000L
        assertEquals(1.0f, ReadingAlchemy.xpMultiplier(context, start), 0.0001f)
        assertEquals(0, ReadingAlchemy.xpBoostRemainingMinutes(context, start))

        grantSparks(60)
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.XP_DOUBLE, nowMs = start))
        assertEquals(30, ReadingGame.sparks(context))
        assertEquals(2.0f, ReadingAlchemy.xpMultiplier(context, start), 0.0001f)
        assertEquals(60, ReadingAlchemy.xpBoostRemainingMinutes(context, start))
        assertEquals(1, ReadingAlchemy.xpBoostRemainingMinutes(context, start + 59L * 60_000L + 1L))
        assertEquals(1.0f, ReadingAlchemy.xpMultiplier(context, start + 60L * 60_000L), 0.0001f)
        assertEquals(0, ReadingAlchemy.xpBoostRemainingMinutes(context, start + 60L * 60_000L))

        // Re-brewing before expiration extends active timer by another 60 minutes.
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.XP_DOUBLE, nowMs = start + 10L * 60_000L))
        assertEquals(110, ReadingAlchemy.xpBoostRemainingMinutes(context, start + 10L * 60_000L))
        assertEquals(2.0f, ReadingAlchemy.xpMultiplier(context, start + 119L * 60_000L), 0.0001f)
        assertEquals(1.0f, ReadingAlchemy.xpMultiplier(context, start + 120L * 60_000L), 0.0001f)
    }

    @Test
    fun sparksBoostGrantsThreeChargesAndBoostsReadingGameQuestSparks() {
        assertEquals(0, ReadingAlchemy.sparksBoostCharges(context))
        assertEquals(1.0f, ReadingAlchemy.consumeSparksBoostMultiplier(context), 0.0001f)

        grantSparks(20)
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.SPARKS_BOOST))
        assertEquals(0, ReadingGame.sparks(context))
        assertEquals(3, ReadingAlchemy.sparksBoostCharges(context))

        val day = LocalDate.of(2026, 11, 19)
        val stats = GameStats(
            lifetimeMinutes = 60L,
            dailySeconds = listOf(0L, 0L, 0L, 0L, 0L, 0L, 3000L),
            totalBooks = 1,
            finishedBooks = 0,
            notes = 0,
            level = 2,
            calendarDate = day
        )
        // daily_10 base reward = 4 sparks -> boosted 1.5x = 6 sparks, consumes 1 charge (3 -> 2).
        assertTrue(ReadingGame.claimQuest(context, "daily_10", day, stats))
        assertEquals(6, ReadingGame.sparks(context))
        assertEquals(2, ReadingAlchemy.sparksBoostCharges(context))

        // Consume remaining 2 charges directly.
        assertEquals(1.5f, ReadingAlchemy.consumeSparksBoostMultiplier(context), 0.0001f)
        assertEquals(1.5f, ReadingAlchemy.consumeSparksBoostMultiplier(context), 0.0001f)
        assertEquals(0, ReadingAlchemy.sparksBoostCharges(context))
        assertEquals(1.0f, ReadingAlchemy.consumeSparksBoostMultiplier(context), 0.0001f)

        // With 0 charges left, quest reward uses normal 1x Sparks.
        assertTrue(ReadingGame.claimQuest(context, "daily_25", day, stats))
        assertEquals(14, ReadingGame.sparks(context))
    }

    @Test
    fun bossBladeDoublesBossDamageAndXpDoubleDoublesReadingGameXp() {
        val now = System.currentTimeMillis()
        assertEquals(1, ReadingAlchemy.bossDamageMultiplier(context, now))
        grantSparks(55)
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.BOSS_BLADE, nowMs = now))
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.XP_DOUBLE, nowMs = now))
        assertEquals(2, ReadingAlchemy.bossDamageMultiplier(context, now + 23L * 3_600_000L))
        assertEquals(1, ReadingAlchemy.bossDamageMultiplier(context, now + 24L * 3_600_000L))

        val buffs = ReadingAlchemy.activeBuffs(context, now)
        assertEquals(setOf(AlchemyElixir.XP_DOUBLE, AlchemyElixir.BOSS_BLADE), buffs.map { it.elixir }.toSet())

        ReadingGame.recordBossReadingProgress(context, 15)
        assertEquals(30, ReadingGame.bossDamageMinutes(context)["distraction_golem"])

        assertTrue(ReadingGame.recordChapterCompleted(context, "b1", 0))
        // Base chapter XP = 3 min -> doubled = 6 min (360s).
        assertEquals(360L, ReadingRewards.bonusXpSeconds(context))
    }

    @Test
    fun snapshotAndMergeAreIdempotentAndPreserveHigherLocalState() {
        val t0 = 5_000_000L
        grantSparks(100)
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.STREAK_SHIELD, nowMs = t0))
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.SPARKS_BOOST, nowMs = t0))
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.XP_DOUBLE, nowMs = t0))
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.BOSS_BLADE, nowMs = t0))

        val snapshot = ReadingAlchemy.prefsSnapshotJson(context)
        context.getSharedPreferences("reading_alchemy", Context.MODE_PRIVATE).edit().clear().commit()

        repeat(2) {
            ReadingAlchemy.mergeBackupJson(context, snapshot)
        }
        assertEquals(1, ReadingAlchemy.streakShieldCount(context))
        assertEquals(3, ReadingAlchemy.sparksBoostCharges(context))
        assertEquals(2.0f, ReadingAlchemy.xpMultiplier(context, t0), 0.0001f)
        assertEquals(2, ReadingAlchemy.bossDamageMultiplier(context, t0))

        // Higher local shield count must not be downgraded by smaller backup.
        grantSparks(25)
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.STREAK_SHIELD, nowMs = t0))
        assertEquals(2, ReadingAlchemy.streakShieldCount(context))
        val smallerBackup = JSONObject().put("streak_shields", 1).put("sparks_boost_charges", 1)
        ReadingAlchemy.mergeBackupJson(context, smallerBackup)
        assertEquals(2, ReadingAlchemy.streakShieldCount(context))
        assertEquals(3, ReadingAlchemy.sparksBoostCharges(context))
    }
}
