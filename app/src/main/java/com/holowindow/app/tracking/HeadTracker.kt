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
import kotlin.math.min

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
    /** Which eye the view is rendered for: 0 = midpoint of both eyes, 1 = right eye, 2 = left eye. */
    @Volatile var viewEye = 0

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

    /** Focal length in active-array pixels, and the active array size (long, short side). */
    private var focalActivePx = 0f
    private var activeLong = 0f
    private var activeShort = 0f

    private val filter = PoseFilter()
    private val filtered = FloatArray(6)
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

    /**
     * Reads the front camera's focal length in active-array pixels: the per-unit calibration
     * (LENS_INTRINSIC_CALIBRATION) when present, else focal length (mm) / physical sensor size.
     * Converted to analysis-image pixels per frame in [focalPx], which accounts for the crop
     * CameraX applies when the stream's aspect ratio differs from the sensor's.
     */
    private fun computeIntrinsics() {
        try {
            val cm = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            for (id in cm.cameraIdList) {
                val ch = cm.getCameraCharacteristics(id)
                if (ch.get(CameraCharacteristics.LENS_FACING) != CameraCharacteristics.LENS_FACING_FRONT) continue
                val active = ch.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) ?: continue
                val aLong = max(active.width(), active.height()).toFloat()
                val aShort = min(active.width(), active.height()).toFloat()
                if (aLong <= 0f) continue
                var f = 0f
                val calib = ch.get(CameraCharacteristics.LENS_INTRINSIC_CALIBRATION)
                if (calib != null && calib.size >= 2 && calib[0] > 0f) {
                    f = (calib[0] + calib[1]) / 2f
                } else {
                    val focal = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: 0f
                    val phys = ch.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                    val pix = ch.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                    if (focal > 0f && phys != null && pix != null) {
                        val physLong = max(phys.width, phys.height)
                        val pixLong = max(pix.width, pix.height).toFloat()
                        if (physLong > 0f) f = focal / physLong * pixLong
                    }
                }
                // Sanity: 40..130 degree horizontal FOV on the long side.
                val ratio = f / aLong
                if (ratio in 0.3f..1.8f) {
                    focalActivePx = f; activeLong = aLong; activeShort = aShort
                    Log.i(TAG, "Front camera focal ${"%.0f".format(f)} px on ${aLong.toInt()}x${aShort.toInt()} (ratio %.3f)".format(ratio))
                    break
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "No camera intrinsics, using default", e)
        }
    }

    /** Focal length in pixels of an upright [w] x [h] analysis image. */
    private fun focalPx(w: Int, h: Int): Float {
        val iLong = max(w, h).toFloat()
        val iShort = min(w, h).toFloat()
        if (focalActivePx <= 0f) return DEFAULT_FOCAL_RATIO * iLong
        // The stream is the largest centered crop of the active array with the stream's aspect,
        // scaled to the stream size.
        val scale = max(iLong / activeLong, iShort / activeShort)
        return focalActivePx * scale
    }

    @OptIn(ExperimentalGetImage::class)
    private fun analyze(proxy: ImageProxy) {
        val media = proxy.image
        val det = detector
        if (media == null || det == null) {
            proxy.close()
            return
        }
        // Sensor timestamp of the frame (elapsedRealtimeNanos base on almost all devices); fall back
        // to a fixed latency estimate if it is not in that time base.
        val now = SystemClock.elapsedRealtimeNanos()
        val ts = proxy.imageInfo.timestamp
        val captureNs = if (ts in (now - MAX_PLAUSIBLE_AGE_NS)..now) ts else now - 30_000_000L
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
        // Eye point: midpoint of both eyes, or one eye (sharper parallax for one-eyed viewing),
        // or the face box center shifted up to eye height. ML Kit's LEFT_EYE is the subject's
        // left eye.
        val pick = when (viewEye) { 1 -> re; 2 -> le; else -> null }
        val u: Float
        val v: Float
        if (pick != null) {
            u = pick.x; v = pick.y
        } else if (le != null && re != null) {
            u = (le.x + re.x) / 2f; v = (le.y + re.y) / 2f
        } else {
            u = box.exactCenterX(); v = box.exactCenterY() - box.height() * 0.1f
        }

        val ratio = box.width().toFloat() / upW
        if (ratio <= 0.01f) return
        val f = focalPx(upW, upH)

        // Distance from the apparent face size, relative to the calibrated baseline.
        val baseline = if (baselineRatio > 0f) baselineRatio else FACE_WIDTH_CM * f / (CALIBRATION_DISTANCE_CM * upW)
        val zCm = (CALIBRATION_DISTANCE_CM * baseline / ratio).coerceIn(12f, 150f)

        // Pinhole back-projection into camera space (image right / image down). The eye is at
        // depth zCm in front of the screen plane; the lens sits in that plane at the camera offset.
        val xc = (u - upW / 2f) * zCm / f
        val yc = (v - upH / 2f) * zCm / f

        // The front camera faces the user, so image-right is the screen's left: mirror X.
        val sx = cameraOffsetX + if (invertX) xc else -xc
        val sy = cameraOffsetY - yc

        filter.setSmoothing(smoothing)
        filter.process(sx, sy, zCm, captureNs / 1e9, filtered)
        latest.set(
            FaceSample(
                filtered[0], filtered[1], filtered[2], filtered[3], filtered[4], filtered[5], captureNs, ratio,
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
        private const val MAX_PLAUSIBLE_AGE_NS = 300_000_000L
        /** ~64 degree horizontal FOV on the long side when intrinsics are unavailable. */
        const val DEFAULT_FOCAL_RATIO = 0.8f
    }
}
