package com.holowindow.app.tracking

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max

/** One tracked measurement, already converted to screen space in centimeters. */
class FaceSample(
    /** Filtered eye midpoint relative to the screen center (cm): +x right, +y up, +z toward the viewer. */
    val x: Float, val y: Float, val z: Float,
    /** Filtered velocity (cm/s) used for latency-hiding prediction. */
    val vx: Float, val vy: Float, val vz: Float,
    /** Estimated capture time (elapsedRealtimeNanos). */
    val timeNanos: Long,
    /** Face box width / upright image width (used for calibration). */
    val faceRatio: Float,
    /** Face box and eye midpoint, normalized 0..1 in the upright, unmirrored camera image. */
    val boxLeft: Float, val boxTop: Float, val boxRight: Float, val boxBottom: Float,
    val eyeU: Float, val eyeV: Float,
)

/**
 * Front-camera head tracker: CameraX ImageAnalysis (~640x480, keep-only-latest) feeding the
 * bundled ML Kit face detector on a background executor. The latest sample is published through
 * an [AtomicReference] so the GL thread can read it lock-free.
 */
class HeadTracker(context: Context) {
    private val appContext = context.applicationContext

    val latest = AtomicReference<FaceSample?>(null)

    @Volatile var baselineRatio = 0f
    @Volatile var smoothing = 0.5f
    @Volatile var invertX = false

    /** Position of the camera lens relative to the screen center, in cm. */
    @Volatile var cameraOffsetX = 0f
    @Volatile var cameraOffsetY = 7.5f

    @Volatile var isRunning = false
        private set
    @Volatile var hasCamera = true
        private set
    @Volatile var analysisFps = 0f
        private set

    // Daemon thread that is never shut down: ML Kit may still deliver results to it after release.
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "HeadTracker").apply { isDaemon = true }
    }
    private var detector: FaceDetector? = null
    private var provider: ProcessCameraProvider? = null
    private var owner: LifecycleOwner? = null
    private var previewProvider: Preview.SurfaceProvider? = null

    /** focal length / sensor long side (dimensionless); multiply by the image long side to get pixels. */
    private var focalRatio = DEFAULT_FOCAL_RATIO

    private val fx = OneEuroFilter()
    private val fy = OneEuroFilter()
    private val fz = OneEuroFilter()
    private var lastFaceSec = 0.0
    private var fpsFrames = 0
    private var fpsStart = 0L

    fun start(lifecycleOwner: LifecycleOwner) {
        if (owner != null) return
        owner = lifecycleOwner
        if (detector == null) {
            val options = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
                .setMinFaceSize(0.12f)
                .build()
            detector = FaceDetection.getClient(options)
        }
        computeIntrinsics()
        val future = ProcessCameraProvider.getInstance(appContext)
        future.addListener({
            try {
                provider = future.get()
                bind()
            } catch (e: Exception) {
                Log.e(TAG, "Camera provider failed", e)
                hasCamera = false
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    /** Attaches (or detaches with null) a debug preview surface; rebinds the camera. */
    fun setPreview(surfaceProvider: Preview.SurfaceProvider?) {
        previewProvider = surfaceProvider
        if (provider != null && owner != null) bind()
    }

    private fun resolutionSelector() = ResolutionSelector.Builder()
        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
        .setResolutionStrategy(
            ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
        )
        .build()

    private fun bind() {
        val p = provider ?: return
        val o = owner ?: return
        try {
            p.unbindAll()
            val selector = CameraSelector.DEFAULT_FRONT_CAMERA
            if (!p.hasCamera(selector)) {
                hasCamera = false
                return
            }
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(resolutionSelector())
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build()
            analysis.setAnalyzer(executor) { proxy -> analyze(proxy) }
            val useCases = ArrayList<UseCase>()
            useCases += analysis
            previewProvider?.let { sp ->
                val preview = Preview.Builder().setResolutionSelector(resolutionSelector()).build()
                preview.setSurfaceProvider(sp)
                useCases += preview
            }
            p.bindToLifecycle(o, selector, *useCases.toTypedArray())
            hasCamera = true
            isRunning = true
        } catch (e: Exception) {
            Log.e(TAG, "Camera bind failed", e)
            hasCamera = false
            isRunning = false
        }
    }

    private fun computeIntrinsics() {
        try {
            val cm = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            for (id in cm.cameraIdList) {
                val ch = cm.getCameraCharacteristics(id)
                if (ch.get(CameraCharacteristics.LENS_FACING) != CameraCharacteristics.LENS_FACING_FRONT) continue
                val focal = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: continue
                val size = ch.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) ?: continue
                val long = max(size.width, size.height)
                if (focal > 0f && long > 0f) {
                    focalRatio = (focal / long).coerceIn(0.4f, 1.6f)
                    break
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "No camera intrinsics, using default", e)
        }
    }

    @OptIn(ExperimentalGetImage::class)
    private fun analyze(proxy: ImageProxy) {
        val media = proxy.image
        val det = detector
        if (media == null || det == null) {
            proxy.close()
            return
        }
        // Rough exposure + readout latency of the frame we are about to process.
        val captureNs = SystemClock.elapsedRealtimeNanos() - 25_000_000L
        val rot = proxy.imageInfo.rotationDegrees
        val upW = if (rot % 180 == 0) proxy.width else proxy.height
        val upH = if (rot % 180 == 0) proxy.height else proxy.width
        val input = InputImage.fromMediaImage(media, rot)
        countFps()
        det.process(input)
            .addOnSuccessListener(executor) { faces -> handleFaces(faces, upW, upH, captureNs) }
            .addOnCompleteListener(executor) { proxy.close() }
    }

    private fun countFps() {
        val now = SystemClock.elapsedRealtime()
        if (fpsStart == 0L) fpsStart = now
        fpsFrames++
        if (now - fpsStart >= 1000) {
            analysisFps = fpsFrames * 1000f / (now - fpsStart)
            fpsFrames = 0
            fpsStart = now
        }
    }

    private fun handleFaces(faces: List<Face>, upW: Int, upH: Int, captureNs: Long) {
        val face = faces.maxByOrNull { it.boundingBox.width() } ?: return
        val box = face.boundingBox
        val le = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val re = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        // Eye midpoint, or the face box center shifted up to eye height.
        val u = if (le != null && re != null) (le.x + re.x) / 2f else box.exactCenterX()
        val v = if (le != null && re != null) (le.y + re.y) / 2f else box.exactCenterY() - box.height() * 0.1f

        val ratio = box.width().toFloat() / upW
        if (ratio <= 0.01f) return
        val f = focalRatio * max(upW, upH)

        // Distance from the apparent face size, relative to the calibrated baseline.
        val baseline = if (baselineRatio > 0f) baselineRatio else FACE_WIDTH_CM * f / (CALIBRATION_DISTANCE_CM * upW)
        val zCm = (CALIBRATION_DISTANCE_CM * baseline / ratio).coerceIn(12f, 150f)

        // Pinhole back-projection into camera space (image right / image down).
        val xc = (u - upW / 2f) * zCm / f
        val yc = (v - upH / 2f) * zCm / f

        // The front camera faces the user, so image-right is the screen's left: mirror X.
        val sx = cameraOffsetX + if (invertX) xc else -xc
        val sy = cameraOffsetY - yc

        val tSec = captureNs / 1e9
        if (tSec - lastFaceSec > 0.5) {
            fx.reset(); fy.reset(); fz.reset()
        }
        lastFaceSec = tSec
        val s = smoothing.coerceIn(0f, 1f)
        val minCutoff = 4.0f + (0.35f - 4.0f) * s
        val beta = 0.06f + (0.012f - 0.06f) * s
        fx.minCutoff = minCutoff; fx.beta = beta
        fy.minCutoff = minCutoff; fy.beta = beta
        fz.minCutoff = minCutoff * 0.6f; fz.beta = beta * 0.5f

        val x = fx.filter(sx, tSec)
        val y = fy.filter(sy, tSec)
        val z = fz.filter(zCm, tSec)

        latest.set(
            FaceSample(
                x, y, z, fx.velocity, fy.velocity, fz.velocity, captureNs, ratio,
                box.left.toFloat() / upW, box.top.toFloat() / upH, box.right.toFloat() / upW, box.bottom.toFloat() / upH,
                u / upW, v / upH,
            )
        )
    }

    fun release() {
        try { provider?.unbindAll() } catch (_: Exception) {}
        owner = null
        isRunning = false
        val d = detector
        detector = null
        executor.execute { d?.close() }
    }

    companion object {
        private const val TAG = "HeadTracker"
        const val CALIBRATION_DISTANCE_CM = 40f
        /** Typical width of the ML Kit face box on a real face. */
        const val FACE_WIDTH_CM = 14.5f
        /** ~64 degree horizontal FOV on the long side when intrinsics are unavailable. */
        const val DEFAULT_FOCAL_RATIO = 0.8f
    }
}
