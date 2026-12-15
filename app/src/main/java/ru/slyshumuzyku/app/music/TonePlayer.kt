package ru.slyshumuzyku.app.music

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/** Locally synthesized instrument-like tones. A new cue always replaces the previous one. */
object TonePlayer {
    private const val SAMPLE_RATE = 44_100
    private val lock = Any()
    private var generation = 0
    private var activeTrack: AudioTrack? = null
    private var worker: Thread? = null

    fun playPair(firstMidi: Int, secondMidi: Int) = playNotes(listOf(firstMidi, secondMidi))

    fun playInterval(rootMidi: Int, interval: IntervalKind, motion: IntervalMotion) {
        val (first, second) = intervalNotePair(rootMidi, interval, motion)
        when (motion) {
            IntervalMotion.HARMONIC -> playChord(first, second)
            else -> playPair(first, second)
        }
    }

    fun playIntervals(rootMidi: Int, intervals: List<IntervalKind>, motion: IntervalMotion) {
        require(intervals.isNotEmpty())
        val parts = intervals.map { interval ->
            val (first, second) = intervalNotePair(rootMidi, interval, motion)
            if (motion == IntervalMotion.HARMONIC) samplesForChord(first, second) else samplesForNotes(listOf(first, second))
        }
        val pause = silence(300)
        val result = ShortArray(parts.sumOf { it.size } + pause.size * (parts.size - 1))
        var offset = 0
        parts.forEachIndexed { index, part ->
            part.copyInto(result, offset)
            offset += part.size
            if (index != parts.lastIndex) {
                pause.copyInto(result, offset)
                offset += pause.size
            }
        }
        start(result)
    }

    fun playChord(firstMidi: Int, secondMidi: Int) = start(samplesForChord(firstMidi, secondMidi))

    fun playComparison(question: IntervalQuestion) {
        val second = requireNotNull(question.second)
        val firstPair = intervalNotePair(question.firstRoot, question.first, question.motion)
        val secondPair = intervalNotePair(question.secondRoot, second, question.motion)
        val firstSound = if (question.motion == IntervalMotion.HARMONIC) samplesForChord(firstPair.first, firstPair.second) else samplesForNotes(firstPair.toList())
        val secondSound = if (question.motion == IntervalMotion.HARMONIC) samplesForChord(secondPair.first, secondPair.second) else samplesForNotes(secondPair.toList())
        start(firstSound + silence(240) + secondSound)
    }

    fun playNotes(notes: List<Int>) = start(samplesForNotes(notes))

    fun stop() {
        val track: AudioTrack?
        val thread: Thread?
        synchronized(lock) {
            generation++
            thread = worker
            worker = null
            track = activeTrack
            activeTrack = null
        }
        thread?.interrupt()
        release(track)
    }

    private fun start(samples: ShortArray) {
        stop()
        val token = synchronized(lock) { generation.also { generation = it + 1 } }
        val thread = Thread({ playOnWorker(token, samples) }, "slyshu-audio-$token").apply { isDaemon = true }
        synchronized(lock) { if (generation == token + 1) worker = thread }
        thread.start()
    }

    private fun playOnWorker(token: Int, samples: ShortArray) {
        var track: AudioTrack? = null
        try {
            val created = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            track = created
            synchronized(lock) {
                if (generation != token + 1) { release(created); return }
                activeTrack = created
            }
            if (created.write(samples, 0, samples.size) < 0) return
            synchronized(lock) { if (generation == token + 1) created.play() }
            Thread.sleep(samples.size * 1_000L / SAMPLE_RATE + 80)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (_: IllegalStateException) {
            // A newer cue or leaving the screen can stop playback at any point.
        } finally {
            synchronized(lock) {
                if (activeTrack === track) activeTrack = null
                if (worker === Thread.currentThread()) worker = null
            }
            release(track)
        }
    }

    private fun release(track: AudioTrack?) {
        if (track == null) return
        try { if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop() } catch (_: IllegalStateException) { }
        try { track.release() } catch (_: IllegalStateException) { }
    }

    private fun samplesForNotes(notes: List<Int>): ShortArray {
        val noteSamples = SAMPLE_RATE * 520 / 1_000
        val gapSamples = SAMPLE_RATE * 125 / 1_000
        val result = ShortArray(notes.size * noteSamples + (notes.size - 1).coerceAtLeast(0) * gapSamples)
        var offset = 0
        notes.forEachIndexed { index, midi ->
            tone(midi, 520).copyInto(result, offset)
            offset += noteSamples
            if (index != notes.lastIndex) offset += gapSamples
        }
        return result
    }

    private fun samplesForChord(first: Int, second: Int): ShortArray = ShortArray(SAMPLE_RATE * 620 / 1_000) { index ->
        val envelope = envelope(index, SAMPLE_RATE * 620 / 1_000)
        val sum = voice(first, index) + voice(second, index)
        (sum * envelope * 5_200).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }

    private fun tone(midi: Int, durationMs: Int): ShortArray {
        val count = SAMPLE_RATE * durationMs / 1_000
        return ShortArray(count) { index ->
            (voice(midi, index) * envelope(index, count) * 8_400).toInt().toShort()
        }
    }

    private fun voice(midi: Int, index: Int): Double {
        val phase = 2.0 * PI * MusicMath.frequency(midi) * index / SAMPLE_RATE
        return sin(phase) * 0.76 + sin(phase * 2.0) * 0.17 + sin(phase * 3.0) * 0.07
    }

    private fun envelope(index: Int, count: Int): Double = minOf(1.0, index / 240.0, (count - index) / 900.0).coerceAtLeast(0.0)
    private fun silence(durationMs: Int) = ShortArray(SAMPLE_RATE * durationMs / 1_000)
}
