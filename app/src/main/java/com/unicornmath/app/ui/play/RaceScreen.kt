package com.unicornmath.app.ui.play

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unicornmath.app.art.UnicornLook
import com.unicornmath.app.art.UnicornPose
import com.unicornmath.app.art.drawCloud
import com.unicornmath.app.art.drawSparkles
import com.unicornmath.app.art.drawUnicorn
import com.unicornmath.app.art.flower
import com.unicornmath.app.learn.Ans
import com.unicornmath.app.learn.Hebrew
import com.unicornmath.app.ui.Confetti
import com.unicornmath.app.ui.MagicCard
import com.unicornmath.app.ui.ScreenHeader
import com.unicornmath.app.ui.StarPill
import com.unicornmath.app.ui.question.RichText
import com.unicornmath.app.ui.rememberTime
import com.unicornmath.app.ui.theme.DisplayFont
import com.unicornmath.app.ui.theme.Magic
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private val laneY = floatArrayOf(0.5f, 0.66f, 0.82f)
private val gateColors = listOf(Color(0xFFFF8FC7), Color(0xFF8FD3FF), Color(0xFFFFD54F))
private const val UNICORN_X = 0.74f
private const val WAIT_X = 0.36f

private fun label(a: Ans) = if (a is Ans.Num) "${a.v}" else Hebrew.answer(a)

/**
 * The unicorn race: three lanes, three rainbow gates with answers. Tap a lane to run through its
 * gate. In relaxed mode (default) the gates wait; with the timer they keep coming.
 */
@Composable
fun RaceScreen(session: Session, look: UnicornLook, timer: Boolean, onHome: () -> Unit, onAgain: () -> Unit) {
    val t = rememberTime()
    val q = session.question
    val gateX = remember { Animatable(-0.15f) }
    val laneAnim = remember { Animatable(1f) }
    var chosen by remember { mutableIntStateOf(-1) }
    var running by remember { mutableStateOf(true) }
    var scroll by remember { mutableFloatStateOf(0f) }
    var confettiAt by remember { mutableFloatStateOf(-100f) }
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer()

    // Ground keeps scrolling while the unicorn runs.
    LaunchedEffect(Unit) {
        var prev = androidx.compose.runtime.withFrameNanos { it }
        while (true) androidx.compose.runtime.withFrameNanos { n ->
            if (running) scroll += ((n - prev) / 1e9f).coerceAtMost(0.1f)
            prev = n
        }
    }

    LaunchedEffect(session.questionId, session.phase) {
        if (session.phase != Phase.ASK) return@LaunchedEffect
        chosen = -1
        running = true
        gateX.snapTo(-0.15f)
        if (timer) {
            val ms = (6000 + (q?.level ?: 1) * 600)
            gateX.animateTo(UNICORN_X, tween(ms, easing = LinearEasing))
            if (session.phase == Phase.ASK && chosen < 0) session.submit(Ans.Num(-1))
        } else {
            gateX.animateTo(WAIT_X, tween(1300, easing = FastOutSlowInEasing))
            running = false
        }
    }
    LaunchedEffect(session.phase, session.questionId) {
        if (session.phase == Phase.RIGHT) {
            confettiAt = t
            kotlinx.coroutines.delay(1300)
            session.advance()
        }
    }

    fun choose(lane: Int) {
        val qq = q ?: return
        if (session.phase != Phase.ASK || chosen >= 0 || lane !in qq.choices.indices) return
        chosen = lane
        running = true
        com.unicornmath.app.ui.Sfx.whoosh()
        scope.launch {
            launch { laneAnim.animateTo(lane.toFloat(), tween(260)) }
            gateX.stop()
            gateX.animateTo(UNICORN_X + 0.1f, tween(650, easing = LinearEasing))
            session.submit(qq.choices[lane])
        }
    }

    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(session.questionId) {
                    detectTapGestures { p ->
                        val y = p.y / size.height
                        val lane = laneY.indices.minByOrNull { abs(laneY[it] - y) } ?: return@detectTapGestures
                        if (y > 0.4f) choose(lane)
                    }
                },
        ) {
            drawTrack(scroll, t)
            val opts = q?.choices.orEmpty()
            val gx = gateX.value * size.width
            // Gates behind the unicorn first (lane order top to bottom for depth).
            for (i in opts.indices) drawGate(gx, laneY[i] * size.height, i, label(opts[i]), measurer, chosen == i)
            val ly = lerpLane(laneAnim.value) * size.height
            val s = size.height * 0.19f
            val bounce = if (running) abs(sin(t * 11f)) * 10f else abs(sin(t * 3f)) * 2f
            drawUnicorn(
                look.copy(), UnicornPose(time = t, hop = bounce, squash = if (running) sin(t * 22f) * 0.15f else 0f, happy = 0.6f),
                Offset(UNICORN_X * size.width - s * 0.35f, ly - s * 0.92f), s,
            )
            if (session.phase == Phase.RIGHT) drawSparkles(Offset(UNICORN_X * size.width, ly - s * 0.4f), s * 0.8f, t, 12)
        }
        Column(Modifier.fillMaxWidth()) {
            ScreenHeader(session.island?.title ?: "מרוץ חדי הקרן", onHome) { StarPill(session.stars) }
            ProgressDots(session.index, session.rounds)
            if (q != null && session.phase != Phase.DONE) {
                MagicCard(Modifier.padding(horizontal = 24.dp, vertical = 8.dp).fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { RichText(q.prompt, size = 40.sp) }
                }
                if (!timer && session.phase == Phase.ASK && chosen < 0) {
                    androidx.compose.material3.Text(
                        "הקישי על השער עם התשובה הנכונה 🌈",
                        style = TextStyle(fontFamily = DisplayFont, fontSize = 18.sp, color = Magic.Ink),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        }
        AnimatedVisibility(session.phase == Phase.RIGHT, Modifier.align(Alignment.BottomCenter).navigationBarsPadding(), enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) { RightBanner(session) }
        AnimatedVisibility(session.phase == Phase.WRONG, Modifier.align(Alignment.BottomCenter).navigationBarsPadding(), enter = slideInVertically { it } + fadeIn(), exit = fadeOut()) { WrongCard(session, look) }
        if (session.phase == Phase.EXPLAIN && q != null) ExplainSheet(session, q)
        if (session.phase == Phase.DONE) RoundSummary(session, look, onHome, onAgain)
        Confetti(confettiAt, confettiAt, t, count = 40)
    }
}

private fun lerpLane(v: Float): Float {
    val i = v.toInt().coerceIn(0, 1)
    val f = (v - i).coerceIn(0f, 1f)
    return laneY[i] + (laneY[i + 1] - laneY[i]) * f
}

private fun DrawScope.drawTrack(scroll: Float, t: Float) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFFB9E2FF), Color(0xFFFFE4F1)), 0f, h * 0.42f), Offset.Zero, Size(w, h * 0.42f))
    for (i in 0..3) {
        val x = ((i * 0.31f * w + scroll * 18f * (1 + i % 2)) % (w + 300f)) - 150f
        drawCloud(Offset(x, h * (0.25f + (i % 2) * 0.06f)), w * 0.2f)
    }
    drawRect(Color(0xFFA8E6A0), Offset(0f, h * 0.4f), Size(w, h * 0.6f))
    // Rainbow lanes.
    val laneH = h * 0.14f
    val colors = listOf(Color(0xFFFFE0EF), Color(0xFFE3F3FF), Color(0xFFFFF6D6))
    for (i in laneY.indices) {
        val y = laneY[i] * h - laneH * 0.62f
        drawRect(colors[i], Offset(0f, y), Size(w, laneH * 0.95f))
        // Dashes that slide right as the unicorn runs left.
        val dashW = w * 0.08f
        val off = (scroll * w * 0.5f) % (dashW * 2)
        var x = -dashW * 2 + off
        while (x < w) {
            drawLine(Color.White, Offset(x, y + laneH * 0.95f), Offset(x + dashW, y + laneH * 0.95f), h * 0.006f, StrokeCap.Round)
            x += dashW * 2
        }
    }
    // Flowers on the grass edge.
    for (k in 0 until 8) {
        val x = ((k * w / 8f + scroll * w * 0.5f) % (w + 40f)) - 20f
        flower(Offset(x, h * 0.415f), w * 0.018f, listOf(Color(0xFFFF8FC7), Color.White, Color(0xFFB79CFF))[k % 3], rot = sin(t + k) * 0.3f)
        flower(Offset((x + w * 0.06f) % w, h * 0.93f), w * 0.022f, listOf(Color(0xFFFFE27A), Color(0xFF8FD3FF))[k % 2])
    }
}

private fun DrawScope.drawGate(x: Float, groundY: Float, i: Int, text: String, measurer: androidx.compose.ui.text.TextMeasurer, chosen: Boolean) {
    val h = size.height * 0.12f
    val w = size.width * 0.17f
    val c = gateColors[i % gateColors.size]
    val bands = listOf(Color(0xFFFF8A9A), Color(0xFFFFD54F), Color(0xFF8EE08A), Color(0xFF8FD3FF))
    for ((k, b) in bands.withIndex()) {
        val inset = k * h * 0.07f
        drawArc(b, 180f, 180f, false, Offset(x - w / 2 + inset, groundY - h - h * 0.2f + inset), Size(w - inset * 2, h * 1.4f - inset * 2), style = Stroke(h * 0.07f))
    }
    drawLine(Color.White, Offset(x - w / 2 + h * 0.03f, groundY - h * 0.5f), Offset(x - w / 2 + h * 0.03f, groundY), h * 0.07f)
    drawLine(Color.White, Offset(x + w / 2 - h * 0.03f, groundY - h * 0.5f), Offset(x + w / 2 - h * 0.03f, groundY), h * 0.07f)
    // Answer sign.
    val sign = Size(w * 0.82f, h * 0.55f)
    val tl = Offset(x - sign.width / 2, groundY - h * 0.95f)
    drawRoundRect(if (chosen) c else Color.White, tl, sign, androidx.compose.ui.geometry.CornerRadius(sign.height / 2))
    drawRoundRect(c, tl, sign, androidx.compose.ui.geometry.CornerRadius(sign.height / 2), style = Stroke(h * 0.05f))
    val layout = measurer.measure(text, TextStyle(fontFamily = DisplayFont, fontSize = (h * 0.32f / density).sp, color = Magic.Ink))
    drawText(layout, topLeft = Offset(x - layout.size.width / 2f, tl.y + (sign.height - layout.size.height) / 2f))
}
