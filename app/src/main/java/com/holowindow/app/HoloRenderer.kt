package com.holowindow.app

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.os.SystemClock
import android.util.Log
import com.holowindow.app.data.AppSettings
import com.holowindow.app.data.Themes
import com.holowindow.app.debug.FrameStats
import com.holowindow.app.engine.Projection
import com.holowindow.app.engine.Quality
import com.holowindow.app.engine.RenderTargets
import com.holowindow.app.engine.Scene
import com.holowindow.app.engine.SceneContext
import com.holowindow.app.engine.SceneRenderer
import com.holowindow.app.engine.Vec3
import com.holowindow.app.scenes.SceneRegistry
import com.holowindow.app.tracking.HeadPoseProvider
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * GL thread entry point. Each frame: read the fused eye position, update the scene, build the
 * off-axis projection for the physical screen and render through the HDR pipeline.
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
    /** Human-readable pipeline description for the debug overlay. */
    @Volatile var pipelineInfo = ""
        private set
    val stats = FrameStats()
    @Volatile var lastSnapshot = FrameStats.Snapshot()

    private var renderer: SceneRenderer? = null
    private val targets = RenderTargets()
    private var scene: Scene? = null
    private var pendingIndex = -1
    private var widthPx = 1
    private var heightPx = 1
    private var widthCm = 7f
    private var heightCm = 15f
    private var builtDepth = -1f
    private var builtTheme = -1
    private var builtQuality: Quality? = null
    /** Adaptive resolution multiplier, lowered when frames keep missing vsync. */
    private var adaptiveScale = 1f
    private var badWindows = 0
    private var changeSince = 0L
    private var fade = 1f
    private var time = 0f
    private var lastNs = 0L
    private var lastStatsMs = 0L
    private var eye = Vec3(0f, 0f, 40f)
    private var prevEye = eye
    private val viewProj = FloatArray(16)
    private val pa = FloatArray(3)
    private val pb = FloatArray(3)
    private val pc = FloatArray(3)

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
        builtQuality = null
        renderer = SceneRenderer()
        lastNs = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        widthPx = width.coerceAtLeast(1)
        heightPx = height.coerceAtLeast(1)
        // Physical size of the rendered area in centimeters.
        widthCm = widthPx / xdpi * 2.54f
        heightCm = heightPx / ydpi * 2.54f
        builtQuality = null
        rebuildScene()
    }

    private fun quality(): Quality = Quality.entries[settings.quality.coerceIn(0, Quality.entries.size - 1)]

    private fun ensureTargets() {
        val q = quality()
        if (builtQuality == q) return
        if (builtQuality != null && builtQuality != q) adaptiveScale = 1f
        val long = max(widthPx, heightPx)
        val scale = (q.maxLongSide.toFloat() / long).coerceAtMost(1f) * adaptiveScale
        val w = (widthPx * scale).roundToInt().coerceAtLeast(16)
        val h = (heightPx * scale).roundToInt().coerceAtLeast(16)
        targets.create(w, h, q)
        builtQuality = q
        pipelineInfo = "${targets.width}x${targets.height} ${targets.formatName} MSAA ${targets.samples}x " +
            "shadow ${if (q.shadows) targets.shadowSize else 0} ${q.name}"
        Log.i(TAG, "Pipeline: $pipelineInfo")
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
            Log.e(TAG, "Scene build failed", e)
            null
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val frameStart = SystemClock.elapsedRealtimeNanos()
        val intervalMs = if (lastNs == 0L) 16.7f else (frameStart - lastNs) / 1e6f
        val dt = (intervalMs / 1000f).coerceIn(0f, 0.05f)
        lastNs = frameStart
        time += dt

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
                // Building can take a while: don't let that hitch count as motion time.
                lastNs = SystemClock.elapsedRealtimeNanos()
            }
        } else {
            fade = (fade - dt * 3f).coerceAtLeast(0f)
        }

        eye = pose.update(dt, s.effectStrength, s.gyroParallax)
        val renderEye = Vec3(eye.x, eye.y, eye.z.coerceAtLeast(MIN_EYE_Z))

        val sc = scene
        val r = renderer
        if (sc == null || r == null) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glClearColor(0f, 0f, 0f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            return
        }
        ensureTargets()
        sc.step(dt, time, renderEye)

        // The physical screen is the window: corners in cm, eye in cm.
        val hw = widthCm / 2f
        val hh = heightCm / 2f
        pa[0] = -hw; pa[1] = -hh; pa[2] = 0f
        pb[0] = hw; pb[1] = -hh; pb[2] = 0f
        pc[0] = -hw; pc[1] = hh; pc[2] = 0f
        Projection.offAxis(pa, pb, pc, renderEye.x, renderEye.y, renderEye.z, NEAR, FAR, viewProj)
        r.render(sc, viewProj, renderEye, time, widthPx / widthCm, fade, targets, quality(), widthPx, heightPx)

        // Frame statistics (the "debug log").
        val cpuMs = (SystemClock.elapsedRealtimeNanos() - frameStart) / 1e6f
        val dx = eye.x - prevEye.x; val dy = eye.y - prevEye.y; val dz = eye.z - prevEye.z
        prevEye = eye
        stats.add(intervalMs, cpuMs, sqrt(dx * dx + dy * dy + dz * dz))
        val nowMs = frameStart / 1_000_000L
        if (nowMs - lastStatsMs >= STATS_PERIOD_MS) {
            lastStatsMs = nowMs
            val snap = stats.compute()
            fps = snap.fps
            lastSnapshot = snap
            if (s.debug) {
                Log.d(DEBUG_TAG, "$snap mode=${pose.mode} draws=${r.drawCalls} ${pipelineInfo} scale=%.2f".format(adaptiveScale))
            }
            adaptResolution(snap)
        }
    }

    /** Lowers the render resolution if frames keep missing vsync (never below 60%). */
    private fun adaptResolution(snap: FrameStats.Snapshot) {
        if (snap.droppedPct > 10f && snap.cpuMs < 30f) badWindows++ else badWindows = 0
        if (badWindows >= 3 && adaptiveScale > 0.65f) {
            adaptiveScale = (adaptiveScale - 0.1f).coerceAtLeast(0.6f)
            badWindows = 0
            val q = builtQuality
            builtQuality = null
            Log.i(DEBUG_TAG, "Frame drops: render scale -> %.2f (quality %s)".format(adaptiveScale, q))
        }
    }

    companion object {
        private const val TAG = "HoloRenderer"
        const val DEBUG_TAG = "HoloDebug"
        const val NEAR = 2f
        const val FAR = 6000f
        const val MIN_EYE_Z = 12f
        private const val STATS_PERIOD_MS = 2000L
    }
}
