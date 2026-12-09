package com.holowindow.app.scenes

import com.holowindow.app.engine.Geometry
import com.holowindow.app.engine.MeshData
import com.holowindow.app.engine.PointBatch
import com.holowindow.app.engine.Vec3
import kotlin.random.Random

/** Shared helpers for building scenes. */
object SceneKit {
    /** The five inner faces of a box-shaped room behind the screen (uv in cm). */
    class Room(val back: MeshData, val floor: MeshData, val ceiling: MeshData, val left: MeshData, val right: MeshData)

    fun room(w: Float, h: Float, d: Float): Room {
        val x = Vec3(1f, 0f, 0f); val y = Vec3(0f, 1f, 0f); val z = Vec3(0f, 0f, 1f)
        return Room(
            back = Geometry.quad(0f, 0f, -d, x, y, w, h),
            floor = Geometry.quad(0f, -h / 2, -d / 2, x, -z, w, d),
            ceiling = Geometry.quad(0f, h / 2, -d / 2, x, z, w, d),
            left = Geometry.quad(-w / 2, 0f, -d / 2, -z, y, d, h),
            right = Geometry.quad(w / 2, 0f, -d / 2, z, y, d, h),
        )
    }

    /** Horizontal quad (normal +Y) with 0..1 UVs, used for shadow blobs. */
    fun floorBlob(size: Float): MeshData =
        Geometry.quad(0f, 0f, 0f, Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), size, size, uvInCm = false)

    /** Slowly drifting dust motes that give the empty space a sense of depth. */
    class Dust(val count: Int, val minX: Float, val maxX: Float, val minY: Float, val maxY: Float, val minZ: Float, val maxZ: Float, seed: Int) {
        private val rnd = Random(seed)
        private val px = FloatArray(count) { minX + rnd.nextFloat() * (maxX - minX) }
        private val py = FloatArray(count) { minY + rnd.nextFloat() * (maxY - minY) }
        private val pz = FloatArray(count) { minZ + rnd.nextFloat() * (maxZ - minZ) }
        private val ph = FloatArray(count) { rnd.nextFloat() * 6.28f }
        private val sz = FloatArray(count) { 0.06f + rnd.nextFloat() * 0.12f }

        fun fill(batch: PointBatch, time: Float, color: FloatArray, alpha: Float) {
            batch.clear()
            for (i in 0 until count) {
                val t = time * 0.25f + ph[i]
                val x = px[i] + kotlin.math.sin(t) * 0.4f
                val y = py[i] + kotlin.math.sin(t * 0.7f + 1.3f) * 0.5f
                val z = pz[i] + kotlin.math.cos(t * 0.5f) * 0.4f
                val a = alpha * (0.5f + 0.5f * kotlin.math.sin(time * 1.3f + ph[i] * 3f))
                batch.add(x, y, z, color[0], color[1], color[2], a, sz[i])
            }
        }
    }

    fun mix(a: FloatArray, b: FloatArray, t: Float) =
        floatArrayOf(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t)

    fun scale(a: FloatArray, s: Float) = floatArrayOf(a[0] * s, a[1] * s, a[2] * s)
}
