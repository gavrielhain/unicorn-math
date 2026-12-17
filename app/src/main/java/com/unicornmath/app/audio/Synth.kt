package com.unicornmath.app.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Tiny additive synthesizer that renders the game's sounds into PCM (no audio files). */
object Synth {
    const val RATE = 22050

    fun freq(midi: Int): Double = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)

    class Buf(seconds: Double) {
        val data = FloatArray((seconds * RATE).toInt())

        /** A bell/marimba-like note: decaying partials with a soft attack. */
        fun bell(start: Double, f: Double, dur: Double, amp: Double, bright: Double = 0.5, decay: Double = 6.0) {
            val s0 = (start * RATE).toInt()
            val n = (dur * RATE).toInt()
            for (i in 0 until n) {
                val idx = s0 + i
                if (idx !in data.indices) break
                val t = i.toDouble() / RATE
                val env = (1 - exp(-t * 400)) * exp(-t * decay)
                val v = sin(2 * PI * f * t) + bright * 0.5 * sin(2 * PI * f * 2.0 * t) * exp(-t * 4) + bright * 0.25 * sin(2 * PI * f * 3.01 * t) * exp(-t * 9)
                data[idx] += (v * env * amp).toFloat()
            }
        }

        /** A pitch glide (for "boop" and "whoosh"). */
        fun glide(start: Double, f0: Double, f1: Double, dur: Double, amp: Double) {
            val s0 = (start * RATE).toInt()
            val n = (dur * RATE).toInt()
            var phase = 0.0
            for (i in 0 until n) {
                val idx = s0 + i
                if (idx !in data.indices) break
                val t = i.toDouble() / n
                val f = f0 + (f1 - f0) * t
                phase += 2 * PI * f / RATE
                val env = sin(PI * t).coerceAtLeast(0.0)
                data[idx] += (sin(phase) * env * amp).toFloat()
            }
        }

        fun toPcm(): ShortArray {
            var peak = 0f
            for (v in data) peak = maxOf(peak, kotlin.math.abs(v))
            val g = if (peak > 0.95f) 0.95f / peak else 1f
            return ShortArray(data.size) { (data[it] * g * Short.MAX_VALUE).toInt().toShort() }
        }
    }

    fun tap() = Buf(0.08).apply { bell(0.0, freq(88), 0.08, 0.25, 0.2, 40.0) }.toPcm()

    /** Sparkly rising arpeggio for a correct answer. */
    fun correct() = Buf(0.9).apply {
        val notes = intArrayOf(84, 88, 91, 96)
        notes.forEachIndexed { i, m -> bell(i * 0.07, freq(m), 0.8, 0.32, 0.7, 5.0) }
        // Tinkles on top.
        for (i in 0..5) bell(0.3 + i * 0.05, freq(100 + (i * 5) % 8), 0.25, 0.08, 0.2, 14.0)
    }.toPcm()

    /** A soft, friendly "boop" (never a harsh buzzer). */
    fun boop() = Buf(0.35).apply { glide(0.0, 420.0, 280.0, 0.3, 0.3) }.toPcm()

    fun star() = Buf(0.35).apply { bell(0.0, freq(83), 0.3, 0.25, 0.6, 9.0); bell(0.08, freq(88), 0.27, 0.25, 0.6, 9.0) }.toPcm()

    /** Fanfare for level-ups and celebrations. */
    fun fanfare() = Buf(1.6).apply {
        val seq = intArrayOf(72, 76, 79, 84)
        seq.forEachIndexed { i, m -> bell(i * 0.12, freq(m), 0.4, 0.3, 0.8, 4.0) }
        for (m in intArrayOf(72, 76, 79, 84)) bell(0.55, freq(m), 1.05, 0.22, 0.8, 2.2)
        for (i in 0..7) bell(0.6 + i * 0.07, freq(96 + (i * 7) % 12), 0.3, 0.06, 0.2, 12.0)
    }.toPcm()

    /** Happy unicorn giggle (quick high notes with a wobble). */
    fun giggle() = Buf(0.6).apply {
        val seq = intArrayOf(91, 89, 91, 93, 91)
        seq.forEachIndexed { i, m -> bell(i * 0.09, freq(m), 0.12, 0.22, 0.3, 20.0) }
    }.toPcm()

    fun pop() = Buf(0.12).apply { glide(0.0, 500.0, 1100.0, 0.09, 0.3) }.toPcm()

    fun whoosh() = Buf(0.4).apply { glide(0.0, 200.0, 900.0, 0.35, 0.18) }.toPcm()

    fun chew() = Buf(0.5).apply { for (i in 0..3) glide(i * 0.11, 300.0, 200.0, 0.07, 0.18) }.toPcm()
}
