package com.holowindow.app.engine

import android.opengl.Matrix
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Procedural geometry generators. Every model in the app is built here; no asset files. */
object Geometry {
    private const val TAU = (2.0 * PI).toFloat()

    /** Axis-aligned box centered at the origin. */
    fun box(sx: Float, sy: Float, sz: Float): MeshData {
        val b = MeshBuilder()
        val hx = sx / 2; val hy = sy / 2; val hz = sz / 2
        // normal, u axis, v axis (u x v = normal)
        val faces = arrayOf(
            floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f),
            floatArrayOf(-1f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 0f),
            floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, -1f),
            floatArrayOf(0f, -1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f),
            floatArrayOf(0f, 0f, 1f, 1f, 0f, 0f, 0f, 1f, 0f),
            floatArrayOf(0f, 0f, -1f, -1f, 0f, 0f, 0f, 1f, 0f),
        )
        for (f in faces) {
            val corners = arrayOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)
            val ids = IntArray(4)
            for ((k, c) in corners.withIndex()) {
                val px = (f[0] + f[3] * c.first + f[6] * c.second) * hx
                val py = (f[1] + f[4] * c.first + f[7] * c.second) * hy
                val pz = (f[2] + f[5] * c.first + f[8] * c.second) * hz
                ids[k] = b.vertex(px, py, pz, f[0], f[1], f[2], c.first * 0.5f + 0.5f, c.second * 0.5f + 0.5f)
            }
            b.quad(ids[0], ids[1], ids[2], ids[3])
        }
        return b.build()
    }

    /**
     * A flat rectangle centered at (cx, cy, cz), spanned by unit axes u and v.
     * The normal is u x v. With [uvInCm] the UVs are in centimeters (for procedural patterns).
     */
    fun quad(
        cx: Float, cy: Float, cz: Float,
        u: Vec3, v: Vec3, w: Float, h: Float, uvInCm: Boolean = true,
    ): MeshData {
        val b = MeshBuilder()
        val n = u.cross(v).normalized()
        val corners = arrayOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)
        val ids = IntArray(4)
        for ((k, c) in corners.withIndex()) {
            val p = Vec3(cx, cy, cz) + u * (c.first * w / 2) + v * (c.second * h / 2)
            val uu = (c.first * 0.5f + 0.5f) * (if (uvInCm) w else 1f)
            val vv = (c.second * 0.5f + 0.5f) * (if (uvInCm) h else 1f)
            ids[k] = b.vertex(p.x, p.y, p.z, n.x, n.y, n.z, uu, vv)
        }
        b.quad(ids[0], ids[1], ids[2], ids[3])
        return b.build()
    }

    fun sphere(radius: Float, segments: Int = 32, rings: Int = 20): MeshData {
        val b = MeshBuilder()
        for (i in 0..rings) {
            val th = PI.toFloat() * i / rings
            for (j in 0..segments) {
                val ph = TAU * j / segments
                val nx = sin(th) * sin(ph)
                val ny = cos(th)
                val nz = sin(th) * cos(ph)
                b.vertex(nx * radius, ny * radius, nz * radius, nx, ny, nz, j.toFloat() / segments, i.toFloat() / rings)
            }
        }
        val row = segments + 1
        for (i in 0 until rings) for (j in 0 until segments) {
            val a = i * row + j
            b.quadAuto(a, a + row, a + row + 1, a + 1)
        }
        return b.build()
    }

    fun torus(major: Float, minor: Float, segments: Int = 40, sides: Int = 16): MeshData {
        val b = MeshBuilder()
        for (i in 0..segments) {
            val u = TAU * i / segments
            for (j in 0..sides) {
                val w = TAU * j / sides
                val nx = cos(w) * sin(u)
                val ny = sin(w)
                val nz = cos(w) * cos(u)
                val rr = major + minor * cos(w)
                b.vertex(rr * sin(u), minor * ny, rr * cos(u), nx, ny, nz, i.toFloat() / segments, j.toFloat() / sides)
            }
        }
        val row = sides + 1
        for (i in 0 until segments) for (j in 0 until sides) {
            val a = i * row + j
            b.quadAuto(a, a + row, a + row + 1, a + 1)
        }
        return b.build()
    }

    /** Cylinder along +Y from y = 0 to y = height. */
    fun cylinder(radius: Float, height: Float, segments: Int = 16, caps: Boolean = true, topRadius: Float = radius): MeshData {
        val b = MeshBuilder()
        val slope = (radius - topRadius) / height
        for (i in 0..segments) {
            val a = TAU * i / segments
            val nx = sin(a); val nz = cos(a)
            val n = Vec3(nx, slope, nz).normalized()
            b.vertex(nx * radius, 0f, nz * radius, n.x, n.y, n.z, i.toFloat() / segments, 0f)
            b.vertex(nx * topRadius, height, nz * topRadius, n.x, n.y, n.z, i.toFloat() / segments, 1f)
        }
        for (i in 0 until segments) {
            val a = i * 2
            b.quadAuto(a, a + 2, a + 3, a + 1)
        }
        if (caps) {
            for ((y, ny, r) in listOf(Triple(0f, -1f, radius), Triple(height, 1f, topRadius))) {
                val c = b.vertex(0f, y, 0f, 0f, ny, 0f, 0.5f, 0.5f)
                val first = b.vertexCount
                for (i in 0..segments) {
                    val a = TAU * i / segments
                    b.vertex(sin(a) * r, y, cos(a) * r, 0f, ny, 0f, 0.5f + 0.5f * sin(a), 0.5f + 0.5f * cos(a))
                }
                for (i in 0 until segments) b.triAuto(c, first + i, first + i + 1)
            }
        }
        return b.build()
    }

    /**
     * A thin disc ("coin") facing +Z, centered at the origin. Cap UVs are radial (0..1 across the
     * disc) so shaders can draw target rings; the rim gets uv (1,1).
     */
    fun coin(radius: Float, thickness: Float, segments: Int = 40): MeshData {
        val b = MeshBuilder()
        val hz = thickness / 2
        for (i in 0..segments) {
            val a = TAU * i / segments
            val nx = cos(a); val ny = sin(a)
            b.vertex(nx * radius, ny * radius, -hz, nx, ny, 0f, 1f, 1f)
            b.vertex(nx * radius, ny * radius, hz, nx, ny, 0f, 1f, 1f)
        }
        for (i in 0 until segments) {
            val a = i * 2
            b.quadAuto(a, a + 2, a + 3, a + 1)
        }
        for ((z, nz) in listOf(hz to 1f, -hz to -1f)) {
            val c = b.vertex(0f, 0f, z, 0f, 0f, nz, 0.5f, 0.5f)
            val first = b.vertexCount
            for (i in 0..segments) {
                val a = TAU * i / segments
                b.vertex(cos(a) * radius, sin(a) * radius, z, 0f, 0f, nz, 0.5f + 0.5f * cos(a), 0.5f + 0.5f * sin(a))
            }
            for (i in 0 until segments) b.triAuto(c, first + i, first + i + 1)
        }
        return b.build()
    }

    /** Flat ring in the XY plane facing +Z; uv.x runs 0..1 from inner to outer edge. */
    fun annulus(inner: Float, outer: Float, segments: Int = 96): MeshData {
        val b = MeshBuilder()
        for (i in 0..segments) {
            val a = TAU * i / segments
            val c = cos(a); val s = sin(a)
            b.vertex(c * inner, s * inner, 0f, 0f, 0f, 1f, 0f, i.toFloat() / segments)
            b.vertex(c * outer, s * outer, 0f, 0f, 0f, 1f, 1f, i.toFloat() / segments)
        }
        for (i in 0 until segments) {
            val a = i * 2
            b.quadAuto(a, a + 2, a + 3, a + 1)
        }
        return b.build()
    }

    /** A tapered vertical ribbon along +Y (seaweed). Faces +Z; render double-sided. */
    fun ribbon(width: Float, height: Float, segments: Int = 12): MeshData {
        val b = MeshBuilder()
        for (i in 0..segments) {
            val t = i.toFloat() / segments
            val y = t * height
            val w = width * (1f - 0.75f * t) / 2
            b.vertex(-w, y, 0f, 0f, 0f, 1f, 0f, t)
            b.vertex(w, y, 0f, 0f, 0f, 1f, 1f, t)
        }
        for (i in 0 until segments) {
            val a = i * 2
            b.quadAuto(a, a + 1, a + 3, a + 2)
        }
        return b.build()
    }

    /**
     * A building block standing on z = 0 and rising to z = height (used for the top-down city).
     * Side UVs are in cm (u horizontal, v height) for the window shader; the roof gets uv (-1,-1).
     */
    fun building(w: Float, d: Float, height: Float): MeshData {
        val b = MeshBuilder()
        val hx = w / 2; val hy = d / 2
        // Sides: (normal x, normal y, start corner x, y, end corner x, y, width)
        val sides = arrayOf(
            floatArrayOf(0f, -1f, -hx, -hy, hx, -hy, w),
            floatArrayOf(1f, 0f, hx, -hy, hx, hy, d),
            floatArrayOf(0f, 1f, hx, hy, -hx, hy, w),
            floatArrayOf(-1f, 0f, -hx, hy, -hx, -hy, d),
        )
        for (s in sides) {
            val a = b.vertex(s[2], s[3], 0f, s[0], s[1], 0f, 0f, 0f)
            val c = b.vertex(s[4], s[5], 0f, s[0], s[1], 0f, s[6], 0f)
            val e = b.vertex(s[4], s[5], height, s[0], s[1], 0f, s[6], height)
            val f = b.vertex(s[2], s[3], height, s[0], s[1], 0f, 0f, height)
            b.quadAuto(a, c, e, f)
        }
        val r0 = b.vertex(-hx, -hy, height, 0f, 0f, 1f, -1f, -1f)
        val r1 = b.vertex(hx, -hy, height, 0f, 0f, 1f, -1f, -1f)
        val r2 = b.vertex(hx, hy, height, 0f, 0f, 1f, -1f, -1f)
        val r3 = b.vertex(-hx, hy, height, 0f, 0f, 1f, -1f, -1f)
        b.quadAuto(r0, r1, r2, r3)
        return b.build()
    }

    /** Low-poly flat-shaded rock: a displaced, subdivided icosahedron. */
    fun rock(radius: Float, seed: Int, roughness: Float = 0.35f, stretch: Vec3 = Vec3(1f, 1f, 1f)): MeshData {
        val rnd = Random(seed)
        val t = 1.618034f
        val verts = arrayListOf(
            Vec3(-1f, t, 0f), Vec3(1f, t, 0f), Vec3(-1f, -t, 0f), Vec3(1f, -t, 0f),
            Vec3(0f, -1f, t), Vec3(0f, 1f, t), Vec3(0f, -1f, -t), Vec3(0f, 1f, -t),
            Vec3(t, 0f, -1f), Vec3(t, 0f, 1f), Vec3(-t, 0f, -1f), Vec3(-t, 0f, 1f),
        ).map { it.normalized() }.toMutableList()
        var faces = listOf(
            intArrayOf(0, 11, 5), intArrayOf(0, 5, 1), intArrayOf(0, 1, 7), intArrayOf(0, 7, 10), intArrayOf(0, 10, 11),
            intArrayOf(1, 5, 9), intArrayOf(5, 11, 4), intArrayOf(11, 10, 2), intArrayOf(10, 7, 6), intArrayOf(7, 1, 8),
            intArrayOf(3, 9, 4), intArrayOf(3, 4, 2), intArrayOf(3, 2, 6), intArrayOf(3, 6, 8), intArrayOf(3, 8, 9),
            intArrayOf(4, 9, 5), intArrayOf(2, 4, 11), intArrayOf(6, 2, 10), intArrayOf(8, 6, 7), intArrayOf(9, 8, 1),
        )
        // One subdivision step with a midpoint cache.
        val cache = HashMap<Long, Int>()
        fun mid(a: Int, b: Int): Int {
            val key = if (a < b) a.toLong() * 100000 + b else b.toLong() * 100000 + a
            return cache.getOrPut(key) {
                verts.add(((verts[a] + verts[b]) * 0.5f).normalized())
                verts.size - 1
            }
        }
        val sub = ArrayList<IntArray>()
        for (f in faces) {
            val ab = mid(f[0], f[1]); val bc = mid(f[1], f[2]); val ca = mid(f[2], f[0])
            sub += intArrayOf(f[0], ab, ca); sub += intArrayOf(f[1], bc, ab)
            sub += intArrayOf(f[2], ca, bc); sub += intArrayOf(ab, bc, ca)
        }
        faces = sub
        val displaced = verts.map {
            val k = radius * (1f + roughness * (rnd.nextFloat() - 0.5f))
            Vec3(it.x * k * stretch.x, it.y * k * stretch.y, it.z * k * stretch.z)
        }
        // Flat shading: unshared vertices per face.
        val b = MeshBuilder()
        for (f in faces) {
            val p0 = displaced[f[0]]; val p1 = displaced[f[1]]; val p2 = displaced[f[2]]
            var n = (p1 - p0).cross(p2 - p0).normalized()
            val centroid = (p0 + p1 + p2) * (1f / 3f)
            if (n.dot(centroid) < 0f) n = -n
            val shade = 0.85f + 0.15f * rnd.nextFloat()
            val i0 = b.vertex(p0.x, p0.y, p0.z, n.x, n.y, n.z, 0f, 0f, shade, shade, shade)
            val i1 = b.vertex(p1.x, p1.y, p1.z, n.x, n.y, n.z, 1f, 0f, shade, shade, shade)
            val i2 = b.vertex(p2.x, p2.y, p2.z, n.x, n.y, n.z, 0f, 1f, shade, shade, shade)
            b.triAuto(i0, i1, i2)
        }
        return b.build()
    }

    /** A cartoon fish pointing along +Z, length [len]. Uses vertex colors. */
    fun fish(len: Float, body: FloatArray, fin: FloatArray): MeshData {
        val parts = ArrayList<MeshData>()
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.scaleM(m, 0, 0.26f * len, 0.36f * len, 0.5f * len)
        parts += sphere(1f, 18, 12).transformed(m).colored(body[0], body[1], body[2])

        val b = MeshBuilder()
        fun fin2(p0: Vec3, p1: Vec3, p2: Vec3) {
            // Double-sided fin: two triangles with opposite normals.
            for (s in listOf(1f, -1f)) {
                val a = b.vertex(p0.x, p0.y, p0.z, s, 0f, 0f, 0f, 0f, fin[0], fin[1], fin[2])
                val c = b.vertex(p1.x, p1.y, p1.z, s, 0f, 0f, 1f, 0f, fin[0], fin[1], fin[2])
                val d = b.vertex(p2.x, p2.y, p2.z, s, 0f, 0f, 0f, 1f, fin[0], fin[1], fin[2])
                b.triAuto(a, c, d)
            }
        }
        // Tail fin
        fin2(Vec3(0f, 0f, -0.38f * len), Vec3(0f, 0.32f * len, -0.9f * len), Vec3(0f, -0.32f * len, -0.9f * len))
        // Dorsal fin
        fin2(Vec3(0f, 0.3f * len, 0.12f * len), Vec3(0f, 0.55f * len, -0.18f * len), Vec3(0f, 0.3f * len, -0.25f * len))
        parts += b.build()

        // Eyes
        for (sx in listOf(-1f, 1f)) {
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, sx * 0.2f * len, 0.08f * len, 0.3f * len)
            parts += sphere(0.065f * len, 8, 6).transformed(m).colored(0.02f, 0.02f, 0.05f)
        }
        return MeshData.merge(parts)
    }

    /** Axis-aligned box spanning the two corners (world units), with box() face UVs. */
    fun boxAt(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float): MeshData =
        box(x1 - x0, y1 - y0, z1 - z0).translated((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2)

    /**
     * Open cone pointing down -Y from an apex at the origin (light shafts). uv.y runs 0 at the
     * apex to 1 at the base, uv.x around the circumference.
     */
    fun cone(baseRadius: Float, height: Float, segments: Int = 24, apexRadius: Float = 0.5f): MeshData {
        val b = MeshBuilder()
        val slope = (baseRadius - apexRadius) / height
        for (i in 0..segments) {
            val a = i.toFloat() / segments * TAU
            val c = cos(a); val s = sin(a)
            val n = Vec3(c, slope, s).normalized()
            b.vertex(c * apexRadius, 0f, s * apexRadius, n.x, n.y, n.z, i.toFloat() / segments, 0f)
            b.vertex(c * baseRadius, -height, s * baseRadius, n.x, n.y, n.z, i.toFloat() / segments, 1f)
        }
        for (i in 0 until segments) {
            val k = i * 2
            b.quadAuto(k, k + 1, k + 3, k + 2)
        }
        return b.build()
    }

    /**
     * Extrudes a 2D cross-section (x, y pairs, in order) along -Z from [z0] to [z1] with
     * [segments] rings. Normals point toward the inside of a counter-clockwise profile.
     * uv = (z, distance along the profile) in cm, so courses of stone run along the extrusion.
     */
    fun extrude(profile: FloatArray, z0: Float, z1: Float, segments: Int): MeshData {
        val b = MeshBuilder()
        val n = profile.size / 2
        val dist = FloatArray(n)
        for (i in 1 until n) {
            val dx = profile[i * 2] - profile[i * 2 - 2]; val dy = profile[i * 2 + 1] - profile[i * 2 - 1]
            dist[i] = dist[i - 1] + kotlin.math.sqrt(dx * dx + dy * dy)
        }
        for (r in 0..segments) {
            val z = z0 + (z1 - z0) * r / segments
            for (i in 0 until n) {
                // Smooth normal: perpendicular to the averaged edge direction, pointing inward.
                val ia = maxOf(i - 1, 0); val ib = minOf(i + 1, n - 1)
                val tx = profile[ib * 2] - profile[ia * 2]; val ty = profile[ib * 2 + 1] - profile[ia * 2 + 1]
                val nn = Vec3(-ty, tx, 0f).normalized()
                b.vertex(profile[i * 2], profile[i * 2 + 1], z, nn.x, nn.y, 0f, z, dist[i])
            }
        }
        for (r in 0 until segments) for (i in 0 until n - 1) {
            val a = r * n + i
            b.quadAuto(a, a + 1, a + n + 1, a + n)
        }
        return b.build()
    }
}
