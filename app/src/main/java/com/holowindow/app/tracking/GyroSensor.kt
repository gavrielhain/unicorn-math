package com.holowindow.app.tracking

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.holowindow.app.engine.Quat
import java.util.concurrent.atomic.AtomicReference

/**
 * Device orientation from the (game) rotation vector sensor, as a quaternion (w, x, y, z), plus
 * a short timestamped history so the orientation at a camera frame's capture time can be looked
 * up (used to compensate camera latency).
 */
class GyroSensor(context: Context) : SensorEventListener {
    private val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? =
        sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) ?: sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    val available: Boolean get() = sensor != null
    val latest = AtomicReference<FloatArray?>(null)

    private val lock = Any()
    private val times = LongArray(HISTORY)
    private val quats = Array(HISTORY) { FloatArray(4) }
    private var head = 0
    private var count = 0

    fun start() {
        sensor?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sm.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val q = FloatArray(4)
        SensorManager.getQuaternionFromVector(q, event.values)
        synchronized(lock) {
            times[head] = event.timestamp // elapsedRealtimeNanos time base
            q.copyInto(quats[head])
            head = (head + 1) % HISTORY
            if (count < HISTORY) count++
        }
        latest.set(q)
    }

    /** Orientation at [timeNanos] (interpolated), or null if outside the recorded history. */
    fun at(timeNanos: Long, out: FloatArray): Boolean {
        synchronized(lock) {
            if (count < 2) return false
            var newer = -1
            for (k in 0 until count) {
                val i = (head - 1 - k + HISTORY) % HISTORY
                if (times[i] <= timeNanos) {
                    if (newer < 0) { quats[i].copyInto(out); return true }
                    val t = (timeNanos - times[i]).toFloat() / (times[newer] - times[i]).coerceAtLeast(1L)
                    quats[i].copyInto(out)
                    Quat.nlerpInto(out, quats[newer], t.coerceIn(0f, 1f))
                    return true
                }
                newer = i
            }
            return false
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    companion object {
        private const val HISTORY = 64
    }
}
