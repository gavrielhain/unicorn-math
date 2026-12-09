package com.holowindow.app.scenes

import android.opengl.Matrix
import com.holowindow.app.engine.Geometry
import com.holowindow.app.engine.Material
import com.holowindow.app.engine.Node
import com.holowindow.app.engine.PointBatch
import com.holowindow.app.engine.Scene
import com.holowindow.app.engine.SceneContext
import com.holowindow.app.engine.Shaders
import com.holowindow.app.engine.Vec3
import com.holowindow.app.engine.clamp
import com.holowindow.app.engine.damp
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** "Watcher": a cute round creature whose head and eyes follow the viewer's head. */
class WatcherScene(ctx: SceneContext) : Scene(ctx) {
    private class Eye(val group: Node, val pupil: Node, val radius: Float)

    private lateinit var body: Node     // root of the creature (position, hops)
    private lateinit var head: Node     // rotates to look at the viewer
    private lateinit var mouth: Node
    private lateinit var shadow: Node
    private lateinit var antennaTip: Node
    private val eyes = ArrayList<Eye>()
    private lateinit var glow: PointBatch
    private lateinit var dustBatch: PointBatch
    private lateinit var dust: SceneKit.Dust
    private var radius = 2.6f
    private var baseY = 0f
    private var yaw = 0f
    private var pitch = 0f
    private var jumpT = -1f
    private var blinkTimer = 2.5f
    private var blinkT = -1f
    private var lookAt: Vec3? = null
    private var lookTimer = 0f
    private var surprise = 0f
    private val inv = FloatArray(16)
    private val tmp4 = FloatArray(4)
    private val out4 = FloatArray(4)

    override fun build() {
        val t = ctx.theme
        val d = 26f * ctx.depthScale
        val bg = floatArrayOf(0.05f + t.background[0], 0.04f + t.background[1], 0.08f + t.background[2])
        bg.copyInto(env.clearColor)
        bg.copyInto(env.fogColor)
        env.fogDensity = 0.015f / ctx.depthScale
        env.fogStart = 45f
        env.setAmbient(SceneKit.lin(floatArrayOf(0.36f, 0.34f, 0.42f)), SceneKit.lin(SceneKit.scale(floatArrayOf(0.36f, 0.34f, 0.42f), 0.6f)))
        env.shadowCenter = com.holowindow.app.engine.Vec3(0f, 0f, -d / 2f)
        env.shadowRadius = kotlin.math.sqrt(w * w + h * h + d * d) / 2f + 3f
        env.setSun(floatArrayOf(0.4f, 0.8f, 1f), floatArrayOf(0.85f, 0.82f, 0.78f))
        env.setFill(floatArrayOf(-0.8f, 0.2f, 0.4f), SceneKit.lin(SceneKit.scale(t.primary, 0.35f)))

        val room = SceneKit.room(w, h, d)
        val cell = w / 3f
        fun wall(c: Float) = Material(
            mode = Shaders.Mode.GRID,
            color = floatArrayOf(0.16f * c + bg[0], 0.14f * c + bg[1], 0.22f * c + bg[2], 1f),
            color2 = SceneKit.scale(t.primary, 0.45f),
            params = floatArrayOf(cell, 0.025f, 10f, 0f), specular = 0.05f,
        )
        root.add(Node(mesh(room.back), wall(1f)).shell())
        root.add(Node(mesh(room.left), wall(0.8f)).shell())
        root.add(Node(mesh(room.right), wall(0.8f)).shell())
        root.add(Node(mesh(room.ceiling), wall(0.5f)).shell())
        root.add(Node(mesh(room.floor), wall(1.3f)).shell())

        radius = minOf(w * 0.3f, 2.6f)
        val r = radius
        val floorY = -h / 2
        baseY = floorY + r * 1.05f + 0.25f
        val bodyColor = SceneKit.mix(t.primary, floatArrayOf(1f, 1f, 1f), 0.45f)
        val sphere = mesh(Geometry.sphere(1f, 40, 28))

        body = Node().setPos(0f, baseY, -10f * ctx.depthScale)
        body.pickRadius = r * 1.1f
        root.add(body)

        // Feet stay with the body; everything else turns with the head.
        for (sx in listOf(-1f, 1f)) {
            val foot = Node(sphere, Material.lit(bodyColor[0] * 0.7f, bodyColor[1] * 0.7f, bodyColor[2] * 0.75f, 0.2f))
            foot.setPos(sx * r * 0.45f, -r * 0.92f, r * 0.25f)
            foot.sx = r * 0.32f; foot.sy = r * 0.16f; foot.sz = r * 0.4f
            body.add(foot)
        }
        head = body.add(Node())
        val fluff = Node(sphere, Material(
            color = floatArrayOf(bodyColor[0], bodyColor[1], bodyColor[2], 1f),
            specular = 0.25f, shininess = 16f,
            rim = floatArrayOf(0.9f, 0.9f, 1f, 2.2f).also { val k = 0.45f; it[0] *= k; it[1] *= k; it[2] *= k },
        ))
        fluff.setScale(r)
        head.add(fluff)

        // Eyes: white eyeball, pupil (flattened sphere oriented toward the viewer) and a highlight.
        for (sx in listOf(-1f, 1f)) {
            val er = r * 0.3f
            val group = Node().setPos(sx * r * 0.36f, r * 0.22f, r * 0.8f)
            val white = Node(sphere, Material.lit(0.97f, 0.97f, 1f, 0.8f, 60f)).setScale(er)
            group.add(white)
            val pupil = Node(sphere, Material.lit(0.03f, 0.03f, 0.06f, 0.9f, 80f))
            val highlight = Node(sphere, Material(mode = Shaders.Mode.UNLIT, color = floatArrayOf(1f, 1f, 1f, 1f)))
            highlight.setPos(-0.35f, 0.4f, 0.75f).setScale(0.28f)
            pupil.add(highlight)
            group.add(pupil)
            head.add(group)
            eyes += Eye(group, pupil, er)
        }
        // Rosy cheeks.
        for (sx in listOf(-1f, 1f)) {
            val cheek = Node(sphere, Material(color = floatArrayOf(1f, 0.45f, 0.6f, 1f), emissive = floatArrayOf(0.35f, 0.08f, 0.15f), specular = 0f))
            cheek.setPos(sx * r * 0.62f, -r * 0.12f, r * 0.72f)
            cheek.sx = r * 0.16f; cheek.sy = r * 0.09f; cheek.sz = r * 0.06f
            cheek.ry = sx * 38f
            head.add(cheek)
        }
        mouth = Node(sphere, Material.lit(0.25f, 0.05f, 0.1f, 0.3f))
        mouth.setPos(0f, -r * 0.3f, r * 0.94f)
        mouth.sx = r * 0.13f; mouth.sy = r * 0.07f; mouth.sz = r * 0.05f
        head.add(mouth)

        // Antenna with a glowing tip.
        val antenna = Node(mesh(Geometry.cylinder(0.05f, r * 0.55f, 8)), Material.lit(0.8f, 0.8f, 0.85f))
        antenna.setPos(0f, r * 0.95f, 0f)
        antenna.rz = -12f
        head.add(antenna)
        antennaTip = Node(sphere, Material(mode = Shaders.Mode.UNLIT, color = floatArrayOf(t.accent[0], t.accent[1], t.accent[2], 1f), emissive = SceneKit.scale(t.accent, 0.3f)))
        antennaTip.setPos(0f, r * 0.55f, 0f).setScale(0.22f)
        antenna.add(antennaTip)

        shadow = Node(mesh(SceneKit.floorBlob(1f)), Material.shadowBlob(0.6f))
        shadow.setPos(0f, floorY + 0.02f, body.z)
        shadow.setScale(r * 2.6f)
        root.add(shadow)

        glow = batch(4, PointBatch.STYLE_GLOW)
        dustBatch = batch(90, PointBatch.STYLE_GLOW)
        dust = SceneKit.Dust(90, -w / 2, w / 2, -h / 2, h / 2, -d, 4f, seed = 21)
        particles.gravity = Vec3(0f, 4f, 0f)
        particles.drag = 1.5f
    }

    override fun update(dt: Float, time: Float, eye: Vec3) {
        // What to look at: the viewer, or briefly the spot that was tapped.
        lookTimer -= dt
        val target = if (lookTimer > 0f) lookAt ?: eye else eye
        val hp = Vec3(body.x, body.y, body.z)
        val dir = target - hp
        val horiz = sqrt(dir.x * dir.x + dir.z * dir.z)
        val tYaw = clamp(Math.toDegrees(atan2(dir.x, dir.z).toDouble()).toFloat(), -42f, 42f)
        val tPitch = clamp(-Math.toDegrees(atan2(dir.y, horiz).toDouble()).toFloat(), -32f, 32f)
        yaw += (tYaw - yaw) * damp(7f, dt)
        pitch += (tPitch - pitch) * damp(7f, dt)
        head.ry = yaw
        head.rx = pitch
        head.rz = sin(time * 1.1f) * 3f

        // Getting close surprises it: eyes widen, mouth opens.
        val close = clamp((32f - eye.z) / 12f, 0f, 1f)
        surprise += (close - surprise) * damp(4f, dt)

        // Idle breathing bob, and a hop when tapped.
        var hop = 0f
        if (jumpT >= 0f) {
            jumpT += dt
            val tt = jumpT / 0.7f
            if (tt >= 1f) jumpT = -1f else hop = 4f * tt * (1f - tt) * radius * 1.3f
        }
        body.y = baseY + sin(time * 2.2f) * 0.1f + hop
        body.sy = 1f + sin(time * 2.2f + 0.5f) * 0.025f
        shadow.setScale(radius * 2.6f * (1f - hop / (radius * 4f)))
        shadow.material.color[3] = 0.6f * (1f - hop / (radius * 3f))

        // Blinking.
        blinkTimer -= dt
        if (blinkTimer <= 0f) { blinkT = 0f; blinkTimer = 2f + (time * 7.13f % 3f) }
        var lid = 1f
        if (blinkT >= 0f) {
            blinkT += dt
            lid = if (blinkT < 0.08f) 1f - blinkT / 0.08f * 0.92f else if (blinkT < 0.16f) 0.08f + (blinkT - 0.08f) / 0.08f * 0.92f else 1f
            if (blinkT >= 0.16f) blinkT = -1f
        }
        val eyeScale = 1f + 0.22f * surprise
        for (e in eyes) {
            e.group.sx = eyeScale; e.group.sz = eyeScale
            e.group.sy = eyeScale * max(lid, 0.08f)
            aimPupil(e, target)
        }
        mouth.sx = radius * (0.13f - 0.03f * surprise)
        mouth.sy = radius * (0.07f + 0.09f * surprise + if (jumpT >= 0f) 0.06f else 0f)

        glow.clear()
        val tip = antennaTip.worldPos()
        val a = ctx.theme.accent
        glow.add(tip.x, tip.y, tip.z, a[0], a[1], a[2], 0.55f + 0.25f * sin(time * 3f), 1.6f)
        dust.fill(dustBatch, time, ctx.theme.primary, 0.35f)
    }

    /** Points the pupil at [target]: computed in the eye group's local space (last frame's matrix). */
    private fun aimPupil(e: Eye, target: Vec3) {
        if (!Matrix.invertM(inv, 0, e.group.world, 0)) return
        tmp4[0] = target.x; tmp4[1] = target.y; tmp4[2] = target.z; tmp4[3] = 1f
        Matrix.multiplyMV(out4, 0, inv, 0, tmp4, 0)
        var dir = Vec3(out4[0], out4[1], out4[2]).normalized()
        // Keep pupils on the front of the eyeball.
        dir = Vec3(clamp(dir.x, -0.6f, 0.6f), clamp(dir.y, -0.55f, 0.55f), max(dir.z, 0.55f)).normalized()
        val pr = e.radius * 0.5f
        val p = dir * (e.radius * 0.95f)
        e.pupil.setPos(p.x, p.y, p.z)
        e.pupil.ry = Math.toDegrees(atan2(dir.x, dir.z).toDouble()).toFloat()
        e.pupil.rx = Math.toDegrees(-asin(dir.y.toDouble())).toFloat()
        e.pupil.sx = pr * (1f - 0.25f * surprise); e.pupil.sy = pr * (1f - 0.25f * surprise); e.pupil.sz = pr * 0.4f
    }

    override fun onTap(hit: Node?, origin: Vec3, dir: Vec3, time: Float) {
        if (hit === body) {
            if (jumpT < 0f) jumpT = 0f
            body.startBounce()
            val p = Vec3(body.x, body.y + radius, body.z + radius * 0.5f)
            particles.burst(p, floatArrayOf(1f, 0.4f, 0.7f), 40, 7f, particleSize = 0.45f, lifeTime = 1.4f)
            particles.burst(p, ctx.theme.accent, 20, 5f, particleSize = 0.3f, lifeTime = 1.1f)
        } else {
            // Look at where the user tapped for a moment.
            val t = (-4f - origin.z) / dir.z
            lookAt = origin + dir * t
            lookTimer = 1.5f
            particles.burst(lookAt!!, ctx.theme.primary, 14, 3f, particleSize = 0.25f, lifeTime = 0.8f)
        }
    }
}
