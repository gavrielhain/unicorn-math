package com.holowindow.app.scenes

import android.opengl.Matrix
import com.holowindow.app.engine.Geometry
import com.holowindow.app.engine.LightType
import com.holowindow.app.engine.Material
import com.holowindow.app.engine.MeshData
import com.holowindow.app.engine.Node
import com.holowindow.app.engine.PointBatch
import com.holowindow.app.engine.PointLight
import com.holowindow.app.engine.Scene
import com.holowindow.app.engine.SceneContext
import com.holowindow.app.engine.Shaders
import com.holowindow.app.engine.Vec3
import kotlin.math.sin
import kotlin.random.Random

/**
 * A long library aisle between tall bookcases (thousands of procedural books), pendant lamps
 * every 3 m, a rolling ladder, a moonlit window at the far end, and floating candles hovering at
 * every depth: some drift right through the glass and hang in front of the screen.
 */
class LibraryScene(ctx: SceneContext) : Scene(ctx) {
    private val floorY = -135f
    private val ceilY = 165f
    private val aisle = 100f
    private val caseD = 34f
    private val length = 1600f * ctx.depthScale.coerceIn(0.7f, 1.4f)
    private val reveal = 5f
    private val z0 = -reveal

    private class Candle(val node: Node, val x: Float, val y: Float, val z: Float, val phase: Float, val light: PointLight?)

    private val candles = ArrayList<Candle>()
    private lateinit var flames: PointBatch
    private lateinit var dust: SceneKit.Dust
    private lateinit var dustBatch: PointBatch
    private val rnd = Random(42)
    private lateinit var motes: PointBatch
    private val mx = FloatArray(MOTES); private val my = FloatArray(MOTES); private val mz = FloatArray(MOTES); private val mp = FloatArray(MOTES)

    override fun build() {
        val bg = floatArrayOf(0.006f, 0.005f, 0.006f)
        bg.copyInto(env.clearColor)
        floatArrayOf(0.02f, 0.016f, 0.014f).copyInto(env.fogColor)
        env.fogDensity = 0.0006f
        env.fogStart = 200f
        env.setAmbient(floatArrayOf(0.012f, 0.01f, 0.009f), floatArrayOf(0.02f, 0.014f, 0.009f))
        env.setFill(floatArrayOf(0f, 0.3f, -1f), floatArrayOf(0.02f, 0.03f, 0.06f))
        env.exposure = 1.5f
        env.bloomStrength = 0.5f
        env.bloomThreshold = 1.1f
        env.vignette = 0.32f

        val hx = aisle / 2
        val zEnd = z0 - length
        addStatic(SceneKit.reveal(w, h, reveal), SceneKit.frameMaterial(0.3f, 0.2f, 0.12f))

        val floorMat = Material.textured(Shaders.Mode.WOOD, floatArrayOf(0.45f, 0.28f, 0.15f), floatArrayOf(0.18f, 0.09f, 0.04f), floatArrayOf(9f, 60f, 0.6f, 1f), roughness = 0.35f, bump = 0.6f)
        val caseMat = Material.textured(Shaders.Mode.WOOD, floatArrayOf(0.32f, 0.18f, 0.09f), floatArrayOf(0.12f, 0.06f, 0.03f), floatArrayOf(30f, 300f, 0.5f, 1f), roughness = 0.38f, bump = 0.4f)
        val ceilMat = Material.textured(Shaders.Mode.PLASTER, floatArrayOf(0.55f, 0.48f, 0.4f), floatArrayOf(0.8f, 0.75f, 0.7f), floatArrayOf(1f, 0.3f, 0f, 0f), roughness = 0.9f, bump = 0.2f)
        val bookMat = Material(mode = Shaders.Mode.BOOKS, roughness = 0.6f)
        val outer = hx + caseD
        val shelfStep = 33f
        val seg = 300f
        var z = z0
        while (z > zEnd + 1f) {
            val zb = maxOf(z - seg, zEnd)
            addStatic(SceneKit.floor(-outer, outer, zb, z, floorY), floorMat)
            addStatic(SceneKit.ceiling(-outer, outer, zb, z, ceilY), ceilMat)
            for (side in listOf(-1f, 1f)) {
                // Case carcass: back panel, shelves, uprights every 90 cm, cornice and plinth.
                val parts = ArrayList<MeshData>()
                val xFace = side * hx
                val xBack = side * outer
                parts += SceneKit.wallX(xBack, floorY, ceilY, zb, z, side < 0)
                var y = floorY + 10f
                while (y < ceilY - 25f) {
                    parts += Geometry.boxAt(minOf(xFace, xBack), y - 2.5f, zb, maxOf(xFace, xBack), y, z)
                    y += shelfStep
                }
                parts += Geometry.boxAt(minOf(xFace, xBack) - 1f, floorY, zb, maxOf(xFace, xBack) + 1f, floorY + 10f, z)
                parts += Geometry.boxAt(minOf(xFace, xBack) - 3f, ceilY - 22f, zb, maxOf(xFace, xBack) + 3f, ceilY, z)
                var zu = z
                while (zu > zb - 1f) {
                    parts += Geometry.boxAt(minOf(xFace, xBack) - 1.5f, floorY, zu - 2.5f, maxOf(xFace, xBack) + 1.5f, ceilY - 20f, zu)
                    zu -= 90f
                }
                addStatic(MeshData.merge(parts), caseMat)

                // Books: rows in shelf-local space (spines +Z), rotated so the spines face the aisle.
                val books = ArrayList<MeshData>()
                val m = FloatArray(16)
                y = floorY + 10f
                while (y < ceilY - 25f) {
                    val row = ArrayList<MeshData>()
                    // Shelf-local x runs along -z for the left case and +z for the right one.
                    Books.row(0f, z - zb, shelfStep - 3.5f, caseD - 3f, rnd, row, fill = 0.9f)
                    Matrix.setIdentityM(m, 0)
                    if (side < 0) {
                        Matrix.translateM(m, 0, xFace - 1f, y, z)
                        Matrix.rotateM(m, 0, 90f, 0f, 1f, 0f)
                    } else {
                        Matrix.translateM(m, 0, xFace + 1f, y, zb)
                        Matrix.rotateM(m, 0, -90f, 0f, 1f, 0f)
                    }
                    for (b in row) books += b.transformed(m)
                    y += shelfStep
                }
                addStatic(MeshData.merge(books), bookMat)
            }
            z = zb
        }

        // Far end: tall window with mullions and moonlight.
        addStatic(SceneKit.wallZ(zEnd, -outer, outer, floorY, ceilY, true), caseMat)
        root.add(Node(mesh(Geometry.quad(0f, floorY + 160f, zEnd + 0.5f, Vec3(1f, 0f, 0f), Vec3(0f, 1f, 0f), 70f, 200f, uvInCm = false)), Material.emissive(0.4f, 0.55f, 0.9f, 0.85f)))
        val mull = ArrayList<MeshData>()
        mull += Geometry.boxAt(-2f, floorY + 60f, zEnd, 2f, floorY + 260f, zEnd + 4f)
        for (k in 0..4) mull += Geometry.boxAt(-36f, floorY + 60f + k * 50f - 2f, zEnd, 36f, floorY + 60f + k * 50f + 2f, zEnd + 4f)
        mull += Geometry.boxAt(-40f, floorY + 56f, zEnd, 40f, floorY + 60f, zEnd + 14f)
        addStatic(MeshData.merge(mull), Material.pbr(0.08f, 0.06f, 0.05f, roughness = 0.6f))
        env.points += PointLight(0f, floorY + 160f, zEnd + 30f, floatArrayOf(0.4f, 0.55f, 0.9f), range = 700f, dir = Vec3(0f, -0.3f, 1f).normalized(), coneDeg = 70f, intensity = 9000f)

        // Pendant lamps every 3 m.
        val brass = Material.pbr(0.85f, 0.62f, 0.3f, roughness = 0.3f, metallic = 1f)
        val glass = Material.pbr(1f, 0.92f, 0.75f, roughness = 0.3f).also { it.emissive = floatArrayOf(2.6f, 1.7f, 0.8f); it.castShadow = false }
        val rod = mesh(Geometry.cylinder(0.5f, 60f, 8))
        val shade = mesh(Geometry.sphere(11f, 24, 12))
        val beamMesh = mesh(Geometry.cone(60f, ceilY - floorY - 70f, 24, 9f))
        var zl = z0 - 180f
        var li = 0
        while (zl > zEnd + 120f) {
            val ly = ceilY - 70f
            root.add(Node(rod, brass).setPos(0f, ly, zl))
            root.add(Node(shade, glass).setPos(0f, ly, zl).also { it.sy = 0.75f })
            root.add(Node(beamMesh, Material.beam(1f, 0.8f, 0.55f, 0.025f)).setPos(0f, ly - 6f, zl))
            val light = PointLight(0f, ly - 8f, zl, floatArrayOf(1f, 0.75f, 0.45f), range = 700f, dir = Vec3(0f, -1f, 0f), coneDeg = 75f, intensity = 16000f)
            if (li == 2) {
                env.mainType = LightType.SPOT
                env.mainPos = Vec3(light.x, light.y, light.z)
                env.mainDir = Vec3(0f, -1f, 0f)
                env.mainConeOuterDeg = 75f
                env.mainConeInnerDeg = 40f
                env.mainRange = 700f
                floatArrayOf(16000f, 12000f, 7200f).copyInto(env.mainColor)
                env.shadowNear = 5f
                env.shadowFar = 500f
                env.shadowSoftness = 3f
                env.shadowNormalOffset = 0.5f
            } else env.points += light
            // Ceiling glow above each lamp.
            env.points += PointLight(0f, ly + 8f, zl, floatArrayOf(1f, 0.75f, 0.45f), range = 200f, dir = Vec3(0f, 1f, 0f), coneDeg = 80f, intensity = 900f)
            zl -= 300f
            li++
        }

        // Rolling ladder leaning on the right bookcase.
        val lz = z0 - 640f
        val ladder = ArrayList<MeshData>()
        ladder += Geometry.boxAt(-2f, 0f, -22f, 2f, 260f, -18f)
        ladder += Geometry.boxAt(-2f, 0f, 18f, 2f, 260f, 22f)
        var ry = 25f
        while (ry < 255f) { ladder += Geometry.boxAt(-1.5f, ry - 1.5f, -18f, 1.5f, ry + 1.5f, 18f); ry += 30f }
        root.add(Node(mesh(MeshData.merge(ladder)), caseMat.copy().also { it.localTex = true }).setPos(hx - 38f, floorY, lz).also { it.rz = -9f })
        root.add(Node(mesh(Geometry.cylinder(2f, 44f, 10)), brass).setPos(hx - 2f, ceilY - 30f, lz - 22f).also { it.rx = 90f })

        // Reading table near the window end.
        root.add(Node(mesh(MeshData.merge(listOf(
            Geometry.boxAt(-40f, 72f, -30f, 40f, 76f, 30f),
            Geometry.boxAt(-36f, 0f, -26f, -32f, 72f, -22f), Geometry.boxAt(32f, 0f, -26f, 36f, 72f, -22f),
            Geometry.boxAt(-36f, 0f, 22f, -32f, 72f, 26f), Geometry.boxAt(32f, 0f, 22f, 36f, 72f, 26f),
        ))), caseMat).setPos(0f, floorY, zEnd + 110f))
        root.add(Node(mesh(Geometry.cylinder(7f, 2f, 20, true, 5f)), brass).setPos(18f, floorY + 76f, zEnd + 110f))
        root.add(Node(mesh(Geometry.cylinder(9f, 7f, 24, false, 8f)), Material.pbr(0.05f, 0.35f, 0.15f, roughness = 0.2f).also { it.emissive = floatArrayOf(0.02f, 0.25f, 0.08f); it.doubleSided = true }).setPos(18f, floorY + 108f, zEnd + 110f).also { it.rx = 90f })
        env.points += PointLight(18f, floorY + 104f, zEnd + 110f, floatArrayOf(1f, 0.85f, 0.55f), range = 200f, intensity = 900f)

        env.addRoomAo(-hx, hx, floorY, ceilY, zEnd, 26f)

        // Floating candles at every depth, a few in front of the glass.
        flames = batch(160, PointBatch.STYLE_GLOW).also { it.intensity = 6f }
        // Translucent wax: glows warmly near the flame instead of reading as a dark silhouette.
        val wax = Material.pbr(0.93f, 0.9f, 0.82f, roughness = 0.55f).also {
            it.rim = floatArrayOf(0.35f, 0.18f, 0.06f, 2f); it.castShadow = false; it.emissive = floatArrayOf(0.12f, 0.07f, 0.03f)
        }
        val candleMesh = mesh(Geometry.cylinder(0.9f, CANDLE_H, 16))
        val spots = ArrayList<Vec3>()
        var cz = -110f
        while (cz > zEnd + 150f) {
            spots += Vec3((rnd.nextFloat() - 0.5f) * aisle * 0.7f, -30f + rnd.nextFloat() * 120f, cz)
            cz -= 70f + rnd.nextFloat() * 90f
        }
        for ((i, p) in spots.withIndex()) {
            val n = Node(candleMesh, wax).setPos(p.x, p.y, p.z)
            root.add(n)
            val light = if (i % 3 == 1 && p.z < -100f) PointLight(p.x, p.y + CANDLE_H + 2f, p.z, floatArrayOf(1f, 0.6f, 0.25f), range = 160f, intensity = 220f).also { env.points += it } else null
            candles += Candle(n, p.x, p.y, p.z, rnd.nextFloat() * 6.28f, light)
        }

        // Fireflies: tiny glowing motes that drift through the window and hover in front of it.
        motes = batch(MOTES, PointBatch.STYLE_GLOW).also { it.intensity = 4f }
        for (i in 0 until MOTES) {
            mx[i] = (rnd.nextFloat() - 0.5f) * w * 0.8f
            my[i] = (rnd.nextFloat() - 0.5f) * h * 0.8f
            mz[i] = -40f + rnd.nextFloat() * 50f
            mp[i] = rnd.nextFloat() * 6.28f
        }
        dustBatch = batch(220, PointBatch.STYLE_GLOW)
        dust = SceneKit.Dust(220, -45f, 45f, -60f, 120f, -900f, 8f, 4)
    }

    override fun update(dt: Float, time: Float, eye: Vec3) {
        flames.clear()
        for (c in candles) {
            val bob = sin(time * 0.8f + c.phase) * 1.2f
            val y = c.y + bob
            c.node.setPos(c.x, y, c.z)
            val f = 0.85f + 0.1f * sin(time * 11f + c.phase * 3f) + 0.05f * sin(time * 23f + c.phase)
            flames.add(c.x, y + CANDLE_H + 1.1f, c.z, 1f, 0.55f, 0.18f, 0.8f, 2.4f * f)
            flames.add(c.x, y + CANDLE_H + 1.3f, c.z, 1f, 0.85f, 0.55f, 0.9f, 0.8f * f)
            c.light?.let { it.y = y + CANDLE_H + 2f; it.intensity = 220f * f }
        }
        dust.fill(dustBatch, time, floatArrayOf(1f, 0.85f, 0.65f), 0.5f)
        motes.clear()
        for (i in 0 until MOTES) {
            val t = time * 0.35f + mp[i]
            val x = mx[i] + sin(t * 1.3f) * 1.8f
            val y = my[i] + sin(t * 0.9f + 2f) * 2.2f
            val z = mz[i] + sin(t * 0.6f + 1f) * 9f
            val glow = 0.5f + 0.5f * sin(time * 2.2f + mp[i] * 5f)
            motes.add(x, y, z, 1f, 0.85f, 0.4f, 0.4f + 0.6f * glow, 0.22f)
        }
    }

    override fun onTap(hit: Node?, origin: Vec3, dir: Vec3, time: Float) {
        // Tap: the candles drift to new heights.
        for (i in candles.indices) {
            val c = candles[i]
            if (c.z > -10f) continue
            candles[i] = Candle(c.node, c.x, (c.y + (rnd.nextFloat() - 0.5f) * 40f).coerceIn(-60f, 110f), c.z, c.phase, c.light)
        }
    }

    companion object {
        private const val CANDLE_H = 7f
        private const val MOTES = 7
    }
}
