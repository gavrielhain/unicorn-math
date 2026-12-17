package com.unicornmath.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.unicornmath.app.art.UnicornLook
import com.unicornmath.app.art.UnicornPose
import com.unicornmath.app.art.drawSparkles
import com.unicornmath.app.art.drawUnicorn
import com.unicornmath.app.art.heartPath
import com.unicornmath.app.ui.theme.DisplayFont
import kotlinx.coroutines.launch
import kotlin.math.sin

/** Seconds since this composable appeared, updated every frame. */
@Composable
fun rememberTime(): Float {
    var t by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { t = (it - start) / 1e9f }
    }
    return t
}

/** Controls for making the unicorn react from outside (jump, eat, giggle). */
class UnicornActions {
    internal var onHop: (() -> Unit)? = null
    internal var onEat: (() -> Unit)? = null
    fun hop() = onHop?.invoke()
    fun eat() = onEat?.invoke()
}

private class Heart(val x: Float, val born: Float)

/**
 * The animated unicorn: breathing, flowing mane, blinking, sparkles, sleepy at night, and a happy
 * hop with hearts when tapped.
 */
@Composable
fun UnicornView(
    look: UnicornLook,
    modifier: Modifier = Modifier,
    sleeping: Boolean = false,
    happy: Float = 0f,
    actions: UnicornActions = remember { UnicornActions() },
    onTap: (() -> Unit)? = null,
) {
    val t = rememberTime()
    val hop = remember { Animatable(0f) }
    val squash = remember { Animatable(0f) }
    var eating by remember { mutableStateOf(0f) }
    var awakeUntil by remember { mutableStateOf(0f) }
    val hearts = remember { mutableStateListOf<Heart>() }
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer()

    fun doHop() {
        scope.launch {
            squash.animateTo(-0.6f, tween(90))
            squash.animateTo(0.5f, tween(110))
            launch { squash.animateTo(0f, tween(300)) }
            hop.animateTo(34f, tween(230, easing = FastOutSlowInEasing))
            hop.animateTo(0f, tween(260))
            squash.animateTo(-0.4f, tween(70))
            squash.animateTo(0f, tween(160))
        }
        repeat(4) { hearts += Heart(0.3f + it * 0.12f, t + it * 0.08f) }
    }
    actions.onHop = { doHop() }
    actions.onEat = {
        scope.launch {
            val a = Animatable(1f)
            eating = 1f
            a.animateTo(0f, tween(1600)) { eating = value }
        }
    }

    val asleep = sleeping && t > awakeUntil
    // Natural blinking every few seconds.
    val cycle = t % 4.3f
    val blink = if (cycle < 0.08f) cycle / 0.08f else if (cycle < 0.16f) 1f - (cycle - 0.08f) / 0.08f else 0f

    Canvas(
        modifier.pointerInput(Unit) {
            detectTapGestures {
                awakeUntil = t + 10f
                doHop()
                Sfx.giggle()
                onTap?.invoke()
            }
        },
    ) {
        val side = size.minDimension
        val topLeft = Offset((size.width - side) / 2f, size.height - side)
        if (look.stage >= 3 || look.wings) drawSparkles(Offset(size.width / 2f, topLeft.y + side * 0.45f), side * 0.55f, t, 10)
        else drawSparkles(Offset(size.width / 2f, topLeft.y + side * 0.45f), side * 0.5f, t, 5)
        drawUnicorn(
            look,
            UnicornPose(time = t, blink = if (asleep) 1f else blink, hop = hop.value, squash = squash.value, headTilt = if (asleep) 6f else 0f, sleeping = asleep, happy = happy, eating = eating),
            topLeft, side,
        )
        if (asleep) drawZzz(measurer, topLeft, side, t)
        drawHearts(hearts, t, topLeft, side)
        hearts.removeAll { t - it.born > 1.6f }
    }
}

private fun DrawScope.drawHearts(hearts: List<Heart>, t: Float, topLeft: Offset, side: Float) {
    for (h in hearts) {
        val age = t - h.born
        if (age < 0f || age > 1.6f) continue
        val p = Offset(topLeft.x + side * h.x + sin(age * 6f + h.x * 10f) * side * 0.03f, topLeft.y + side * 0.35f - age * side * 0.25f)
        val a = (1f - age / 1.6f).coerceIn(0f, 1f)
        drawPath(heartPath(p, side * 0.035f * (0.6f + age)), Color(0xFFFF5FA8).copy(alpha = a))
    }
}

private fun DrawScope.drawZzz(measurer: androidx.compose.ui.text.TextMeasurer, topLeft: Offset, side: Float, t: Float) {
    for (i in 0..2) {
        val ph = (t * 0.5f + i / 3f) % 1f
        val p = Offset(topLeft.x + side * (0.2f - ph * 0.12f), topLeft.y + side * (0.3f - ph * 0.22f))
        drawText(measurer, "z", p, TextStyle(fontFamily = DisplayFont, fontSize = (14 + ph * 14).sp, color = Color(0xFF8A63F0).copy(alpha = 1f - ph)))
    }
}
