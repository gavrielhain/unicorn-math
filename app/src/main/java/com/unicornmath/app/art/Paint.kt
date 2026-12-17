package com.unicornmath.app.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Shared drawing helpers for the code-drawn art. */

fun Color.darker(f: Float = 0.2f): Color = lerp(this, Color(0xFF4B2A7B), f)
fun Color.lighter(f: Float = 0.3f): Color = lerp(this, Color.White, f)

/** Soft cartoon outline color for a fill color. */
fun Color.outline(): Color = lerp(this, Color(0xFF4B2A7B), 0.55f).copy(alpha = 0.85f)

fun DrawScope.fillOutlined(path: Path, fill: Color, outline: Color = fill.outline(), width: Float) {
    drawPath(path, fill)
    if (width > 0f) drawPath(path, outline, style = Stroke(width))
}

fun ellipsePath(cx: Float, cy: Float, rx: Float, ry: Float): Path = Path().apply {
    addOval(androidx.compose.ui.geometry.Rect(cx - rx, cy - ry, cx + rx, cy + ry))
}

/** A 4-pointed twinkle star. */
fun starPath(c: Offset, r: Float, inner: Float = 0.28f, points: Int = 4, rotation: Float = 0f): Path = Path().apply {
    val n = points * 2
    for (i in 0 until n) {
        val a = rotation + (i * PI / points).toFloat() - (PI / 2).toFloat()
        val rr = if (i % 2 == 0) r else r * inner
        val p = Offset(c.x + cos(a) * rr, c.y + sin(a) * rr)
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

/** A heart centered at [c] with half-width [r]. */
fun heartPath(c: Offset, r: Float): Path = Path().apply {
    moveTo(c.x, c.y + r * 0.9f)
    cubicTo(c.x - r * 1.4f, c.y - r * 0.1f, c.x - r * 0.7f, c.y - r * 1.2f, c.x, c.y - r * 0.45f)
    cubicTo(c.x + r * 0.7f, c.y - r * 1.2f, c.x + r * 1.4f, c.y - r * 0.1f, c.x, c.y + r * 0.9f)
    close()
}

/** A flower with [petals] round petals. */
fun DrawScope.flower(c: Offset, r: Float, petal: Color, center: Color = Color(0xFFFFD54F), petals: Int = 5, rot: Float = 0f) {
    for (i in 0 until petals) {
        val a = rot + i * 2f * PI.toFloat() / petals
        drawCircle(petal, r * 0.55f, Offset(c.x + cos(a) * r * 0.55f, c.y + sin(a) * r * 0.55f))
    }
    drawCircle(center, r * 0.38f, c)
}

/**
 * A flowing hair strand: a tapered tube along a curving centerline. [angle] is the start direction
 * (radians, 0 = +x), [curl] bends it along its length, [wave] adds a sideways wiggle.
 */
fun strandPath(start: Offset, angle: Float, length: Float, width: Float, curl: Float, wave: Float, phase: Float): Path {
    val n = 14
    val left = ArrayList<Offset>(n + 1)
    val right = ArrayList<Offset>(n + 1)
    var p = start
    val step = length / n
    for (i in 0..n) {
        val t = i / n.toFloat()
        val a = angle + curl * t * t + wave * sin(phase + t * 3.2f) * t
        val w = width * (1f - t * 0.92f) * (if (t < 0.12f) 0.75f + t * 2f else 1f)
        val nx = -sin(a); val ny = cos(a)
        left += Offset(p.x + nx * w / 2f, p.y + ny * w / 2f)
        right += Offset(p.x - nx * w / 2f, p.y - ny * w / 2f)
        p = Offset(p.x + cos(a) * step, p.y + sin(a) * step)
    }
    return Path().apply {
        moveTo(left[0].x, left[0].y)
        for (i in 1 until left.size) {
            val m = Offset((left[i - 1].x + left[i].x) / 2f, (left[i - 1].y + left[i].y) / 2f)
            quadraticTo(left[i - 1].x, left[i - 1].y, m.x, m.y)
        }
        lineTo(p.x, p.y)
        for (i in right.size - 1 downTo 0) lineTo(right[i].x, right[i].y)
        close()
    }
}
