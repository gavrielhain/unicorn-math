package com.holowindow.app.engine

import android.opengl.GLES30
import android.opengl.Matrix

/** Draws a [Scene]: opaque meshes, sorted transparent meshes, additive glows, point sprites, then a screen pass. */
class SceneRenderer {
    private val main = ShaderProgram(Shaders.MAIN_VS, Shaders.MAIN_FS)
    private val points = ShaderProgram(Shaders.POINTS_VS, Shaders.POINTS_FS)
    private val screen = ShaderProgram(Shaders.SCREEN_VS, Shaders.SCREEN_FS)
    private val emptyVao = IntArray(1).also { GLES30.glGenVertexArrays(1, it, 0) }

    private val opaque = ArrayList<Node>()
    private val alpha = ArrayList<Node>()
    private val additive = ArrayList<Node>()
    private val inv = FloatArray(16)
    private val normalMat = FloatArray(9)
    private val planes = FloatArray(24)

    /** Extracts the 6 normalized frustum planes from the view-projection matrix (Gribb/Hartmann). */
    private fun extractPlanes(m: FloatArray) {
        // Row i of the column-major matrix: m[i], m[4+i], m[8+i], m[12+i]
        for (p in 0 until 6) {
            val row = p / 2
            val sign = if (p % 2 == 0) 1f else -1f
            val a = m[3] + sign * m[row]
            val b = m[7] + sign * m[4 + row]
            val c = m[11] + sign * m[8 + row]
            val d = m[15] + sign * m[12 + row]
            val len = kotlin.math.sqrt(a * a + b * b + c * c).coerceAtLeast(1e-6f)
            planes[p * 4] = a / len; planes[p * 4 + 1] = b / len; planes[p * 4 + 2] = c / len; planes[p * 4 + 3] = d / len
        }
    }

    private fun visible(n: Node): Boolean {
        val mesh = n.mesh ?: return false
        val r = mesh.radius * n.worldScale() * 1.6f + 0.5f
        val x = n.world[12]; val y = n.world[13]; val z = n.world[14]
        for (p in 0 until 6) {
            if (planes[p * 4] * x + planes[p * 4 + 1] * y + planes[p * 4 + 2] * z + planes[p * 4 + 3] < -r) return false
        }
        return true
    }

    fun render(
        scene: Scene,
        viewProj: FloatArray,
        eye: Vec3,
        time: Float,
        pxPerCm: Float,
        fade: Float,
    ) {
        val env = scene.env
        GLES30.glClearColor(env.clearColor[0], env.clearColor[1], env.clearColor[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)

        opaque.clear(); alpha.clear(); additive.clear()
        extractPlanes(viewProj)
        scene.root.forEachVisible { n ->
            if (n.mesh != null && visible(n)) when (n.material.blend) {
                Blend.OPAQUE -> opaque += n
                Blend.ALPHA -> alpha += n
                Blend.ADDITIVE -> additive += n
            }
        }
        alpha.sortByDescending { (it.worldPos() - eye).length() }

        main.use()
        main.setMat4("uViewProj", viewProj)
        main.set3f("uEye", eye)
        main.set1f("uTime", time)
        main.set3f("uAmbient", env.ambient)
        main.set3f("uLightDir0", env.lightDir0)
        main.set3f("uLightColor0", env.lightColor0)
        main.set3f("uLightDir1", env.lightDir1)
        main.set3f("uLightColor1", env.lightColor1)
        main.set3f("uPointPos", env.pointPos)
        main.set3f("uPointColor", env.pointColor)
        main.set1f("uPointRange", env.pointRange)
        main.set1f("uFogStart", env.fogStart)

        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDepthMask(true)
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

        // Point sprites (premultiplied additive).
        points.use()
        points.setMat4("uViewProj", viewProj)
        points.set1f("uPxPerCm", pxPerCm)
        points.set1f("uEyeDist", maxOf(eye.z, 1f))
        points.set3f("uEye", eye)
        points.set1f("uFogDensity", env.fogDensity)
        points.set1f("uFogStart", env.fogStart)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
        for (b in scene.batches) {
            points.set1i("uStyle", b.style)
            b.draw()
        }
        points.set1i("uStyle", scene.particles.batch.style)
        scene.particles.batch.draw()
        GLES30.glDepthMask(true)

        // Screen-space pass: vignette (a fixed "window frame" cue) and scene-switch fade.
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        screen.use()
        screen.set1f("uFade", fade)
        screen.set1f("uVignette", env.vignette)
        screen.set2f("uAspect", 1f, scene.ctx.heightCm / scene.ctx.widthCm)
        GLES30.glBindVertexArray(emptyVao[0])
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glBindVertexArray(0)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun drawNode(n: Node, env: Environment) {
        val m = n.material
        val mesh = n.mesh ?: return
        if (m.doubleSided) GLES30.glDisable(GLES30.GL_CULL_FACE) else {
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glCullFace(GLES30.GL_BACK)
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
        main.set1f("uShininess", m.shininess)
        main.set4f("uRim", m.rim)
        main.set4f("uParams", m.params)
        main.set1f("uAlpha", m.alpha)
        main.set1i("uWaveMode", m.waveMode)
        main.set4f("uWave", m.wave)
        if (m.fog) {
            main.set1f("uFogDensity", env.fogDensity)
            if (m.blend == Blend.ADDITIVE) main.set3f("uFogColor", 0f, 0f, 0f) else main.set3f("uFogColor", env.fogColor)
        } else {
            main.set1f("uFogDensity", 0f)
        }
        mesh.draw()
    }
}
