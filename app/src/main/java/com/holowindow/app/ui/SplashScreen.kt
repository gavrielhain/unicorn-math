package com.holowindow.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holowindow.app.ui.Drawings.glowCube
import com.holowindow.app.ui.Drawings.glowFrame
import com.holowindow.app.ui.Drawings.perspectiveGrid
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Animated intro: a glowing cube spinning inside a window frame, then the title. */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val appear = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { appear.animateTo(1f, tween(900)) }
        delay(500)
        title.animateTo(1f, tween(700))
        delay(1100)
        onDone()
    }
    val spin = rememberInfiniteTransition(label = "spin")
    val angle by spin.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(5000, easing = LinearEasing), RepeatMode.Restart), label = "a")
    val pulse by spin.animateFloat(0.6f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "p")

    Box(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(HoloColors.Violet.copy(alpha = 0.25f), HoloColors.Bg), radius = 1400f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Canvas(Modifier.size(240.dp).scale(0.6f + 0.4f * appear.value).alpha(appear.value)) {
                val s = size.minDimension
                val tl = Offset((size.width - s * 0.8f) / 2, (size.height - s * 0.8f) / 2)
                val frame = Size(s * 0.8f, s * 0.8f)
                perspectiveGrid(tl, frame, Offset(size.width / 2, size.height / 2), HoloColors.Cyan.copy(alpha = 0.25f * pulse))
                glowFrame(tl, frame, HoloColors.Cyan)
                glowCube(
                    Offset(size.width / 2, size.height / 2), s * 0.16f, angle, 0.5f + 0.15f * kotlin.math.sin(angle * 2f),
                    listOf(HoloColors.Violet, HoloColors.Cyan, HoloColors.Magenta),
                )
            }
            Spacer(Modifier.height(28.dp))
            Text(
                "HoloWindow",
                modifier = Modifier.alpha(title.value),
                style = TextStyle(
                    fontSize = 40.sp, fontWeight = FontWeight.Bold,
                    brush = Brush.linearGradient(listOf(HoloColors.Cyan, HoloColors.Magenta)),
                    shadow = Shadow(HoloColors.Cyan.copy(alpha = 0.8f), blurRadius = 24f),
                ),
            )
            Spacer(Modifier.height(8.dp))
            Text("חלון לעולם תלת-ממדי", color = HoloColors.TextDim, fontSize = 18.sp, modifier = Modifier.alpha(title.value))
        }
    }
}
