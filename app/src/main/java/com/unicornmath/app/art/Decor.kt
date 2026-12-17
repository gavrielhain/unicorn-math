package com.unicornmath.app.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.sin

/** Draws the home decorations she bought, each at its own spot around the unicorn. */
fun DrawScope.drawDecor(decor: List<String>, night: Boolean, t: Float) {
    val w = size.width
    val h = size.height
    val u = w / 100f // decor unit
    // Order matters: farther items first.
    if ("tree" in decor) crystalTree(Offset(w * 0.1f, h * 0.53f), u, t)
    if ("swing" in decor) swing(Offset(w * 0.27f, h * 0.535f), u, t)
    if ("mushroom" in decor) mushroom(Offset(w * 0.9f, h * 0.555f), u, night)
    if ("fountain" in decor) fountain(Offset(w * 0.68f, h * 0.575f), u, t)
    if ("lanterns" in decor) {
        lantern(Offset(w * 0.05f, h * 0.62f), u, t, night)
        lantern(Offset(w * 0.95f, h * 0.62f), u, t + 1f, night)
    }
    if ("flowers" in decor) flowerBed(Offset(w * 0.14f, h * 0.66f), u, t, night)
    if ("table" in decor) cakeTable(Offset(w * 0.86f, h * 0.68f), u)
    if ("bed" in decor) cloudBed(Offset(w * 0.14f, h * 0.78f), u)
}

private fun DrawScope.crystalTree(base: Offset, u: Float, t: Float) {
    drawLine(Color(0xFFB08AD8), base, base + Offset(0f, -u * 14f), u * 2.2f, StrokeCap.Round)
    val colors = listOf(Color(0xFFE7DBFF), Color(0xFF8FD3FF), Color(0xFFFF8FC7), Color(0xFFB79CFF))
    for (i in 0 until 9) {
        val a = i * 0.7f
        val p = base + Offset(sin(a) * u * 6f, -u * (16f + (i % 3) * 4f) + kotlin.math.cos(a) * u * 2f)
        val r = u * (2.6f + (i % 2))
        drawPath(Path().apply { moveTo(p.x, p.y - r * 1.4f); lineTo(p.x + r, p.y); lineTo(p.x, p.y + r * 1.4f); lineTo(p.x - r, p.y); close() }, colors[i % 4].copy(alpha = 0.92f))
        if (sin(t * 2f + i) > 0.6f) drawPath(starPath(p, r * 0.7f, 0.3f, 4), Color.White)
    }
}

private fun DrawScope.swing(base: Offset, u: Float, t: Float) {
    val wood = Color(0xFFC98E5C)
    val l = base + Offset(-u * 6f, 0f); val r = base + Offset(u * 6f, 0f)
    val top = base + Offset(0f, -u * 14f)
    drawLine(wood, l, top + Offset(-u * 4f, 0f), u * 1.2f, StrokeCap.Round)
    drawLine(wood, r, top + Offset(u * 4f, 0f), u * 1.2f, StrokeCap.Round)
    drawLine(wood, top + Offset(-u * 5f, 0f), top + Offset(u * 5f, 0f), u * 1.4f, StrokeCap.Round)
    rotate(sin(t * 1.6f) * 12f, top) {
        val seat = top + Offset(0f, u * 10f)
        drawLine(Color(0xFFFF8FC7), top + Offset(-u * 2.5f, 0f), seat + Offset(-u * 2.5f, 0f), u * 0.4f)
        drawLine(Color(0xFFFF8FC7), top + Offset(u * 2.5f, 0f), seat + Offset(u * 2.5f, 0f), u * 0.4f)
        drawRoundRect(Color(0xFFFF5FA8), seat + Offset(-u * 3.5f, 0f), Size(u * 7f, u * 1.4f), CornerRadius(u))
    }
}

private fun DrawScope.mushroom(base: Offset, u: Float, night: Boolean) {
    drawRoundRect(Color(0xFFFFF3E0), base + Offset(-u * 4f, -u * 8f), Size(u * 8f, u * 8f), CornerRadius(u * 2f))
    drawRoundRect(Color(0xFFC98E5C), base + Offset(-u * 1.5f, -u * 4.5f), Size(u * 3f, u * 4.5f), CornerRadius(u * 1.5f, u * 1.5f))
    drawCircle(if (night) Color(0xFFFFE27A) else Color(0xFF8FD3FF), u * 1.1f, base + Offset(u * 2.4f, -u * 6f))
    val cap = Path().apply {
        moveTo(base.x - u * 8f, base.y - u * 7f)
        cubicTo(base.x - u * 8f, base.y - u * 17f, base.x + u * 8f, base.y - u * 17f, base.x + u * 8f, base.y - u * 7f)
        close()
    }
    drawPath(cap, Color(0xFFFF6F91))
    for (d in listOf(Offset(-4f, -11f), Offset(2f, -13f), Offset(5f, -9f), Offset(-1f, -8.5f))) drawCircle(Color.White, u * 1.2f, base + d * u)
}

private fun DrawScope.fountain(base: Offset, u: Float, t: Float) {
    drawOval(Color(0xFFDCD3F0), base + Offset(-u * 8f, -u * 3f), Size(u * 16f, u * 5f))
    drawOval(Color(0xFF8FD3FF), base + Offset(-u * 7f, -u * 2.6f), Size(u * 14f, u * 3.5f))
    drawRect(Color(0xFFDCD3F0), base + Offset(-u * 1f, -u * 9f), Size(u * 2f, u * 7f))
    drawOval(Color(0xFFDCD3F0), base + Offset(-u * 4f, -u * 10f), Size(u * 8f, u * 2.5f))
    for (i in 0 until 6) {
        val ph = (t * 0.9f + i / 6f) % 1f
        val dir = if (i % 2 == 0) 1f else -1f
        val p = base + Offset(dir * ph * u * 6f, -u * 10f - sin(ph * Math.PI.toFloat()) * u * 5f + ph * u * 7f)
        drawCircle(Color(0xFF8FD3FF).copy(alpha = 1f - ph * 0.6f), u * 0.8f, p)
    }
}

private fun DrawScope.lantern(base: Offset, u: Float, t: Float, night: Boolean) {
    drawLine(Color(0xFF6B5A8E), base, base + Offset(0f, -u * 14f), u * 0.9f, StrokeCap.Round)
    val c = base + Offset(0f, -u * 15.5f)
    val glow = if (night) 1f else 0.4f
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE27A).copy(alpha = 0.7f * glow), Color.Transparent), c, u * 7f), u * 7f, c)
    drawRoundRect(Color(0xFFFFE9A8), c + Offset(-u * 2f, -u * 2.5f), Size(u * 4f, u * 5f), CornerRadius(u))
    drawRoundRect(Color(0xFF6B5A8E), c + Offset(-u * 2f, -u * 2.5f), Size(u * 4f, u * 5f), CornerRadius(u), style = Stroke(u * 0.5f))
    drawCircle(Color(0xFFFFB347).copy(alpha = 0.7f + 0.3f * sin(t * 5f)), u * 0.9f, c)
}

private fun DrawScope.flowerBed(c: Offset, u: Float, t: Float, night: Boolean) {
    drawOval(Color(0xFFA0704A), c + Offset(-u * 10f, -u * 1.5f), Size(u * 20f, u * 5f))
    val petals = listOf(Color(0xFFFF8FC7), Color(0xFFFFE27A), Color(0xFFB79CFF), Color(0xFFFFFFFF), Color(0xFFFF6F91))
    for (i in 0 until 7) {
        val p = c + Offset((i - 3) * u * 2.8f, -u * (3f + (i % 2) * 2f))
        drawLine(Color(0xFF4FA35A), p, p + Offset(0f, u * 4f), u * 0.5f)
        flower(p, u * 2f, if (night) petals[i % 5].darker(0.25f) else petals[i % 5], rot = sin(t + i) * 0.3f)
    }
}

private fun DrawScope.cakeTable(base: Offset, u: Float) {
    drawRect(Color(0xFFC98E5C), base + Offset(-u * 6f, -u * 6f), Size(u * 1.2f, u * 6f))
    drawRect(Color(0xFFC98E5C), base + Offset(u * 4.8f, -u * 6f), Size(u * 1.2f, u * 6f))
    drawRoundRect(Color(0xFFFFFFFF), base + Offset(-u * 8f, -u * 7.5f), Size(u * 16f, u * 2f), CornerRadius(u))
    // Layer cake with a cherry.
    drawRoundRect(Color(0xFFFFB3D1), base + Offset(-u * 4f, -u * 12f), Size(u * 8f, u * 4.5f), CornerRadius(u))
    drawRoundRect(Color(0xFFFFFFFF), base + Offset(-u * 4f, -u * 12.4f), Size(u * 8f, u * 1.6f), CornerRadius(u))
    drawCircle(Color(0xFFE53961), u * 1.1f, base + Offset(0f, -u * 13.4f))
}

private fun DrawScope.cloudBed(c: Offset, u: Float) {
    drawRoundRect(Color(0xFFB79CFF), c + Offset(-u * 11f, -u * 2f), Size(u * 22f, u * 4f), CornerRadius(u * 1.5f))
    drawCloud(c + Offset(0f, -u * 3f), u * 24f)
    drawPath(heartPath(c + Offset(u * 6f, -u * 5f), u * 2.2f), Color(0xFFFF8FC7))
}

/** One decoration drawn standing on [base] (for shop icons). */
fun DrawScope.drawDecorItem(value: String, base: Offset, u: Float, t: Float) {
    when (value) {
        "tree" -> crystalTree(base, u, t)
        "swing" -> swing(base, u, t)
        "mushroom" -> mushroom(base, u, false)
        "fountain" -> fountain(base, u, t)
        "lanterns" -> lantern(base, u, t, true)
        "flowers" -> flowerBed(base + Offset(0f, -u), u, t, false)
        "table" -> cakeTable(base, u)
        "bed" -> cloudBed(base + Offset(0f, -u * 2f), u)
    }
}
