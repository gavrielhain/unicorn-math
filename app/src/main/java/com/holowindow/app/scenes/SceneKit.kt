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

    private val X = Vec3(1f, 0f, 0f)
    private val Y = Vec3(0f, 1f, 0f)
    private val Z = Vec3(0f, 0f, 1f)

    /** Horizontal quad facing up (+Y) spanning x0..x1, z0..z1 at height y. */
    fun floor(x0: Float, x1: Float, z0: Float, z1: Float, y: Float): MeshData =
        Geometry.quad((x0 + x1) / 2, y, (z0 + z1) / 2, X, -Z, kotlin.math.abs(x1 - x0), kotlin.math.abs(z1 - z0))

    /** Horizontal quad facing down (-Y). */
    fun ceiling(x0: Float, x1: Float, z0: Float, z1: Float, y: Float): MeshData =
        Geometry.quad((x0 + x1) / 2, y, (z0 + z1) / 2, X, Z, kotlin.math.abs(x1 - x0), kotlin.math.abs(z1 - z0))

    /** Vertical quad in the plane x = const, facing +X if [facePlus] else -X. */
    fun wallX(x: Float, y0: Float, y1: Float, z0: Float, z1: Float, facePlus: Boolean): MeshData =
        Geometry.quad(x, (y0 + y1) / 2, (z0 + z1) / 2, if (facePlus) -Z else Z, Y, kotlin.math.abs(z1 - z0), kotlin.math.abs(y1 - y0))

    /** Vertical quad in the plane z = const, facing +Z if [facePlus] else -Z. */
    fun wallZ(z: Float, x0: Float, x1: Float, y0: Float, y1: Float, facePlus: Boolean): MeshData =
        Geometry.quad((x0 + x1) / 2, (y0 + y1) / 2, z, if (facePlus) X else -X, Y, kotlin.math.abs(x1 - x0), kotlin.math.abs(y1 - y0))

    /**
     * The window "reveal": the four inner faces of an opening that starts exactly at the
     * physical screen edges (z = 0) and runs [depth] cm into the wall. This is what makes the
     * phone's bezel read as a real window frame.
     */
    fun reveal(w: Float, h: Float, depth: Float): MeshData = MeshData.merge(
        listOf(
            wallX(-w / 2, -h / 2, h / 2, -depth, 0f, true),
            wallX(w / 2, -h / 2, h / 2, -depth, 0f, false),
            floor(-w / 2, w / 2, -depth, 0f, -h / 2),
            ceiling(-w / 2, w / 2, -depth, 0f, h / 2),
        )
    )

    /** Satin-painted window frame: smooth, so it reads cleanly at arm's length. */
    fun frameMaterial(r: Float = 0.82f, g: Float = 0.8f, b: Float = 0.76f) =
        com.holowindow.app.engine.Material.pbr(r, g, b, roughness = 0.42f).also { it.castShadow = false }

    fun mix(a: FloatArray, b: FloatArray, t: Float) =
        floatArrayOf(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t)

    fun scale(a: FloatArray, s: Float) = floatArrayOf(a[0] * s, a[1] * s, a[2] * s)

    /** sRGB -> linear (approximate gamma 2.2). */
    fun lin(a: FloatArray) = floatArrayOf(lin(a[0]), lin(a[1]), lin(a[2]))
    fun lin(v: Float) = Math.pow(v.toDouble().coerceAtLeast(0.0), 2.2).toFloat()
}
