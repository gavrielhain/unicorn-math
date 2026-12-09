package com.holowindow.app.ui

import android.os.SystemClock
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.holowindow.app.MainActivity
import kotlinx.coroutines.delay
import java.util.Locale

/** Debug overlay: small mirrored camera preview with the face box and eye point, eye position and FPS. */
@Composable
fun DebugPanel(act: MainActivity, cameraAllowed: Boolean, modifier: Modifier = Modifier) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) { delay(100); tick++ }
    }
    val context = LocalContext.current
    Column(
        modifier
            .background(Color(0xB3000000), RoundedCornerShape(12.dp))
            .padding(8.dp),
    ) {
        if (cameraAllowed) {
            Box(Modifier.size(width = 108.dp, height = 144.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, HoloColors.Cyan, RoundedCornerShape(8.dp))) {
                val previewView = remember {
                    PreviewView(context).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        // TextureView-based, so it composes correctly above the GL SurfaceView.
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    }
                }
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                DisposableEffect(Unit) {
                    act.tracker.setPreview(previewView.surfaceProvider)
                    onDispose { act.tracker.setPreview(null) }
                }
                Canvas(Modifier.fillMaxSize()) {
                    if (tick < 0) return@Canvas // reading tick redraws the overlay every 100 ms
                    val s = act.tracker.latest.get() ?: return@Canvas
                    val fresh = SystemClock.elapsedRealtimeNanos() - s.timeNanos < 500_000_000L
                    val c = if (fresh) HoloColors.Green else HoloColors.Magenta
                    // The preview is mirrored for the front camera; the detector coordinates are not.
                    val l = (1f - s.boxRight) * size.width
                    val r = (1f - s.boxLeft) * size.width
                    drawRect(c, Offset(l, s.boxTop * size.height), Size(r - l, (s.boxBottom - s.boxTop) * size.height), style = Stroke(2.5f))
                    drawCircle(HoloColors.Yellow, 4f, Offset((1f - s.eyeU) * size.width, s.eyeV * size.height))
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        val e = if (tick >= 0) act.pose.currentEye.get() else return@Column
        val mono = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HoloColors.Text)
        Text(String.format(Locale.US, "FPS %.0f  CAM %.0f", act.renderer.fps, act.tracker.analysisFps), style = mono)
        Text(String.format(Locale.US, "eye x %+.1f", e.x), style = mono)
        Text(String.format(Locale.US, "eye y %+.1f", e.y), style = mono)
        Text(String.format(Locale.US, "eye z %.1f cm", e.z), style = mono)
        Text("mode ${act.pose.mode.name}", style = mono)
        val st = act.renderer.lastSnapshot
        Text(String.format(Locale.US, "frame %.1f/%.1f ms cpu %.1f", st.avgMs, st.maxMs, st.cpuMs), style = mono)
        Text(String.format(Locale.US, "dropped %d (%.1f%%)", st.dropped, st.droppedPct), style = mono)
        Text(String.format(Locale.US, "eye step %.2f/%.2f mm", st.eyeJitterMm, st.eyeMaxStepMm), style = mono)
        Text(act.renderer.pipelineInfo, style = mono.copy(fontSize = 9.sp, color = HoloColors.TextDim))
        Text("logcat: HoloDebug", style = mono.copy(fontSize = 9.sp, color = HoloColors.TextDim))
    }
}
