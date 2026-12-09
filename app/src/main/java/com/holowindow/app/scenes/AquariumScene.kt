package com.holowindow.app.scenes

import com.holowindow.app.engine.Geometry
import com.holowindow.app.engine.Material
import com.holowindow.app.engine.Mesh
import com.holowindow.app.engine.Node
import com.holowindow.app.engine.PointBatch
import com.holowindow.app.engine.Scene
import com.holowindow.app.engine.SceneContext
import com.holowindow.app.engine.Shaders
import com.holowindow.app.engine.Vec3
import com.holowindow.app.engine.damp
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** "Aquarium": boids-flocking fish, swaying seaweed, rising bubbles and animated caustics on the sand. */
class AquariumScene(ctx: SceneContext) : Scene(ctx) {
    private class Fish(val node: Node, val len: Float, val speed: Float) {
        var px = 0f; var py = 0f; var pz = 0f
        var vx = 0f; var vy = 0f; var vz = 0f
        var yaw = 0f; var pitch = 0f
    }

    private val rnd = Random(3)
    private val fish = ArrayList<Fish>()
    private lateinit var bubbles: PointBatch
    private val bubbleCount = 80
    private val bx = FloatArray(bubbleCount); private val by = FloatArray(bubbleCount); private val bz = FloatArray(bubbleCount)
    private val bs = FloatArray(bubbleCount); private val bv = FloatArray(bubbleCount); private val bp = FloatArray(bubbleCount)
    private var d = 32f
    private var minX = 0f; private var maxX = 0f; private var minY = 0f; private var maxY = 0f
    private var minZ = 0f; private val maxZ = 5f

    override fun build() {
        d = 32f * ctx.depthScale
        val water = floatArrayOf(0.0f, 0.075f, 0.12f)
        water.copyInto(env.clearColor)
        water.copyInto(env.fogColor)
        env.fogDensity = 0.03f / ctx.depthScale
        env.fogStart = 38f
        env.setAmbient(SceneKit.lin(floatArrayOf(0.25f, 0.36f, 0.42f)), SceneKit.lin(SceneKit.scale(floatArrayOf(0.25f, 0.36f, 0.42f), 0.6f)))
        env.setSun(floatArrayOf(0.15f, 1f, 0.35f), floatArrayOf(0.75f, 0.92f, 1f))
        env.setFill(floatArrayOf(-0.3f, -0.2f, 1f), SceneKit.lin(floatArrayOf(0.06f, 0.14f, 0.18f)))
        env.vignette = 0.6f

        minX = -w / 2 + 0.8f; maxX = w / 2 - 0.8f
        minY = -h / 2 + 1.2f; maxY = h / 2 - 1.2f
        minZ = -d + 2.5f

        val room = SceneKit.room(w, h, d)
        val wallMat = Material(color = floatArrayOf(0.05f, 0.2f, 0.28f, 1f), specular = 0.05f)
        root.add(Node(mesh(room.back), Material(mode = Shaders.Mode.CAUSTIC, color = floatArrayOf(0.06f, 0.22f, 0.3f, 1f), color2 = floatArrayOf(0.2f, 0.45f, 0.55f), params = floatArrayOf(0.25f, 0.6f, 0f, 0f), specular = 0.05f)).shell())
        root.add(Node(mesh(room.left), wallMat).shell())
        root.add(Node(mesh(room.right), wallMat).shell())
        // Water surface glimmering above.
        root.add(Node(mesh(room.ceiling), Material(mode = Shaders.Mode.CAUSTIC, color = floatArrayOf(0.1f, 0.35f, 0.45f, 1f), color2 = floatArrayOf(0.6f, 0.9f, 1f), params = floatArrayOf(0.7f, 1.2f, 0f, 0f), specular = 0.6f)).shell())
        // Sandy floor with animated caustics.
        root.add(Node(mesh(room.floor), Material(mode = Shaders.Mode.CAUSTIC, color = floatArrayOf(0.78f, 0.68f, 0.48f, 1f), color2 = floatArrayOf(0.55f, 0.85f, 1f), params = floatArrayOf(0.6f, 1f, 0f, 0f), specular = 0.05f)).shell())

        // Rocks half-buried in the sand.
        for (i in 0 until 6) {
            val r = 0.6f + rnd.nextFloat() * 1.3f
            val n = Node(mesh(Geometry.rock(r, 300 + i, 0.5f, Vec3(1.3f, 0.7f, 1f))), Material.lit(0.42f, 0.4f, 0.38f, 0.05f))
            n.setPos(minX + rnd.nextFloat() * (maxX - minX), -h / 2 + r * 0.25f, -d + 2f + rnd.nextFloat() * (d - 6f))
            n.ry = rnd.nextFloat() * 360f
            root.add(n)
        }

        // Swaying seaweed.
        for (i in 0 until 11) {
            val height = h * (0.35f + rnd.nextFloat() * 0.45f)
            val ribbon = mesh(Geometry.ribbon(0.9f + rnd.nextFloat() * 0.6f, height, 14))
            val g = 0.45f + rnd.nextFloat() * 0.4f
            val m = Material(
                color = floatArrayOf(0.12f, g, 0.22f + rnd.nextFloat() * 0.15f, 1f),
                specular = 0.15f, doubleSided = true,
                waveMode = 1,
                wave = floatArrayOf(0.9f / (height * height) * 1.2f, 1.1f + rnd.nextFloat() * 0.6f, 0.35f, rnd.nextFloat() * 6f),
            )
            val n = Node(ribbon, m)
            n.setPos(-w / 2 + 0.5f + rnd.nextFloat() * (w - 1f), -h / 2, -d + 1.5f + rnd.nextFloat() * (d * 0.8f))
            n.ry = rnd.nextFloat() * 180f
            root.add(n)
        }

        // Fish.
        val palettes = listOf(
            floatArrayOf(1f, 0.5f, 0.1f) to floatArrayOf(1f, 0.95f, 0.9f),
            floatArrayOf(1f, 0.85f, 0.15f) to floatArrayOf(0.2f, 0.4f, 1f),
            floatArrayOf(0.2f, 0.6f, 1f) to floatArrayOf(1f, 0.9f, 0.2f),
            floatArrayOf(1f, 0.35f, 0.6f) to floatArrayOf(1f, 0.8f, 0.9f),
            floatArrayOf(0.3f, 1f, 0.8f) to floatArrayOf(0.1f, 0.5f, 0.6f),
        )
        val fishMeshes = HashMap<Int, Mesh>()
        for (i in 0 until 22) {
            val variant = i % palettes.size
            val big = i % 7 == 0
            val len = if (big) 2.6f else 1.3f + (i % 3) * 0.3f
            val key = variant * 10 + if (big) 9 else i % 3
            val m = fishMeshes.getOrPut(key) { mesh(Geometry.fish(len, palettes[variant].first, palettes[variant].second)) }
            val node = Node(m, Material(specular = 0.5f, shininess = 40f, waveMode = 2, wave = floatArrayOf(0.05f, 9f + rnd.nextFloat() * 3f, 1.6f / len, rnd.nextFloat() * 6f)))
            node.pickRadius = len * 0.55f
            node.bounceAxis = 0
            val f = Fish(node, len, if (big) 2.5f else 3.5f + rnd.nextFloat() * 2f)
            f.px = minX + rnd.nextFloat() * (maxX - minX)
            f.py = minY + rnd.nextFloat() * (maxY - minY)
            f.pz = minZ + rnd.nextFloat() * (maxZ - minZ)
            f.vx = rnd.nextFloat() - 0.5f; f.vy = (rnd.nextFloat() - 0.5f) * 0.3f; f.vz = rnd.nextFloat() - 0.5f
            fish += f
            root.add(node)
        }

        bubbles = batch(bubbleCount, PointBatch.STYLE_BUBBLE)
        for (i in 0 until bubbleCount) resetBubble(i, initial = true)
        particles.gravity = Vec3(0f, 7f, 0f)
        particles.drag = 2f
    }

    private fun resetBubble(i: Int, initial: Boolean) {
        // Two bubble streams plus random strays; some rise in front of the glass.
        val stream = i % 3
        when (stream) {
            0 -> { bx[i] = -w * 0.28f; bz[i] = -d * 0.7f }
            1 -> { bx[i] = w * 0.3f; bz[i] = -d * 0.35f }
            else -> { bx[i] = (rnd.nextFloat() - 0.5f) * w; bz[i] = -d + 2f + rnd.nextFloat() * (d + 3f) }
        }
        bx[i] += (rnd.nextFloat() - 0.5f) * 0.6f
        by[i] = if (initial) -h / 2 + rnd.nextFloat() * h else -h / 2 - rnd.nextFloat() * 2f
        bs[i] = 0.12f + rnd.nextFloat() * 0.35f
        bv[i] = 2f + rnd.nextFloat() * 3f
        bp[i] = rnd.nextFloat() * 6.28f
    }

    override fun update(dt: Float, time: Float, eye: Vec3) {
        updateBoids(dt)

        bubbles.clear()
        for (i in 0 until bubbleCount) {
            by[i] += bv[i] * dt
            if (by[i] > h / 2) resetBubble(i, initial = false)
            val wobble = sin(time * 3f + bp[i]) * 0.15f
            bubbles.add(bx[i] + wobble, by[i], bz[i], 0.75f, 0.92f, 1f, 0.8f, bs[i])
        }
    }

    private fun updateBoids(dt: Float) {
        val n = fish.size
        for (i in 0 until n) {
            val a = fish[i]
            var sepX = 0f; var sepY = 0f; var sepZ = 0f
            var aliX = 0f; var aliY = 0f; var aliZ = 0f
            var cohX = 0f; var cohY = 0f; var cohZ = 0f
            var count = 0
            for (j in 0 until n) {
                if (i == j) continue
                val b = fish[j]
                val dx = b.px - a.px; val dy = b.py - a.py; val dz = b.pz - a.pz
                val d2 = dx * dx + dy * dy + dz * dz
                if (d2 < 25f) {
                    count++
                    aliX += b.vx; aliY += b.vy; aliZ += b.vz
                    cohX += b.px; cohY += b.py; cohZ += b.pz
                    if (d2 < 2.5f) {
                        val inv = 1f / (d2 + 0.05f)
                        sepX -= dx * inv; sepY -= dy * inv; sepZ -= dz * inv
                    }
                }
            }
            var ax = sepX * 1.6f; var ay = sepY * 1.6f; var az = sepZ * 1.6f
            if (count > 0) {
                val c = 1f / count
                ax += (aliX * c - a.vx) * 0.8f + (cohX * c - a.px) * 0.35f
                ay += (aliY * c - a.vy) * 0.8f + (cohY * c - a.py) * 0.35f
                az += (aliZ * c - a.vz) * 0.8f + (cohZ * c - a.pz) * 0.35f
            }
            // Soft walls.
            val k = 6f
            if (a.px < minX) ax += (minX - a.px) * k
            if (a.px > maxX) ax -= (a.px - maxX) * k
            if (a.py < minY) ay += (minY - a.py) * k
            if (a.py > maxY) ay -= (a.py - maxY) * k
            if (a.pz < minZ) az += (minZ - a.pz) * k
            if (a.pz > maxZ) az -= (a.pz - maxZ) * k
            // Fish prefer swimming level.
            ay -= a.vy * 0.6f

            a.vx += ax * dt; a.vy += ay * dt; a.vz += az * dt
            val sp = sqrt(a.vx * a.vx + a.vy * a.vy + a.vz * a.vz).coerceAtLeast(0.001f)
            val target = sp.coerceIn(a.speed * 0.6f, a.speed * 2.2f)
            // Relax back toward cruising speed after a scare.
            val newSp = target + (a.speed - target) * damp(0.8f, dt)
            a.vx *= newSp / sp; a.vy *= newSp / sp; a.vz *= newSp / sp
            a.px += a.vx * dt; a.py += a.vy * dt; a.pz += a.vz * dt

            // Orientation: +Z of the fish mesh points along the velocity.
            val hor = sqrt(a.vx * a.vx + a.vz * a.vz)
            val yaw = Math.toDegrees(atan2(a.vx, a.vz).toDouble()).toFloat()
            val pitch = Math.toDegrees(-asin((a.vy / newSp).coerceIn(-0.8f, 0.8f)).toDouble()).toFloat()
            var dy = yaw - a.yaw
            while (dy > 180f) dy -= 360f
            while (dy < -180f) dy += 360f
            if (hor > 0.01f) a.yaw += dy * damp(5f, dt)
            a.pitch += (pitch - a.pitch) * damp(5f, dt)
            a.node.setPos(a.px, a.py, a.pz)
            a.node.ry = a.yaw
            a.node.rx = a.pitch
        }
    }

    override fun onTap(hit: Node?, origin: Vec3, dir: Vec3, time: Float) {
        val center: Vec3
        val tapped = fish.firstOrNull { it.node === hit }
        if (tapped != null) {
            tapped.node.startBounce()
            center = Vec3(tapped.px, tapped.py, tapped.pz)
        } else {
            // Tap on water: burst of bubbles where the ray meets a plane 6 cm behind the glass.
            val t = (-6f - origin.z) / dir.z
            center = origin + dir * t
            particles.burst(center, floatArrayOf(0.7f, 0.9f, 1f), 35, 6f, particleSize = 0.3f, lifeTime = 1.6f)
        }
        // Scatter nearby fish away from the disturbance.
        for (f in fish) {
            val dx = f.px - center.x; val dy = f.py - center.y; val dz = f.pz - center.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist < 7f) {
                val push = (7f - dist) * 2.2f / (dist + 0.3f)
                f.vx += dx * push; f.vy += dy * push * 0.5f; f.vz += dz * push
            }
        }
        if (tapped != null) {
            tapped.vx *= 2f; tapped.vz *= 2f
            particles.burst(center, floatArrayOf(0.7f, 0.9f, 1f), 18, 4f, particleSize = 0.22f, lifeTime = 1.2f)
        }
    }
}
