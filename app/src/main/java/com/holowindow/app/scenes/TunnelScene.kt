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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * An old arched stone mine tunnel at real scale: rails and sleepers running into the dark,
 * timber supports, puddles, wall torches with flickering light and rising embers, thick depth fog
 * and a faint cold glow at the far end.
 */
class TunnelScene(ctx: SceneContext) : Scene(ctx) {
    private val floorY = -140f
    private val halfW = 150f
    private val wallH = 190f
    private val length = 3600f * ctx.depthScale.coerceIn(0.6f, 1.5f)
    private val reveal = 5f
    private val z0 = -reveal

    private class Torch(val light: PointLight, val x: Float, val y: Float, val z: Float, val phase: Float, val main: Boolean)

    private val torches = ArrayList<Torch>()
    private lateinit var flames: PointBatch
    private lateinit var embers: PointBatch
    private lateinit var endGlow: PointBatch
    private val ex = FloatArray(EMBERS); private val ey = FloatArray(EMBERS); private val ez = FloatArray(EMBERS)
    private val evx = FloatArray(EMBERS); private val evy = FloatArray(EMBERS); private val evz = FloatArray(EMBERS)
    private val eLife = FloatArray(EMBERS); private val eMax = FloatArray(EMBERS)
    private val rnd = Random(7)
    private var mainBase = 0f

    override fun build() {
        val fog = floatArrayOf(0.025f, 0.022f, 0.02f)
        floatArrayOf(0.004f, 0.004f, 0.005f).copyInto(env.clearColor)
        fog.copyInto(env.fogColor)
        env.fogDensity = 0.0008f
        env.fogStart = 120f
        env.setAmbient(floatArrayOf(0.01f, 0.012f, 0.018f), floatArrayOf(0.012f, 0.009f, 0.006f))
        env.exposure = 1.6f
        env.bloomStrength = 0.6f
        env.bloomThreshold = 1.0f
        env.vignette = 0.35f

        val zEnd = z0 - length

        // --- Opening in a rough stone wall, flush with the screen edges.
        val stoneNear = Material.textured(Shaders.Mode.STONE, floatArrayOf(0.4f, 0.37f, 0.33f), floatArrayOf(0.3f, 0.28f, 0.26f), floatArrayOf(22f, 14f, 0.6f, 0.2f), roughness = 0.9f, bump = 0.5f)
        addStatic(SceneKit.reveal(w, h, reveal), stoneNear)

        // --- Vaulted stone tube, in segments (for culling and per-segment light selection).
        val prof = ArrayList<Float>()
        prof += halfW; prof += floorY
        prof += halfW; prof += floorY + wallH
        val arcSeg = 16
        for (i in 1 until arcSeg) {
            val a = PI.toFloat() * i / arcSeg
            prof += cos(a) * halfW; prof += floorY + wallH + sin(a) * halfW * 0.85f
        }
        prof += -halfW; prof += floorY + wallH
        prof += -halfW; prof += floorY
        val profile = prof.toFloatArray()
        val stone = Material.textured(Shaders.Mode.STONE, floatArrayOf(0.42f, 0.38f, 0.33f), floatArrayOf(0.28f, 0.27f, 0.25f), floatArrayOf(48f, 30f, 1.6f, 0.7f), roughness = 0.85f, bump = 1.2f).also { it.uvTex = true }
        val ground = Material.textured(Shaders.Mode.CONCRETE, floatArrayOf(0.26f, 0.22f, 0.18f), floatArrayOf(0.6f, 0.55f, 0.5f), floatArrayOf(0f, 0f, 0f, 0f), roughness = 0.95f, bump = 1.5f)
        val segLen = 300f
        var z = z0
        while (z > zEnd + 1f) {
            val zb = maxOf(z - segLen, zEnd)
            addStatic(Geometry.extrude(profile, z, zb, 2), stone)
            addStatic(SceneKit.floor(-halfW, halfW, zb, z, floorY), ground)
            z = zb
        }
        // End wall: a dark rock face with a cold glow leaking through a gap.
        addStatic(SceneKit.wallZ(zEnd, -halfW, halfW, floorY, floorY + wallH + halfW, true), stone.copy().also { it.uvTex = false })
        endGlow = batch(4, PointBatch.STYLE_GLOW).also { it.intensity = 2.5f }
        endGlow.add(0f, floorY + 90f, zEnd + 5f, 0.45f, 0.6f, 1f, 0.8f, 260f)
        endGlow.add(0f, floorY + 60f, zEnd + 5f, 0.6f, 0.75f, 1f, 0.9f, 120f)
        env.points += PointLight(0f, floorY + 70f, zEnd + 60f, floatArrayOf(0.45f, 0.6f, 1f), range = 500f, intensity = 2200f)

        // --- Rails on sleepers: long converging lines.
        val rail = Material.textured(Shaders.Mode.METAL, floatArrayOf(0.38f, 0.3f, 0.26f), floatArrayOf(1f, 1f, 1f), floatArrayOf(0f, 0f, 0f, 1f), roughness = 0.4f)
        val sleeperMat = Material.textured(Shaders.Mode.WOOD, floatArrayOf(0.3f, 0.22f, 0.15f), floatArrayOf(0.12f, 0.08f, 0.05f), floatArrayOf(18f, 160f, 0.4f, 0f), roughness = 0.9f, bump = 1f)
        val gauge = 60f
        z = z0 - 40f
        while (z > zEnd + 40f) {
            val zb = maxOf(z - segLen, zEnd + 40f)
            addStatic(MeshData.merge(listOf(
                Geometry.boxAt(-gauge / 2 - 3f, floorY + 12f, zb, -gauge / 2 + 3f, floorY + 20f, z),
                Geometry.boxAt(gauge / 2 - 3f, floorY + 12f, zb, gauge / 2 + 3f, floorY + 20f, z),
            )), rail)
            val sl = ArrayList<MeshData>()
            var sz = z - 20f
            while (sz > zb) {
                val jitter = (rnd.nextFloat() - 0.5f) * 6f
                sl += Geometry.boxAt(-55f + jitter, floorY, sz - 10f, 55f + jitter, floorY + 12f, sz + 10f)
                sz -= 62f
            }
            addStatic(MeshData.merge(sl), sleeperMat)
            z = zb
        }

        // --- Timber supports every 5 m.
        val timber = Material.textured(Shaders.Mode.WOOD, floatArrayOf(0.36f, 0.25f, 0.15f), floatArrayOf(0.14f, 0.09f, 0.05f), floatArrayOf(25f, 400f, 0.35f, 1f), roughness = 0.85f, bump = 1.2f)
        var zs = z0 - 260f
        while (zs > zEnd + 200f) {
            addStatic(MeshData.merge(listOf(
                Geometry.boxAt(-halfW + 4f, floorY, zs - 12f, -halfW + 26f, floorY + wallH + 18f, zs + 12f),
                Geometry.boxAt(halfW - 26f, floorY, zs - 12f, halfW - 4f, floorY + wallH + 18f, zs + 12f),
                Geometry.boxAt(-halfW + 4f, floorY + wallH + 18f, zs - 13f, halfW - 4f, floorY + wallH + 42f, zs + 13f),
            )), timber)
            env.addAoSphere(-halfW + 15f, floorY + 20f, zs, 22f)
            env.addAoSphere(halfW - 15f, floorY + 20f, zs, 22f)
            zs -= 500f
        }

        // --- Puddles (glossy, dark, slightly above the ground).
        val puddle = Material.pbr(0.02f, 0.025f, 0.03f, roughness = 0.05f).also { it.specular = 0.8f; it.decal = true; it.castShadow = false; it.blend = com.holowindow.app.engine.Blend.ALPHA; it.alpha = 0.55f; it.depthWrite = false }
        for ((px, pz, sx, sz) in listOf(floatArrayOf(-80f, -520f, 70f, 120f), floatArrayOf(45f, -980f, 90f, 60f), floatArrayOf(-30f, -1500f, 120f, 90f), floatArrayOf(90f, -2100f, 60f, 140f))) {
            val m = Geometry.sphere(1f, 24, 4)
            val s = FloatArray(16)
            Matrix.setIdentityM(s, 0)
            Matrix.translateM(s, 0, px, floorY + 0.4f, pz)
            Matrix.scaleM(s, 0, sx / 2, 0.05f, sz / 2)
            addStatic(m.transformed(s), puddle)
        }

        // --- Torches on alternating walls.
        flames = batch(64, PointBatch.STYLE_GLOW).also { it.intensity = 7f }
        embers = batch(EMBERS, PointBatch.STYLE_GLOW).also { it.intensity = 5f }
        val bracket = Material.pbr(0.18f, 0.16f, 0.15f, roughness = 0.55f, metallic = 1f)
        val stick = Material.pbr(0.25f, 0.16f, 0.09f, roughness = 0.9f)
        var zt = z0 - 140f
        var side = -1f
        var idx = 0
        while (zt > zEnd + 300f) {
            val tx = side * (halfW - 22f)
            val ty = floorY + 165f
            root.add(Node(mesh(Geometry.boxAt(-3f, -3f, -3f, 3f, 3f, 3f)), bracket).setPos(side * (halfW - 3f), ty - 18f, zt).also { it.sx = 2f })
            root.add(Node(mesh(Geometry.cylinder(2.2f, 38f, 10, true, 3.2f)), stick).setPos(tx + side * 6f, ty - 36f, zt).also { it.rz = side * 18f })
            val isMain = idx == 2
            val light = PointLight(tx, ty + 6f, zt, floatArrayOf(1f, 0.52f, 0.18f), range = 750f, intensity = 20000f)
            if (!isMain) env.points += light
            torches += Torch(light, tx, ty, zt, rnd.nextFloat() * 10f, isMain)
            if (isMain) {
                env.mainType = LightType.POINT
                env.mainPos = Vec3(tx, ty + 6f, zt)
                env.shadowCenter = Vec3(-side * 40f, floorY + 60f, zt - 150f)
                env.shadowRadius = 260f
                env.shadowNear = 5f
                env.shadowFar = 900f
                env.mainRange = 750f
                env.shadowSoftness = 2.5f
                env.shadowNormalOffset = 0.8f
                mainBase = 20000f
            }
            zt -= 470f
            side = -side
            idx++
        }
        for (i in 0 until EMBERS) eLife[i] = -1f
        env.addRoomAo(-halfW, halfW, floorY, floorY + wallH + halfW, zEnd, 30f)
        env.aoPlanes.removeAt(1) // no flat ceiling plane in a vault
    }

    override fun update(dt: Float, time: Float, eye: Vec3) {
        flames.clear()
        for (t in torches) {
            val f = flicker(time * 1.3f + t.phase)
            val dx = sin(time * 2.1f + t.phase) * 1.2f
            t.light.intensity = 20000f * f
            t.light.x = t.x + dx * 0.5f
            if (t.main) {
                env.mainPos = Vec3(t.x + dx * 0.5f, t.y + 6f, t.z)
                floatArrayOf(1f * mainBase * f, 0.52f * mainBase * f, 0.18f * mainBase * f).copyInto(env.mainColor)
            }
            // Flame: layered glowing sprites, tallest in the middle.
            for (k in 0 until 5) {
                val kk = k / 4f
                val wob = sin(time * (9f + k * 3f) + t.phase + k) * (0.8f + kk * 1.6f)
                val size = (16f - k * 2.6f) * (0.85f + 0.3f * f)
                flames.add(t.x + wob * 0.6f, t.y + k * 2.6f * (0.8f + 0.4f * f), t.z, 1f, 0.38f + 0.3f * kk, 0.1f + 0.12f * kk, 0.6f - kk * 0.3f, size)
            }
            flames.add(t.x, t.y + 3f, t.z, 1f, 0.85f, 0.55f, 0.9f, 4f)
        }
        updateEmbers(dt, time)
    }

    private fun updateEmbers(dt: Float, time: Float) {
        embers.clear()
        // Spawn embers from the torches and from just behind the window (drifting through the glass).
        val spawnPerFrame = 2
        repeat(spawnPerFrame) {
            for (i in 0 until EMBERS) {
                if (eLife[i] > 0f) continue
                if (rnd.nextFloat() < 0.12f) {
                    ex[i] = (rnd.nextFloat() - 0.5f) * w * 0.8f
                    ey[i] = -h * 0.6f + rnd.nextFloat() * h * 0.4f
                    ez[i] = -60f + rnd.nextFloat() * 30f
                    evx[i] = (rnd.nextFloat() - 0.5f) * 2f
                    evy[i] = 2f + rnd.nextFloat() * 3f
                    evz[i] = 3f + rnd.nextFloat() * 6f
                } else {
                    val t = torches[rnd.nextInt(torches.size)]
                    ex[i] = t.x; ey[i] = t.y + 14f; ez[i] = t.z
                    evx[i] = (rnd.nextFloat() - 0.5f) * 12f
                    evy[i] = 18f + rnd.nextFloat() * 25f
                    evz[i] = (rnd.nextFloat() - 0.5f) * 12f
                }
                eMax[i] = 2f + rnd.nextFloat() * 3f
                eLife[i] = eMax[i]
                break
            }
        }
        for (i in 0 until EMBERS) {
            if (eLife[i] <= 0f) continue
            eLife[i] -= dt
            val sway = sin(time * 3f + i) * 4f
            ex[i] += (evx[i] + sway) * dt; ey[i] += evy[i] * dt; ez[i] += evz[i] * dt
            evy[i] *= 1f - 0.3f * dt
            val a = (eLife[i] / eMax[i]).coerceIn(0f, 1f)
            val blink = 0.6f + 0.4f * sin(time * 20f + i * 1.7f)
            embers.add(ex[i], ey[i], ez[i], 1f, 0.45f, 0.12f, a * blink, if (ez[i] > -80f) 0.07f + 0.05f * a else 0.25f + 0.15f * a)
        }
    }

    private fun flicker(t: Float): Float =
        0.78f + 0.12f * sin(t * 7.3f) + 0.07f * sin(t * 13.7f + 1.3f) + 0.05f * sin(t * 29.1f + 0.4f)

    override fun onTap(hit: Node?, origin: Vec3, dir: Vec3, time: Float) {
        // A gust: every torch flares and throws a shower of sparks.
        for (t in torches) burstTorch(t)
    }

    private fun burstTorch(t: Torch) {
        particles.gravity = Vec3(0f, 25f, 0f)
        particles.drag = 1.5f
        particles.batch.intensity = 5f
        particles.burst(Vec3(t.x, t.y + 10f, t.z), floatArrayOf(1f, 0.5f, 0.15f), 25, 60f, 0.5f, 1.6f)
    }

    companion object {
        private const val EMBERS = 140
    }
}
