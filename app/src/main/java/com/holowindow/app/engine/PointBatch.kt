package com.holowindow.app.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.sqrt

/**
 * A dynamic batch of camera-facing point sprites (stars, bubbles, particles, lights).
 * Layout per point: position(3) color(4) size(1, diameter in cm).
 */
class PointBatch(val capacity: Int, var style: Int = STYLE_GLOW, var intensity: Float = 1f) {
    private val data = FloatArray(capacity * STRIDE)
    private val buffer: FloatBuffer =
        ByteBuffer.allocateDirect(capacity * STRIDE * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val vao = IntArray(1)
    private val vbo = IntArray(1)
    var count = 0
        private set
    private var dirty = true
    private var created = false

    fun clear() {
        count = 0; dirty = true
    }

    fun add(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float, size: Float) {
        if (count >= capacity) return
        val o = count * STRIDE
        data[o] = x; data[o + 1] = y; data[o + 2] = z
        data[o + 3] = r; data[o + 4] = g; data[o + 5] = b; data[o + 6] = a
        data[o + 7] = size
        count++
        dirty = true
    }

    private fun ensureCreated() {
        if (created) return
        created = true
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        GLES30.glBindVertexArray(vao[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, capacity * STRIDE * 4, null, GLES30.GL_DYNAMIC_DRAW)
        val stride = STRIDE * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, stride, 28)
        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        if (count == 0) return
        ensureCreated()
        GLES30.glBindVertexArray(vao[0])
        if (dirty) {
            buffer.position(0)
            buffer.put(data, 0, count * STRIDE)
            buffer.position(0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
            GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, count * STRIDE * 4, buffer)
            dirty = false
        }
        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, count)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        if (!created) return
        GLES30.glDeleteBuffers(1, vbo, 0)
        GLES30.glDeleteVertexArrays(1, vao, 0)
        created = false
    }

    companion object {
        const val STRIDE = 8
        const val STYLE_GLOW = 0
        const val STYLE_BUBBLE = 1
        const val STYLE_STAR = 2
    }
}

/** Simple CPU particle system rendered through a [PointBatch]. */
class ParticleSystem(private val capacity: Int) {
    private val px = FloatArray(capacity); private val py = FloatArray(capacity); private val pz = FloatArray(capacity)
    private val vx = FloatArray(capacity); private val vy = FloatArray(capacity); private val vz = FloatArray(capacity)
    private val life = FloatArray(capacity); private val maxLife = FloatArray(capacity)
    private val cr = FloatArray(capacity); private val cg = FloatArray(capacity); private val cb = FloatArray(capacity)
    private val size = FloatArray(capacity)
    private var next = 0
    var gravity = Vec3(0f, -9f, 0f)
    var drag = 1.2f
    val batch = PointBatch(capacity, PointBatch.STYLE_GLOW)

    /** Spawns a spherical burst of glowing particles. */
    fun burst(at: Vec3, color: FloatArray, count: Int, speed: Float, particleSize: Float = 0.35f, lifeTime: Float = 1.1f) {
        val rnd = kotlin.random.Random
        repeat(count) {
            val i = next
            next = (next + 1) % capacity
            // Random direction on a sphere.
            val u = rnd.nextFloat() * 2f - 1f
            val th = rnd.nextFloat() * 6.2831855f
            val s = sqrt(1f - u * u)
            val sp = speed * (0.35f + 0.65f * rnd.nextFloat())
            px[i] = at.x; py[i] = at.y; pz[i] = at.z
            vx[i] = s * kotlin.math.cos(th) * sp; vy[i] = s * kotlin.math.sin(th) * sp; vz[i] = u * sp
            maxLife[i] = lifeTime * (0.6f + 0.4f * rnd.nextFloat())
            life[i] = maxLife[i]
            val tint = 0.75f + 0.5f * rnd.nextFloat()
            cr[i] = color[0] * tint; cg[i] = color[1] * tint; cb[i] = color[2] * tint
            size[i] = particleSize * (0.6f + 0.8f * rnd.nextFloat())
        }
    }

    fun update(dt: Float) {
        val k = exp(-drag * dt)
        batch.clear()
        for (i in 0 until capacity) {
            if (life[i] <= 0f) continue
            life[i] -= dt
            vx[i] = vx[i] * k + gravity.x * dt
            vy[i] = vy[i] * k + gravity.y * dt
            vz[i] = vz[i] * k + gravity.z * dt
            px[i] += vx[i] * dt; py[i] += vy[i] * dt; pz[i] += vz[i] * dt
            val t = (life[i] / maxLife[i]).coerceIn(0f, 1f)
            batch.add(px[i], py[i], pz[i], cr[i], cg[i], cb[i], t, size[i] * (0.4f + 0.6f * t))
        }
    }

    private fun exp(v: Float) = kotlin.math.exp(v)
}
