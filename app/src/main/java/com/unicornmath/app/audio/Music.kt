package com.unicornmath.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.random.Random

/**
 * Gentle procedural background music: a soft music-box melody over slow chords, in a major
 * pentatonic scale so it always sounds sweet. Rendered bar by bar into a streaming AudioTrack.
 */
object Music {
    @Volatile private var wanted = false
    @Volatile private var thread: Thread? = null
    private const val VOLUME = 0.22f

    fun setPlaying(play: Boolean) {
        wanted = play
        if (play && thread == null) {
            thread = Thread({ loop() }, "music").apply { isDaemon = true; start() }
        }
    }

    private fun loop() {
        val track = runCatching {
            val min = AudioTrack.getMinBufferSize(Synth.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(Synth.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(min, Synth.RATE))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull()
        if (track == null) { thread = null; return }
        try {
            track.setVolume(VOLUME)
            track.play()
            val rnd = Random(System.nanoTime())
            var bar = 0
            while (wanted) {
                val pcm = renderBar(bar++, rnd)
                var off = 0
                while (off < pcm.size && wanted) {
                    val n = track.write(pcm, off, pcm.size - off)
                    if (n <= 0) break
                    off += n
                }
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { track.pause(); track.flush(); track.release() }
            thread = null
            if (wanted) setPlaying(true)
        }
    }

    // C major pentatonic (MIDI), chords I - vi - IV - V.
    private val scale = intArrayOf(72, 74, 76, 79, 81, 84, 86, 88)
    private val chords = arrayOf(intArrayOf(48, 55, 64), intArrayOf(45, 52, 60), intArrayOf(41, 48, 57), intArrayOf(43, 50, 59))
    private const val BEAT = 0.42

    private fun renderBar(bar: Int, rnd: Random): ShortArray {
        val buf = Synth.Buf(BEAT * 4)
        val chord = chords[bar % 4]
        for ((i, m) in chord.withIndex()) buf.bell(i * 0.03, Synth.freq(m), BEAT * 4, 0.12, 0.2, 1.2)
        var idx = 2 + (bar % 3)
        for (beat in 0 until 8) {
            if (rnd.nextFloat() < 0.3f && beat % 2 == 1) continue
            idx = (idx + listOf(-1, 0, 1, 1, 2, -2).random(rnd)).coerceIn(0, scale.lastIndex)
            buf.bell(beat * BEAT / 2, Synth.freq(scale[idx]), BEAT * 2, 0.2, 0.6, 4.0)
        }
        return buf.toPcm()
    }
}
