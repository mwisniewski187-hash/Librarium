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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CompanionEvolutionTest {
    private lateinit var context: Context

    @Before fun reset() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("companion_evolution", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test fun defaultsToStageOneWithZeroBondXp() {
        val state = CompanionEvolution.stateFor(context, petUnlockLevel = 1)
        assertEquals(1, state.petUnlockLevel)
        assertEquals(0, state.bondXp)
        assertEquals(EvolutionStage.STAGE_1, state.unlockedStage)
        assertEquals(EvolutionStage.STAGE_1, state.displayStage)
        assertEquals(EvolutionStage.STAGE_2, state.nextStage)
        assertEquals(0f, state.progressToNext, 0.0001f)
        assertEquals(1, CompanionEvolution.activeDisplayStage(context, 1))
    }

    @Test fun progressesThroughStageTwoAndStageThreeAndIgnoresNonPositiveXp() {
        val ignoredZero = CompanionEvolution.awardBondXp(context, 2, 0)
        assertEquals(0, ignoredZero.bondXp)
        val ignoredNegative = CompanionEvolution.awardBondXp(context, 2, -50)
        assertEquals(0, ignoredNegative.bondXp)

        val halfwayOne = CompanionEvolution.awardBondXp(context, 2, 60)
        assertEquals(EvolutionStage.STAGE_1, halfwayOne.unlockedStage)
        assertEquals(EvolutionStage.STAGE_2, halfwayOne.nextStage)
        assertEquals(0.5f, halfwayOne.progressToNext, 0.001f)

        val stageTwo = CompanionEvolution.awardBondXp(context, 2, 60)
        assertEquals(120, stageTwo.bondXp)
        assertEquals(EvolutionStage.STAGE_2, stageTwo.unlockedStage)
        assertEquals(EvolutionStage.STAGE_2, stageTwo.displayStage)
        assertEquals(EvolutionStage.STAGE_3, stageTwo.nextStage)
        assertEquals(0f, stageTwo.progressToNext, 0.001f)

        val halfwayTwo = CompanionEvolution.awardBondXp(context, 2, 120)
        assertEquals(240, halfwayTwo.bondXp)
        assertEquals(EvolutionStage.STAGE_2, halfwayTwo.unlockedStage)
        assertEquals(0.5f, halfwayTwo.progressToNext, 0.001f)

        val stageThree = CompanionEvolution.awardBondXp(context, 2, 120)
        assertEquals(360, stageThree.bondXp)
        assertEquals(EvolutionStage.STAGE_3, stageThree.unlockedStage)
        assertEquals(EvolutionStage.STAGE_3, stageThree.displayStage)
        assertNull(stageThree.nextStage)
        assertEquals(1f, stageThree.progressToNext, 0.001f)

        // Independent per companion
        assertEquals(EvolutionStage.STAGE_1, CompanionEvolution.stateFor(context, 1).unlockedStage)
    }

    @Test fun blocksLockedStagesAndSwitchesFreelyBetweenUnlockedStages() {
        assertFalse(CompanionEvolution.setDisplayStage(context, 1, 2))
        assertFalse(CompanionEvolution.setDisplayStage(context, 1, 3))
        assertFalse(CompanionEvolution.setDisplayStage(context, 1, 0))
        assertEquals(1, CompanionEvolution.activeDisplayStage(context, 1))

        CompanionEvolution.awardBondXp(context, 1, 150)
        assertFalse(CompanionEvolution.setDisplayStage(context, 1, 3))
        assertTrue(CompanionEvolution.setDisplayStage(context, 1, 1))
        assertEquals(1, CompanionEvolution.activeDisplayStage(context, 1))
        assertTrue(CompanionEvolution.setDisplayStage(context, 1, 2))
        assertEquals(2, CompanionEvolution.activeDisplayStage(context, 1))

        CompanionEvolution.awardBondXp(context, 1, 250)
        assertTrue(CompanionEvolution.setDisplayStage(context, 1, 3))
        assertEquals(3, CompanionEvolution.activeDisplayStage(context, 1))
        assertTrue(CompanionEvolution.setDisplayStage(context, 1, 1))
        assertEquals(EvolutionStage.STAGE_3, CompanionEvolution.stateFor(context, 1).unlockedStage)
        assertEquals(EvolutionStage.STAGE_1, CompanionEvolution.stateFor(context, 1).displayStage)
    }

    @Test fun snapshotRoundTripAndBackupMergeKeepMaxBondAndValidDisplayOverrides() {
        CompanionEvolution.awardBondXp(context, 1, 180)
        assertTrue(CompanionEvolution.setDisplayStage(context, 1, 1))
        CompanionEvolution.awardBondXp(context, 3, 400)
        assertTrue(CompanionEvolution.setDisplayStage(context, 3, 2))

        val snapshot = CompanionEvolution.prefsSnapshotJson(context)

        // Simulate device with partial local progress on pet 1 (higher) and pet 4 (local only)
        context.getSharedPreferences("companion_evolution", Context.MODE_PRIVATE)
            .edit().clear().commit()
        CompanionEvolution.awardBondXp(context, 1, 420)
        assertTrue(CompanionEvolution.setDisplayStage(context, 1, 2))
        CompanionEvolution.awardBondXp(context, 4, 130)

        // Inject an out-of-range display stage in backup for pet 5 (only 50 XP -> max stage 1)
        snapshot.getJSONObject("bond_xp").put("5", 50)
        snapshot.getJSONObject("display_stages").put("5", 3)

        repeat(2) {
            CompanionEvolution.restoreFromBackup(context, snapshot)
        }

        // Pet 1 keeps local higher XP (420 vs 180) and valid local display stage (2)
        val pet1 = CompanionEvolution.stateFor(context, 1)
        assertEquals(420, pet1.bondXp)
        assertEquals(EvolutionStage.STAGE_3, pet1.unlockedStage)
        assertEquals(EvolutionStage.STAGE_2, pet1.displayStage)

        // Pet 3 restores XP (400) and valid backup display override (2)
        val pet3 = CompanionEvolution.stateFor(context, 3)
        assertEquals(400, pet3.bondXp)
        assertEquals(EvolutionStage.STAGE_3, pet3.unlockedStage)
        assertEquals(EvolutionStage.STAGE_2, pet3.displayStage)

        // Pet 4 keeps local-only progress
        val pet4 = CompanionEvolution.stateFor(context, 4)
        assertEquals(130, pet4.bondXp)
        assertEquals(EvolutionStage.STAGE_2, pet4.unlockedStage)

        // Pet 5 rejects invalid stage 3 override because unlocked stage is 1
        val pet5 = CompanionEvolution.stateFor(context, 5)
        assertEquals(50, pet5.bondXp)
        assertEquals(EvolutionStage.STAGE_1, pet5.unlockedStage)
        assertEquals(EvolutionStage.STAGE_1, pet5.displayStage)
    }

    @Test fun stageDialogueAndEvolutionPixelLayersAreValid32By32() {
        for (stage in EvolutionStage.entries) {
            val line = CompanionEvolution.stageDialogue("Kot Koko", stage)
            assertTrue(line.contains("Kot Koko"))
        }

        assertNull(PremiumMascotArt.evolutionStageLayer(0))
        assertNull(PremiumMascotArt.evolutionStageLayer(1))

        val layer2 = PremiumMascotArt.evolutionStageLayer(2)
        val layer3 = PremiumMascotArt.evolutionStageLayer(3)
        assertNotNull(layer2)
        assertNotNull(layer3)
        assertNotEquals(layer2!!.rows, layer3!!.rows)

        listOf(layer2, layer3).forEach { layer ->
            assertEquals(32, layer.rows.size)
            layer.rows.forEach { row ->
                assertEquals(32, row.length)
                row.forEach { ch ->
                    assertTrue(
                        "Pixel char '$ch' missing from palette",
                        ch == '.' || layer.palette.containsKey(ch)
                    )
                }
            }
        }
    }
}
