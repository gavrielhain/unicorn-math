package com.holowindow.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holowindow.app.MainActivity
import com.holowindow.app.data.AppSettings
import com.holowindow.app.scenes.SceneRegistry
import com.holowindow.app.tracking.TrackingMode
import kotlinx.coroutines.delay
import kotlin.math.abs

/** The live 3D view's gesture layer and its minimal, auto-hiding overlay. */
@Composable
fun MainScreen(
    act: MainActivity,
    settings: AppSettings,
    cameraAllowed: Boolean,
    showTip: Boolean,
    onRecalibrate: () -> Unit,
    onTutorial: () -> Unit,
    onEnableCamera: () -> Unit,
) {
    var sceneIndex by remember { mutableIntStateOf(act.renderer.sceneIndex) }
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var overlayVisible by remember { mutableStateOf(true) }
    var bannerKey by remember { mutableIntStateOf(0) }
    var bannerVisible by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var toastKey by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    var tipVisible by remember { mutableStateOf(showTip) }
    val swipeThreshold = with(LocalDensity.current) { 70.dp.toPx() }

    LaunchedEffect(lastTouch) {
        overlayVisible = true
        delay(3000)
        overlayVisible = false
    }
    LaunchedEffect(bannerKey) {
        bannerVisible = true
        delay(1700)
        bannerVisible = false
    }
    LaunchedEffect(toastKey) {
        if (toast != null) {
            delay(1600)
            toast = null
        }
    }
    LaunchedEffect(Unit) {
        if (tipVisible) {
            delay(7000)
            tipVisible = false
        }
    }
    val mode by produceState(act.pose.mode) {
        while (true) { value = act.pose.mode; delay(300) }
    }

    fun switchBy(delta: Int) {
        val n = SceneRegistry.count
        sceneIndex = (sceneIndex + delta).mod(n)
        act.switchScene(sceneIndex)
        val idx = sceneIndex
        act.updateSettings { it.copy(lastScene = idx) }
        bannerKey++
    }

    Box(
        Modifier
            .fillMaxSize()
            // Any touch wakes the overlay (observed only, never consumed).
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    lastTouch = System.currentTimeMillis()
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { o -> act.tap(o.x, o.y) },
                    onDoubleTap = {
                        act.pose.requestRecenter()
                        toast = "המרכז כויל מחדש ✓"
                        toastKey++
                    },
                    onLongPress = { showSettings = true },
                )
            }
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (abs(total) > swipeThreshold) switchBy(if (total < 0f) 1 else -1) },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        total += amount
                    },
                )
            },
    ) {
        val safe = Modifier.windowInsetsPadding(WindowInsets.displayCutout)

        // Scene name banner, shown briefly after every switch.
        AnimatedVisibility(
            visible = bannerVisible,
            enter = fadeIn(tween(250)) + scaleIn(tween(350), initialScale = 0.8f),
            exit = fadeOut(tween(500)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Text(
                SceneRegistry.names[sceneIndex],
                style = TextStyle(
                    color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold,
                    shadow = Shadow(HoloColors.Cyan, blurRadius = 30f),
                ),
            )
        }

        // Auto-hiding overlay.
        AnimatedVisibility(
            visible = overlayVisible && !showSettings,
            enter = fadeIn(tween(250)),
            exit = fadeOut(tween(700)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize().then(safe).padding(16.dp)) {
                StatusChip(mode, cameraAllowed, Modifier.align(Alignment.TopStart))
                Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
                    PageDots(SceneRegistry.count, sceneIndex)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "החלק להחלפת סצנה • לחיצה ארוכה להגדרות",
                            color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp,
                            modifier = Modifier.background(Color(0x66000000), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier.size(42.dp).background(Color(0x88000000), CircleShape).clickable { showSettings = true },
                            contentAlignment = Alignment.Center,
                        ) { Text("⚙️", fontSize = 20.sp) }
                    }
                }
            }
        }

        // One-eye tip after calibration / on launch.
        AnimatedVisibility(
            visible = tipVisible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).then(safe).padding(top = 64.dp),
        ) {
            Text(
                "💡 עצום עין אחת – האפקט התלת-ממדי הכי חזק!",
                color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp).background(Color(0xAA1A0F33), RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }

        toast?.let {
            Text(
                it, color = Color.White, fontSize = 16.sp,
                modifier = Modifier.align(Alignment.Center).padding(top = 140.dp).background(Color(0xAA000000), RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }

        if (settings.debug) {
            DebugPanel(act, cameraAllowed, Modifier.align(Alignment.TopEnd).then(safe).padding(top = 56.dp, end = 12.dp))
        }
    }

    LaunchedEffect(Unit) { bannerKey++ }

    if (showSettings) {
        SettingsSheet(
            act, settings, cameraAllowed,
            onDismiss = { showSettings = false; lastTouch = System.currentTimeMillis() },
            onRecalibrate = { showSettings = false; onRecalibrate() },
            onTutorial = { showSettings = false; onTutorial() },
            onEnableCamera = { showSettings = false; onEnableCamera() },
        )
    }
}

@Composable
private fun StatusChip(mode: TrackingMode, cameraAllowed: Boolean, modifier: Modifier = Modifier) {
    val (label, color) = when {
        !cameraAllowed -> "📱 מצב ג'ירוסקופ" to HoloColors.Yellow
        mode == TrackingMode.FACE -> "👤 מעקב ראש פעיל" to HoloColors.Green
        mode == TrackingMode.SEARCHING -> "🔍 מחפש פנים…" to HoloColors.Yellow
        else -> "📱 מצב ג'ירוסקופ" to HoloColors.Magenta
    }
    Row(
        modifier.background(Color(0x88000000), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, fontSize = 13.sp)
    }
}
