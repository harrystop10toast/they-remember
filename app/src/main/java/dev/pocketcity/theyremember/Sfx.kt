package dev.pocketcity.theyremember

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class Sound { POP, LIFT, SPLASH, SCREAM, SLAM, CHIME, CHOMP, SPARKLE, RAIN, BOING, DING, HOP, RUSTLE, CRICKETS, HONK, CRASH, WHOOSH }

private const val RATE = 22_050

/** Sounds synthesised in code: no audio files. */
class Sfx {
    private val noise = Random(3)
    private var now = 0.0

    private val tracks: Map<Sound, AudioTrack> = mapOf(
        Sound.POP to make(0.09) { t -> wave(500 + 2500 * t) * exp(-30 * t) },
        Sound.LIFT to make(0.25) { t -> wave(300 + 900 * t) * 0.6 * exp(-6 * t) },
        Sound.SPLASH to make(0.8) { t -> hiss() * exp(-5 * t) + wave(160 - 90 * t) * exp(-9 * t) },
        Sound.SCREAM to make(1.0) { t ->
            // A wobbling, rising "aaah".
            val f = 520 + 420 * t + 45 * sin(2 * PI * 11 * t)
            (wave(f) * 0.6 + wave(f * 2) * 0.25 + wave(f * 3) * 0.15) * minOf(1.0, t * 20, (1.0 - t) * 6)
        },
        Sound.SLAM to make(0.25) { t -> (wave(90.0) + hiss() * 0.6) * exp(-22 * t) },
        Sound.CHIME to make(0.7) { t ->
            if (t < 0.18) wave(784.0) * exp(-6 * t) else wave(1175.0) * exp(-5 * (t - 0.18))
        },
        Sound.CHOMP to make(0.45) { t -> hiss() * (exp(-45 * (t % 0.15))) * 0.8 },
        Sound.SPARKLE to make(0.6) { t -> wave(1320.0 + 660 * (t * 10).toInt()) * exp(-4 * t) * 0.5 },
        Sound.BOING to make(0.6) { t -> wave(150.0 + 220 * exp(-5 * t) * (1 + 0.5 * sin(2 * PI * 14 * t))) * exp(-4 * t) },
        Sound.DING to make(0.5) { t -> (wave(1568.0) + wave(2352.0) * 0.4) * exp(-7 * t) * 0.7 },
        Sound.HOP to make(0.07) { t -> wave(220 + 900 * t) * exp(-40 * t) },
        Sound.RUSTLE to make(0.45) { t -> hiss() * (0.3 + 0.7 * sin(2 * PI * 13 * t).coerceAtLeast(0.0)) * exp(-5 * t) * 0.7 },
        Sound.HONK to make(0.5) { t -> if (t % 0.25 < 0.18) (wave(415.0) + wave(523.0)) * 0.4 else 0.0 },
        Sound.CRASH to make(0.9) { t -> hiss() * exp(-6 * t) + wave(70.0) * exp(-8 * t) + wave(2100.0) * exp(-14 * t) * 0.3 },
        Sound.CRICKETS to make(1.6, loop = true) { t ->
            val chirp = if (t % 0.8 < 0.18 && sin(2 * PI * 28 * t) > 0) 1.0 else 0.0
            wave(4300.0) * chirp * 0.08
        },
        Sound.WHOOSH to make(1.3, loop = true) { t -> hiss() * (0.16 + 0.10 * sin(2 * PI * t / 1.3)) + wave(90.0) * 0.08 },
        Sound.RAIN to make(1.0, loop = true) { _ -> hiss() * 0.12 },
    )

    private fun wave(hz: Double): Double {
        // Phase from the sample position, so that a sweep stays continuous enough for effects.
        return sin(2 * PI * hz * now)
    }

    private fun hiss() = noise.nextDouble() * 2 - 1

    /** [x] is where it happens, so that a crash on the left is heard on the left. */
    @Suppress("DEPRECATION")
    fun play(sound: Sound, volume: Float = 1f, x: Float? = null) {
        val track = tracks.getValue(sound)
        val pan = ((x ?: 0f) / 0.9f).coerceIn(-1f, 1f)
        track.setStereoVolume(volume * minOf(1f, 1f - pan * 0.9f), volume * minOf(1f, 1f + pan * 0.9f))
        track.stop()
        track.reloadStaticData()
        track.play()
        if (sound != Sound.HOP) Log.i(TAG, "sound $sound")
    }

    fun stop(sound: Sound) = tracks.getValue(sound).stop()

    fun release() = tracks.values.forEach { it.release() }

    private fun make(seconds: Double, loop: Boolean = false, f: (Double) -> Double): AudioTrack {
        val count = (RATE * seconds).toInt()
        val samples = ShortArray(count) { i ->
            now = i.toDouble() / RATE
            // Short fade in and out so that nothing clicks.
            val envelope = if (loop) 1.0 else minOf(1.0, i / 100.0, (count - i) / 300.0)
            ((f(now) * envelope * 0.5).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build())
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(count * 2)
            .build()
        track.write(samples, 0, count)
        if (loop) track.setLoopPoints(0, count, -1)
        return track
    }
}
