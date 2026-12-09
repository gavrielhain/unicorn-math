package com.holowindow.app.tracking

import android.os.SystemClock
import com.holowindow.app.engine.Quat
import com.holowindow.app.engine.Vec3
import com.holowindow.app.engine.damp
import com.holowindow.app.engine.lerp
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

enum class TrackingMode { FACE, SEARCHING, GYRO }

/**
 * Fuses the camera head position and the gyroscope into the eye position used for rendering.
 * Called once per frame on the GL thread.
 *
 * - FACE: latest filtered face sample, extrapolated forward with its velocity to hide latency,
 *   plus a subtle high-passed gyro offset (it reacts instantly to quick phone rotations).
 * - SEARCHING: the face was lost for over 0.5 s; ease smoothly back to the center.
 * - GYRO: no camera / no face; fake the parallax from device rotation, assuming the head stays
 *   still in the world while the phone turns.
 */
class HeadPoseProvider(private val tracker: HeadTracker, private val gyro: GyroSensor) {
    @Volatile var mode = TrackingMode.GYRO
        private set
    val currentEye = AtomicReference(Vec3(0f, 0f, DEFAULT_Z))

    private val recenterRequested = AtomicBoolean(false)
    private var offsetX = 0f
    private var offsetY = 0f
    private var eye = Vec3(0f, 0f, DEFAULT_Z)
    private var lastFaceZ = DEFAULT_Z
    private val refSlow = Quat.identity()
    private val refFast = Quat.identity()
    private var refInit = false

    /** Double tap: make the current head position the new center. Thread-safe. */
    fun requestRecenter() = recenterRequested.set(true)

    fun update(dt: Float, strength: Float, gyroParallax: Boolean): Vec3 {
        val now = SystemClock.elapsedRealtimeNanos()
        val s = tracker.latest.get()
        val age = if (s == null) Float.MAX_VALUE else (now - s.timeNanos) / 1e9f

        // --- Gyroscope ---
        val q = gyro.latest.get()
        var gyroEye = Vec3(0f, 0f, lastFaceZ)
        var gyroFast = Vec3.ZERO
        if (q != null) {
            if (!refInit) {
                q.copyInto(refSlow); q.copyInto(refFast); refInit = true
            }
            Quat.nlerpInto(refSlow, q, damp(0.35f, dt)) // slowly re-centers (~3 s)
            Quat.nlerpInto(refFast, q, damp(5f, dt))    // high-pass: only quick motions
            // Eye fixed in the world along the reference "screen normal", seen from the current pose.
            gyroEye = Quat.rotate(Quat.mul(Quat.conj(q), refSlow), Vec3(0f, 0f, lastFaceZ))
            val fast = Quat.rotate(Quat.mul(Quat.conj(q), refFast), Vec3(0f, 0f, lastFaceZ))
            gyroFast = Vec3(fast.x, fast.y, 0f)
        }

        if (recenterRequested.getAndSet(false)) {
            if (s != null && age < FACE_TIMEOUT) {
                offsetX = s.x; offsetY = s.y
            } else {
                offsetX = 0f; offsetY = 0f
            }
            if (q != null) { q.copyInto(refSlow); q.copyInto(refFast) }
        }

        val target: Vec3
        val rate: Float
        if (s != null && age < FACE_TIMEOUT) {
            mode = TrackingMode.FACE
            // Predict where the head is *now* (plus one display frame).
            val horizon = (age + DISPLAY_LATENCY).coerceAtMost(MAX_PREDICTION) * PREDICTION_GAIN
            val vx = s.vx.coerceIn(-MAX_SPEED, MAX_SPEED)
            val vy = s.vy.coerceIn(-MAX_SPEED, MAX_SPEED)
            val vz = s.vz.coerceIn(-MAX_SPEED, MAX_SPEED)
            var t = Vec3(
                s.x + vx * horizon - offsetX,
                s.y + vy * horizon - offsetY,
                (s.z + vz * horizon).coerceIn(15f, 120f),
            )
            lastFaceZ = t.z
            if (gyroParallax) t += gyroFast * 0.6f
            target = t
            rate = 30f
        } else if (s != null && age < GYRO_AFTER && tracker.isRunning) {
            mode = TrackingMode.SEARCHING
            target = Vec3(0f, 0f, lastFaceZ)
            rate = 3f
        } else {
            mode = TrackingMode.GYRO
            // Exaggerate a little: phone tilts are small compared with head motion.
            target = Vec3(gyroEye.x * 1.6f, gyroEye.y * 1.6f, lastFaceZ)
            rate = 6f
        }
        eye = lerp(eye, target, damp(rate, dt))
        val out = Vec3(eye.x * strength, eye.y * strength, eye.z)
        currentEye.set(out)
        return out
    }

    companion object {
        const val DEFAULT_Z = 40f
        const val FACE_TIMEOUT = 0.5f
        const val GYRO_AFTER = 1.6f
        const val DISPLAY_LATENCY = 0.016f
        const val MAX_PREDICTION = 0.1f
        const val PREDICTION_GAIN = 0.85f
        const val MAX_SPEED = 150f
    }
}
