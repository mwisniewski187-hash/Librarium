package pl.librarium.reader

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.core.content.edit
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/** Short 8-bit chiptune RPG sound cues triggered by UI and gamification events. */
enum class SfxTone {
    CLICK,
    PET_PURR,
    GIFT_CHIME,
    BREW_POTION,
    CHEST_OPEN,
    CHAPTER_DONE,
    BOOK_VICTORY,
    LEVEL_UP
}

private enum class ChiptuneWave {
    SQUARE,
    PULSE_25,
    TRIANGLE
}

private data class ChiptuneNote(
    val startFreqHz: Float,
    val endFreqHz: Float,
    val durationMs: Int,
    val wave: ChiptuneWave,
    val gain: Float = 0.42f,
    val tremoloHz: Float = 0f
)

/**
 * Deterministic 8-bit chiptune sound synthesizer and non-blocking AudioTrack player.
 * `synthesizeTone` uses pure math so JVM and Robolectric tests run without audio hardware.
 */
object PixelSfxEngine {
    private const val PREFS = "reader_settings"
    private const val KEY_ENABLED = "pixelSfxEnabled"
    private const val SAMPLE_RATE = 22050

    private val playbackExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "Librarium-PixelSfx").apply { isDaemon = true }
    }

    private fun prefs(context: Context) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit(commit = true) { putBoolean(KEY_ENABLED, enabled) }
    }

    fun synthesizeTone(tone: SfxTone, sampleRate: Int = SAMPLE_RATE): ShortArray {
        val rate = sampleRate.coerceIn(8000, 48000)
        val notes = notesFor(tone)
        val counts = IntArray(notes.size) { idx ->
            ((notes[idx].durationMs.coerceAtLeast(10) * rate) / 1000.0).roundToInt().coerceAtLeast(16)
        }
        val totalSamples = counts.sum()
        val out = ShortArray(totalSamples)
        var offset = 0

        for (noteIndex in notes.indices) {
            val note = notes[noteIndex]
            val noteSamples = counts[noteIndex]
            val attackSamples = maxOf(1, minOf((rate * 0.005f).roundToInt(), noteSamples / 4))
            val releaseSamples = maxOf(1, minOf((rate * 0.018f).roundToInt(), noteSamples / 2))
            var phase = 0.0

            for (i in 0 until noteSamples) {
                val u = if (noteSamples > 1) i.toFloat() / (noteSamples - 1).toFloat() else 0f
                val freq = note.startFreqHz + (note.endFreqHz - note.startFreqHz) * u
                phase = (phase + freq.toDouble() / rate.toDouble()) % 1.0

                val waveSample = when (note.wave) {
                    ChiptuneWave.SQUARE -> if (phase < 0.5) 1f else -1f
                    ChiptuneWave.PULSE_25 -> if (phase < 0.25) 1f else -1f
                    ChiptuneWave.TRIANGLE -> {
                        val p = phase.toFloat()
                        if (p < 0.5f) 4f * p - 1f else 3f - 4f * p
                    }
                }

                val attackEnv = if (i < attackSamples) i.toFloat() / attackSamples.toFloat() else 1f
                val distToEnd = noteSamples - 1 - i
                val releaseEnv = if (distToEnd < releaseSamples) distToEnd.toFloat() / releaseSamples.toFloat() else 1f
                val decayEnv = exp(-1.5f * u)
                val tremolo = if (note.tremoloHz > 0f) {
                    val t = i.toDouble() / rate.toDouble()
                    0.65f + 0.35f * sin((2.0 * PI * note.tremoloHz * t).toFloat())
                } else {
                    1f
                }

                val amp = waveSample * note.gain * attackEnv * releaseEnv * decayEnv * tremolo
                out[offset + i] = (amp * 24_000f).roundToInt().coerceIn(-32_767, 32_767).toShort()
            }
            offset += noteSamples
        }
        return out
    }

    fun play(context: Context, tone: SfxTone) {
        if (!isEnabled(context)) return
        runCatching {
            playbackExecutor.execute {
                streamToneSafely(tone)
            }
        }
    }

    private fun streamToneSafely(tone: SfxTone) {
        var track: AudioTrack? = null
        try {
            val samples = synthesizeTone(tone, SAMPLE_RATE)
            if (samples.isEmpty()) return
            val minBuffer = runCatching {
                AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
            }.getOrDefault(-1)
            if (minBuffer <= 0) return

            val bufferBytes = maxOf(minBuffer, samples.size * 2)
            track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(bufferBytes)
                    .build()
            }.getOrNull()

            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) return
            if (runCatching { track.play() }.isFailure) return
            val written = runCatching {
                track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
            }.getOrDefault(-1)
            if (written > 0) {
                val durationMs = ((samples.size * 1000L) / SAMPLE_RATE.toLong()).coerceIn(30L, 900L)
                runCatching { Thread.sleep(durationMs) }
            }
        } catch (_: Throwable) {
            // Never crash on headless/Robolectric environments or missing audio sinks.
        } finally {
            runCatching { track?.pause() }
            runCatching { track?.flush() }
            runCatching { track?.stop() }
            runCatching { track?.release() }
        }
    }

    private fun notesFor(tone: SfxTone): List<ChiptuneNote> = when (tone) {
        SfxTone.CLICK -> listOf(
            ChiptuneNote(784f, 523.25f, 45, ChiptuneWave.PULSE_25, gain = 0.30f)
        )
        SfxTone.PET_PURR -> listOf(
            ChiptuneNote(185f, 220f, 110, ChiptuneWave.TRIANGLE, gain = 0.50f, tremoloHz = 24f),
            ChiptuneNote(220f, 246.94f, 120, ChiptuneWave.TRIANGLE, gain = 0.46f, tremoloHz = 24f)
        )
        SfxTone.GIFT_CHIME -> listOf(
            ChiptuneNote(523.25f, 523.25f, 75, ChiptuneWave.TRIANGLE, gain = 0.45f),
            ChiptuneNote(659.25f, 659.25f, 75, ChiptuneWave.PULSE_25, gain = 0.40f),
            ChiptuneNote(1046.50f, 1046.50f, 140, ChiptuneWave.TRIANGLE, gain = 0.46f)
        )
        SfxTone.BREW_POTION -> listOf(
            ChiptuneNote(293.66f, 349.23f, 55, ChiptuneWave.TRIANGLE, gain = 0.44f),
            ChiptuneNote(392.00f, 440.00f, 55, ChiptuneWave.TRIANGLE, gain = 0.44f),
            ChiptuneNote(493.88f, 587.33f, 55, ChiptuneWave.PULSE_25, gain = 0.40f),
            ChiptuneNote(659.25f, 783.99f, 65, ChiptuneWave.PULSE_25, gain = 0.40f),
            ChiptuneNote(880.00f, 1046.50f, 105, ChiptuneWave.PULSE_25, gain = 0.42f)
        )
        SfxTone.CHEST_OPEN -> listOf(
            ChiptuneNote(523.25f, 523.25f, 80, ChiptuneWave.SQUARE, gain = 0.36f),
            ChiptuneNote(659.25f, 659.25f, 80, ChiptuneWave.SQUARE, gain = 0.38f),
            ChiptuneNote(783.99f, 783.99f, 80, ChiptuneWave.PULSE_25, gain = 0.40f),
            ChiptuneNote(1046.50f, 1046.50f, 175, ChiptuneWave.PULSE_25, gain = 0.44f)
        )
        SfxTone.CHAPTER_DONE -> listOf(
            ChiptuneNote(392.00f, 392.00f, 70, ChiptuneWave.PULSE_25, gain = 0.38f),
            ChiptuneNote(493.88f, 493.88f, 70, ChiptuneWave.PULSE_25, gain = 0.38f),
            ChiptuneNote(587.33f, 587.33f, 70, ChiptuneWave.PULSE_25, gain = 0.40f),
            ChiptuneNote(783.99f, 783.99f, 150, ChiptuneWave.TRIANGLE, gain = 0.48f)
        )
        SfxTone.BOOK_VICTORY -> listOf(
            ChiptuneNote(523.25f, 523.25f, 80, ChiptuneWave.SQUARE, gain = 0.36f),
            ChiptuneNote(659.25f, 659.25f, 80, ChiptuneWave.SQUARE, gain = 0.38f),
            ChiptuneNote(783.99f, 783.99f, 80, ChiptuneWave.SQUARE, gain = 0.40f),
            ChiptuneNote(880.00f, 880.00f, 100, ChiptuneWave.PULSE_25, gain = 0.42f),
            ChiptuneNote(1046.50f, 1046.50f, 220, ChiptuneWave.PULSE_25, gain = 0.45f)
        )
        SfxTone.LEVEL_UP -> listOf(
            ChiptuneNote(523.25f, 523.25f, 70, ChiptuneWave.PULSE_25, gain = 0.38f),
            ChiptuneNote(587.33f, 587.33f, 70, ChiptuneWave.PULSE_25, gain = 0.38f),
            ChiptuneNote(659.25f, 659.25f, 70, ChiptuneWave.PULSE_25, gain = 0.40f),
            ChiptuneNote(783.99f, 783.99f, 80, ChiptuneWave.SQUARE, gain = 0.40f),
            ChiptuneNote(1046.50f, 1046.50f, 95, ChiptuneWave.SQUARE, gain = 0.42f),
            ChiptuneNote(1318.51f, 1318.51f, 200, ChiptuneWave.PULSE_25, gain = 0.45f)
        )
    }
}
