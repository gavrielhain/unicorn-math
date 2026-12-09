package com.holowindow.app

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.os.SystemClock
import android.util.Log
import com.holowindow.app.data.AppSettings
import com.holowindow.app.data.Themes
import com.holowindow.app.engine.Projection
import com.holowindow.app.engine.Scene
import com.holowindow.app.engine.SceneContext
import com.holowindow.app.engine.SceneRenderer
import com.holowindow.app.engine.Vec3
import com.holowindow.app.scenes.SceneRegistry
import com.holowindow.app.tracking.HeadPoseProvider
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * GL thread entry point. Each frame: read the fused eye position, update the scene, build the
 * off-axis projection for the physical screen and render.
 */
class HoloRenderer(
    private val pose: HeadPoseProvider,
    private val xdpi: Float,
    private val ydpi: Float,
) : GLSurfaceView.Renderer {
    @Volatile var settings = AppSettings()
    @Volatile var fps = 0f
        private set
    @Volatile var sceneIndex = 0
        private set

    private var renderer: SceneRenderer? = null
    private var scene: Scene? = null
    private var pendingIndex = -1
    private var widthPx = 1
    private var heightPx = 1
    private var widthCm = 7f
    private var heightCm = 15f
    private var builtDepth = -1f
    private var builtTheme = -1
    private var changeSince = 0L
    private var fade = 1f
    private var time = 0f
    private var lastNs = 0L
    private var fpsFrames = 0
    private var fpsStart = 0L
    private var eye = Vec3(0f, 0f, 40f)
    private val viewProj = FloatArray(16)

    fun initialScene(i: Int) { sceneIndex = i.mod(SceneRegistry.count) }

    /** Must run on the GL thread (via queueEvent). */
    fun switchScene(index: Int) {
        pendingIndex = index.mod(SceneRegistry.count)
    }

    /** Tap at view pixel coordinates. Must run on the GL thread (via queueEvent). */
    fun tap(xPx: Float, yPx: Float) {
        val sc = scene ?: return
        // The tap point on the physical screen plane, then a ray from the eye through it.
        val p = Vec3((xPx / widthPx - 0.5f) * widthCm, (0.5f - yPx / heightPx) * heightCm, 0f)
        val dir = (p - eye).normalized()
        sc.onTap(sc.pick(eye, dir), eye, dir, time)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // A new context means all GL objects are gone: rebuild everything.
        scene = null
        renderer = SceneRenderer()
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        lastNs = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        widthPx = width.coerceAtLeast(1)
        heightPx = height.coerceAtLeast(1)
        // Physical size of the rendered area in centimeters.
        widthCm = widthPx / xdpi * 2.54f
        heightCm = heightPx / ydpi * 2.54f
        rebuildScene()
    }

    private fun rebuildScene() {
        scene?.release()
        val s = settings
        builtDepth = s.sceneDepth
        builtTheme = s.theme
        val ctx = SceneContext(widthCm, heightCm, s.sceneDepth, Themes.get(s.theme), widthPx / widthCm)
        scene = try {
            SceneRegistry.create(sceneIndex, ctx).also { it.build() }
        } catch (e: Exception) {
            Log.e("HoloRenderer", "Scene build failed", e)
            null
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val frameStart = SystemClock.elapsedRealtimeNanos()
        val dt = if (lastNs == 0L) 0.016f else ((frameStart - lastNs) / 1e9f).coerceIn(0f, 0.05f)
        lastNs = frameStart
        time += dt
        countFps()

        val s = settings
        // Rebuild after depth/theme changes once the slider has settled.
        if (s.sceneDepth != builtDepth || s.theme != builtTheme) {
            if (changeSince == 0L) changeSince = frameStart
            if (frameStart - changeSince > 300_000_000L) { changeSince = 0L; rebuildScene() }
        } else changeSince = 0L

        // Scene switching with a quick fade through black.
        if (pendingIndex >= 0) {
            fade = (fade + dt * 6f).coerceAtMost(1f)
            if (fade >= 1f) {
                sceneIndex = pendingIndex
                pendingIndex = -1
                rebuildScene()
            }
        } else {
            fade = (fade - dt * 3f).coerceAtLeast(0f)
        }

        eye = pose.update(dt, s.effectStrength, s.gyroParallax)
        val renderEye = Vec3(eye.x, eye.y, eye.z.coerceAtLeast(12f))

        val sc = scene
        val r = renderer
        if (sc == null || r == null) {
            GLES30.glClearColor(0f, 0f, 0f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            return
        }
        sc.step(dt, time, renderEye)

        // The physical screen is the window: corners in cm, eye in cm.
        val hw = widthCm / 2f
        val hh = heightCm / 2f
        Projection.offAxis(
            Vec3(-hw, -hh, 0f), Vec3(hw, -hh, 0f), Vec3(-hw, hh, 0f),
            renderEye, NEAR, FAR, viewProj,
        )
        r.render(sc, viewProj, renderEye, time, widthPx / widthCm, fade)

        // Aim for a steady 60 fps on high refresh rate screens (saves battery and heat).
        val elapsedMs = (SystemClock.elapsedRealtimeNanos() - frameStart) / 1_000_000L
        if (elapsedMs < 14) {
            try { Thread.sleep(14 - elapsedMs) } catch (_: InterruptedException) {}
        }
    }

    private fun countFps() {
        val now = SystemClock.elapsedRealtime()
        if (fpsStart == 0L) fpsStart = now
        fpsFrames++
        if (now - fpsStart >= 500) {
            fps = fpsFrames * 1000f / (now - fpsStart)
            fpsFrames = 0
            fpsStart = now
        }
    }

    companion object {
        const val NEAR = 2f
        const val FAR = 6000f
    }
}
