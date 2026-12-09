package com.holowindow.app.engine

import android.opengl.Matrix
import kotlin.math.exp
import kotlin.math.sqrt

/** Small immutable 3D vector. All world units in this app are centimeters. */
data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    operator fun unaryMinus() = Vec3(-x, -y, -z)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun length() = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val l = length()
        return if (l > 1e-6f) Vec3(x / l, y / l, z / l) else Vec3(0f, 0f, 0f)
    }

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
    }
}

fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
fun lerp(a: Vec3, b: Vec3, t: Float) = Vec3(lerp(a.x, b.x, t), lerp(a.y, b.y, t), lerp(a.z, b.z, t))
fun clamp(v: Float, lo: Float, hi: Float) = if (v < lo) lo else if (v > hi) hi else v
fun smoothstep(e0: Float, e1: Float, x: Float): Float {
    val t = clamp((x - e0) / (e1 - e0), 0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Frame-rate independent exponential smoothing factor. */
fun damp(rate: Float, dt: Float) = 1f - exp(-rate * dt)

object Projection {
    /**
     * Generalized off-axis perspective projection (Robert Kooima, "Generalized Perspective Projection").
     *
     * pa, pb, pc are the lower-left, lower-right and upper-left corners of the physical screen,
     * pe is the eye position, all in the same world space (cm). The result is the full
     * projection * view matrix (P * M^T * T) written to [out].
     */
    fun offAxis(pa: Vec3, pb: Vec3, pc: Vec3, pe: Vec3, near: Float, far: Float, out: FloatArray) {
        // Orthonormal basis of the screen.
        val vr = (pb - pa).normalized()
        val vu = (pc - pa).normalized()
        val vn = vr.cross(vu).normalized()

        // Vectors from the eye to the screen corners.
        val va = pa - pe
        val vb = pb - pe
        val vc = pc - pe

        // Distance from the eye to the screen plane (kept positive).
        val d = maxOf(-va.dot(vn), 0.5f)

        // Frustum extents on the near plane.
        val l = vr.dot(va) * near / d
        val r = vr.dot(vb) * near / d
        val b = vu.dot(va) * near / d
        val t = vu.dot(vc) * near / d

        val p = FloatArray(16)
        Matrix.frustumM(p, 0, l, r, b, t, near, far)

        // Rotation into screen space: rows are vr, vu, vn (column-major storage).
        val m = FloatArray(16)
        m[0] = vr.x; m[4] = vr.y; m[8] = vr.z
        m[1] = vu.x; m[5] = vu.y; m[9] = vu.z
        m[2] = vn.x; m[6] = vn.y; m[10] = vn.z
        m[15] = 1f

        // Move the eye to the origin.
        val tr = FloatArray(16)
        Matrix.setIdentityM(tr, 0)
        Matrix.translateM(tr, 0, -pe.x, -pe.y, -pe.z)

        val mt = FloatArray(16)
        Matrix.multiplyMM(mt, 0, m, 0, tr, 0)
        Matrix.multiplyMM(out, 0, p, 0, mt, 0)
    }
}

/** Quaternion helpers, stored as FloatArray(w, x, y, z). */
object Quat {
    fun identity() = floatArrayOf(1f, 0f, 0f, 0f)

    fun mul(a: FloatArray, b: FloatArray, out: FloatArray = FloatArray(4)): FloatArray {
        val w = a[0] * b[0] - a[1] * b[1] - a[2] * b[2] - a[3] * b[3]
        val x = a[0] * b[1] + a[1] * b[0] + a[2] * b[3] - a[3] * b[2]
        val y = a[0] * b[2] - a[1] * b[3] + a[2] * b[0] + a[3] * b[1]
        val z = a[0] * b[3] + a[1] * b[2] - a[2] * b[1] + a[3] * b[0]
        out[0] = w; out[1] = x; out[2] = y; out[3] = z
        return out
    }

    fun conj(q: FloatArray) = floatArrayOf(q[0], -q[1], -q[2], -q[3])

    fun normalize(q: FloatArray): FloatArray {
        val l = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3])
        if (l > 1e-9f) for (i in 0..3) q[i] /= l
        return q
    }

    /** Normalized linear interpolation along the shortest arc, in place into [a]. */
    fun nlerpInto(a: FloatArray, b: FloatArray, t: Float) {
        val dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3]
        val s = if (dot < 0f) -1f else 1f
        for (i in 0..3) a[i] = a[i] + (b[i] * s - a[i]) * t
        normalize(a)
    }

    fun rotate(q: FloatArray, v: Vec3): Vec3 {
        val p = floatArrayOf(0f, v.x, v.y, v.z)
        val r = mul(mul(q, p), conj(q))
        return Vec3(r[1], r[2], r[3])
    }
}

/** Ray vs sphere; returns distance along the (normalized) ray or -1 if missed. */
fun raySphere(origin: Vec3, dir: Vec3, center: Vec3, radius: Float): Float {
    val oc = origin - center
    val b = oc.dot(dir)
    val c = oc.dot(oc) - radius * radius
    val h = b * b - c
    if (h < 0f) return -1f
    val sq = sqrt(h)
    val t0 = -b - sq
    if (t0 > 0f) return t0
    val t1 = -b + sq
    return if (t1 > 0f) t1 else -1f
}
