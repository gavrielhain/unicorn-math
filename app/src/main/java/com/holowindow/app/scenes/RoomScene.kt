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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * A cozy living room at night, at real scale, seen through a small window in its front wall:
 * a windowsill with a candle and a trailing plant whose vines hang out through the window, a
 * round table under a warm lamp (the shadow-casting light), and a bookcase against the back wall.
 */
class RoomScene(ctx: SceneContext) : Scene(ctx) {
    private val floorY = -96f
    private val ceilY = 164f
    private val rw = 380f
    private val depth = 520f * ctx.depthScale.coerceIn(0.7f, 1.5f)
    private val reveal = 5f

    private lateinit var candle: PointLight
    private lateinit var flame: Node
    private lateinit var lampShade: Node
    private val vines = ArrayList<Node>()
    private lateinit var dust: SceneKit.Dust
    private lateinit var dustBatch: PointBatch
    private val moth = Node()
    private val wingL = Node()
    private val wingR = Node()
    private val lampPos = Vec3(-20f, -8f, -210f)
    private var mainBase = 0f

    override fun build() {
        val bg = floatArrayOf(0.01f, 0.007f, 0.005f)
        bg.copyInto(env.clearColor)
        bg.copyInto(env.fogColor)
        env.fogDensity = 0.0004f
        env.fogStart = 150f
        env.setAmbient(floatArrayOf(0.022f, 0.016f, 0.011f), floatArrayOf(0.03f, 0.02f, 0.012f))
        env.setFill(floatArrayOf(-0.6f, 0.4f, 0.5f), floatArrayOf(0.01f, 0.014f, 0.03f))
        env.exposure = 1.6f
        env.bloomStrength = 0.45f
        env.bloomThreshold = 1.2f
        env.vignette = 0.32f

        val hx = rw / 2
        val zBack = -depth

        // --- Window: reveal + an interior sill.
        addStatic(SceneKit.reveal(w, h, reveal), SceneKit.frameMaterial(0.86f, 0.83f, 0.77f))
        val sillMat = Material.textured(Shaders.Mode.WOOD, floatArrayOf(0.62f, 0.42f, 0.24f), floatArrayOf(0.3f, 0.17f, 0.08f), floatArrayOf(30f, 300f, 0.7f, 1f), roughness = 0.35f, bump = 0.4f)
        addStatic(Geometry.boxAt(-w / 2 - 14f, -h / 2 - 3f, -reveal - 12f, w / 2 + 14f, -h / 2, -reveal + 0.01f), sillMat)
        env.points += PointLight(0f, -h * 0.1f, -45f, floatArrayOf(1f, 0.75f, 0.5f), range = 140f, intensity = 180f)

        // --- Shell.
        val floorMat = Material.textured(Shaders.Mode.WOOD, floatArrayOf(0.58f, 0.38f, 0.22f), floatArrayOf(0.24f, 0.13f, 0.06f), floatArrayOf(14f, 140f, 0.45f, 0f), roughness = 0.42f, bump = 0.6f)
        val wallMat = Material.textured(Shaders.Mode.PLASTER, floatArrayOf(0.8f, 0.66f, 0.5f), floatArrayOf(0.85f, 0.8f, 0.72f), floatArrayOf(1f, 0.3f, 0f, 0f), roughness = 0.85f, bump = 0.15f)
        val panelMat = Material.textured(Shaders.Mode.WOOD, floatArrayOf(0.36f, 0.22f, 0.12f), floatArrayOf(0.16f, 0.08f, 0.04f), floatArrayOf(12f, 400f, 0.5f, 1f), roughness = 0.5f, bump = 0.5f)
        val ceilMat = Material.textured(Shaders.Mode.PLASTER, floatArrayOf(0.85f, 0.8f, 0.72f), floatArrayOf(0.9f, 0.85f, 0.8f), floatArrayOf(1f, 0.2f, 0f, 0f), roughness = 0.9f, bump = 0.2f)
        val wain = floorY + 90f
        val step = 130f
        var z = -reveal
        while (z > zBack + 1f) {
            val zb = maxOf(z - step, zBack)
            addStatic(SceneKit.floor(-hx, hx, zb, z, floorY), floorMat)
            addStatic(SceneKit.ceiling(-hx, hx, zb, z, ceilY), ceilMat)
            addStatic(MeshData.merge(listOf(SceneKit.wallX(-hx, wain, ceilY, zb, z, true), SceneKit.wallX(hx, wain, ceilY, zb, z, false))), wallMat)
            addStatic(MeshData.merge(listOf(SceneKit.wallX(-hx, floorY, wain, zb, z, true), SceneKit.wallX(hx, floorY, wain, zb, z, false))), panelMat)
            z = zb
        }
        addStatic(SceneKit.wallZ(zBack, -hx, hx, wain, ceilY, true), wallMat)
        addStatic(SceneKit.wallZ(zBack, -hx, hx, floorY, wain, true), panelMat)
        // Ceiling beams: depth lines overhead.
        val beamMat = panelMat.copy()
        for (bz in listOf(-150f, -330f)) addStatic(Geometry.boxAt(-hx, ceilY - 16f, bz - 9f, hx, ceilY, bz + 9f), beamMat)
        env.addRoomAo(-hx, hx, floorY, ceilY, zBack, 32f)

        // --- Rug.
        addStatic(
            Geometry.quad(0f, floorY + 0.3f, -195f, Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), 210f, 160f, uvInCm = false),
            Material(mode = Shaders.Mode.FABRIC, color = floatArrayOf(0.5f, 0.16f, 0.1f, 1f), color2 = floatArrayOf(0.85f, 0.7f, 0.42f), params = floatArrayOf(0.6f, 0f, 0f, 0f), roughness = 0.95f, decal = true, castShadow = false),
        )

        // --- Round table with a lamp, a mug, books and apples.
        val tableMat = Material.textured(Shaders.Mode.WOOD, floatArrayOf(0.5f, 0.3f, 0.16f), floatArrayOf(0.2f, 0.1f, 0.05f), floatArrayOf(110f, 110f, 0.8f, 0f), roughness = 0.3f, bump = 0.3f)
        val topY = floorY + 74f
        val tz = -195f
        root.add(Node(mesh(Geometry.cylinder(52f, 4f, 48)), tableMat).setPos(0f, topY - 4f, tz))
        root.add(Node(mesh(Geometry.cylinder(5f, 66f, 20)), tableMat).setPos(0f, floorY + 4f, tz))
        root.add(Node(mesh(Geometry.cylinder(26f, 4f, 32, true, 22f)), tableMat).setPos(0f, floorY, tz))
        env.addAoSphere(0f, floorY + 10f, tz, 30f)

        // Chairs.
        val chairMat = tableMat.copy()
        for ((cx, cz, rot) in listOf(Triple(-78f, -175f, 80f), Triple(70f, -235f, -110f))) {
            val parts = listOf(
                Geometry.boxAt(-21f, 44f, -21f, 21f, 48f, 21f),
                Geometry.boxAt(-20f, 0f, -20f, -16f, 44f, -16f), Geometry.boxAt(16f, 0f, -20f, 20f, 44f, -16f),
                Geometry.boxAt(-20f, 0f, 16f, -16f, 44f, 20f), Geometry.boxAt(16f, 0f, 16f, 20f, 44f, 20f),
                Geometry.boxAt(-20f, 48f, -21f, -16f, 95f, -17f), Geometry.boxAt(16f, 48f, -21f, 20f, 95f, -17f),
                Geometry.boxAt(-20f, 78f, -21f, 20f, 92f, -18f),
            )
            root.add(Node(mesh(MeshData.merge(parts)), chairMat).setPos(cx, floorY, cz).also { it.ry = rot })
            env.addAoSphere(cx, floorY + 22f, cz, 18f)
        }

        // Table lamp (brass base, fabric shade glowing from the bulb inside).
        val brass = Material.pbr(0.9f, 0.68f, 0.35f, roughness = 0.28f, metallic = 1f)
        root.add(Node(mesh(Geometry.cylinder(8f, 2.5f, 32, true, 6f)), brass).setPos(lampPos.x, topY, lampPos.z))
        root.add(Node(mesh(Geometry.cylinder(0.9f, 28f, 12)), brass).setPos(lampPos.x, topY + 2.5f, lampPos.z))
        val shadeMat = Material.pbr(0.92f, 0.8f, 0.6f, roughness = 0.95f).also {
            it.emissive = floatArrayOf(0.55f, 0.3f, 0.11f); it.doubleSided = true; it.castShadow = false
        }
        lampShade = Node(mesh(Geometry.cylinder(13f, 15f, 40, false, 8f)), shadeMat).setPos(lampPos.x, topY + 19f, lampPos.z)
        root.add(lampShade)
        root.add(Node(mesh(Geometry.sphere(3f, 16, 12)), Material.emissive(1f, 0.8f, 0.55f, 12f)).setPos(lampPos.x, topY + 27f, lampPos.z))

        // Mug with handle.
        val mugMat = Material.pbr(0.18f, 0.32f, 0.5f, roughness = 0.18f).also { it.doubleSided = true }
        root.add(Node(mesh(MeshData.merge(listOf(
            Geometry.cylinder(4.2f, 9.5f, 28, false),
            Geometry.cylinder(4.2f, 0.6f, 28, true),
            Geometry.torus(2.6f, 0.6f, 20, 10).let { t ->
                val m = FloatArray(16); Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, 5f, 5f, 0f); Matrix.rotateM(m, 0, 90f, 1f, 0f, 0f); t.transformed(m)
            },
        ))), mugMat).setPos(14f, topY, tz + 26f).also { it.ry = -30f })
        // Coffee surface.
        root.add(Node(mesh(Geometry.cylinder(3.9f, 0.2f, 24)), Material.pbr(0.12f, 0.06f, 0.03f, roughness = 0.1f)).setPos(14f, topY + 8f, tz + 26f))

        // A small stack of books.
        val bookParts = ArrayList<MeshData>()
        val br = Random(3)
        var by = topY
        repeat(3) { i ->
            val m = FloatArray(16)
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, 22f, by + 22f, tz - 14f)
            Matrix.rotateM(m, 0, -15f + i * 12f, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, 90f, 0f, 0f, 1f)
            val t = 3f + br.nextFloat() * 1.5f
            bookParts += Books.book(t, 22f, 15f, listOf(floatArrayOf(0.5f, 0.1f, 0.08f), floatArrayOf(0.12f, 0.22f, 0.15f), floatArrayOf(0.6f, 0.5f, 0.32f))[i])
                .translated(0f, -11f, 7.5f).transformed(m)
            by += t
        }
        root.add(Node(mesh(MeshData.merge(bookParts)), Material(mode = Shaders.Mode.BOOKS, roughness = 0.6f)))

        // Apples.
        val apple = mesh(Geometry.sphere(4f, 20, 14))
        root.add(Node(apple, Material.pbr(0.62f, 0.06f, 0.04f, roughness = 0.32f)).setPos(-8f, topY + 3.8f, tz + 32f).also { it.sy = 0.9f })
        root.add(Node(apple, Material.pbr(0.55f, 0.45f, 0.05f, roughness = 0.35f)).setPos(-1f, topY + 3.8f, tz + 36f).also { it.sy = 0.88f })

        // --- Bookcase on the back wall.
        val caseMat = Material.textured(Shaders.Mode.WOOD, floatArrayOf(0.34f, 0.2f, 0.1f), floatArrayOf(0.14f, 0.07f, 0.03f), floatArrayOf(30f, 220f, 0.6f, 1f), roughness = 0.4f, bump = 0.4f)
        val caseW = 200f
        val caseH = 210f
        val caseD = 34f
        val cz = zBack + caseD
        val caseParts = ArrayList<MeshData>()
        caseParts += Geometry.boxAt(-caseW / 2, floorY, zBack, -caseW / 2 + 3f, floorY + caseH, cz)
        caseParts += Geometry.boxAt(caseW / 2 - 3f, floorY, zBack, caseW / 2, floorY + caseH, cz)
        caseParts += Geometry.boxAt(-caseW / 2, floorY + caseH - 3f, zBack, caseW / 2, floorY + caseH, cz)
        caseParts += Geometry.boxAt(-1.5f, floorY, zBack, 1.5f, floorY + caseH, cz)
        val shelfYs = listOf(0f, 8f, 52f, 94f, 136f, 176f)
        for (sy in shelfYs) caseParts += Geometry.boxAt(-caseW / 2, floorY + sy, zBack, caseW / 2, floorY + sy + 2.5f, cz)
        addStatic(MeshData.merge(caseParts), caseMat)
        val books = ArrayList<MeshData>()
        val rnd = Random(21)
        for (si in 1 until shelfYs.size) {
            val y0 = floorY + shelfYs[si] + 2.5f
            val maxH = (if (si + 1 < shelfYs.size) shelfYs[si + 1] else caseH - 3f) - shelfYs[si] - 3f
            for (half in 0..1) {
                val x0 = if (half == 0) -caseW / 2 + 3f else 1.5f
                val x1 = if (half == 0) -1.5f else caseW / 2 - 3f
                val row = ArrayList<MeshData>()
                Books.row(x0, x1, maxH, caseD - 4f, rnd, row, fill = 0.85f)
                for (b in row) books += b.translated(0f, y0, cz - 1f)
            }
        }
        root.add(Node(mesh(MeshData.merge(books)), Material(mode = Shaders.Mode.BOOKS, roughness = 0.6f)))
        // A few objects on the shelves: vase, globe, small plant.
        root.add(Node(mesh(Geometry.cylinder(6f, 24f, 24, true, 3.5f)), Material.pbr(0.2f, 0.35f, 0.45f, roughness = 0.12f)).setPos(-60f, floorY + 94f + 2.5f, cz - 16f))
        root.add(Node(mesh(Geometry.sphere(11f, 28, 20)), Material(mode = Shaders.Mode.PLANET, color = floatArrayOf(0.15f, 0.3f, 0.5f, 1f), color2 = floatArrayOf(0.6f, 0.55f, 0.35f), params = floatArrayOf(0.4f, 0.3f, 0f, 0f), roughness = 0.35f)).setPos(55f, floorY + 136f + 2.5f + 13f, cz - 16f))
        root.add(Node(mesh(Geometry.cylinder(1f, 3f, 10)), brass).setPos(55f, floorY + 136f + 2.5f, cz - 16f))

        // --- Armchair and floor lamp at the back.
        val fabric = Material(mode = Shaders.Mode.FABRIC, color = floatArrayOf(0.25f, 0.32f, 0.28f, 1f), color2 = floatArrayOf(0.25f, 0.32f, 0.28f), roughness = 0.95f, localTex = true)
        root.add(Node(mesh(MeshData.merge(listOf(
            Geometry.boxAt(-45f, 10f, -40f, 45f, 45f, 40f),
            Geometry.boxAt(-45f, 45f, -40f, 45f, 100f, -22f),
            Geometry.boxAt(-45f, 10f, -40f, -32f, 68f, 40f),
            Geometry.boxAt(32f, 10f, -40f, 45f, 68f, 40f),
        ))), fabric).setPos(-140f, floorY, zBack + 110f).also { it.ry = 30f })
        env.addAoSphere(-140f, floorY + 30f, zBack + 110f, 45f)
        root.add(Node(mesh(Geometry.cylinder(1.2f, 150f, 12)), brass).setPos(135f, floorY, zBack + 70f))
        root.add(Node(mesh(Geometry.cylinder(22f, 28f, 40, false, 14f)), shadeMat.copy()).setPos(135f, floorY + 145f, zBack + 70f))
        env.points += PointLight(135f, floorY + 150f, zBack + 70f, floatArrayOf(1f, 0.7f, 0.4f), range = 600f, intensity = 2600f)

        // --- Main light: the table lamp bulb, shadows of everything on the table and floor.
        env.mainType = LightType.SPOT
        env.mainPos = Vec3(lampPos.x, topY + 27f, lampPos.z)
        env.mainDir = Vec3(0f, -1f, 0f)
        env.mainConeOuterDeg = 78f
        env.mainConeInnerDeg = 50f
        env.mainRange = 500f
        mainBase = 3200f
        floatArrayOf(1f * mainBase, 0.72f * mainBase, 0.42f * mainBase).copyInto(env.mainColor)
        env.shadowNear = 2f
        env.shadowFar = 350f
        env.shadowSoftness = 3.5f
        env.shadowNormalOffset = 0.25f
        // Light leaking through the top of the shade onto the ceiling.
        env.points += PointLight(lampPos.x, topY + 30f, lampPos.z, floatArrayOf(1f, 0.72f, 0.42f), range = 400f, dir = Vec3(0f, 1f, 0f), coneDeg = 55f, intensity = 2600f)

        // --- Candle on the table (flickering light).
        val cx0 = 8f
        val cz0 = tz + 6f
        root.add(Node(mesh(Geometry.cylinder(1.6f, 9f, 20)), Material.pbr(0.92f, 0.88f, 0.8f, roughness = 0.6f).also { it.rim = floatArrayOf(0.25f, 0.12f, 0.05f, 2f) }).setPos(cx0, topY, cz0))
        root.add(Node(mesh(Geometry.cylinder(3.2f, 0.8f, 24)), brass).setPos(cx0, topY, cz0))
        flame = Node(mesh(Geometry.sphere(0.5f, 12, 8)), Material.emissive(1f, 0.6f, 0.2f, 14f)).setPos(cx0, topY + 9.9f, cz0)
        flame.sy = 2.2f
        root.add(flame)
        candle = PointLight(cx0, topY + 11f, cz0, floatArrayOf(1f, 0.55f, 0.2f), range = 120f, intensity = 90f)
        env.points += candle
        buildVines()

        dustBatch = batch(120, PointBatch.STYLE_GLOW)
        dust = SceneKit.Dust(120, -60f, 60f, floorY + 60f, 40f, -260f, -120f, 8)
        buildMoth()
    }

    /** Pothos vines hanging from above the window, curving out through the opening. */
    private fun buildVines() {
        val leafMat = Material.pbr(1f, 1f, 1f, roughness = 0.4f).also { it.doubleSided = true; it.rim = floatArrayOf(0.05f, 0.14f, 0.02f, 2.5f); it.emissive = floatArrayOf(0.004f, 0.012f, 0.002f) }
        val stemMat = Material.pbr(0.25f, 0.4f, 0.12f, roughness = 0.6f)
        val rnd = Random(9)
        for ((vx, len) in listOf(-w * 0.34f to h * 0.62f, w * 0.3f to h * 0.22f)) {
            val pivot = Node().setPos(vx, h / 2 + 2f, -reveal - 3f)
            val leaves = ArrayList<MeshData>()
            val stem = ArrayList<MeshData>()
            val n = (len / 1.1f).toInt().coerceAtLeast(3)
            for (i in 0..n) {
                val t = i.toFloat() / n
                val y = -t * len
                val zz = t * t * (reveal + 7f) // curves outward past the glass
                val x = sin(t * 5f + vx) * 0.6f
                if (i < n) {
                    val m = FloatArray(16)
                    Matrix.setIdentityM(m, 0)
                    Matrix.translateM(m, 0, x, y, zz)
                    stem += Geometry.cylinder(0.08f, len / n + 0.1f, 6, false).transformed(m.also { Matrix.rotateM(it, 0, 180f, 1f, 0f, 0f) })
                }
                if (i % 1 == 0 && i > 0) {
                    val side = if (i % 2 == 0) 1f else -1f
                    val m = FloatArray(16)
                    Matrix.setIdentityM(m, 0)
                    Matrix.translateM(m, 0, x + side * 0.5f, y, zz + 0.2f)
                    Matrix.rotateM(m, 0, side * (50f + rnd.nextFloat() * 30f), 0f, 0f, 1f)
                    Matrix.rotateM(m, 0, 60f + rnd.nextFloat() * 30f, 1f, 0f, 0f)
                    val s = 0.8f + 0.5f * rnd.nextFloat() * (1f - t * 0.4f)
                    Matrix.scaleM(m, 0, 0.42f * s, 0.08f, 0.6f * s)
                    val g = 0.7f + 0.3f * rnd.nextFloat()
                    leaves += Geometry.sphere(1f, 16, 8).transformed(m).colored(0.2f * g, 0.5f * g, 0.12f * g)
                }
            }
            pivot.add(Node(mesh(MeshData.merge(leaves)), leafMat))
            pivot.add(Node(mesh(MeshData.merge(stem)), stemMat))
            root.add(pivot)
            vines += pivot
        }
    }

    private fun buildMoth() {
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.scaleM(m, 0, 0.18f, 0.18f, 0.7f)
        moth.mesh = mesh(Geometry.sphere(1f, 10, 8).transformed(m))
        moth.material = Material.pbr(0.35f, 0.28f, 0.2f, roughness = 0.9f)
        val wingMat = Material.pbr(0.8f, 0.72f, 0.6f, roughness = 0.95f).also { it.doubleSided = true }
        wingL.mesh = mesh(Geometry.quad(0.9f, 0f, 0f, Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), 1.8f, 1.3f, uvInCm = false)); wingL.material = wingMat
        wingR.mesh = mesh(Geometry.quad(-0.9f, 0f, 0f, Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), 1.8f, 1.3f, uvInCm = false)); wingR.material = wingMat
        moth.add(wingL); moth.add(wingR)
        root.add(moth)
    }

    override fun update(dt: Float, time: Float, eye: Vec3) {
        // Candle flicker.
        val f = 0.82f + 0.1f * sin(time * 9.3f) + 0.06f * sin(time * 23.1f + 1f) + 0.04f * sin(time * 41f)
        candle.intensity = 70f * f
        flame.sy = 2.2f * (0.9f + 0.15f * sin(time * 17f))
        flame.rz = sin(time * 3.3f) * 6f
        // Vines sway gently, swinging through the window plane.
        for ((i, v) in vines.withIndex()) {
            v.rx = sin(time * 0.7f + i * 1.7f) * 6f + 4f
            v.rz = sin(time * 0.5f + i * 2.3f) * 3f
        }
        dust.fill(dustBatch, time, floatArrayOf(1f, 0.85f, 0.6f), 0.6f)
        // A moth circling the table lamp.
        val t = time * 1.4f
        moth.setPos(lampPos.x + cos(t) * 24f + sin(t * 2.7f) * 4f, lampPos.y + 26f + sin(t * 1.9f) * 8f, lampPos.z + sin(t) * 24f)
        moth.ry = Math.toDegrees(t.toDouble()).toFloat() + 180f
        val flap = sin(time * 40f) * 55f
        wingL.rz = flap
        wingR.rz = -flap
    }

    override fun onTap(hit: Node?, origin: Vec3, dir: Vec3, time: Float) {
        // Tap toggles the table lamp.
        val on = env.mainColor[0] > 0f
        val k = if (on) 0f else mainBase
        floatArrayOf(1f * k, 0.72f * k, 0.42f * k).copyInto(env.mainColor)
        lampShade.material.emissive = if (on) floatArrayOf(0.02f, 0.015f, 0.01f) else floatArrayOf(0.55f, 0.3f, 0.11f)
    }
}
