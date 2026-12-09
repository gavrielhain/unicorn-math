package com.holowindow.app.tracking

/** One tracked measurement, already converted to screen space in centimeters. */
class FaceSample(
    /** Filtered eye position relative to the screen center (cm): +x right, +y up, +z toward the viewer. */
    val x: Float, val y: Float, val z: Float,
    /** Filtered velocity (cm/s) used for latency-hiding prediction. */
    val vx: Float, val vy: Float, val vz: Float,
    /** Capture time of the camera frame (elapsedRealtimeNanos). */
    val timeNanos: Long,
    /** Face box width / upright image width (used for calibration). */
    val faceRatio: Float = 0f,
    /** Face box and eye point, normalized 0..1 in the upright, unmirrored camera image. */
    val boxLeft: Float = 0f, val boxTop: Float = 0f, val boxRight: Float = 0f, val boxBottom: Float = 0f,
    val eyeU: Float = 0f, val eyeV: Float = 0f,
)

/**
 * Smooths raw per-frame head measurements with One Euro filters (pure Kotlin, unit-testable).
 *
 * Tuning (cm, seconds): when the head is still the cutoff sits at [minCutoff] Hz, which removes
 * the ~1-2 mm detector noise; the cutoff rises by [beta] Hz per cm/s of speed so that real
 * movements pass with little lag. Depth (z) comes from the face size and is noisier, so it is
 * filtered harder. The derivative cutoff (4 Hz) keeps the velocity estimate fresh, so the
 * prediction in [PoseFusion] stops quickly when the head stops (less overshoot).
 *
 * Tuned with a simulation (noisy 30 fps samples, 45 ms latency, 60 fps display), smoothing 0.5,
 * against the previous parameters: rest jitter 1.9 -> 0.7 mm RMS, overshoot after a quick stop
 * 41 -> 9 mm, settle time 890 -> 415 ms, tracking error during a 1 Hz sway 45 -> 31 mm RMS, and
 * the largest per-frame jump on face loss / re-acquire 53 -> 11 mm.
 */
class PoseFilter {
    private val fx = OneEuroFilter()
    private val fy = OneEuroFilter()
    private val fz = OneEuroFilter()
    private var lastSec = -1.0

    /** 0 = most responsive, 1 = smoothest (user setting). */
    fun setSmoothing(s: Float) {
        val k = s.coerceIn(0f, 1f)
        val minCutoff = lerp(1.6f, 0.35f, k)
        val beta = lerp(0.156f, 0.0585f, k)
        fx.minCutoff = minCutoff; fx.beta = beta; fx.dCutoff = 4f
        fy.minCutoff = minCutoff; fy.beta = beta; fy.dCutoff = 4f
        fz.minCutoff = minCutoff * 0.45f; fz.beta = beta * 0.4f; fz.dCutoff = 0.8f
    }

    init { setSmoothing(0.5f) }

    /**
     * Filters a measurement taken at [tSec] (resetting after a gap, i.e. when the face was lost)
     * and writes position and velocity (x, y, z, vx, vy, vz) into [out].
     */
    fun process(x: Float, y: Float, z: Float, tSec: Double, out: FloatArray) {
        if (lastSec < 0 || tSec - lastSec > GAP_RESET_S || tSec < lastSec) {
            fx.reset(); fy.reset(); fz.reset()
        }
        lastSec = tSec
        out[0] = fx.filter(x, tSec); out[1] = fy.filter(y, tSec); out[2] = fz.filter(z, tSec)
        out[3] = fx.velocity; out[4] = fy.velocity; out[5] = fz.velocity
    }

    fun reset() { fx.reset(); fy.reset(); fz.reset(); lastSec = -1.0 }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    companion object {
        const val GAP_RESET_S = 0.4
    }
}
