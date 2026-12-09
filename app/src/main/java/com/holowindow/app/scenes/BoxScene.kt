package com.holowindow.app.scenes

import com.holowindow.app.engine.Blend
import com.holowindow.app.engine.Geometry
import com.holowindow.app.engine.Material
import com.holowindow.app.engine.Node
import com.holowindow.app.engine.PointBatch
import com.holowindow.app.engine.Scene
import com.holowindow.app.engine.SceneContext
import com.holowindow.app.engine.Shaders
import com.holowindow.app.engine.Vec3
import kotlin.math.sin

/**
 * "The Box": the classic head-coupled-perspective demo. A deep neon-grid room behind the glass with
 * target discs on thin sticks at different depths; some of them float in front of the screen.
 */
class BoxScene(ctx: SceneContext) : Scene(ctx) {
    private class Target(val disc: Node, val color: FloatArray, val phase: Float)

    private val targets = ArrayList<Target>()
    private lateinit var dust: SceneKit.Dust
    private lateinit var dustBatch: PointBatch
    private lateinit var haloBatch: PointBatch

    override fun build() {
        val t = ctx.theme
        val d = 30f * ctx.depthScale
        val bg = t.background
        env.clearColor[0] = bg[0]; env.clearColor[1] = bg[1]; env.clearColor[2] = bg[2]
        bg.copyInto(env.fogColor)
        env.fogDensity = 0.016f / ctx.depthScale
        env.fogStart = 42f
        env.setAmbient(SceneKit.lin(floatArrayOf(0.28f, 0.28f, 0.34f)), SceneKit.lin(SceneKit.scale(floatArrayOf(0.28f, 0.28f, 0.34f), 0.6f)))
        env.shadowCenter = com.holowindow.app.engine.Vec3(0f, 0f, -d / 2f)
        env.shadowRadius = kotlin.math.sqrt(w * w + h * h + d * d) / 2f + 3f
        env.setSun(floatArrayOf(0.25f, 0.55f, 1f), floatArrayOf(0.85f, 0.85f, 0.9f))
        env.setFill(floatArrayOf(-0.5f, -0.3f, 0.6f), SceneKit.lin(SceneKit.scale(t.primary, 0.3f)))

        // Room with glowing grid walls.
        val room = SceneKit.room(w, h, d)
        val cell = w / 4f
        fun wall(alphaBoost: Float) = Material(
            mode = Shaders.Mode.GRID,
            color = floatArrayOf(0.05f + bg[0], 0.05f + bg[1], 0.08f + bg[2], 1f),
            color2 = SceneKit.scale(t.primary, alphaBoost),
            params = floatArrayOf(cell, 0.03f, 7f, 0f),
            specular = 0.05f,
        )
        root.add(Node(mesh(room.back), wall(1.1f)).shell())
        root.add(Node(mesh(room.floor), wall(1f)).shell())
        root.add(Node(mesh(room.ceiling), wall(0.8f)).shell())
        root.add(Node(mesh(room.left), wall(0.9f)).shell())
        root.add(Node(mesh(room.right), wall(0.9f)).shell())

        // Targets: (x, y) as fractions of the screen size, z in cm (positive = in front of the glass).
        val specs = listOf(
            floatArrayOf(-0.24f, 0.32f, -0.85f * d, 1.25f),
            floatArrayOf(0.22f, 0.12f, -0.6f * d, 1.15f),
            floatArrayOf(-0.18f, -0.22f, -0.38f * d, 1.05f),
            floatArrayOf(0.2f, -0.36f, -0.18f * d, 0.95f),
            floatArrayOf(0.24f, 0.38f, -0.25f * d, 0.85f),
            floatArrayOf(-0.08f, 0.08f, 4.5f, 0.8f),
            floatArrayOf(0.1f, -0.12f, 9f, 0.65f),
            floatArrayOf(-0.04f, -0.36f, 2.5f, 0.75f),
        )
        val discMeshes = HashMap<Float, com.holowindow.app.engine.Mesh>()
        val stickMesh = mesh(Geometry.cylinder(0.06f, 1f, 8, caps = false))
        val blobMesh = mesh(SceneKit.floorBlob(1f))
        val palette = listOf(t.secondary, t.primary, t.accent)
        for ((i, s) in specs.withIndex()) {
            val r = s[3] * minOf(w / 7f, 1.2f)
            val x = s[0] * w
            val y = s[1] * h
            val z = s[2]
            val ringColor = palette[i % palette.size]
            val disc = Node(
                discMeshes.getOrPut(r) { mesh(Geometry.coin(r, 0.22f)) },
                Material(
                    mode = Shaders.Mode.TARGET,
                    color = floatArrayOf(0.95f, 0.95f, 0.97f, 1f),
                    color2 = ringColor,
                    emissive = SceneKit.scale(ringColor, 0.9f),
                    params = floatArrayOf(5f, 0f, 0f, 0f),
                    specular = 0.45f, shininess = 40f,
                ),
            ).setPos(x, y, z)
            disc.pickRadius = r
            disc.bounceAxis = 2
            root.add(disc)
            targets += Target(disc, ringColor, i * 0.9f)

            // Thin stick from the back wall to the disc (cylinder +Y rotated to point to -Z).
            val len = z + d
            val stick = Node(stickMesh, Material.lit(0.75f, 0.75f, 0.8f, specular = 0.6f, shininess = 50f))
            stick.setPos(x, y, z - 0.12f)
            stick.rx = -90f
            stick.sy = len
            root.add(stick)

            // Soft shadow on the floor under the disc, fading with height.
            val height = (y + h / 2) / h
            val blob = Node(blobMesh, Material.shadowBlob(0.55f * (1f - height * 0.7f)))
            blob.setPos(x, -h / 2 + 0.02f, z)
            blob.setScale(r * 2.6f)
            root.add(blob)
        }

        // Glow halos behind the pop-out targets.
        haloBatch = batch(16, PointBatch.STYLE_GLOW)
        dustBatch = batch(140, PointBatch.STYLE_GLOW)
        dust = SceneKit.Dust(140, -w / 2, w / 2, -h / 2, h / 2, -d, 6f, seed = 7)
        particles.gravity = Vec3(0f, -6f, 0f)
    }

    override fun update(dt: Float, time: Float, eye: Vec3) {
        haloBatch.clear()
        for (tg in targets) {
            // Gentle hover swing keeps the scene alive.
            tg.disc.ry = sin(time * 0.8f + tg.phase) * 10f
            tg.disc.rx = sin(time * 0.6f + tg.phase * 1.7f) * 6f
            if (tg.disc.visible && tg.disc.z > 0f) {
                haloBatch.add(tg.disc.x, tg.disc.y, tg.disc.z - 0.3f, tg.color[0], tg.color[1], tg.color[2], 0.35f, tg.disc.pickRadius * 4.5f)
            }
        }
        dust.fill(dustBatch, time, ctx.theme.primary, 0.5f)
    }

    override fun onTap(hit: Node?, origin: Vec3, dir: Vec3, time: Float) {
        val tg = targets.firstOrNull { it.disc === hit } ?: return
        explode(tg.disc, tg.color, count = 90, speed = 18f)
    }
}
