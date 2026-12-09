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
 * A long institutional hallway, at real scale, seen through the phone as if through an opening
 * in its end wall: checkered tile floor, two-tone plaster walls, doors on both sides, ceiling
 * lights every 3 m casting pools of light, and a dark far end with a flickering lamp.
 */
class CorridorScene(ctx: SceneContext) : Scene(ctx) {
    // Real-world dimensions (cm). The window center sits 125 cm above the floor.
    private val cw = 170f
    private val floorY = -125f
    private val ceilY = 135f
    private val reveal = 4f
    private val length = 3000f * ctx.depthScale.coerceIn(0.6f, 1.6f)
    private val spacing = 300f
    private val z0 = -reveal

    private val lamps = ArrayList<PointLight>()
    private val lampPanels = ArrayList<Node>()
    private val lampBeams = ArrayList<Node>()
    private val lampBase = ArrayList<Float>()
    private lateinit var dust: SceneKit.Dust
    private lateinit var dustBatch: PointBatch
    private val moth = Node()
    private val wingL = Node()
    private val wingR = Node()

    override fun build() {
        val bg = floatArrayOf(0.004f, 0.004f, 0.005f)
        bg.copyInto(env.clearColor)
        bg.copyInto(env.fogColor)
        env.fogDensity = 0.00055f
        env.fogStart = 250f
        env.setAmbient(floatArrayOf(0.006f, 0.006f, 0.007f), floatArrayOf(0.05f, 0.04f, 0.03f))
        env.fillColor.fill(0f)
        env.exposure = 1.15f
        env.bloomStrength = 0.35f
        env.bloomThreshold = 1.1f
        env.vignette = 0.3f

        val hx = cw / 2
        val zEnd = z0 - length
        val lampColor = floatArrayOf(1f, 0.9f, 0.76f)

        // --- Window reveal: the opening in the end wall, flush with the screen edges.
        addStatic(SceneKit.reveal(w, h, reveal), SceneKit.frameMaterial())
        // Bounce light from the hallway that softly lights the inside of the opening.
        env.points += PointLight(0f, -h * 0.2f, -40f, floatArrayOf(1f, 0.88f, 0.72f), range = 120f, intensity = 260f)

        // --- Materials.
        val tiles = Material.textured(
            Shaders.Mode.TILES, floatArrayOf(0.82f, 0.8f, 0.75f), floatArrayOf(0.09f, 0.09f, 0.1f),
            floatArrayOf(40f, 0.5f, 1f, 0.08f), roughness = 0.22f, bump = 0.8f,
        )
        val ceilingMat = Material.textured(Shaders.Mode.PLASTER, floatArrayOf(0.8f, 0.79f, 0.76f), floatArrayOf(0.9f, 0.85f, 0.8f), floatArrayOf(1.5f, 0.2f, 0f, 0f), roughness = 0.9f, bump = 0.4f)
        val upperWall = Material.textured(Shaders.Mode.PLASTER, floatArrayOf(0.78f, 0.74f, 0.64f), floatArrayOf(0.85f, 0.8f, 0.72f), floatArrayOf(1f, 0.5f, 0f, 0f), roughness = 0.8f, bump = 0.2f)
        val lowerWall = Material.textured(Shaders.Mode.PLASTER, floatArrayOf(0.32f, 0.42f, 0.38f), floatArrayOf(0.8f, 0.8f, 0.78f), floatArrayOf(1.4f, 0.6f, 0f, 0f), roughness = 0.45f, bump = 0.15f)
        val trim = Material.textured(Shaders.Mode.WOOD, floatArrayOf(0.5f, 0.32f, 0.18f), floatArrayOf(0.24f, 0.13f, 0.06f), floatArrayOf(20f, 240f, 0.6f, 0f), roughness = 0.4f, bump = 0.5f)

        // --- Shell, built in 3 m segments so each piece gets its own nearby lights.
        val segments = (length / spacing).toInt() + 1
        for (k in 0 until segments) {
            val za = z0 - k * spacing
            val zb = maxOf(z0 - (k + 1) * spacing, zEnd)
            if (za <= zEnd) break
            val chair = floorY + 100f
            addStatic(SceneKit.floor(-hx, hx, zb, za, floorY), tiles)
            addStatic(SceneKit.ceiling(-hx, hx, zb, za, ceilY), ceilingMat)
            addStatic(MeshData.merge(listOf(
                SceneKit.wallX(-hx, chair, ceilY, zb, za, true),
                SceneKit.wallX(hx, chair, ceilY, zb, za, false),
            )), upperWall)
            addStatic(MeshData.merge(listOf(
                SceneKit.wallX(-hx, floorY, chair, zb, za, true),
                SceneKit.wallX(hx, floorY, chair, zb, za, false),
            )), lowerWall)
            // Baseboards and chair rail (real 3D strips: they catch light and cast contact shadows).
            addStatic(MeshData.merge(listOf(
                Geometry.boxAt(-hx, floorY, zb, -hx + 1.6f, floorY + 12f, za),
                Geometry.boxAt(hx - 1.6f, floorY, zb, hx, floorY + 12f, za),
                Geometry.boxAt(-hx, chair - 2f, zb, -hx + 2.2f, chair + 4f, za),
                Geometry.boxAt(hx - 2.2f, chair - 2f, zb, hx, chair + 4f, za),
            )), trim)
        }

        // --- Ceiling lamps every 3 m: emissive panel, unshadowed spot light and a faint light shaft.
        val panelMesh = mesh(Geometry.boxAt(-30f, -1.2f, -30f, 30f, 0f, 30f))
        val housing = mesh(Geometry.boxAt(-34f, -0.6f, -34f, 34f, 0.3f, 34f))
        val beamMesh = mesh(Geometry.cone(95f, ceilY - floorY - 4f, 28, 30f))
        val housingMat = Material.pbr(0.55f, 0.55f, 0.56f, roughness = 0.35f, metallic = 1f)
        var zl = z0 - spacing / 2
        var i = 0
        while (zl > zEnd + 50f) {
            val y = ceilY - 1.5f
            val base = when {
                zl < zEnd + 450f -> 0f            // the last lamp is dead: darkness at the far end
                zl < zEnd + 750f -> 0.55f         // a failing, flickering one before it
                else -> 1f
            }
            lampBase += base
            root.add(Node(housing, housingMat).setPos(0f, ceilY - 0.3f, zl))
            val panel = Node(panelMesh, Material.emissive(1f, 0.93f, 0.82f, 3.5f * base + 0.02f)).setPos(0f, y, zl)
            root.add(panel)
            lampPanels += panel
            val beam = Node(beamMesh, Material.beam(1f, 0.9f, 0.75f, 0.035f * base)).setPos(0f, y - 1f, zl)
            root.add(beam)
            lampBeams += beam
            val light = PointLight(0f, y - 3f, zl, lampColor.copyOf(), range = 900f, dir = Vec3(0f, -1f, 0f), coneDeg = 62f, intensity = 38000f * base)
            lamps += light
            env.points += light
            zl -= spacing
            i++
        }

        // --- Main shadow-casting light: the 4th lamp, over the bench and plant.
        val mainIdx = 3.coerceAtMost(lamps.size - 1)
        val ml = lamps[mainIdx]
        env.points.remove(ml)
        env.mainType = LightType.SPOT
        env.mainPos = Vec3(ml.x, ml.y, ml.z)
        env.mainDir = Vec3(0f, -1f, 0f)
        env.mainConeOuterDeg = 62f
        env.mainConeInnerDeg = 30f
        env.mainRange = 900f
        floatArrayOf(lampColor[0] * 38000f, lampColor[1] * 38000f, lampColor[2] * 38000f).copyInto(env.mainColor)
        env.shadowNear = 5f
        env.shadowFar = 600f
        env.shadowSoftness = 3f
        env.shadowNormalOffset = 0.6f
        val propZ = ml.z

        // --- Doors on both sides, alternating.
        val rnd = Random(11)
        val doorColors = listOf(
            floatArrayOf(0.2f, 0.26f, 0.22f), floatArrayOf(0.36f, 0.12f, 0.1f),
            floatArrayOf(0.14f, 0.18f, 0.3f), floatArrayOf(0.5f, 0.46f, 0.4f),
        )
        var zd = z0 - 260f
        var side = -1f
        var doorIdx = 0
        while (zd > zEnd + 200f) {
            if (kotlin.math.abs(zd - propZ) > 90f) addDoor(side, zd, doorColors[doorIdx % doorColors.size], wood = doorIdx % 3 == 1, lightUnder = doorIdx == 4)
            doorIdx++
            zd -= 320f + rnd.nextFloat() * 160f
            side = -side
        }

        // --- End wall with closed double doors and a glowing exit sign.
        addStatic(SceneKit.wallZ(zEnd, -hx, hx, floorY, ceilY, true), upperWall)
        val endDoor = Material.pbr(0.18f, 0.2f, 0.2f, roughness = 0.5f)
        addStatic(Geometry.boxAt(-70f, floorY, zEnd, 70f, floorY + 220f, zEnd + 3f), endDoor)
        addStatic(Geometry.boxAt(-0.6f, floorY, zEnd + 3f, 0.6f, floorY + 220f, zEnd + 3.4f), Material.pbr(0.02f, 0.02f, 0.02f))
        root.add(Node(mesh(Geometry.boxAt(-18f, -6f, 0f, 18f, 6f, 4f)), Material.emissive(0.25f, 1f, 0.45f, 5f)).setPos(0f, floorY + 238f, zEnd))
        env.points += PointLight(0f, floorY + 236f, zEnd + 20f, floatArrayOf(0.25f, 1f, 0.45f), range = 300f, intensity = 900f)

        // --- Props around the shadowed pool of light.
        val bench = trim.copy().also { it.localTex = false }
        val bx = -hx + 25f
        addStatic(MeshData.merge(listOf(
            Geometry.boxAt(bx - 20f, floorY + 42f, propZ - 75f, bx + 20f, floorY + 46f, propZ + 75f),
            Geometry.boxAt(-hx + 1f, floorY + 60f, propZ - 75f, -hx + 4f, floorY + 85f, propZ + 75f),
            Geometry.boxAt(bx - 18f, floorY, propZ - 70f, bx - 14f, floorY + 42f, propZ - 66f),
            Geometry.boxAt(bx + 14f, floorY, propZ - 70f, bx + 18f, floorY + 42f, propZ - 66f),
            Geometry.boxAt(bx - 18f, floorY, propZ + 66f, bx - 14f, floorY + 42f, propZ + 70f),
            Geometry.boxAt(bx + 14f, floorY, propZ + 66f, bx + 18f, floorY + 42f, propZ + 70f),
        )), bench)
        env.addAoSphere(bx, floorY + 30f, propZ, 26f)

        // Potted plant on the right.
        val px = hx - 30f
        val pz = propZ + 60f
        root.add(Node(mesh(Geometry.cylinder(16f, 40f, 24, true, 19f)), Material.pbr(0.45f, 0.2f, 0.12f, roughness = 0.75f)).setPos(px, floorY, pz))
        root.add(Node(mesh(Geometry.cylinder(17f, 2f, 24)), Material.textured(Shaders.Mode.CONCRETE, floatArrayOf(0.15f, 0.11f, 0.08f), floatArrayOf(0.8f, 0.8f, 0.8f), floatArrayOf(0f, 0f, 0f, 0f), roughness = 1f)).setPos(px, floorY + 37f, pz))
        val leaves = ArrayList<MeshData>()
        val lr = Random(5)
        repeat(26) {
            val a = lr.nextFloat() * 6.283f
            val r = 4f + lr.nextFloat() * 16f
            val yy = floorY + 45f + lr.nextFloat() * 60f
            val m = FloatArray(16)
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, px + cos(a) * r, yy, pz + sin(a) * r)
            Matrix.rotateM(m, 0, lr.nextFloat() * 360f, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, 20f + lr.nextFloat() * 50f, 1f, 0f, 0f)
            Matrix.scaleM(m, 0, 4f, 0.5f, 13f)
            val g = 0.6f + 0.4f * lr.nextFloat()
            leaves += Geometry.sphere(1f, 10, 6).transformed(m).colored(0.16f * g, 0.38f * g, 0.12f * g)
        }
        root.add(Node(mesh(MeshData.merge(leaves)), Material.pbr(1f, 1f, 1f, roughness = 0.55f).also { it.rim = floatArrayOf(0.02f, 0.05f, 0.01f, 3f) }))
        env.addAoSphere(px, floorY + 20f, pz, 22f)

        // Fire extinguisher on the right wall and a steel bin.
        root.add(Node(mesh(Geometry.cylinder(8f, 52f, 20, true)), Material.pbr(0.7f, 0.05f, 0.03f, roughness = 0.3f)).setPos(hx - 10f, floorY + 95f, propZ - 70f))
        root.add(Node(mesh(Geometry.boxAt(-6f, -10f, -1f, 6f, 10f, 1f)), Material.pbr(0.9f, 0.9f, 0.88f, roughness = 0.6f)).setPos(hx - 1.5f, floorY + 175f, propZ - 70f).also { it.ry = 90f })
        root.add(Node(mesh(Geometry.cylinder(14f, 48f, 24, false, 15f)), Material.textured(Shaders.Mode.METAL, floatArrayOf(0.62f, 0.62f, 0.64f), floatArrayOf(1f, 1f, 1f), floatArrayOf(0f, 0f, 0f, 1f), roughness = 0.35f).also { it.doubleSided = true }).setPos(-hx + 22f, floorY, propZ - 260f))
        env.addAoSphere(-hx + 22f, floorY + 12f, propZ - 260f, 16f)

        // Long runner rug down the middle (a strong perspective line).
        val rug = Material(mode = Shaders.Mode.FABRIC, color = floatArrayOf(0.42f, 0.1f, 0.08f, 1f), color2 = floatArrayOf(0.75f, 0.6f, 0.3f), params = floatArrayOf(0f, 0f, 0f, 0f), roughness = 0.95f, decal = true, castShadow = false)
        val rz0 = z0 - 420f
        val rz1 = maxOf(z0 - 2400f, zEnd + 300f)
        addStatic(Geometry.quad(0f, floorY + 0.25f, (rz0 + rz1) / 2, Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), 80f, rz0 - rz1, uvInCm = false), rug)

        env.addRoomAo(-hx, hx, floorY, ceilY, zEnd, 30f)

        // --- Near the glass: dust in the air and a moth fluttering through the window plane.
        dustBatch = batch(160, PointBatch.STYLE_GLOW)
        dust = SceneKit.Dust(160, -w * 1.5f, w * 1.5f, -h * 0.6f, h * 0.6f, -160f, 6f, 3)
        buildMoth()
    }

    private fun addDoor(side: Float, z: Float, color: FloatArray, wood: Boolean, lightUnder: Boolean) {
        val wx = side * cw / 2
        val inward = -side
        val doorW = 92f
        val doorH = 212f
        val y0 = floorY
        // Door leaf, slightly proud of the wall.
        val leaf = Geometry.boxAt(-doorW / 2, 0f, -2f, doorW / 2, doorH, 2f)
        val mat = if (wood) Material.textured(Shaders.Mode.WOOD, floatArrayOf(0.55f, 0.36f, 0.2f), floatArrayOf(0.26f, 0.14f, 0.07f), floatArrayOf(23f, 212f, 0.5f, 1f), roughness = 0.45f).also { it.localTex = true }
        else Material.pbr(color[0], color[1], color[2], roughness = 0.38f)
        val leafNode = Node(mesh(leaf), mat).setPos(wx + inward * 1.2f, y0, z)
        leafNode.ry = 90f
        root.add(leafNode)
        // Raised panels for painted doors.
        if (!wood) {
            val panels = MeshData.merge(listOf(
                Geometry.boxAt(-34f, 118f, 1.5f, 34f, 196f, 3f),
                Geometry.boxAt(-34f, 16f, 1.5f, 34f, 100f, 3f),
            ))
            root.add(Node(mesh(panels), mat).setPos(wx + inward * 1.2f, y0, z).also { it.ry = if (side < 0) 90f else -90f })
        }
        // Frame (architrave).
        val frame = MeshData.merge(listOf(
            Geometry.boxAt(-doorW / 2 - 8f, 0f, -0.5f, -doorW / 2, doorH + 8f, 3.5f),
            Geometry.boxAt(doorW / 2, 0f, -0.5f, doorW / 2 + 8f, doorH + 8f, 3.5f),
            Geometry.boxAt(-doorW / 2 - 8f, doorH, -0.5f, doorW / 2 + 8f, doorH + 8f, 3.5f),
        ))
        root.add(Node(mesh(frame), Material.pbr(0.86f, 0.84f, 0.78f, roughness = 0.4f)).setPos(wx, y0, z).also { it.ry = if (side < 0) 90f else -90f })
        // Lever handle.
        val handle = MeshData.merge(listOf(
            Geometry.boxAt(-1.5f, -4f, 0f, 1.5f, 4f, 1.2f),
            Geometry.boxAt(-1f, -0.8f, 1.2f, 1f, 0.8f, 5f),
            Geometry.boxAt(-1f, -0.8f, 4f, 11f, 0.8f, 5.6f),
        ))
        root.add(Node(mesh(handle), Material.pbr(0.85f, 0.7f, 0.4f, roughness = 0.25f, metallic = 1f)).setPos(wx + inward * 3.2f, y0 + 100f, z + 36f * (if (side < 0) 1f else -1f)).also { it.ry = if (side < 0) 90f else -90f })
        if (lightUnder) {
            root.add(Node(mesh(Geometry.boxAt(-doorW / 2 + 2f, 0f, -0.4f, doorW / 2 - 2f, 1.2f, 0.4f)), Material.emissive(1f, 0.75f, 0.45f, 6f)).setPos(wx + inward * 0.2f, y0, z).also { it.ry = 90f })
            env.points += PointLight(wx + inward * 6f, y0 + 2f, z, floatArrayOf(1f, 0.7f, 0.4f), range = 120f, intensity = 160f)
        }
    }

    private fun buildMoth() {
        val body = Geometry.sphere(1f, 10, 8)
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.scaleM(m, 0, 0.15f, 0.15f, 0.6f)
        moth.mesh = mesh(body.transformed(m))
        moth.material = Material.pbr(0.3f, 0.24f, 0.18f, roughness = 0.9f)
        val wing = Geometry.quad(0.75f, 0f, 0f, Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), 1.5f, 1.1f, uvInCm = false)
        val wingMat = Material.pbr(0.75f, 0.68f, 0.56f, roughness = 0.95f).also { it.doubleSided = true; it.rim = floatArrayOf(0.1f, 0.08f, 0.05f, 2f) }
        wingL.mesh = mesh(wing); wingL.material = wingMat
        wingR.mesh = mesh(Geometry.quad(-0.75f, 0f, 0f, Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), 1.5f, 1.1f, uvInCm = false)); wingR.material = wingMat
        moth.add(wingL); moth.add(wingR)
        root.add(moth)
    }

    override fun update(dt: Float, time: Float, eye: Vec3) {
        // Flickering lamps (only those with a reduced base level).
        for ((idx, l) in lamps.withIndex()) {
            val base = lampBase[idx]
            if (base <= 0f || base >= 1f) continue
            val f = flicker(time + idx * 3.1f)
            val level = base * f
            l.intensity = 38000f * level
            lampPanels[idx].material.emissive.let { e -> e[0] = 3.5f * level; e[1] = 3.25f * level; e[2] = 2.9f * level }
            lampBeams[idx].material.params[0] = 0.035f * level
        }
        dust.fill(dustBatch, time, floatArrayOf(1f, 0.92f, 0.8f), 0.55f)

        // Moth: wanders on a Lissajous path that crosses the glass now and then.
        val t = time * 0.55f
        val x = sin(t * 1.3f) * w * 0.28f + sin(t * 3.1f) * 0.6f
        val y = sin(t * 0.9f + 1f) * h * 0.25f + cos(t * 4.3f) * 0.5f
        val z = -14f + 16f * (0.5f + 0.5f * sin(t * 0.7f))
        val nx = cos(t * 1.3f) * 1.3f
        val nz = cos(t * 0.7f) * 0.7f
        moth.setPos(x, y, z)
        moth.ry = Math.toDegrees(kotlin.math.atan2(nx.toDouble(), nz.toDouble())).toFloat()
        val flap = sin(time * 38f) * 55f
        wingL.rz = flap
        wingR.rz = -flap
    }

    private fun flicker(t: Float): Float {
        // Mostly on, with irregular dropouts.
        val a = sin(t * 13f) * sin(t * 7.3f + 1f) * sin(t * 2.1f)
        return if (a > 0.45f) 0.08f else if (a > 0.3f) 0.5f else 1f
    }

    override fun onTap(hit: Node?, origin: Vec3, dir: Vec3, time: Float) {
        // Tapping toggles the dead lamp at the far end.
        val idx = lampBase.indexOfFirst { it == 0f }
        if (idx < 0) return
        lampBase[idx] = 1f
        lamps[idx].intensity = 38000f
        lampPanels[idx].material.emissive.let { e -> e[0] = 3.5f; e[1] = 3.25f; e[2] = 2.9f }
        lampBeams[idx].material.params[0] = 0.035f
    }
}
