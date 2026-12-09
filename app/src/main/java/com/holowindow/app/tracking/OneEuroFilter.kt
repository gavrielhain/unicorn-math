package com.holowindow.app.tracking

import kotlin.math.PI
import kotlin.math.abs

/**
 * One Euro Filter (Casiez, Roussel, Vogel 2012): an adaptive low-pass filter whose cutoff rises
 * with speed, so slow movements are smooth and fast movements stay responsive.
 */
class OneEuroFilter(
    var minCutoff: Float = 1.0f,
    var beta: Float = 0.02f,
    var dCutoff: Float = 1.0f,
) {
    private var hasPrev = false
    private var xPrev = 0f
    private var dxPrev = 0f
    private var tPrev = 0.0

    /** Filtered derivative (units per second), useful for motion prediction. */
    val velocity: Float get() = dxPrev

    private fun alpha(cutoff: Float, dt: Float): Float {
        val tau = 1f / (2f * PI.toFloat() * cutoff)
        return 1f / (1f + tau / dt)
    }

    fun filter(x: Float, tSeconds: Double): Float {
        if (!hasPrev) {
            hasPrev = true
            xPrev = x; dxPrev = 0f; tPrev = tSeconds
            return x
        }
        val dt = (tSeconds - tPrev).toFloat().coerceIn(1e-3f, 0.5f)
        tPrev = tSeconds
        val dx = (x - xPrev) / dt
        val aD = alpha(dCutoff, dt)
        dxPrev += aD * (dx - dxPrev)
        val cutoff = minCutoff + beta * abs(dxPrev)
        val a = alpha(cutoff, dt)
        xPrev += a * (x - xPrev)
        return xPrev
    }

    fun reset() { hasPrev = false; dxPrev = 0f }
}
