package pl.librarium.reader

import android.content.Context
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AmbientSoundscapeTest {
    private lateinit var context: Context

    @Before fun reset() {
        AmbientSoundscapePlayer.stop()
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun rms(samples: ShortArray): Double {
        if (samples.isEmpty()) return 0.0
        var sumSq = 0.0
        for (s in samples) {
            val v = s.toDouble()
            sumSq += v * v
        }
        return sqrt(sumSq / samples.size)
    }

    @Test fun offAndZeroVolumeProduceExactSilence() {
        val offSamples = generatePcmSamples(AmbientSoundPreset.OFF, 2048, 22050, 0.8f)
        assertEquals(2048, offSamples.size)
        assertTrue(offSamples.all { it.toInt() == 0 })

        for (preset in AmbientSoundPreset.entries) {
            val muted = generatePcmSamples(preset, 2048, 22050, 0f)
            assertEquals(2048, muted.size)
            assertTrue("Preset $preset with volume=0 must be silent", muted.all { it.toInt() == 0 })
        }
    }

    @Test fun activePresetsProduceDistinctBoundedNonZeroWaveforms() {
        val sampleRate = 22050
        val count = 22050
        val active = listOf(
            AmbientSoundPreset.FIREPLACE,
            AmbientSoundPreset.RAIN,
            AmbientSoundPreset.NIGHT_WIND,
            AmbientSoundPreset.PENDULUM
        )
        val generated = active.associateWith { preset ->
            generatePcmSamples(preset, count, sampleRate, 0.6f)
        }

        for ((preset, samples) in generated) {
            assertEquals(count, samples.size)
            assertTrue("$preset should have non-zero energy", rms(samples) > 10.0)
            assertTrue(
                "$preset samples must stay bounded within Short range",
                samples.all { it.toInt() in Short.MIN_VALUE.toInt()..Short.MAX_VALUE.toInt() }
            )
            val repeat = generatePcmSamples(preset, count, sampleRate, 0.6f)
            assertArrayEquals(samples, repeat)
        }

        for (i in active.indices) {
            for (j in i + 1 until active.size) {
                val a = generated[active[i]]!!
                val b = generated[active[j]]!!
                val diffCount = a.indices.count { abs(a[it] - b[it]) > 8 }
                assertTrue(
                    "Presets ${active[i]} and ${active[j]} should produce distinct waveforms",
                    diffCount > count / 4
                )
            }
        }

        val rain = generated[AmbientSoundPreset.RAIN]!!
        val pendulum = generated[AmbientSoundPreset.PENDULUM]!!
        val rainCrest = rain.maxOf { abs(it.toInt()) } / rms(rain).coerceAtLeast(1.0)
        val pendulumCrest = pendulum.maxOf { abs(it.toInt()) } / rms(pendulum).coerceAtLeast(1.0)
        assertTrue(
            "Pendulum crest factor ($pendulumCrest) should exceed steady rain ($rainCrest)",
            pendulumCrest > rainCrest
        )
    }

    @Test fun volumeScalingScalesAmplitudeMonotonically() {
        val quiet = generatePcmSamples(AmbientSoundPreset.RAIN, 4096, 22050, 0.2f)
        val loud = generatePcmSamples(AmbientSoundPreset.RAIN, 4096, 22050, 0.8f)
        assertTrue(rms(loud) > rms(quiet) * 2.5)
    }

    @Test fun playerPersistsSettingsInReaderSettingsWithoutCrashingUnderRobolectric() {
        assertEquals(AmbientSoundPreset.OFF, AmbientSoundscapePlayer.currentPreset(context))
        assertEquals(0.45f, AmbientSoundscapePlayer.currentVolume(context), 0.001f)
        assertFalse(AmbientSoundscapePlayer.isPlaying())

        AmbientSoundscapePlayer.start(context, AmbientSoundPreset.FIREPLACE, 0.72f)
        assertEquals(AmbientSoundPreset.FIREPLACE, AmbientSoundscapePlayer.currentPreset(context))
        assertEquals(0.72f, AmbientSoundscapePlayer.currentVolume(context), 0.001f)

        val prefs = context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE)
        assertEquals("fireplace", prefs.getString("ambient_preset", ""))
        assertEquals(0.72f, prefs.getFloat("ambient_volume", 0f), 0.001f)

        AmbientSoundscapePlayer.setVolume(context, 0.30f)
        assertEquals(0.30f, AmbientSoundscapePlayer.currentVolume(context), 0.001f)

        AmbientSoundscapePlayer.start(context, AmbientSoundPreset.OFF, 0.30f)
        assertEquals(AmbientSoundPreset.OFF, AmbientSoundscapePlayer.currentPreset(context))
        assertFalse(AmbientSoundscapePlayer.isPlaying())
        AmbientSoundscapePlayer.stop()
        assertFalse(AmbientSoundscapePlayer.isPlaying())
    }
}
