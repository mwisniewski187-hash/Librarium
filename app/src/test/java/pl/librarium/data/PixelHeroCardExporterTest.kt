package pl.librarium.data

import android.content.Context
import android.graphics.BitmapFactory
import androidx.core.content.edit
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.librarium.AppUiSkin
import pl.librarium.CompanionEvolution
import pl.librarium.EvolutionStage
import pl.librarium.HeroAttributes
import pl.librarium.PetAura
import pl.librarium.ReadingGame
import pl.librarium.ReadingRewards
import pl.librarium.reader.ExpeditionPreset
import pl.librarium.reader.ReadingExpeditionStore
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PixelHeroCardExporterTest {

    private fun sampleHeroCardData(
        nickname: String = "Marek Złotopióry",
        skin: AppUiSkin = AppUiSkin.PIXEL_GRIMOIRE,
        bossDefeats: Map<String, Int> = emptyMap(),
        stage: EvolutionStage = EvolutionStage.STAGE_2
    ): HeroCardData = HeroCardData(
        nickname = nickname,
        level = ReadingRewards.progress(totalSeconds = 18_000L),
        milestoneTitle = "Strażnik opowieści",
        pet = ReadingRewards.petForLevel(10),
        evolutionStage = stage,
        accessoryId = "wizard_hat",
        attributes = HeroAttributes(
            wisdom = 24,
            stamina = 18,
            focus = 31,
            erudition = 27,
            sparkBonusPercent = 6
        ),
        totalMinutes = 300L,
        completedBooksCount = 7,
        streakDays = 12,
        expeditionsCompleted = 4,
        bossDefeats = bossDefeats,
        skin = skin,
        auraId = PetAura.STARDUST.id
    )

    private fun assertValidPng(bytes: ByteArray, expectedWidth: Int, expectedHeight: Int) {
        assertTrue("PNG payload must not be empty", bytes.size > 64)
        assertEquals(0x89.toByte(), bytes[0])
        assertEquals(0x50.toByte(), bytes[1]) // 'P'
        assertEquals(0x4E.toByte(), bytes[2]) // 'N'
        assertEquals(0x47.toByte(), bytes[3]) // 'G'
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertNotNull("Decoded bitmap must not be null", decoded)
        assertEquals(expectedWidth, decoded!!.width)
        assertEquals(expectedHeight, decoded.height)
        decoded.recycle()
    }

    @Test
    fun renderHeroCardBitmapHasDefault1080x1350Dimensions() {
        val bitmap = PixelHeroCardExporter.renderHeroCardBitmap(sampleHeroCardData())
        try {
            assertEquals(1080, bitmap.width)
            assertEquals(1350, bitmap.height)
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun exportPngBytesProducesValidDistinctPngAcrossAllFourSkins() {
        val hashes = AppUiSkin.entries.map { skin ->
            val bytes = PixelHeroCardExporter.exportPngBytes(
                sampleHeroCardData(
                    nickname = "",
                    skin = skin,
                    stage = EvolutionStage.STAGE_3
                )
            )
            assertValidPng(bytes, 1080, 1350)
            bytes.contentHashCode()
        }
        assertEquals(AppUiSkin.entries.size, hashes.distinct().size)
    }

    @Test
    fun renderChangesVisuallyBetweenZeroAndDefeatedBosses() {
        val zeroBossBytes = PixelHeroCardExporter.exportPngBytes(
            sampleHeroCardData(
                bossDefeats = mapOf(
                    "distraction_golem" to 0,
                    "procrastination_dragon" to 0,
                    "oblivion_archmage" to 0,
                    "insomnia_leviathan" to 0
                )
            )
        )
        val defeatedBossBytes = PixelHeroCardExporter.exportPngBytes(
            sampleHeroCardData(
                bossDefeats = mapOf(
                    "distraction_golem" to 2,
                    "procrastination_dragon" to 1,
                    "oblivion_archmage" to 0,
                    "insomnia_leviathan" to 3
                )
            )
        )
        assertValidPng(zeroBossBytes, 1080, 1350)
        assertValidPng(defeatedBossBytes, 1080, 1350)
        assertFalse(
            "Hero card PNG must visually differ when guild bosses are defeated",
            zeroBossBytes.contentEquals(defeatedBossBytes)
        )
    }

    @Test
    fun heroProfilePrefsSanitizesNicknameAndRoundTripsJsonBackup() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("hero_profile", Context.MODE_PRIVATE).edit(commit = true) { clear() }

        assertEquals("", HeroProfilePrefs.nickname(context))

        HeroProfilePrefs.setNickname(context, "  Arcymistrz_Bardzo_Długi_Przydomek_Ponad_Limit  ")
        val saved = HeroProfilePrefs.nickname(context)
        assertTrue(saved.isNotEmpty())
        assertTrue(saved.length <= HeroProfilePrefs.MAX_NICKNAME_LENGTH)
        assertEquals("Arcymistrz_Bardzo_Długi_Przy", saved)

        val snapshot = HeroProfilePrefs.prefsSnapshotJson(context)
        context.getSharedPreferences("hero_profile", Context.MODE_PRIVATE).edit(commit = true) { clear() }
        assertEquals("", HeroProfilePrefs.nickname(context))

        HeroProfilePrefs.restoreFromBackup(context, snapshot)
        assertEquals(saved, HeroProfilePrefs.nickname(context))

        // Also supports LibraryBackup {"kind":"string","value":"..."} envelope when local is empty.
        context.getSharedPreferences("hero_profile", Context.MODE_PRIVATE).edit(commit = true) { clear() }
        val wrapped = JSONObject().put(
            "nickname",
            JSONObject().put("kind", "string").put("value", "  Skryba Złoty  ")
        )
        HeroProfilePrefs.restoreFromBackup(context, wrapped)
        assertEquals("Skryba Złoty", HeroProfilePrefs.nickname(context))
    }

    @Test
    fun buildHeroCardDataCollectsLiveProgressionState() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("hero_profile", Context.MODE_PRIVATE).edit(commit = true) { clear() }
        context.getSharedPreferences("reading_rewards", Context.MODE_PRIVATE).edit(commit = true) { clear() }
        context.getSharedPreferences("companion_evolution", Context.MODE_PRIVATE).edit(commit = true) { clear() }
        context.getSharedPreferences("reading_expeditions", Context.MODE_PRIVATE).edit(commit = true) { clear() }

        HeroProfilePrefs.setNickname(context, "Kronikarz Echo")
        CompanionEvolution.awardBondXp(context, petUnlockLevel = 1, amount = 160)
        ReadingExpeditionStore.recordCompletion(context, ExpeditionPreset.STANDARD_25, elapsedSeconds = 1500)
        ReadingGame.awardBonusSparks(context, 40)
        ReadingGame.buyOrSelectAura(context, PetAura.STARDUST)

        val data = HeroProfilePrefs.buildHeroCardData(
            context = context,
            completedBooksCount = 4,
            totalReadingSeconds = 7200L,
            activeSkin = AppUiSkin.CLASSIC_EDITORIAL
        )

        assertEquals("Kronikarz Echo", data.nickname)
        assertEquals(EvolutionStage.STAGE_2, data.evolutionStage)
        assertEquals(4, data.completedBooksCount)
        assertEquals(1, data.expeditionsCompleted)
        assertEquals(AppUiSkin.CLASSIC_EDITORIAL, data.skin)
        assertEquals(PetAura.STARDUST.id, data.auraId)
        assertTrue(data.totalMinutes >= 120L)
        assertTrue(data.attributes.erudition >= 1)
    }

    @Test
    fun writeTempShareFileAndShareUriForFileCreateReadableCachePng() {
        val context = RuntimeEnvironment.getApplication()
        val file = PixelHeroCardExporter.writeTempShareFile(
            context = context,
            data = sampleHeroCardData(skin = AppUiSkin.COZY_PIXEL_WOOD)
        )

        assertTrue(file.exists())
        assertTrue(file.isFile)
        assertEquals("shared_hero_cards", file.parentFile?.name)
        assertEquals("librarium-karta-bohatera.png", file.name)

        val bytes = file.readBytes()
        assertValidPng(bytes, 1080, 1350)

        val uri = PixelHeroCardExporter.shareUriForFile(context, file)
        assertEquals("content", uri.scheme)
        assertEquals("${context.packageName}.fileprovider", uri.authority)
        assertEquals("/shared_hero_cards/librarium-karta-bohatera.png", uri.path)

        val outsideFile = File(context.filesDir, "outside-hero.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        var rejectedOutside = false
        try {
            PixelHeroCardExporter.shareUriForFile(context, outsideFile)
        } catch (_: IllegalArgumentException) {
            rejectedOutside = true
        }
        assertTrue("Files outside cache/shared_hero_cards must be rejected", rejectedOutside)
    }
}
