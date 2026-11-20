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
class PixelSfxEngineTest {
    private lateinit var context: Context

    @Before
    fun reset() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun rms(samples: ShortArray): Double {
        if (samples.isEmpty()) return 0.0
        var sumSq = 0.0
        for (sample in samples) {
            val v = sample.toDouble()
            sumSq += v * v
        }
        return sqrt(sumSq / samples.size)
    }

    @Test
    fun enabledPreferenceDefaultsTrueAndPersistsInReaderSettings() {
        assertTrue(PixelSfxEngine.isEnabled(context))
        PixelSfxEngine.setEnabled(context, false)
        assertFalse(PixelSfxEngine.isEnabled(context))
        assertFalse(
            context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE)
                .getBoolean("pixelSfxEnabled", true)
        )
        PixelSfxEngine.setEnabled(context, true)
        assertTrue(PixelSfxEngine.isEnabled(context))
    }

    @Test
    fun synthesizeToneIsDeterministicSmoothBoundedAndDistinctAcrossAllTones() {
        assertEquals(8, SfxTone.entries.size)
        val generated = SfxTone.entries.associateWith { tone ->
            PixelSfxEngine.synthesizeTone(tone, 22050)
        }

        for ((tone, samples) in generated) {
            assertTrue("$tone should produce samples", samples.size >= 400)
            assertEquals("$tone attack should begin cleanly at zero", 0, samples.first().toInt())
            assertEquals("$tone release should end cleanly at zero", 0, samples.last().toInt())
            assertTrue("$tone must have audible RMS energy", rms(samples) > 100.0)
            assertTrue(
                "$tone samples must stay bounded",
                samples.all { it.toInt() in -32_767..32_767 }
            )
            assertArrayEquals(
                "$tone synthesis must be deterministic",
                samples,
                PixelSfxEngine.synthesizeTone(tone, 22050)
            )
            val highRate = PixelSfxEngine.synthesizeTone(tone, 44100)
            assertTrue("$tone length should scale with sampleRate", highRate.size > samples.size * 1.8)
        }

        val tones = SfxTone.entries
        for (i in tones.indices) {
            for (j in i + 1 until tones.size) {
                val a = generated[tones[i]]!!
                val b = generated[tones[j]]!!
                val len = minOf(a.size, b.size)
                val diffs = (0 until len).count { abs(a[it] - b[it]) > 16 }
                assertTrue(
                    "Tones ${tones[i]} and ${tones[j]} must have distinct waveforms",
                    a.size != b.size || diffs > len / 5
                )
            }
        }
    }

    @Test
    fun playDoesNotCrashUnderRobolectricWhenEnabledOrDisabled() {
        PixelSfxEngine.setEnabled(context, false)
        for (tone in SfxTone.entries) {
            PixelSfxEngine.play(context, tone)
        }
        PixelSfxEngine.setEnabled(context, true)
        for (tone in SfxTone.entries) {
            PixelSfxEngine.play(context, tone)
        }
        // Let background executor drain cleanly without exceptions.
        Thread.sleep(50L)
        assertTrue(PixelSfxEngine.isEnabled(context))
    }
}
