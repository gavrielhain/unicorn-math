package com.holowindow.app.scenes

import android.opengl.Matrix
import com.holowindow.app.engine.Geometry
import com.holowindow.app.engine.Material
import com.holowindow.app.engine.MeshBuilder
import com.holowindow.app.engine.MeshData
import com.holowindow.app.engine.PointBatch
import com.holowindow.app.engine.Vec3
import kotlin.random.Random

/** Room shell surfaces receive shadows but do not cast them (the light enters through the window). */
fun com.holowindow.app.engine.Node.shell(): com.holowindow.app.engine.Node {
    material = material.copy().also { it.castShadow = false }
    return this
}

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
        Material.pbr(r, g, b, roughness = 0.42f).also { it.castShadow = false }

    fun mix(a: FloatArray, b: FloatArray, t: Float) =
        floatArrayOf(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t)

    fun scale(a: FloatArray, s: Float) = floatArrayOf(a[0] * s, a[1] * s, a[2] * s)

    /** sRGB -> linear (approximate gamma 2.2). */
    fun lin(a: FloatArray) = floatArrayOf(lin(a[0]), lin(a[1]), lin(a[2]))
    fun lin(v: Float) = Math.pow(v.toDouble().coerceAtLeast(0.0), 2.2).toFloat()
}

/** Procedural books: boxes whose faces are tagged (via uv) as spine, pages or cover for Shaders.Mode.BOOKS. */
object Books {
    private val palette = listOf(
        floatArrayOf(0.45f, 0.08f, 0.07f), floatArrayOf(0.1f, 0.2f, 0.12f), floatArrayOf(0.08f, 0.12f, 0.3f),
        floatArrayOf(0.5f, 0.35f, 0.15f), floatArrayOf(0.2f, 0.12f, 0.08f), floatArrayOf(0.55f, 0.5f, 0.38f),
        floatArrayOf(0.3f, 0.06f, 0.15f), floatArrayOf(0.12f, 0.1f, 0.09f), floatArrayOf(0.62f, 0.25f, 0.1f),
        floatArrayOf(0.25f, 0.3f, 0.32f),
    )

    /**
     * One book in local space: thickness along X (centered), height along +Y from 0, depth along
     * -Z from 0 (the spine is the +Z face at z = 0).
     */
    fun book(t: Float, hgt: Float, d: Float, c: FloatArray): MeshData {
        val b = MeshBuilder()
        val x0 = -t / 2; val x1 = t / 2
        fun face(p: Array<FloatArray>, n: FloatArray, uvs: Array<FloatArray>) {
            val ids = IntArray(4) { k -> b.vertex(p[k][0], p[k][1], p[k][2], n[0], n[1], n[2], uvs[k][0], uvs[k][1], c[0], c[1], c[2], 1f) }
            b.quadAuto(ids[0], ids[1], ids[2], ids[3])
        }
        val pg = Array(4) { floatArrayOf(-1f, -1f) }
        val cv = Array(4) { floatArrayOf(-2f, -2f) }
        // Spine (+Z): uv.y runs along the height for the gold bands.
        face(arrayOf(floatArrayOf(x0, 0f, 0f), floatArrayOf(x1, 0f, 0f), floatArrayOf(x1, hgt, 0f), floatArrayOf(x0, hgt, 0f)), floatArrayOf(0f, 0f, 1f),
            arrayOf(floatArrayOf(0f, 0f), floatArrayOf(1f, 0f), floatArrayOf(1f, 1f), floatArrayOf(0f, 1f)))
        // Fore-edge (-Z), top and bottom: pages.
        face(arrayOf(floatArrayOf(x0, 0f, -d), floatArrayOf(x1, 0f, -d), floatArrayOf(x1, hgt, -d), floatArrayOf(x0, hgt, -d)), floatArrayOf(0f, 0f, -1f), pg)
        face(arrayOf(floatArrayOf(x0, hgt, 0f), floatArrayOf(x1, hgt, 0f), floatArrayOf(x1, hgt, -d), floatArrayOf(x0, hgt, -d)), floatArrayOf(0f, 1f, 0f), pg)
        face(arrayOf(floatArrayOf(x0, 0f, 0f), floatArrayOf(x1, 0f, 0f), floatArrayOf(x1, 0f, -d), floatArrayOf(x0, 0f, -d)), floatArrayOf(0f, -1f, 0f), pg)
        // Covers (±X).
        face(arrayOf(floatArrayOf(x0, 0f, 0f), floatArrayOf(x0, hgt, 0f), floatArrayOf(x0, hgt, -d), floatArrayOf(x0, 0f, -d)), floatArrayOf(-1f, 0f, 0f), cv)
        face(arrayOf(floatArrayOf(x1, 0f, 0f), floatArrayOf(x1, hgt, 0f), floatArrayOf(x1, hgt, -d), floatArrayOf(x1, 0f, -d)), floatArrayOf(1f, 0f, 0f), cv)
        return b.build()
    }

    /**
     * Fills a shelf from x0 to x1 (local shelf space: spines face +Z at z = 0, standing on y = 0)
     * with books of varied size and color; occasionally leaves gaps or leans a book.
     */
    fun row(x0: Float, x1: Float, maxH: Float, depth: Float, rnd: Random, out: MutableList<MeshData>, fill: Float = 0.92f) {
        var x = x0
        val m = FloatArray(16)
        while (x < x1 - 2f) {
            val t = 1.8f + rnd.nextFloat() * 3.6f
            if (x + t > x1) break
            if (rnd.nextFloat() > fill) { x += 4f + rnd.nextFloat() * 10f; continue }
            val hgt = (maxH * (0.62f + rnd.nextFloat() * 0.34f)).coerceAtMost(maxH - 1f)
            val d = (depth * (0.7f + rnd.nextFloat() * 0.25f))
            val base = palette[rnd.nextInt(palette.size)]
            val v = 0.75f + rnd.nextFloat() * 0.5f
            val c = floatArrayOf((base[0] * v).coerceAtMost(1f), (base[1] * v).coerceAtMost(1f), (base[2] * v).coerceAtMost(1f))
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, x + t / 2, 0f, -0.5f - rnd.nextFloat() * 1.5f)
            out += book(t, hgt, d, c).transformed(m)
            x += t + 0.05f
        }
    }
}
