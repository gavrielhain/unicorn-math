package com.holowindow.app.engine

import android.opengl.GLES30
import android.opengl.Matrix
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Renders a [Scene] through the full pipeline:
 * shadow map -> multisampled HDR scene (opaque, transparent, additive, sprites) -> resolve ->
 * bloom (dual Kawase) -> composite (exposure, ACES, gamma, vignette, fade, dither) to the window.
 */
class SceneRenderer {
    private val main = ShaderProgram(Shaders.MAIN_VS, Shaders.MAIN_FS)
    private val depth = ShaderProgram(Shaders.DEPTH_VS, Shaders.DEPTH_FS)
    private val points = ShaderProgram(Shaders.POINTS_VS, Shaders.POINTS_FS)
    private val prefilter = ShaderProgram(Shaders.POST_VS, Shaders.BLOOM_PREFILTER_FS)
    private val down = ShaderProgram(Shaders.POST_VS, Shaders.BLOOM_DOWN_FS)
    private val up = ShaderProgram(Shaders.POST_VS, Shaders.BLOOM_UP_FS)
    private val composite = ShaderProgram(Shaders.POST_VS, Shaders.COMPOSITE_FS)
    private val emptyVao = IntArray(1).also { GLES30.glGenVertexArrays(1, it, 0) }

    private val opaque = ArrayList<Node>()
    private val alpha = ArrayList<Node>()
    private val additive = ArrayList<Node>()
    private val casters = ArrayList<Node>()
    private val inv = FloatArray(16)
    private val normalMat = FloatArray(9)
    private val planes = FloatArray(24)
    private val lightPlanes = FloatArray(24)
    private val lightVP = FloatArray(16)
    private val lightView = FloatArray(16)
    private val lightProj = FloatArray(16)
    private val eyeArr = FloatArray(3)
    private var frameTime = 0f
    private var eyeX = 0f; private var eyeY = 0f; private var eyeZ = 0f

    // Per-frame light tables (all lights) and the per-draw selection uploaded to the shader.
    private var lightCount = 0
    private var lPos = FloatArray(0)
    private var lCol = FloatArray(0)
    private var lSpot = FloatArray(0)
    private var lRange = FloatArray(0)
    private var lLum = FloatArray(0)
    private val selIdx = IntArray(Shaders.MAX_POINTS)
    private val selScore = FloatArray(Shaders.MAX_POINTS)
    private val lastSel = IntArray(Shaders.MAX_POINTS)
    private var lastSelCount = -1
    private val upPos = FloatArray(Shaders.MAX_POINTS * 3)
    private val upCol = FloatArray(Shaders.MAX_POINTS * 3)
    private val upSpot = FloatArray(Shaders.MAX_POINTS * 4)
    private val upRange = FloatArray(Shaders.MAX_POINTS)
    private val aoPlaneArr = FloatArray(Shaders.MAX_AO_PLANES * 4)
    private val aoSphereArr = FloatArray(Shaders.MAX_AO_SPHERES * 4)

    /** Number of draw calls in the last frame (debug overlay). */
    var drawCalls = 0
        private set

    /** Extracts the 6 normalized frustum planes from a view-projection matrix (Gribb/Hartmann). */
    private fun extractPlanes(m: FloatArray, out: FloatArray) {
        for (p in 0 until 6) {
            val row = p / 2
            val sign = if (p % 2 == 0) 1f else -1f
            val a = m[3] + sign * m[row]
            val b = m[7] + sign * m[4 + row]
            val c = m[11] + sign * m[8 + row]
            val d = m[15] + sign * m[12 + row]
            val len = sqrt(a * a + b * b + c * c).coerceAtLeast(1e-6f)
            out[p * 4] = a / len; out[p * 4 + 1] = b / len; out[p * 4 + 2] = c / len; out[p * 4 + 3] = d / len
        }
    }

    private fun boundRadius(n: Node): Float = (n.mesh?.radius ?: 0f) * n.worldScale() * 1.05f + 0.5f

    private fun inFrustum(n: Node, pl: FloatArray): Boolean {
        val r = boundRadius(n)
        val x = n.world[12]; val y = n.world[13]; val z = n.world[14]
        for (p in 0 until 6) {
            if (pl[p * 4] * x + pl[p * 4 + 1] * y + pl[p * 4 + 2] * z + pl[p * 4 + 3] < -r) return false
        }
        return true
    }

    private fun dist2ToEye(n: Node): Float {
        val dx = n.world[12] - eyeX; val dy = n.world[13] - eyeY; val dz = n.world[14] - eyeZ
        return dx * dx + dy * dy + dz * dz
    }

    fun render(
        scene: Scene,
        viewProj: FloatArray,
        eye: Vec3,
        time: Float,
        pxPerCm: Float,
        fade: Float,
        targets: RenderTargets,
        quality: Quality,
        screenW: Int,
        screenH: Int,
    ) {
        val env = scene.env
        eyeX = eye.x; eyeY = eye.y; eyeZ = eye.z
        eyeArr[0] = eye.x; eyeArr[1] = eye.y; eyeArr[2] = eye.z
        drawCalls = 0
        frameTime = time

        // ---- Collect and sort visible nodes.
        opaque.clear(); alpha.clear(); additive.clear(); casters.clear()
        extractPlanes(viewProj, planes)
        val shadowsOn = env.shadows && quality.shadows && env.mainType != LightType.NONE && targets.shadowFbo != 0
        if (shadowsOn) {
            computeLightVP(env)
            extractPlanes(lightVP, lightPlanes)
        } else {
            Matrix.setIdentityM(lightVP, 0)
        }
        scene.root.forEachVisible { n ->
            if (n.mesh != null) {
                if (shadowsOn && n.material.castShadow && n.material.blend == Blend.OPAQUE && inFrustum(n, lightPlanes)) casters += n
                if (inFrustum(n, planes)) when (n.material.blend) {
                    Blend.OPAQUE -> opaque += n
                    Blend.ALPHA -> alpha += n
                    Blend.ADDITIVE -> additive += n
                }
            }
        }
        // Front to back for early depth rejection; transparent back to front.
        opaque.sortBy { dist2ToEye(it) }
        alpha.sortByDescending { dist2ToEye(it) }

        // ---- Shadow pass.
        if (shadowsOn) renderShadowMap(targets)

        // ---- Main HDR pass.
        val offscreen = targets.sceneFbo != 0
        val outScale = if (offscreen) targets.outScale else 1f
        if (offscreen) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, targets.sceneFbo)
            GLES30.glViewport(0, 0, targets.width, targets.height)
        } else {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, screenW, screenH)
        }
        GLES30.glClearColor(lin(env.clearColor[0]) * outScale, lin(env.clearColor[1]) * outScale, lin(env.clearColor[2]) * outScale, 1f)
        GLES30.glDepthMask(true)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)

        main.use()
        setFrameUniforms(env, viewProj, time, outScale, shadowsOn, targets, quality)
        prepareLights(env)
        lastSelCount = -1

        GLES30.glDisable(GLES30.GL_BLEND)
        for (n in opaque) drawNode(n, env)

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        for (n in alpha) {
            GLES30.glDepthMask(n.material.depthWrite)
            drawNode(n, env)
        }
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glDepthMask(false)
        for (n in additive) drawNode(n, env)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)

        // Point sprites (premultiplied additive).
        points.use()
        points.setMat4("uViewProj", viewProj)
        points.set1f("uPxPerCm", pxPerCm * (if (offscreen) targets.width.toFloat() / screenW else 1f))
        points.set1f("uEyeDist", max(eye.z, 1f))
        points.set3f("uEye", eye)
        points.set1f("uFogDensity", env.fogDensity)
        points.set1f("uFogStart", env.fogStart)
        points.set1f("uOutScale", outScale)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
        for (b in scene.batches) {
            if (b.count == 0) continue
            points.set1i("uStyle", b.style)
            points.set1f("uIntensity", b.intensity)
            b.draw(); drawCalls++
        }
        val pb = scene.particles.batch
        if (pb.count > 0) {
            points.set1i("uStyle", pb.style)
            points.set1f("uIntensity", pb.intensity)
            pb.draw(); drawCalls++
        }
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)

        if (!offscreen) return

        // ---- Resolve MSAA.
        GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, targets.sceneFbo)
        GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, targets.resolveFbo)
        GLES30.glBlitFramebuffer(
            0, 0, targets.width, targets.height, 0, 0, targets.width, targets.height,
            GLES30.GL_COLOR_BUFFER_BIT, GLES30.GL_NEAREST,
        )
        // Tell tilers that the multisampled data does not need to be written back.
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, targets.sceneFbo)
        GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 2, INVALIDATE_ATTACHMENTS, 0)

        GLES30.glBindVertexArray(emptyVao[0])

        // ---- Bloom.
        val bloomOn = quality.bloom && env.bloomStrength > 0f && targets.bloomLevels > 0
        if (bloomOn) renderBloom(targets, env)

        // ---- Composite to the window.
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, screenW, screenH)
        composite.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, targets.resolveTex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (targets.bloomLevels > 0) targets.bloomTex[0] else targets.resolveTex)
        composite.set1i("uScene", 0)
        composite.set1i("uBloom", 1)
        composite.set1f("uInvOutScale", 1f / targets.outScale)
        composite.set1f("uBloomStrength", if (bloomOn) env.bloomStrength / targets.bloomLevels else 0f)
        composite.set1f("uExposure", env.exposure)
        composite.set1f("uVignette", env.vignette)
        composite.set1f("uFade", fade)
        composite.set2f("uAspect", 1f, 1f)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        drawCalls++
        GLES30.glBindVertexArray(0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    }

    private fun renderBloom(t: RenderTargets, env: Environment) {
        // Prefilter: full-res resolve -> half-res level 0.
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, t.bloomFbo[0])
        GLES30.glViewport(0, 0, t.bloomW[0], t.bloomH[0])
        prefilter.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t.resolveTex)
        prefilter.set1i("uTex", 0)
        prefilter.set2f("uTexel", 1f / t.width, 1f / t.height)
        prefilter.set1f("uThreshold", env.bloomThreshold)
        prefilter.set1f("uInvOutScale", 1f / t.outScale)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        // Downsample chain.
        down.use()
        down.set1i("uTex", 0)
        for (i in 1 until t.bloomLevels) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, t.bloomFbo[i])
            GLES30.glViewport(0, 0, t.bloomW[i], t.bloomH[i])
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t.bloomTex[i - 1])
            down.set2f("uTexel", 1f / t.bloomW[i - 1], 1f / t.bloomH[i - 1])
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        }
        // Upsample and accumulate back to level 0.
        up.use()
        up.set1i("uTex", 0)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
        for (i in t.bloomLevels - 1 downTo 1) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, t.bloomFbo[i - 1])
            GLES30.glViewport(0, 0, t.bloomW[i - 1], t.bloomH[i - 1])
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t.bloomTex[i])
            up.set2f("uTexel", 1f / t.bloomW[i], 1f / t.bloomH[i])
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        }
        GLES30.glDisable(GLES30.GL_BLEND)
        drawCalls += t.bloomLevels * 2
    }

    // ------------------------------------------------------------------ shadows

    private fun computeLightVP(env: Environment) {
        val d = env.mainDir.normalized()
        val upV = if (kotlin.math.abs(d.y) > 0.9f) Vec3(0f, 0f, -1f) else Vec3(0f, 1f, 0f)
        when (env.mainType) {
            LightType.DIRECTIONAL -> {
                val c = env.shadowCenter
                val r = env.shadowRadius
                val e = c - d * (r * 2f)
                Matrix.setLookAtM(lightView, 0, e.x, e.y, e.z, c.x, c.y, c.z, upV.x, upV.y, upV.z)
                Matrix.orthoM(lightProj, 0, -r, r, -r, r, 0.1f, r * 4f)
            }
            LightType.SPOT -> {
                val p = env.mainPos
                Matrix.setLookAtM(lightView, 0, p.x, p.y, p.z, p.x + d.x, p.y + d.y, p.z + d.z, upV.x, upV.y, upV.z)
                val fov = min(env.mainConeOuterDeg * 2f + 6f, 165f)
                Matrix.perspectiveM(lightProj, 0, fov, 1f, env.shadowNear, env.shadowFar)
            }
            else -> {
                // Point light: aim a shadow frustum from the light at the region of interest.
                val p = env.mainPos
                val c = env.shadowCenter
                val to = c - p
                val dist = max(to.length(), 1f)
                val dn = to * (1f / dist)
                val u2 = if (kotlin.math.abs(dn.y) > 0.9f) Vec3(0f, 0f, -1f) else Vec3(0f, 1f, 0f)
                Matrix.setLookAtM(lightView, 0, p.x, p.y, p.z, c.x, c.y, c.z, u2.x, u2.y, u2.z)
                val fov = min(Math.toDegrees(2.0 * atan((env.shadowRadius / dist).toDouble())).toFloat() + 6f, 165f)
                Matrix.perspectiveM(lightProj, 0, fov, 1f, env.shadowNear, env.shadowFar)
            }
        }
        Matrix.multiplyMM(lightVP, 0, lightProj, 0, lightView, 0)
    }

    private fun renderShadowMap(t: RenderTargets) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, t.shadowFbo)
        GLES30.glViewport(0, 0, t.shadowSize, t.shadowSize)
        GLES30.glDepthMask(true)
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glDisable(GLES30.GL_BLEND)
        // Single-sided walls must cast too, so no culling; slope-scaled offset prevents acne.
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glPolygonOffset(1.6f, 4f)
        depth.use()
        depth.setMat4("uLightVP", lightVP)
        depth.set1f("uTime", frameTime)
        for (n in casters) {
            val m = n.material
            depth.setMat4("uModel", n.world)
            depth.set1i("uWaveMode", m.waveMode)
            depth.set4f("uWave", m.wave)
            n.mesh?.draw()
            drawCalls++
        }
        GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, INVALIDATE_COLOR, 0)
    }

    // ------------------------------------------------------------------ uniforms

    private fun setFrameUniforms(
        env: Environment, viewProj: FloatArray, time: Float, outScale: Float,
        shadowsOn: Boolean, t: RenderTargets, quality: Quality,
    ) {
        main.setMat4("uViewProj", viewProj)
        main.set3f("uEye", eyeArr)
        main.set1f("uTime", time)
        main.set1f("uOutScale", outScale)
        main.set3f("uSkyColor", env.sky)
        main.set3f("uGroundColor", env.ground)
        main.set1i("uMainType", env.mainType.ordinal)
        main.set3f("uMainPos", env.mainPos)
        main.set3f("uMainDir", env.mainDir.normalized())
        main.set3f("uMainColor", env.mainColor)
        main.set2f("uMainCone", cos(Math.toRadians(env.mainConeOuterDeg.toDouble())).toFloat(), cos(Math.toRadians(env.mainConeInnerDeg.toDouble())).toFloat())
        main.set1f("uMainRange", env.mainRange)
        main.set3f("uFillDir", env.fillDir.normalized())
        main.set3f("uFillColor", env.fillColor)

        main.setMat4("uShadowVP", lightVP)
        main.set1f("uShadowOn", if (shadowsOn) 1f else 0f)
        main.set1f("uShadowSoft", env.shadowSoftness * quality.shadowTaps * t.shadowSize / 2048f + 1f)
        main.set2f("uShadowTexel", 1f / t.shadowSize, 1f / t.shadowSize)
        main.set1f("uShadowNormalOffset", env.shadowNormalOffset)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t.shadowTex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        main.set1i("uShadowMap", 1)

        val np = min(env.aoPlanes.size, Shaders.MAX_AO_PLANES)
        for (i in 0 until np) env.aoPlanes[i].copyInto(aoPlaneArr, i * 4, 0, 4)
        main.set1i("uNumAoPlanes", np)
        main.set4fv("uAoPlanes", np, aoPlaneArr)
        main.set1f("uAoPlaneRadius", env.aoPlaneRadius)
        val ns = min(env.aoSpheres.size, Shaders.MAX_AO_SPHERES)
        for (i in 0 until ns) env.aoSpheres[i].copyInto(aoSphereArr, i * 4, 0, 4)
        main.set1i("uNumAoSpheres", ns)
        main.set4fv("uAoSpheres", ns, aoSphereArr)

        main.set1f("uFogStart", env.fogStart)
    }

    private fun prepareLights(env: Environment) {
        val n = env.points.size
        if (lPos.size < n * 3) {
            lPos = FloatArray(n * 3); lCol = FloatArray(n * 3); lSpot = FloatArray(n * 4)
            lRange = FloatArray(n); lLum = FloatArray(n)
        }
        lightCount = n
        for (i in 0 until n) {
            val l = env.points[i]
            lPos[i * 3] = l.x; lPos[i * 3 + 1] = l.y; lPos[i * 3 + 2] = l.z
            val r = l.color[0] * l.intensity; val g = l.color[1] * l.intensity; val b = l.color[2] * l.intensity
            lCol[i * 3] = r; lCol[i * 3 + 1] = g; lCol[i * 3 + 2] = b
            lLum[i] = 0.2126f * r + 0.7152f * g + 0.0722f * b
            if (l.coneDeg >= 179f) {
                lSpot[i * 4] = 0f; lSpot[i * 4 + 1] = -1f; lSpot[i * 4 + 2] = 0f; lSpot[i * 4 + 3] = -2f
            } else {
                val d = l.dir.normalized()
                lSpot[i * 4] = d.x; lSpot[i * 4 + 1] = d.y; lSpot[i * 4 + 2] = d.z
                lSpot[i * 4 + 3] = cos(Math.toRadians(l.coneDeg.toDouble())).toFloat()
            }
            lRange[i] = l.range
        }
    }

    /** Picks the (up to 8) most relevant point lights for this node's bounding sphere. */
    private fun selectLights(nd: Node) {
        var count = 0
        if (lightCount > 0) {
            val cx = nd.world[12]; val cy = nd.world[13]; val cz = nd.world[14]
            val r = boundRadius(nd)
            for (i in 0 until lightCount) {
                val dx = lPos[i * 3] - cx; val dy = lPos[i * 3 + 1] - cy; val dz = lPos[i * 3 + 2] - cz
                val d = max(sqrt(dx * dx + dy * dy + dz * dz) - r, 0f)
                val range = lRange[i]
                if (d >= range) continue
                val x = d / range
                val score = lLum[i] * (1f - x * x) / (d * d + 400f)
                if (score <= 0f) continue
                // Insertion into the small sorted top-k list.
                var pos = count
                if (count < Shaders.MAX_POINTS) count++ else if (score <= selScore[count - 1]) continue else pos = count - 1
                while (pos > 0 && selScore[pos - 1] < score) {
                    selScore[pos] = selScore[pos - 1]; selIdx[pos] = selIdx[pos - 1]; pos--
                }
                selScore[pos] = score; selIdx[pos] = i
            }
        }
        if (count == lastSelCount) {
            var same = true
            for (k in 0 until count) if (selIdx[k] != lastSel[k]) { same = false; break }
            if (same) return
        }
        for (k in 0 until count) {
            val i = selIdx[k]
            lastSel[k] = i
            System.arraycopy(lPos, i * 3, upPos, k * 3, 3)
            System.arraycopy(lCol, i * 3, upCol, k * 3, 3)
            System.arraycopy(lSpot, i * 4, upSpot, k * 4, 4)
            upRange[k] = lRange[i]
        }
        lastSelCount = count
        main.set1i("uNumPoints", count)
        main.set3fv("uPointPos", count, upPos)
        main.set3fv("uPointColor", count, upCol)
        main.set4fv("uPointSpot", count, upSpot)
        main.set1fv("uPointRange", count, upRange)
    }

    private fun drawNode(n: Node, env: Environment) {
        val m = n.material
        val mesh = n.mesh ?: return
        if (m.doubleSided) GLES30.glDisable(GLES30.GL_CULL_FACE) else {
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glCullFace(GLES30.GL_BACK)
        }
        if (m.decal) {
            GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
            GLES30.glPolygonOffset(-1f, -4f)
        } else {
            GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
        }
        main.setMat4("uModel", n.world)
        if (Matrix.invertM(inv, 0, n.world, 0)) {
            // Normal matrix = transpose(inverse(model)) upper 3x3, column-major.
            for (c in 0..2) for (r in 0..2) normalMat[c * 3 + r] = inv[r * 4 + c]
        } else {
            for (c in 0..2) for (r in 0..2) normalMat[c * 3 + r] = n.world[c * 4 + r]
        }
        main.setMat3("uNormalMat", normalMat)
        main.set1i("uMode", m.mode)
        main.set4f("uColor", m.color)
        main.set3f("uColor2", m.color2)
        main.set3f("uEmissive", m.emissive)
        main.set1f("uSpecular", m.specular)
        main.set1f("uRoughness", m.effectiveRoughness)
        main.set1f("uMetallic", m.metallic)
        main.set4f("uRim", m.rim)
        main.set4f("uParams", m.params)
        main.set4f("uParams2", m.params2)
        main.set1f("uAlpha", m.alpha)
        main.set1i("uTexSpace", if (m.uvTex) 2 else if (m.localTex) 1 else 0)
        main.set1f("uBump", m.bump)
        main.set1f("uReceiveShadow", if (m.receiveShadow) 1f else 0f)
        main.set1i("uWaveMode", m.waveMode)
        main.set4f("uWave", m.wave)
        if (m.fog) {
            main.set1f("uFogDensity", env.fogDensity)
            if (m.blend == Blend.ADDITIVE) main.set3f("uFogColor", 0f, 0f, 0f) else main.set3f("uFogColor", env.fogColor)
        } else {
            main.set1f("uFogDensity", 0f)
        }
        if (m.mode != Shaders.Mode.UNLIT && m.mode != Shaders.Mode.BLOB && m.mode != Shaders.Mode.BEAM) selectLights(n)
        mesh.draw()
        drawCalls++
    }

    private fun lin(c: Float): Float = Math.pow(c.toDouble(), 2.2).toFloat()

    companion object {
        private val INVALIDATE_ATTACHMENTS = intArrayOf(GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_DEPTH_ATTACHMENT)
        private val INVALIDATE_COLOR = intArrayOf(GLES30.GL_COLOR_ATTACHMENT0)
    }
}
