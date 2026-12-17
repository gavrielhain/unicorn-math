package com.unicornmath.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import com.unicornmath.app.art.heartPath
import com.unicornmath.app.art.starPath
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

val ConfettiColors = listOf(
    Color(0xFFFF8FC7), Color(0xFFB79CFF), Color(0xFF8FD3FF), Color(0xFFFFE27A), Color(0xFF7FE3C4), Color(0xFFFFB48F),
)

private class Bit(val x: Float, val vx: Float, val vy: Float, val spin: Float, val color: Color, val shape: Int, val size: Float)

/**
 * A burst of confetti, stars and hearts that falls over the screen. Restart it by changing [key].
 * [startTime] is the [rememberTime] value when the burst began.
 */
@Composable
fun Confetti(key: Any, startTime: Float, time: Float, modifier: Modifier = Modifier.fillMaxSize(), count: Int = 70) {
    val bits = remember(key) {
        val r = Random(key.hashCode())
        List(count) {
            Bit(
                x = r.nextFloat(), vx = (r.nextFloat() - 0.5f) * 0.5f, vy = 0.6f + r.nextFloat() * 0.9f,
                spin = (r.nextFloat() - 0.5f) * 720f, color = ConfettiColors[r.nextInt(ConfettiColors.size)],
                shape = r.nextInt(4), size = 7f + r.nextFloat() * 9f,
            )
        }
    }
    val age = time - startTime
    if (age < 0f || age > 3.2f) return
    Canvas(modifier) {
        val d = density
        for (b in bits) {
            // Shoot up from the bottom center, then fall with gravity and a little sway.
            val tt = age
            val x = size.width * (0.5f + (b.x - 0.5f) * 0.3f + b.vx * tt) + sin(tt * 3f + b.x * 9f) * 12f * d
            val y = size.height * (1.02f - b.vy * tt + 0.55f * tt * tt)
            if (y > size.height * 1.1f) continue
            val alpha = (1f - (age - 2.4f) / 0.8f).coerceIn(0f, 1f)
            val c = b.color.copy(alpha = alpha)
            val s = b.size * d
            rotate(b.spin * tt, Offset(x, y)) {
                when (b.shape) {
                    0 -> drawRect(c, Offset(x - s / 2, y - s / 4), Size(s, s / 2))
                    1 -> drawPath(starPath(Offset(x, y), s * 0.7f, 0.45f, 5), c)
                    2 -> drawPath(heartPath(Offset(x, y), s * 0.55f), c)
                    else -> drawCircle(c, s * 0.35f, Offset(x, y))
                }
            }
        }
    }
}

/** Calls [onDone] after the finger is held down for [millis] (used for the parents' lock). */
fun Modifier.holdToActivate(millis: Long, onProgress: (Float) -> Unit = {}, onDone: () -> Unit): Modifier =
    pointerInput(millis) {
        detectTapGestures(onPress = {
            coroutineScope {
                val job = launch {
                    val steps = 30
                    for (i in 1..steps) {
                        delay(millis / steps)
                        onProgress(i / steps.toFloat())
                    }
                    onDone()
                    onProgress(0f)
                }
                tryAwaitRelease()
                if (job.isActive) { job.cancel(); onProgress(0f) }
            }
        })
    }

/** Point on a circle, handy for radial layouts. */
fun polar(c: Offset, r: Float, angleRad: Float) = Offset(c.x + cos(angleRad) * r, c.y + sin(angleRad) * r)
