package com.holowindow.app.tracking

import android.os.SystemClock
import com.holowindow.app.engine.Vec3
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Glue between the sensors and [PoseFusion]; called once per frame on the GL thread. The camera
 * thread and sensor thread publish through atomics only, so the GL thread never blocks on them.
 */
class HeadPoseProvider(private val tracker: HeadTracker, private val gyro: GyroSensor) {
    val mode: TrackingMode get() = fusion.mode
    val currentEye = AtomicReference(Vec3(0f, 0f, PoseFusion.DEFAULT_Z))

    private val fusion = PoseFusion()
    private val recenterRequested = AtomicBoolean(false)
    private val qAt = FloatArray(4)

    /** Double tap: make the current head position the new center. Thread-safe. */
    fun requestRecenter() = recenterRequested.set(true)

    fun update(dt: Float, strength: Float, gyroParallax: Boolean): Vec3 {
        val now = SystemClock.elapsedRealtimeNanos()
        val s = tracker.latest.get()
        val qNow = gyro.latest.get()
        val haveAt = s != null && qNow != null && gyro.at(s.timeNanos, qAt)
        val out = fusion.update(
            now / 1e9, dt, s, qNow, if (haveAt) qAt else null,
            tracker.isRunning, strength, gyroParallax, recenterRequested.getAndSet(false),
        )
        currentEye.set(out)
        return out
    }
}
