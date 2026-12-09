package com.holowindow.app.tracking

import com.holowindow.app.engine.Quat
import com.holowindow.app.engine.Vec3
import com.holowindow.app.engine.damp
import com.holowindow.app.engine.smoothstep
import kotlin.math.sqrt

enum class TrackingMode { FACE, SEARCHING, GYRO }

/**
 * Turns the latest (filtered, ~30 Hz, delayed) face sample plus the gyroscope into a smooth eye
 * position for every rendered frame. Pure logic with injected time so it can be simulated.
 *
 * Jitter/jump sources handled here:
 * - camera latency: the sample is rotated by the phone rotation measured by the gyro since the
 *   frame was captured (exact for the dominant motion: turning the phone in the hand);
 * - head motion latency: a short velocity extrapolation (display latency only) with a soft knee,
 *   so sensor noise at rest is never extrapolated, and a hard cap on the predicted offset
 *   (prevents overshoot on stops);
 * - 30 Hz samples on a 60 Hz display: a light output smoother removes the stair-steps;
 * - face lost: hold the last pose for [HOLD_S], then glide to the center along a smoothstep;
 * - face found again: cross-fade from where the view is now to the tracked pose over [REACQUIRE_S];
 * - re-centering is eased instead of snapping.
 */
class PoseFusion {
    var mode = TrackingMode.GYRO
        private set

    private var eye = Vec3(0f, 0f, DEFAULT_Z)
    private var lastFaceZ = DEFAULT_Z
    private var offX = 0f; private var offY = 0f
    private var offTargetX = 0f; private var offTargetY = 0f
    private var lostAtSec = -1.0
    private var lostFrom = eye
    private var foundAtSec = -1.0
    private var foundFrom = eye
    private var wasFace = false
    private val refSlow = Quat.identity()
    private var refInit = false
    private val tmpQ = FloatArray(4)
    private val tmpQ2 = FloatArray(4)

    /**
     * @param nowSec current time (s); [sample] latest face sample (or null);
     * @param qNow current device orientation (or null); [qAtSample] orientation when the sample's
     * frame was captured (or null); [trackerRunning] whether the camera is delivering frames.
     */
    fun update(
        nowSec: Double, dt: Float, sample: FaceSample?, qNow: FloatArray?, qAtSample: FloatArray?,
        trackerRunning: Boolean, strength: Float, gyroParallax: Boolean, recenter: Boolean,
    ): Vec3 {
        val age = if (sample == null) Float.MAX_VALUE else (nowSec - sample.timeNanos / 1e9).toFloat()

        // Slowly-adapting reference orientation for the gyro-only mode.
        var gyroEye = Vec3(0f, 0f, lastFaceZ)
        if (qNow != null) {
            if (!refInit) { qNow.copyInto(refSlow); refInit = true }
            Quat.nlerpInto(refSlow, qNow, damp(0.35f, dt))
            Quat.mul(Quat.conj(qNow), refSlow, tmpQ)
            gyroEye = Quat.rotate(tmpQ, Vec3(0f, 0f, lastFaceZ))
        }

        val faceOk = sample != null && age < HOLD_S
        if (recenter) {
            if (faceOk && sample != null) { offTargetX = sample.x; offTargetY = sample.y } else { offTargetX = 0f; offTargetY = 0f }
            if (qNow != null) qNow.copyInto(refSlow)
        }
        val ro = damp(RECENTER_RATE, dt)
        offX += (offTargetX - offX) * ro
        offY += (offTargetY - offY) * ro

        val target: Vec3
        if (faceOk && sample != null) {
            if (!wasFace) { foundAtSec = nowSec; foundFrom = eye }
            wasFace = true
            lostAtSec = -1.0
            mode = TrackingMode.FACE
            var p = Vec3(sample.x, sample.y, sample.z)
            // 1) Rotation since capture, from the gyro (no guessing involved).
            if (qNow != null && qAtSample != null) {
                Quat.mul(Quat.conj(qNow), qAtSample, tmpQ2)
                p = Quat.rotate(tmpQ2, p)
            }
            // 2) Head translation: extrapolate only over the display latency plus sample age, capped.
            val horizon = (minOf(age, MAX_AGE_PREDICT) + DISPLAY_LATENCY_S).coerceAtMost(MAX_HORIZON_S) * PREDICTION_GAIN
            val speed = sqrt(sample.vx * sample.vx + sample.vy * sample.vy)
            val knee = smoothstep(KNEE_LO, KNEE_HI, speed)
            var dx = sample.vx * horizon * knee
            var dy = sample.vy * horizon * knee
            val dz = (sample.vz * horizon * smoothstep(KNEE_LO * 2f, KNEE_HI * 2f, kotlin.math.abs(sample.vz))).coerceIn(-MAX_PRED_CM, MAX_PRED_CM)
            val mag = sqrt(dx * dx + dy * dy)
            if (mag > MAX_PRED_CM) { dx *= MAX_PRED_CM / mag; dy *= MAX_PRED_CM / mag }
            p = Vec3(p.x + dx - offX, p.y + dy - offY, (p.z + dz).coerceIn(MIN_Z, MAX_Z))
            lastFaceZ = p.z
            // Cross-fade in after re-acquiring the face.
            val tf = ((nowSec - foundAtSec) / REACQUIRE_S).toFloat()
            target = if (tf < 1f) lerpV(foundFrom, p, smoothstep(0f, 1f, tf)) else p
        } else if (sample != null && trackerRunning && age < GYRO_AFTER_S) {
            if (wasFace || lostAtSec < 0) { lostAtSec = nowSec; lostFrom = eye }
            wasFace = false
            mode = TrackingMode.SEARCHING
            val t = ((nowSec - lostAtSec) / SEARCH_GLIDE_S).toFloat()
            target = lerpV(lostFrom, Vec3(0f, 0f, lastFaceZ), smoothstep(0f, 1f, t))
        } else {
            if (wasFace) { lostAtSec = nowSec; lostFrom = eye }
            wasFace = false
            mode = TrackingMode.GYRO
            val g = if (gyroParallax) Vec3(gyroEye.x * 1.6f, gyroEye.y * 1.6f, lastFaceZ) else Vec3(0f, 0f, lastFaceZ)
            val t = if (lostAtSec < 0) 1f else ((nowSec - lostAtSec) / SEARCH_GLIDE_S).toFloat()
            target = lerpV(lostFrom, g, smoothstep(0f, 1f, t))
        }
        // Light output smoothing: hides the 30 Hz -> 60 Hz stair-steps without adding visible lag.
        eye = lerpV(eye, target, damp(if (mode == TrackingMode.FACE) OUTPUT_RATE else 12f, dt))
        return Vec3(eye.x * strength, eye.y * strength, eye.z)
    }

    private fun lerpV(a: Vec3, b: Vec3, t: Float) = Vec3(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t)

    companion object {
        const val DEFAULT_Z = 40f
        const val MIN_Z = 15f
        const val MAX_Z = 120f
        const val HOLD_S = 0.5f
        const val SEARCH_GLIDE_S = 1.2f
        const val GYRO_AFTER_S = 2.5f
        const val REACQUIRE_S = 0.35f
        const val RECENTER_RATE = 5f
        const val DISPLAY_LATENCY_S = 0.016f
        const val MAX_AGE_PREDICT = 0.05f
        const val MAX_HORIZON_S = 0.06f
        const val PREDICTION_GAIN = 0.6f
        const val KNEE_LO = 3f
        const val KNEE_HI = 12f
        const val MAX_PRED_CM = 1.5f
        const val OUTPUT_RATE = 35f
    }
}
