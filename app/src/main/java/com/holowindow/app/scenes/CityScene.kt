package com.holowindow.app.scenes

import com.holowindow.app.engine.Geometry
import com.holowindow.app.engine.Material
import com.holowindow.app.engine.Node
import com.holowindow.app.engine.PointBatch
import com.holowindow.app.engine.Scene
import com.holowindow.app.engine.SceneContext
import com.holowindow.app.engine.Shaders
import com.holowindow.app.engine.Vec3
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * "Neon City": low-poly city blocks seen from straight above, as if the phone were a window in the
 * floor of a skyscraper. The ground lies deep behind the glass (-Z is "down"); buildings rise toward
 * the viewer and the tallest towers poke out of the screen. Car lights move along the streets.
 */
class CityScene(ctx: SceneContext) : Scene(ctx) {
    private class Car(val horizontal: Boolean, val line: Float, var pos: Float, val dir: Float, val speed: Float)
    private class Beacon(val x: Float, val y: Float, val z: Float, val phase: Float)

    private val rnd = Random(11)
    private val cars = ArrayList<Car>()
    private val beacons = ArrayList<Beacon>()
    private val buildings = ArrayList<Node>()
    private lateinit var lights: PointBatch
    private var groundZ = -45f
    private val period = 5.5f
    private val street = 1.4f
    private var extentX = 30f
    private var extentY = 40f

    override fun build() {
        val t = ctx.theme
        groundZ = -45f * ctx.depthScale
        val bg = floatArrayOf(0.02f + t.background[0], 0.015f + t.background[1], 0.05f + t.background[2])
        bg.copyInto(env.clearColor)
        bg.copyInto(env.fogColor)
        env.fogDensity = 0.011f / ctx.depthScale
        env.fogStart = 45f
        env.setAmbient(SceneKit.lin(floatArrayOf(0.22f, 0.2f, 0.32f)), SceneKit.lin(SceneKit.scale(floatArrayOf(0.22f, 0.2f, 0.32f), 0.6f)))
        env.setSun(floatArrayOf(0.35f, 0.55f, 1f), floatArrayOf(0.5f, 0.5f, 0.7f))
        env.setFill(floatArrayOf(-0.6f, -0.4f, 0.5f), SceneKit.lin(SceneKit.scale(t.secondary, 0.3f)))

        // Ground big enough to fill the window even with large head movements.
        val n = 7
        extentX = n * period
        extentY = (n + 2) * period
        val minX = 0.5f * period - street / 2 - extentX
        val minY = 0.5f * period - street / 2 - extentY
        val gw = 2 * extentX
        val gh = 2 * extentY
        val ground = Geometry.quad(minX + gw / 2, minY + gh / 2, groundZ, Vec3(1f, 0f, 0f), Vec3(0f, 1f, 0f), gw, gh)
        root.add(
            Node(
                mesh(ground),
                Material(
                    mode = Shaders.Mode.STREETS, color = floatArrayOf(0.16f, 0.15f, 0.22f, 1f),
                    color2 = t.accent, params = floatArrayOf(period, street, 0f, 0f), specular = 0.1f,
                ),
            )
        )

        // Buildings: blocks are centered on multiples of the street period.
        val maxH = -groundZ
        val bx = (w * 1.6f / period).toInt() + 2
        val by = (h * 1.6f / period).toInt() + 2
        val lot = period - street
        val windowColors = listOf(t.primary, t.accent, t.secondary)
        for (i in -bx..bx) for (j in -by..by) {
            val cx = i * period
            val cy = j * period
            val split = rnd.nextInt(3)
            val parts = when (split) {
                0 -> listOf(floatArrayOf(0f, 0f, lot * 0.86f, lot * 0.86f))
                1 -> listOf(floatArrayOf(-lot * 0.24f, 0f, lot * 0.42f, lot * 0.86f), floatArrayOf(lot * 0.24f, 0f, lot * 0.42f, lot * 0.86f))
                else -> listOf(
                    floatArrayOf(-lot * 0.24f, -lot * 0.24f, lot * 0.4f, lot * 0.4f), floatArrayOf(lot * 0.24f, -lot * 0.24f, lot * 0.4f, lot * 0.4f),
                    floatArrayOf(-lot * 0.24f, lot * 0.24f, lot * 0.4f, lot * 0.4f), floatArrayOf(lot * 0.24f, lot * 0.24f, lot * 0.4f, lot * 0.4f),
                )
            }
            val nearCenter = abs(cx) < w * 0.6f && abs(cy) < h * 0.45f
            for (p in parts) {
                if (rnd.nextFloat() < 0.08f) continue // a few empty lots / plazas
                var height = maxH * (0.12f + 0.5f * rnd.nextFloat() * rnd.nextFloat())
                if (rnd.nextFloat() < 0.12f) height = maxH * (0.6f + 0.3f * rnd.nextFloat())
                // A couple of towers reach out of the screen near the center.
                if (nearCenter && rnd.nextFloat() < 0.28f) height = maxH + 2f + rnd.nextFloat() * 4f
                val bw = p[2] * (0.85f + 0.15f * rnd.nextFloat())
                val bd = p[3] * (0.85f + 0.15f * rnd.nextFloat())
                val shade = 0.12f + rnd.nextFloat() * 0.12f
                val node = Node(
                    mesh(Geometry.building(bw, bd, height)),
                    Material(
                        mode = Shaders.Mode.WINDOWS,
                        color = floatArrayOf(shade, shade * 0.95f, shade * 1.3f, 1f),
                        color2 = windowColors[rnd.nextInt(windowColors.size)],
                        emissive = SceneKit.scale(t.primary, 0.05f),
                        params = floatArrayOf(0.7f, 0.95f, 1.1f, rnd.nextFloat() * 100f),
                        specular = 0.2f,
                    ),
                ).setPos(cx + p[0], cy + p[1], groundZ)
                node.bounceAxis = 2
                node.bounceStrength = 0.25f
                node.pickRadius = maxOf(bw, bd) * 0.75f
                node.pickOffset = Vec3(0f, 0f, height * 0.85f)
                root.add(node)
                buildings += node
                if (height > maxH * 0.45f && rnd.nextFloat() < 0.6f) {
                    beacons += Beacon(node.x, node.y, groundZ + height + 0.15f, rnd.nextFloat() * 6f)
                }
            }
        }

        // Cars driving on both sides of each street.
        for (k in 0 until 90) {
            val horizontal = rnd.nextBoolean()
            val lineIdx = rnd.nextInt(-n, n)
            val center = (lineIdx + 0.5f) * period
            val dir = if (rnd.nextBoolean()) 1f else -1f
            val lane = center + dir * street * 0.22f * (if (horizontal) -1f else 1f)
            val range = if (horizontal) extentX else extentY
            cars += Car(horizontal, lane, (rnd.nextFloat() * 2f - 1f) * range, dir, 3f + rnd.nextFloat() * 5f)
        }
        lights = batch(cars.size * 3 + beacons.size + 8, PointBatch.STYLE_GLOW)
        particles.gravity = Vec3(0f, 0f, -12f)
    }

    override fun update(dt: Float, time: Float, eye: Vec3) {
        lights.clear()
        val z = groundZ + 0.2f
        for (c in cars) {
            c.pos += c.dir * c.speed * dt
            val range = if (c.horizontal) extentX else extentY
            if (c.pos > range) c.pos -= 2 * range
            if (c.pos < -range) c.pos += 2 * range
            val x = if (c.horizontal) c.pos else c.line
            val y = if (c.horizontal) c.line else c.pos
            val fx = if (c.horizontal) c.dir else 0f
            val fy = if (c.horizontal) 0f else c.dir
            // Headlight glow ahead, warm headlights and red tail lights.
            lights.add(x + fx * 0.55f, y + fy * 0.55f, z, 1f, 0.95f, 0.75f, 0.9f, 0.45f)
            lights.add(x + fx * 1.1f, y + fy * 1.1f, z - 0.1f, 1f, 0.9f, 0.6f, 0.25f, 1.1f)
            lights.add(x - fx * 0.55f, y - fy * 0.55f, z, 1f, 0.1f, 0.1f, 0.9f, 0.35f)
        }
        for (b in beacons) {
            val blink = if (sin(time * 2.5f + b.phase) > 0.6f) 1f else 0.15f
            lights.add(b.x, b.y, b.z, 1f, 0.15f, 0.2f, blink, 0.5f)
        }
    }

    override fun onTap(hit: Node?, origin: Vec3, dir: Vec3, time: Float) {
        if (hit == null || hit !in buildings) return
        hit.startBounce()
        val top = hit.pickCenter()
        particles.burst(top, ctx.theme.accent, 40, 8f, particleSize = 0.3f, lifeTime = 0.9f)
    }

    @Suppress("unused")
    private fun snap(v: Float) = floor(v / period) * period
}
