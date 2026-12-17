package com.unicornmath.app.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.unicornmath.app.learn.Animal
import kotlin.math.sin

private val CInk = Color(0xFF4B2A7B)

/**
 * The story characters who order cakes and buy candy (index into Characters.names):
 * 0 fairy, 1 teddy bear, 2 kitten, 3 little dragon, 4 bunny. Drawn in a square of side [s].
 */
fun DrawScope.drawCharacter(who: Int, c: Offset, s: Float, t: Float) {
    val bob = sin(t * 2.2f + who) * s * 0.015f
    val p = c + Offset(0f, bob)
    when (who) {
        0 -> fairy(p, s, t)
        1 -> drawAnimal(Animal.BEAR, p, s, blink = (t % 3.7f) < 0.12f)
        2 -> drawAnimal(Animal.KITTEN, p, s, blink = (t % 4.1f) < 0.12f)
        3 -> dragon(p, s, t)
        else -> drawAnimal(Animal.BUNNY, p + Offset(0f, s * 0.08f), s * 0.9f, blink = (t % 3.3f) < 0.12f)
    }
}

private fun DrawScope.fairy(c: Offset, s: Float, t: Float) {
    val r = s * 0.3f
    val w = s * 0.025f
    // Wings flutter.
    val flap = 1f + sin(t * 9f) * 0.12f
    for (sx in listOf(-1f, 1f)) {
        rotate(sx * 25f * flap, c + Offset(sx * r * 0.3f, r * 0.3f)) {
            drawOval(Color(0xFFBDE7FF).copy(alpha = 0.85f), c + Offset(if (sx < 0) -r * 1.6f else r * 0.4f, -r * 0.2f), Size(r * 1.2f, r * 0.75f))
        }
    }
    // Hair back.
    drawCircle(Color(0xFFFFB86B), r * 1.12f, c + Offset(0f, -r * 0.05f))
    fillOutlined(ellipsePath(c.x, c.y, r, r * 0.95f), Color(0xFFFFE0CC), width = w)
    // Bangs.
    drawArc(Color(0xFFFFB86B), 180f, 180f, true, Offset(c.x - r, c.y - r * 1.05f), Size(r * 2f, r * 1.1f))
    for (sx in listOf(-1f, 1f)) {
        val e = c + Offset(sx * r * 0.38f, r * 0.12f)
        drawCircle(CInk, r * 0.11f, e)
        drawCircle(Color.White, r * 0.04f, e + Offset(-r * 0.03f, -r * 0.04f))
        drawCircle(Color(0xFFFF8FB3).copy(alpha = 0.55f), r * 0.12f, c + Offset(sx * r * 0.6f, r * 0.38f))
    }
    drawArc(CInk, 20f, 140f, false, Offset(c.x - r * 0.15f, c.y + r * 0.3f), Size(r * 0.3f, r * 0.2f), style = Stroke(w, cap = StrokeCap.Round))
    // Little crown of flowers and a wand.
    for (k in -2..2) flower(c + Offset(k * r * 0.35f, -r * 0.95f + kotlin.math.abs(k) * r * 0.08f), r * 0.2f, listOf(Color(0xFFFF8FC7), Color.White, Color(0xFFB79CFF))[(k + 2) % 3])
    val wandTip = c + Offset(r * 1.35f, -r * 0.7f)
    drawLine(Color(0xFFC98E5C), c + Offset(r * 1.0f, r * 0.4f), wandTip, w * 1.4f, StrokeCap.Round)
    drawPath(starPath(wandTip, r * 0.28f, 0.45f, 5, sin(t * 2f) * 0.3f), Color(0xFFFFD54F))
}

private fun DrawScope.dragon(c: Offset, s: Float, t: Float) {
    val r = s * 0.34f
    val w = s * 0.025f
    val body = Color(0xFF8EE08A)
    // Spikes.
    for (k in -2..2) {
        val b = c + Offset(k * r * 0.32f, -r * 0.85f + kotlin.math.abs(k) * r * 0.12f)
        drawPath(Path().apply { moveTo(b.x - r * 0.14f, b.y + r * 0.1f); lineTo(b.x, b.y - r * 0.25f); lineTo(b.x + r * 0.14f, b.y + r * 0.1f); close() }, Color(0xFFB79CFF))
    }
    // Horns.
    for (sx in listOf(-1f, 1f)) drawPath(Path().apply {
        moveTo(c.x + sx * r * 0.55f, c.y - r * 0.6f); lineTo(c.x + sx * r * 0.85f, c.y - r * 1.05f); lineTo(c.x + sx * r * 0.3f, c.y - r * 0.72f); close()
    }, Color(0xFFFFE27A))
    fillOutlined(ellipsePath(c.x, c.y, r, r * 0.9f), body, width = w)
    drawOval(body.lighter(0.4f), Offset(c.x - r * 0.45f, c.y + r * 0.1f), Size(r * 0.9f, r * 0.6f))
    for (sx in listOf(-1f, 1f)) {
        val e = c + Offset(sx * r * 0.38f, -r * 0.15f)
        drawCircle(CInk, r * 0.12f, e)
        drawCircle(Color.White, r * 0.045f, e + Offset(-r * 0.04f, -r * 0.04f))
        drawCircle(CInk, r * 0.03f, c + Offset(sx * r * 0.12f, r * 0.25f))
        drawCircle(Color(0xFFFF8FB3).copy(alpha = 0.6f), r * 0.12f, c + Offset(sx * r * 0.62f, r * 0.12f))
    }
    drawArc(CInk, 20f, 140f, false, Offset(c.x - r * 0.2f, c.y + r * 0.3f), Size(r * 0.4f, r * 0.24f), style = Stroke(w, cap = StrokeCap.Round))
    // Tiny puff of smoke.
    val ph = (t * 0.6f) % 1f
    drawCircle(Color.White.copy(alpha = 0.7f * (1f - ph)), r * (0.1f + ph * 0.15f), c + Offset(r * (0.9f + ph * 0.4f), -r * (0.1f + ph * 0.5f)))
}
