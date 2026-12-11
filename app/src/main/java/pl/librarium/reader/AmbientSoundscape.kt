package pl.librarium.reader

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.core.content.edit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

enum class AmbientSoundPreset(
    val id: String,
    val label: String,
    val description: String
) {
    OFF("off", "Cisza", "Brak dźwięku tła"),
    FIREPLACE("fireplace", "Trzaskający kominek", "Ciepły szum i trzaski paleniska"),
    RAIN("rain", "Deszcz o szybę", "Miękki deszcz i krople"),
    NIGHT_WIND("night_wind", "Nocny wiatr", "Spokojny powiew za oknem"),
    PENDULUM("pendulum", "Zegar wahadłowy", "Rytmiczny tyk-tak starego zegara");

    companion object {
        fun fromId(raw: String?): AmbientSoundPreset {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.id.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            } ?: OFF
        }
    }
}

private fun hashFloat(index: Long, seed: Long): Float {
    var x = index * -7046029254386353131L + seed * -4417276706812531889L
    x = (x xor (x ushr 30)) * -4658895280553007687L
    x = (x xor (x ushr 27)) * -7723592293110705685L
    x = x xor (x ushr 31)
    val bits = ((x ushr 40) and 0xFFFFFFL).toInt()
    return (bits / 8388607.5f) - 1f
}

/**
 * Pure deterministic 16-bit mono PCM synthesizer for Librarium ambient soundscapes.
 * Safe to invoke directly in JVM unit tests without Android audio hardware.
 */
fun generatePcmSamples(
    preset: AmbientSoundPreset,
    sampleCount: Int,
    sampleRate: Int = 22050,
    volume: Float = 0.5f,
    sampleOffset: Long = 0L
): ShortArray {
    val count = sampleCount.coerceAtLeast(0)
    if (count == 0) return ShortArray(0)
    val vol = volume.coerceIn(0f, 1f)
    if (preset == AmbientSoundPreset.OFF || vol <= 0f) return ShortArray(count)

    val rate = sampleRate.coerceAtLeast(8000)
    val out = ShortArray(count)
    var lp1 = 0f
    var lp2 = 0f
    val twoPi = (2.0 * PI).toFloat()

    for (i in 0 until count) {
        val idx = sampleOffset + i.toLong()
        val t = idx.toDouble() / rate.toDouble()
        val white = hashFloat(idx, 17L)

        val rawSample: Float = when (preset) {
            AmbientSoundPreset.OFF -> 0f
            AmbientSoundPreset.FIREPLACE -> {
                lp1 = lp1 * 0.93f + white * 0.07f
                lp2 = lp2 * 0.985f + lp1 * 0.015f
                val hearthHum = 0.06f * sin(twoPi * 62f * t.toFloat()) +
                    0.03f * sin(twoPi * 124f * t.toFloat())
                val block = idx / 48L
                val blockPos = (idx % 48L).toInt()
                val triggerHash = hashFloat(block, 911L)
                val crackle = if (triggerHash > 0.92f) {
                    val env = exp(-blockPos / 9.0).toFloat()
                    val snapTone = hashFloat(idx, 409L) * 0.55f +
                        0.45f * sin(twoPi * (1450f + 700f * triggerHash) * t.toFloat())
                    snapTone * env * 0.65f
                } else {
                    0f
                }
                lp1 * 0.95f + lp2 * 1.4f + hearthHum + crackle
            }
            AmbientSoundPreset.RAIN -> {
                lp1 = lp1 * 0.74f + white * 0.26f
                val highTexture = (white - lp1) * 0.22f
                val dropBlock = idx / 240L
                val dropPos = (idx % 240L).toInt()
                val dropTrigger = hashFloat(dropBlock, 523L)
                val droplet = if (dropTrigger > 0.86f) {
                    val freq = 720f + (dropTrigger - 0.86f) * 3200f
                    val env = exp(-dropPos / 36.0).toFloat()
                    sin(twoPi * freq * t.toFloat()) * env * 0.26f
                } else {
                    0f
                }
                lp1 * 0.58f + highTexture + droplet
            }
            AmbientSoundPreset.NIGHT_WIND -> {
                lp1 = lp1 * 0.91f + white * 0.09f
                lp2 = lp2 * 0.96f + lp1 * 0.04f
                val gustLfo = 0.48f +
                    0.34f * sin((2.0 * PI * 0.19 * t).toFloat()) +
                    0.18f * sin((2.0 * PI * 0.47 * t + 1.1).toFloat())
                val whistleFreq = 210f + 42f * sin((2.0 * PI * 0.23 * t).toFloat())
                val whistle = 0.055f * gustLfo * sin(twoPi * whistleFreq * t.toFloat())
                lp2 * (1.85f * gustLfo) + lp1 * (0.28f * gustLfo) + whistle
            }
            AmbientSoundPreset.PENDULUM -> {
                lp1 = lp1 * 0.95f + white * 0.05f
                val periodSamples = rate
                val halfPeriod = periodSamples / 2
                val posInSec = (idx % periodSamples.toLong()).toInt()
                val isTick = posInSec < halfPeriod
                val localPos = if (isTick) posInSec else posInSec - halfPeriod
                val decayTau = rate * 0.0055
                val strike = if (localPos < (rate * 0.045).toInt()) {
                    val env = exp(-localPos / decayTau).toFloat()
                    val toneFreq = if (isTick) 1720f else 1340f
                    val bodyFreq = if (isTick) 640f else 510f
                    val click = hashFloat(localPos.toLong(), if (isTick) 31L else 73L) * 0.22f
                    val tone = 0.65f * sin(twoPi * toneFreq * (localPos.toFloat() / rate.toFloat())) +
                        0.35f * sin(twoPi * bodyFreq * (localPos.toFloat() / rate.toFloat()))
                    (tone + click) * env * 0.85f
                } else {
                    0f
                }
                lp1 * 0.03f + strike
            }
        }

        val scaled = (rawSample * vol * 24_000f).roundToInt().coerceIn(-32_767, 32_767)
        out[i] = scaled.toShort()
    }
    return out
}

object AmbientSoundscapePlayer {
    private const val PREFS = "reader_settings"
    private const val KEY_PRESET = "ambient_preset"
    private const val KEY_VOLUME = "ambient_volume"
    private const val DEFAULT_VOLUME = 0.45f
    private const val DUCK_ATTENUATION = 0.55f
    private const val SAMPLE_RATE = 22050
    private const val CHUNK_SAMPLES = 2205

    private val lock = Any()
    private val playing = AtomicBoolean(false)
    private val ducked = AtomicBoolean(false)

    @Volatile
    private var activePreset: AmbientSoundPreset = AmbientSoundPreset.OFF

    @Volatile
    private var activeVolume: Float = DEFAULT_VOLUME

    @Volatile
    private var workerThread: Thread? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    internal fun effectiveGain(volume: Float, isDucked: Boolean): Float {
        val clamped = volume.coerceIn(0f, 1f)
        return (if (isDucked) clamped * DUCK_ATTENUATION else clamped).coerceIn(0f, 1f)
    }

    fun start(context: Context, preset: AmbientSoundPreset, volume: Float) {
        val clampedVolume = volume.coerceIn(0f, 1f)
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit(commit = true) {
                putString(KEY_PRESET, preset.id)
                putFloat(KEY_VOLUME, clampedVolume)
            }

        synchronized(lock) {
            activePreset = preset
            activeVolume = clampedVolume
            if (preset == AmbientSoundPreset.OFF || clampedVolume <= 0f) {
                stopInternalLocked()
                return
            }
            applyTrackGainLocked()
            if (playing.get() && workerThread?.isAlive == true) {
                return
            }
            stopInternalLocked()
            playing.set(true)
            val thread = Thread({
                streamAudioLoop()
            }, "Librarium-AmbientSoundscape").apply {
                isDaemon = true
            }
            workerThread = thread
            thread.start()
        }
    }

    fun setVolume(context: Context, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit(commit = true) {
                putFloat(KEY_VOLUME, clamped)
            }
        synchronized(lock) {
            activeVolume = clamped
            if (clamped <= 0f) {
                stopInternalLocked()
            } else {
                applyTrackGainLocked()
            }
        }
    }

    /**
     * Toggles live TTS auto-ducking attenuation (`volume * 0.55f` when enabled)
     * without overwriting the user's saved volume in SharedPreferences.
     */
    fun setDucking(enabled: Boolean) {
        ducked.set(enabled)
        synchronized(lock) {
            applyTrackGainLocked()
        }
    }

    fun isDucked(): Boolean = ducked.get()

    internal fun currentEffectiveGain(): Float = effectiveGain(activeVolume, ducked.get())

    private fun applyTrackGainLocked() {
        val track = activeTrack ?: return
        val gain = effectiveGain(activeVolume, ducked.get())
        runCatching { track.setVolume(gain) }
    }

    fun stop() {
        synchronized(lock) {
            stopInternalLocked()
        }
    }

    private fun stopInternalLocked() {
        playing.set(false)
        workerThread?.interrupt()
        workerThread = null
    }

    fun currentPreset(context: Context): AmbientSoundPreset {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PRESET, AmbientSoundPreset.OFF.id)
        return AmbientSoundPreset.fromId(raw)
    }

    fun currentVolume(context: Context): Float =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getFloat(KEY_VOLUME, DEFAULT_VOLUME)
            .coerceIn(0f, 1f)

    fun isPlaying(): Boolean = playing.get()

    private fun streamAudioLoop() {
        var track: AudioTrack? = null
        try {
            val minBuffer = runCatching {
                AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
            }.getOrDefault(-1)
            if (minBuffer <= 0) {
                playing.set(false)
                return
            }
            val bufferBytes = maxOf(minBuffer, CHUNK_SAMPLES * 2 * 2)
            track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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

            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                playing.set(false)
                return
            }

            synchronized(lock) {
                if (!playing.get()) {
                    return
                }
                activeTrack = track
                applyTrackGainLocked()
            }

            val playStarted = runCatching { track.play() }.isSuccess
            if (!playStarted) {
                playing.set(false)
                return
            }

            var sampleOffset = 0L
            while (playing.get() && !Thread.currentThread().isInterrupted) {
                val preset = activePreset
                val vol = activeVolume
                if (preset == AmbientSoundPreset.OFF || vol <= 0f) break
                val samples = generatePcmSamples(
                    preset = preset,
                    sampleCount = CHUNK_SAMPLES,
                    sampleRate = SAMPLE_RATE,
                    volume = 1f,
                    sampleOffset = sampleOffset
                )
                sampleOffset += CHUNK_SAMPLES.toLong()
                val written = runCatching {
                    track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
                }.getOrDefault(-1)
                if (written < 0) break
            }
        } catch (_: Throwable) {
            playing.set(false)
        } finally {
            playing.set(false)
            synchronized(lock) {
                if (activeTrack === track) {
                    activeTrack = null
                }
            }
            runCatching { track?.pause() }
            runCatching { track?.flush() }
            runCatching { track?.stop() }
            runCatching { track?.release() }
        }
    }
}
