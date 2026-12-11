package pl.librarium.reader

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.librarium.AppUiSkin
import pl.librarium.LibrariumTheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1100dp-h700dp-land")
class TtsAudiobookControlsTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        AmbientSoundscapePlayer.setDucking(false)
        AmbientSoundscapePlayer.stop()
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @After
    fun tearDown() {
        AmbientSoundscapePlayer.setDucking(false)
        AmbientSoundscapePlayer.stop()
    }

    @Test
    fun allSleepTimerPresetsExposeExpectedIdsLabelsAndMinutes() {
        assertEquals(6, SleepTimerPreset.entries.size)

        assertEquals("off", SleepTimerPreset.OFF.id)
        assertEquals("Wyłączony", SleepTimerPreset.OFF.labelPl)
        assertEquals(0, SleepTimerPreset.OFF.minutes)

        assertEquals("min_15", SleepTimerPreset.MIN_15.id)
        assertEquals("15 min", SleepTimerPreset.MIN_15.labelPl)
        assertEquals(15, SleepTimerPreset.MIN_15.minutes)

        assertEquals("min_30", SleepTimerPreset.MIN_30.id)
        assertEquals("30 min", SleepTimerPreset.MIN_30.labelPl)
        assertEquals(30, SleepTimerPreset.MIN_30.minutes)

        assertEquals("min_45", SleepTimerPreset.MIN_45.id)
        assertEquals("45 min", SleepTimerPreset.MIN_45.labelPl)
        assertEquals(45, SleepTimerPreset.MIN_45.minutes)

        assertEquals("min_60", SleepTimerPreset.MIN_60.id)
        assertEquals("60 min", SleepTimerPreset.MIN_60.labelPl)
        assertEquals(60, SleepTimerPreset.MIN_60.minutes)

        assertEquals("end_chapter", SleepTimerPreset.END_OF_CHAPTER.id)
        assertEquals("Koniec rozdziału", SleepTimerPreset.END_OF_CHAPTER.labelPl)
        assertEquals(-1, SleepTimerPreset.END_OF_CHAPTER.minutes)

        assertEquals(SleepTimerPreset.MIN_45, SleepTimerPreset.fromId("min_45"))
        assertEquals(SleepTimerPreset.END_OF_CHAPTER, SleepTimerPreset.fromId("END_OF_CHAPTER"))
        assertEquals(SleepTimerPreset.OFF, SleepTimerPreset.fromId("unknown"))
        assertEquals(SleepTimerPreset.OFF, SleepTimerPreset.fromId(null))

        assertNull(ActiveSleepTimer.fromPreset(SleepTimerPreset.OFF))
        assertEquals(900, ActiveSleepTimer.fromPreset(SleepTimerPreset.MIN_15)!!.remainingSeconds)
        assertEquals(1800, ActiveSleepTimer.fromPreset(SleepTimerPreset.MIN_30)!!.remainingSeconds)
        assertEquals(2700, ActiveSleepTimer.fromPreset(SleepTimerPreset.MIN_45)!!.remainingSeconds)
        assertEquals(3600, ActiveSleepTimer.fromPreset(SleepTimerPreset.MIN_60)!!.remainingSeconds)
        assertEquals(0, ActiveSleepTimer.fromPreset(SleepTimerPreset.END_OF_CHAPTER)!!.remainingSeconds)
    }

    @Test
    fun activeSleepTimerTickAndExpirationDistinguishTimedVsEndOfChapter() {
        val timer15 = ActiveSleepTimer.fromPreset(SleepTimerPreset.MIN_15)!!
        assertEquals("15:00", timer15.formatLabel())
        assertFalse(timer15.isExpired(chapterCompleted = false))
        assertFalse(timer15.isExpired(chapterCompleted = true))

        val ticked = timer15.tick()
        assertEquals(899, ticked.remainingSeconds)
        assertEquals("14:59", ticked.formatLabel())

        val lastSecond = ActiveSleepTimer(SleepTimerPreset.MIN_15, remainingSeconds = 1)
        assertFalse(lastSecond.isExpired())
        val expired = lastSecond.tick()
        assertEquals(0, expired.remainingSeconds)
        assertEquals("00:00", expired.formatLabel())
        assertTrue(expired.isExpired(chapterCompleted = false))
        assertEquals(0, expired.tick().remainingSeconds)

        val timer60 = ActiveSleepTimer.fromPreset(SleepTimerPreset.MIN_60)!!
        assertEquals("60:00", timer60.formatLabel())

        val chapterTimer = ActiveSleepTimer.fromPreset(SleepTimerPreset.END_OF_CHAPTER)!!
        assertEquals("Rozdz.", chapterTimer.formatLabel())
        assertEquals(0, chapterTimer.tick().remainingSeconds)
        assertFalse(chapterTimer.isExpired(chapterCompleted = false))
        assertTrue(chapterTimer.isExpired(chapterCompleted = true))

        val offTimer = ActiveSleepTimer(SleepTimerPreset.OFF, remainingSeconds = 0)
        assertFalse(offTimer.isExpired(chapterCompleted = true))
    }

    @Test
    fun ambientDuckingAttenuatesLiveGainWithoutOverwritingSavedVolume() {
        AmbientSoundscapePlayer.start(context, AmbientSoundPreset.RAIN, 0.80f)
        assertFalse(AmbientSoundscapePlayer.isDucked())
        assertEquals(0.80f, AmbientSoundscapePlayer.currentVolume(context), 0.001f)
        assertEquals(0.80f, AmbientSoundscapePlayer.currentEffectiveGain(), 0.001f)

        AmbientSoundscapePlayer.setDucking(true)
        assertTrue(AmbientSoundscapePlayer.isDucked())
        assertEquals(0.80f, AmbientSoundscapePlayer.currentVolume(context), 0.001f)
        assertEquals(0.80f * 0.55f, AmbientSoundscapePlayer.currentEffectiveGain(), 0.001f)

        AmbientSoundscapePlayer.setVolume(context, 0.60f)
        assertTrue(AmbientSoundscapePlayer.isDucked())
        assertEquals(0.60f, AmbientSoundscapePlayer.currentVolume(context), 0.001f)
        assertEquals(0.60f * 0.55f, AmbientSoundscapePlayer.currentEffectiveGain(), 0.001f)

        AmbientSoundscapePlayer.start(context, AmbientSoundPreset.FIREPLACE, 0.50f)
        assertTrue(AmbientSoundscapePlayer.isDucked())
        assertEquals(0.50f, AmbientSoundscapePlayer.currentVolume(context), 0.001f)
        assertEquals(0.50f * 0.55f, AmbientSoundscapePlayer.currentEffectiveGain(), 0.001f)

        AmbientSoundscapePlayer.setDucking(false)
        assertFalse(AmbientSoundscapePlayer.isDucked())
        assertEquals(0.50f, AmbientSoundscapePlayer.currentVolume(context), 0.001f)
        assertEquals(0.50f, AmbientSoundscapePlayer.currentEffectiveGain(), 0.001f)
    }

    @Test
    fun ttsSpeedCycleStepsThroughExpectedPresets() {
        assertEquals(1.0f, nextTtsAudiobookSpeed(0.8f), 0.001f)
        assertEquals(1.2f, nextTtsAudiobookSpeed(1.0f), 0.001f)
        assertEquals(1.5f, nextTtsAudiobookSpeed(1.2f), 0.001f)
        assertEquals(0.8f, nextTtsAudiobookSpeed(1.5f), 0.001f)
        assertEquals(0.8f, nextTtsAudiobookSpeed(1.8f), 0.001f)
        assertEquals("0.8×", formatTtsSpeedLabel(0.8f))
        assertEquals("1.0×", formatTtsSpeedLabel(1.0f))
        assertEquals("1.2×", formatTtsSpeedLabel(1.2f))
        assertEquals("1.5×", formatTtsSpeedLabel(1.5f))
    }

    @Test
    fun ttsAudiobookMiniBarRendersControlsSpeedCycleTimerPillAndDuckingBadge() {
        var speaking by mutableStateOf(true)
        var speed by mutableFloatStateOf(1.0f)
        var ambientPlaying by mutableStateOf(true)
        var ambientDucked by mutableStateOf(true)
        var timerPickerOpened = false
        var stopped = false

        rule.setContent {
            LibrariumTheme(dark = false, skin = AppUiSkin.PIXEL_GRIMOIRE) {
                TtsAudiobookMiniBar(
                    speaking = speaking,
                    ttsSpeed = speed,
                    sleepTimer = ActiveSleepTimer(SleepTimerPreset.MIN_15, remainingSeconds = 14 * 60 + 55),
                    ambientPlaying = ambientPlaying,
                    ambientDucked = ambientDucked,
                    onTogglePlayPause = { speaking = !speaking },
                    onSpeedChange = { speed = it },
                    onOpenSleepTimer = { timerPickerOpened = true },
                    onStop = { stopped = true }
                )
            }
        }

        rule.onNodeWithTag("tts-audiobook-minibar").assertIsDisplayed()
        rule.onNodeWithText("Pauza").assertIsDisplayed()
        rule.onNodeWithText("1.0×").assertIsDisplayed()
        rule.onNodeWithText("⏱ 14:55").assertIsDisplayed()
        rule.onNodeWithText("Ambient -40%").assertIsDisplayed()

        rule.onNodeWithTag("tts-mini-speed").performClick()
        assertEquals(1.2f, speed, 0.001f)
        rule.onNodeWithText("1.2×").assertIsDisplayed()

        rule.onNodeWithTag("tts-mini-speed").performClick()
        assertEquals(1.5f, speed, 0.001f)
        rule.onNodeWithText("1.5×").assertIsDisplayed()

        rule.onNodeWithTag("tts-mini-speed").performClick()
        assertEquals(0.8f, speed, 0.001f)
        rule.onNodeWithText("0.8×").assertIsDisplayed()

        rule.onNodeWithTag("tts-mini-play-pause").performClick()
        assertFalse(speaking)
        rule.onNodeWithText("Graj").assertIsDisplayed()

        rule.onNodeWithTag("tts-mini-sleep-timer").performClick()
        assertTrue(timerPickerOpened)

        ambientDucked = false
        rule.waitForIdle()
        rule.onNodeWithText("Ambient -40%").assertDoesNotExist()

        rule.onNodeWithTag("tts-mini-stop").performClick()
        assertTrue(stopped)
    }

    @Test
    fun ttsAudiobookMiniBarShowsEndOfChapterTimerAndHidesDuckingWhenAmbientStopped() {
        rule.setContent {
            LibrariumTheme(dark = true, skin = AppUiSkin.COZY_PIXEL_WOOD) {
                TtsAudiobookMiniBar(
                    speaking = true,
                    ttsSpeed = 1.2f,
                    sleepTimer = ActiveSleepTimer.fromPreset(SleepTimerPreset.END_OF_CHAPTER),
                    ambientPlaying = false,
                    ambientDucked = true,
                    onTogglePlayPause = {},
                    onSpeedChange = {},
                    onOpenSleepTimer = {},
                    onStop = {}
                )
            }
        }

        rule.onNodeWithText("⏱ Rozdz.").assertIsDisplayed()
        rule.onNodeWithText("1.2×").assertIsDisplayed()
        rule.onNodeWithText("Ambient -40%").assertDoesNotExist()
    }

    @Test
    fun sleepTimerPickerDialogRendersAllPresetsAndDispatchesSelectionAndDismiss() {
        var selected: SleepTimerPreset? = null
        var dismissed = false

        rule.setContent {
            LibrariumTheme(dark = false, skin = AppUiSkin.PIXEL_GRIMOIRE) {
                SleepTimerPickerDialog(
                    activeTimer = ActiveSleepTimer.fromPreset(SleepTimerPreset.MIN_30),
                    onSelectPreset = { selected = it },
                    onDismiss = { dismissed = true }
                )
            }
        }

        rule.onNodeWithTag("sleep-timer-dialog").assertIsDisplayed()
        rule.onNodeWithText("Timer snu").assertIsDisplayed()
        SleepTimerPreset.entries.forEach { preset ->
            rule.onNodeWithText(preset.labelPl).assertIsDisplayed()
        }

        rule.onNodeWithTag("sleep-timer-preset-end_chapter").performClick()
        assertEquals(SleepTimerPreset.END_OF_CHAPTER, selected)

        rule.onNodeWithTag("sleep-timer-dismiss").performClick()
        assertTrue(dismissed)
    }
}
