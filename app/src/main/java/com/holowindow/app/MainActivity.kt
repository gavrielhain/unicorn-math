package com.holowindow.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.holowindow.app.data.AppSettings
import com.holowindow.app.data.SettingsRepository
import com.holowindow.app.tracking.GyroSensor
import com.holowindow.app.tracking.HeadPoseProvider
import com.holowindow.app.tracking.HeadTracker
import com.holowindow.app.ui.HoloApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    lateinit var repo: SettingsRepository
        private set
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> get() = _settings

    lateinit var tracker: HeadTracker
        private set
    lateinit var gyro: GyroSensor
        private set
    lateinit var pose: HeadPoseProvider
        private set
    lateinit var renderer: HoloRenderer
        private set
    lateinit var glView: HoloGLView
        private set

    private var xdpi = 400f
    private var ydpi = 400f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        hideSystemBars()

        repo = SettingsRepository(this)
        // The preferences file is tiny; reading it up front keeps the startup flow simple.
        _settings.value = runBlocking { repo.settings.first() }

        tracker = HeadTracker(this)
        gyro = GyroSensor(this)
        pose = HeadPoseProvider(tracker, gyro)
        computeDpi(resources.displayMetrics)
        renderer = HoloRenderer(pose, xdpi, ydpi)
        renderer.settings = _settings.value
        renderer.initialScene(_settings.value.lastScene)
        glView = HoloGLView(this, renderer)

        lifecycleScope.launch {
            _settings.collect { s ->
                renderer.settings = s
                tracker.smoothing = s.smoothing
                tracker.invertX = s.invertX
                tracker.viewEye = s.viewEye
                tracker.baselineRatio = s.baselineFaceRatio
            }
        }
        // Locate the front camera relative to the screen center once the window is laid out.
        window.decorView.post { computeCameraOffset() }

        setContent { HoloApp(this) }
    }

    /** Some devices report bogus xdpi/ydpi; fall back to densityDpi when they look wrong. */
    private fun computeDpi(dm: DisplayMetrics) {
        val density = dm.densityDpi.toFloat()
        fun sane(v: Float) = if (v < 100f || abs(v - density) / density > 0.4f) density else v
        xdpi = sane(dm.xdpi)
        ydpi = sane(dm.ydpi)
    }

    private fun computeCameraOffset() {
        val view = window.decorView
        val wPx = view.width.toFloat()
        val hPx = view.height.toFloat()
        if (wPx <= 0f || hPx <= 0f) return
        var cx = wPx / 2f
        var cy = -0.5f / 2.54f * ydpi // default: ~5 mm above the top edge of the screen
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val rect = view.rootWindowInsets?.displayCutout?.boundingRects?.firstOrNull { it.top <= 0 && it.bottom < hPx / 2 }
            if (rect != null) {
                // Punch-hole / notch: the camera sits at the center of the cutout.
                cx = rect.exactCenterX()
                cy = rect.exactCenterY()
            }
        }
        tracker.cameraOffsetX = (cx - wPx / 2f) / xdpi * 2.54f
        tracker.cameraOffsetY = (hPx / 2f - cy) / ydpi * 2.54f
    }

    fun hasCameraPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    /** Applies a settings change immediately; persists it to DataStore when [persist] is true. */
    fun updateSettings(persist: Boolean = true, transform: (AppSettings) -> AppSettings) {
        val s = transform(_settings.value)
        _settings.value = s
        if (persist) persist()
    }

    fun persist() {
        val s = _settings.value
        lifecycleScope.launch { repo.save(s) }
    }

    fun switchScene(index: Int) {
        glView.queueEvent { renderer.switchScene(index) }
    }

    fun tap(x: Float, y: Float) {
        glView.queueEvent { renderer.tap(x, y) }
    }

    fun hideSystemBars() {
        val c = WindowCompat.getInsetsController(window, window.decorView)
        c.hide(WindowInsetsCompat.Type.systemBars())
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        glView.onResume()
        gyro.start()
        hideSystemBars()
        window.decorView.post { computeCameraOffset() }
    }

    override fun onPause() {
        // The camera is bound to this activity's lifecycle, so CameraX stops it automatically.
        glView.onPause()
        gyro.stop()
        persist()
        super.onPause()
    }

    override fun onDestroy() {
        tracker.release()
        super.onDestroy()
    }
}
