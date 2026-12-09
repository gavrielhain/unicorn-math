package com.holowindow.app.scenes

import com.holowindow.app.engine.Blend
import com.holowindow.app.engine.Geometry
import com.holowindow.app.engine.Material
import com.holowindow.app.engine.Mesh
import com.holowindow.app.engine.Node
import com.holowindow.app.engine.PointBatch
import com.holowindow.app.engine.Scene
import com.holowindow.app.engine.SceneContext
import com.holowindow.app.engine.Shaders
import com.holowindow.app.engine.Vec3
import kotlin.math.sin
import kotlin.random.Random

/** "Space": deep starfield, a ringed planet, drifting asteroids and one asteroid right in front of the glass. */
class SpaceScene(ctx: SceneContext) : Scene(ctx) {
    private class Rock(val node: Node, var vx: Float, var vy: Float, var vz: Float, val spin: Vec3)

    private val rnd = Random(42)
    private val rocks = ArrayList<Rock>()
    private lateinit var hero: Node
    private lateinit var planet: Node
    private lateinit var stars: PointBatch
    private lateinit var nebula: PointBatch
    private val starCount = 2400
    private val sx = FloatArray(starCount); private val sy = FloatArray(starCount); private val sz = FloatArray(starCount)
    private val sc = Array(starCount) { FloatArray(3) }
    private val sTw = FloatArray(starCount)
    private val far = 2600f
    private val ds get() = ctx.depthScale

    override fun build() {
        env.clearColor.fill(0f)
        env.fogDensity = 0f
        env.setAmbient(SceneKit.lin(floatArrayOf(0.06f, 0.06f, 0.09f)), SceneKit.lin(SceneKit.scale(floatArrayOf(0.06f, 0.06f, 0.09f), 0.6f)))
        env.setSun(floatArrayOf(-0.8f, 0.45f, 0.55f), floatArrayOf(1.25f, 1.18f, 1.05f))
        env.setFill(floatArrayOf(0.6f, -0.4f, 0.3f), SceneKit.lin(SceneKit.scale(ctx.theme.primary, 0.12f)))
        env.vignette = 0.35f

        // Stars: distributed through the volume visible through the window (with margin for head motion).
        stars = batch(starCount, PointBatch.STYLE_STAR)
        for (i in 0 until starCount) respawnStar(i, initial = true)

        // Nebula clouds: huge, faint glows far away.
        nebula = batch(24, PointBatch.STYLE_GLOW)
        val t = ctx.theme
        for (i in 0 until 14) {
            val z = -far * (0.8f + 0.2f * rnd.nextFloat())
            val span = (40f - z) / 40f
            val c = if (i % 2 == 0) t.primary else t.secondary
            nebula.add(
                (rnd.nextFloat() - 0.5f) * w * span * 1.6f, (rnd.nextFloat() - 0.5f) * h * span * 1.4f, z,
                c[0], c[1], c[2], 0.07f + 0.05f * rnd.nextFloat(), 500f + rnd.nextFloat() * 700f,
            )
        }

        // Ringed gas giant.
        val pr = 20f * ds
        val pz = -200f * ds
        planet = Node(
            mesh(Geometry.sphere(pr, 48, 32)),
            Material(
                mode = Shaders.Mode.PLANET,
                color = floatArrayOf(0.85f, 0.55f, 0.32f, 1f),
                color2 = floatArrayOf(0.98f, 0.88f, 0.66f),
                params = floatArrayOf(7f / pr, 2.5f / pr, 0f, 0f),
                rim = floatArrayOf(0.25f, 0.45f, 1f, 3f),
                specular = 0.05f,
                fog = false,
            ),
        ).setPos(-w * 0.9f, h * 0.95f, pz)
        planet.rz = 18f
        root.add(planet)
        val ring = Node(
            mesh(Geometry.annulus(pr * 1.35f, pr * 2.3f)),
            Material(
                mode = Shaders.Mode.RING, color = floatArrayOf(0.95f, 0.85f, 0.7f, 1f),
                blend = Blend.ALPHA, doubleSided = true, depthWrite = false, fog = false,
            ),
        ).setPos(planet.x, planet.y, planet.z)
        ring.rx = 74f; ring.ry = 0f; ring.rz = 18f
        root.add(ring)

        // A small moon.
        val moon = Node(mesh(Geometry.sphere(2.6f * ds, 24, 16)), Material.lit(0.7f, 0.72f, 0.78f, 0.1f))
        moon.setPos(w * 0.6f, -h * 1.1f, -150f * ds)
        root.add(moon)

        // Drifting asteroids.
        val rockMeshes: List<Mesh> = (0 until 5).map { mesh(Geometry.rock(1f, 100 + it, 0.45f, Vec3(1f, 0.8f + 0.3f * it / 5f, 0.9f))) }
        for (i in 0 until 16) {
            val n = Node(rockMeshes[i % rockMeshes.size], rockMaterial())
            n.setScale(0.7f + rnd.nextFloat() * 2.6f)
            n.pickRadius = 1f
            placeRock(n, initial = true)
            root.add(n)
            rocks += Rock(
                n, (rnd.nextFloat() - 0.5f) * 2f, (rnd.nextFloat() - 0.5f) * 1.6f, 1f + rnd.nextFloat() * 3f,
                Vec3(rnd.nextFloat() * 30f - 15f, rnd.nextFloat() * 40f - 20f, rnd.nextFloat() * 20f - 10f),
            )
        }

        // The hero asteroid floating right in front of the glass.
        hero = Node(mesh(Geometry.rock(1f, 7, 0.5f)), rockMaterial().also { it.rim = floatArrayOf(0.2f, 0.25f, 0.4f, 2.5f) })
        hero.setScale(minOf(1.35f, w * 0.17f))
        hero.setPos(w * 0.1f, -h * 0.12f, 7f)
        hero.pickRadius = 1f
        root.add(hero)

        particles.gravity = Vec3.ZERO
        particles.drag = 0.4f
    }

    private fun rockMaterial() = Material(
        color = floatArrayOf(0.55f, 0.5f, 0.46f, 1f), specular = 0.08f, shininess = 12f,
        rim = floatArrayOf(0.08f, 0.1f, 0.18f, 3f),
    )

    private fun placeRock(n: Node, initial: Boolean) {
        val z = if (initial) -(15f + rnd.nextFloat() * 150f) * ds else -170f * ds
        val span = (40f - z) / 40f
        n.setPos((rnd.nextFloat() - 0.5f) * w * span * 1.1f, (rnd.nextFloat() - 0.5f) * h * span * 0.9f, z)
    }

    private fun respawnStar(i: Int, initial: Boolean) {
        val z = if (initial) -60f - (far - 60f) * rnd.nextFloat() else -far
        val span = (40f - z) / 40f + 0.5f
        sx[i] = (rnd.nextFloat() - 0.5f) * (w + 30f) * span
        sy[i] = (rnd.nextFloat() - 0.5f) * (h + 30f) * span
        sz[i] = z
        val k = rnd.nextFloat()
        val c = sc[i]
        when {
            k < 0.15f -> { c[0] = 0.7f; c[1] = 0.8f; c[2] = 1f }
            k < 0.25f -> { c[0] = 1f; c[1] = 0.85f; c[2] = 0.6f }
            else -> { c[0] = 1f; c[1] = 1f; c[2] = 1f }
        }
        sTw[i] = rnd.nextFloat() * 6.28f
    }

    override fun update(dt: Float, time: Float, eye: Vec3) {
        // Slow drift toward the viewer: a gentle warp feeling, and constant parallax cues.
        val px = ctx.pxPerCm
        stars.clear()
        for (i in 0 until starCount) {
            sz[i] += 9f * dt
            if (sz[i] > -50f) respawnStar(i, initial = false)
            val dist = 40f - sz[i]
            // Size chosen so stars are ~1.5-3.5 px regardless of depth.
            val pixels = 1.6f + 2.2f * ((i * 7919) % 100) / 100f
            val size = pixels * dist / (40f * px)
            val tw = 0.75f + 0.25f * sin(time * 3f + sTw[i])
            val fadeIn = ((far - (-sz[i])) / 300f).coerceIn(0f, 1f)
            val c = sc[i]
            stars.add(sx[i], sy[i], sz[i], c[0], c[1], c[2], tw * fadeIn, size)
        }

        planet.ry += dt * 3f
        for (r in rocks) {
            val n = r.node
            n.x += r.vx * dt; n.y += r.vy * dt; n.z += r.vz * dt
            n.rx += r.spin.x * dt; n.ry += r.spin.y * dt; n.rz += r.spin.z * dt
            val span = (40f - n.z) / 40f
            if (n.z > -12f * ds || kotlin.math.abs(n.x) > w * span || kotlin.math.abs(n.y) > h * span) placeRock(n, initial = false)
        }
        hero.rx += dt * 9f
        hero.ry += dt * 14f
        hero.y = -h * 0.12f + sin(time * 0.7f) * 0.35f
        hero.x = w * 0.1f + sin(time * 0.45f) * 0.3f
    }

    override fun onTap(hit: Node?, origin: Vec3, dir: Vec3, time: Float) {
        if (hit == null) return
        if (hit === hero || rocks.any { it.node === hit }) {
            explode(hit, floatArrayOf(1f, 0.6f, 0.25f), count = 110, speed = if (hit === hero) 10f else 22f, respawnDelay = 1.6f)
        }
    }
}
