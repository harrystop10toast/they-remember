package dev.pocketcity.theyremember

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlin.math.PI
import kotlin.math.sin

/** Sounds synthesised in code: no audio files. */
class Sfx {
    private val beep = tone(hz = 880.0, seconds = 0.15)

    fun beep() {
        beep.stop()
        beep.reloadStaticData()
        beep.play()
        Log.i(TAG, "beep playState=${beep.playState}")
    }

    fun release() = beep.release()

    private fun tone(hz: Double, seconds: Double): AudioTrack {
        val rate = 44_100
        val count = (rate * seconds).toInt()
        val samples = ShortArray(count) { i ->
            // Short fade in and out so the tone does not click.
            val envelope = minOf(1.0, i / 400.0, (count - i) / 1500.0)
            (sin(2 * PI * hz * i / rate) * envelope * 0.5 * Short.MAX_VALUE).toInt().toShort()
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
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(count * 2)
            .build()
        track.write(samples, 0, count)
        return track
    }
}
