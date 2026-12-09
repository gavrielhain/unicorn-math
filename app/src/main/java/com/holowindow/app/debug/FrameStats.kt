package com.holowindow.app.debug

import kotlin.math.sqrt

/**
 * Rolling frame-pacing and tracking-smoothness statistics. Pure Kotlin (no Android types) so it
 * can be unit-tested; the GL thread feeds it and the debug overlay / logcat reads [summary].
 */
class FrameStats(private val window: Int = 240) {
    private val intervals = FloatArray(window)
    private val cpu = FloatArray(window)
    private val eyeStep = FloatArray(window)
    private var n = 0
    private var head = 0

    @Volatile var summary = Snapshot()
        private set

    class Snapshot(
        val fps: Float = 0f,
        val avgMs: Float = 0f,
        val maxMs: Float = 0f,
        val cpuMs: Float = 0f,
        val dropped: Int = 0,
        val droppedPct: Float = 0f,
        /** RMS frame-to-frame eye motion (mm) over the window: high values while still = jitter. */
        val eyeJitterMm: Float = 0f,
        /** Largest single-frame eye jump (mm). */
        val eyeMaxStepMm: Float = 0f,
    ) {
        override fun toString() = "fps=%.1f avg=%.1fms max=%.1fms cpu=%.1fms dropped=%d (%.1f%%) eyeRms=%.2fmm eyeMax=%.2fmm"
            .format(java.util.Locale.US, fps, avgMs, maxMs, cpuMs, dropped, droppedPct, eyeJitterMm, eyeMaxStepMm)
    }

    /** [intervalMs]: time since the previous frame; [cpuMs]: time spent in onDrawFrame; [eyeStepCm]: eye motion this frame. */
    fun add(intervalMs: Float, cpuMs: Float, eyeStepCm: Float) {
        intervals[head] = intervalMs
        cpu[head] = cpuMs
        eyeStep[head] = eyeStepCm * 10f
        head = (head + 1) % window
        if (n < window) n++
    }

    /** Recomputes [summary]; call every second or two. */
    fun compute(): Snapshot {
        if (n == 0) return summary
        val sorted = intervals.copyOf(n).also { it.sort() }
        // The display period is the typical (lower-quartile) interval; anything 1.5x longer missed a vsync.
        val period = sorted[n / 4].coerceAtLeast(4f)
        var sum = 0f; var mx = 0f; var cs = 0f; var dropped = 0; var e2 = 0f; var emax = 0f
        for (i in 0 until n) {
            val v = intervals[i]
            sum += v; if (v > mx) mx = v
            cs += cpu[i]
            if (v > period * 1.5f) dropped++
            e2 += eyeStep[i] * eyeStep[i]
            if (eyeStep[i] > emax) emax = eyeStep[i]
        }
        val avg = sum / n
        summary = Snapshot(
            fps = if (avg > 0f) 1000f / avg else 0f,
            avgMs = avg, maxMs = mx, cpuMs = cs / n,
            dropped = dropped, droppedPct = dropped * 100f / n,
            eyeJitterMm = sqrt(e2 / n), eyeMaxStepMm = emax,
        )
        return summary
    }
}
