package com.holowindow.app.ui

import android.os.SystemClock
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holowindow.app.MainActivity
import kotlinx.coroutines.delay

/**
 * "Hold the phone at a normal distance and tap": records the current face size as the baseline
 * for ~40 cm, and makes the current head position the center.
 */
@Composable
fun CalibrationScreen(act: MainActivity, onDone: () -> Unit) {
    var faceSeen by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val s = act.tracker.latest.get()
            faceSeen = s != null && (SystemClock.elapsedRealtimeNanos() - s.timeNanos) < 400_000_000L
            delay(120)
        }
    }
    LaunchedEffect(done) {
        if (done) {
            delay(1100)
            onDone()
        }
    }
    val t = rememberInfiniteTransition(label = "cal")
    val ring by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Restart), label = "r")

    fun calibrate() {
        if (done) return
        val s = act.tracker.latest.get()
        val fresh = s != null && (SystemClock.elapsedRealtimeNanos() - s.timeNanos) < 500_000_000L
        if (s != null && fresh) {
            act.updateSettings { it.copy(baselineFaceRatio = s.faceRatio, tutorialDone = true) }
            act.tracker.baselineRatio = s.faceRatio
            act.pose.requestRecenter()
            message = "מכויל! ✓"
            done = true
        } else {
            message = "לא זוהו פנים – ודא שהפנים שלך מול המצלמה הקדמית ושיש מספיק אור"
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { calibrate() },
    ) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("כיול", color = HoloColors.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Text(
                "החזק את הטלפון במרחק רגיל מהפנים (בערך 40 ס\"מ), הסתכל ישר על המסך – והקש.",
                color = HoloColors.Text, fontSize = 19.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(36.dp))
            Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2, size.height / 2)
                    val base = if (done) HoloColors.Green else if (faceSeen) HoloColors.Cyan else HoloColors.Magenta
                    drawCircle(base.copy(alpha = (1f - ring) * 0.6f), size.minDimension / 2 * (0.5f + 0.5f * ring), c, style = Stroke(6f))
                    drawCircle(base.copy(alpha = 0.2f), size.minDimension * 0.3f, c)
                    drawCircle(base, size.minDimension * 0.3f, c, style = Stroke(5f))
                }
                Text(if (done) "✓" else "👆", fontSize = 44.sp)
            }
            Spacer(Modifier.height(28.dp))
            Row(
                Modifier.background(Color(0x66000000), RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).background(if (faceSeen) HoloColors.Green else HoloColors.Magenta, CircleShape))
                Spacer(Modifier.width(10.dp))
                Text(if (faceSeen) "הפנים זוהו" else "מחפש פנים…", color = HoloColors.Text, fontSize = 15.sp)
            }
            message?.let {
                Spacer(Modifier.height(18.dp))
                Text(it, color = if (done) HoloColors.Green else HoloColors.Yellow, fontSize = 17.sp, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "💡 טיפ: עצום עין אחת – האפקט התלת-ממדי הכי חזק ככה!",
                color = HoloColors.TextDim, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            GhostButton("דלג", Modifier.fillMaxWidth()) {
                act.updateSettings { it.copy(tutorialDone = true) }
                onDone()
            }
        }
    }
}
