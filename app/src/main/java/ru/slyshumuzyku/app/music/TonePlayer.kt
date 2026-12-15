package ru.slyshumuzyku.app.music

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/** Generates gentle, short sine tones locally; no sample files or network are used. */
object TonePlayer {
    @Volatile private var active: AudioTrack? = null

    fun playPair(firstMidi: Int, secondMidi: Int) {
        stop()
        Thread {
            val rate = 44_100
            val first = tone(firstMidi, rate, 480)
            val second = tone(secondMidi, rate, 480)
            val silence = ShortArray(rate / 8)
            val samples = first + silence + second
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(samples.size * 2).build()
            active = track
            try {
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep(1_100)
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            } catch (_: IllegalStateException) {
                // The user may leave the exercise while the tone is playing.
            } finally {
                try { track.release() } catch (_: IllegalStateException) { }
                if (active === track) active = null
            }
        }.start()
    }

    fun stop() { active?.let { try { it.pause(); it.flush(); it.release() } catch (_: IllegalStateException) { } }; active = null }

    private fun tone(midi: Int, rate: Int, durationMs: Int): ShortArray {
        val count = rate * durationMs / 1000
        val hz = MusicMath.frequency(midi)
        return ShortArray(count) { index ->
            val envelope = minOf(1.0, index / 180.0, (count - index) / 700.0)
            (sin(2.0 * PI * hz * index / rate) * envelope * 7_000).toInt().toShort()
        }
    }
}
