package com.unicornmath.app.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The unicorn's home areas (backgrounds of the hub). */
enum class Area { MEADOW, CLOUDS, CRYSTAL, BEACH }

/** Deterministic pseudo-random numbers for scenery placement (same picture every frame). */
internal fun hash(i: Int, salt: Int = 0): Float {
    var x = i * 374761393 + salt * 668265263
    x = (x xor (x ushr 13)) * 1274126177
    return ((x xor (x ushr 16)) and 0xFFFF) / 65535f
}

fun DrawScope.drawSky(night: Boolean, area: Area, t: Float) {
    val colors = when {
        night -> listOf(Color(0xFF1E1650), Color(0xFF3B2A7A), Color(0xFF7A4DA8))
        area == Area.CRYSTAL -> listOf(Color(0xFF6E5BD6), Color(0xFFB79CFF), Color(0xFFFFC2E0))
        area == Area.BEACH -> listOf(Color(0xFF7CCBFF), Color(0xFFB9E2FF), Color(0xFFFFE3C7))
        else -> listOf(Color(0xFF8FD3FF), Color(0xFFB9E2FF), Color(0xFFFFD6EC))
    }
    drawRect(Brush.verticalGradient(colors, 0f, size.height * 0.75f))
    if (night) {
        for (i in 0 until 70) {
            val p = Offset(hash(i, 1) * size.width, hash(i, 2) * size.height * 0.55f)
            val tw = 0.5f + 0.5f * sin(t * (1.5f + hash(i, 3) * 2f) + i)
            val r = (1.2f + hash(i, 4) * 2.2f) * size.minDimension / 400f
            if (i % 9 == 0) drawPath(starPath(p, r * 2.6f, 0.3f, 4, t * 0.2f), Color.White.copy(alpha = 0.5f + 0.5f * tw))
            else drawCircle(Color.White.copy(alpha = 0.3f + 0.6f * tw), r, p)
        }
        drawMoon(Offset(size.width * 0.22f, size.height * 0.12f), size.minDimension * 0.08f)
    } else {
        drawSun(Offset(size.width * 0.18f, size.height * 0.1f), size.minDimension * 0.085f, t)
    }
}

fun DrawScope.drawSun(c: Offset, r: Float, t: Float) {
    drawCircle(Brush.radialGradient(listOf(Color(0x88FFF3B0), Color.Transparent), c, r * 2.6f), r * 2.6f, c)
    rotate(t * 8f, c) {
        for (i in 0 until 12) {
            val a = i * PI.toFloat() / 6f
            drawLine(Color(0xFFFFD54F), Offset(c.x + cos(a) * r * 1.25f, c.y + sin(a) * r * 1.25f), Offset(c.x + cos(a) * r * 1.6f, c.y + sin(a) * r * 1.6f), r * 0.16f, cap = StrokeCap.Round)
        }
    }
    drawCircle(Color(0xFFFFE27A), r, c)
    // Sleepy-happy sun face.
    drawCircle(Color(0xFF8A5A00), r * 0.08f, c + Offset(-r * 0.32f, -r * 0.1f))
    drawCircle(Color(0xFF8A5A00), r * 0.08f, c + Offset(r * 0.32f, -r * 0.1f))
    drawArc(Color(0xFF8A5A00), 20f, 140f, false, Offset(c.x - r * 0.3f, c.y - r * 0.15f), Size(r * 0.6f, r * 0.5f), style = Stroke(r * 0.07f, cap = StrokeCap.Round))
    drawCircle(Color(0x66FF8FC7), r * 0.14f, c + Offset(-r * 0.55f, r * 0.2f))
    drawCircle(Color(0x66FF8FC7), r * 0.14f, c + Offset(r * 0.55f, r * 0.2f))
}

fun DrawScope.drawMoon(c: Offset, r: Float) {
    drawCircle(Brush.radialGradient(listOf(Color(0x55FFF8D0), Color.Transparent), c, r * 2.5f), r * 2.5f, c)
    drawCircle(Color(0xFFFFF4C2), r, c)
    drawCircle(Color(0xFFF2E3A0), r * 0.2f, c + Offset(r * 0.35f, -r * 0.3f))
    drawCircle(Color(0xFFF2E3A0), r * 0.13f, c + Offset(-r * 0.4f, r * 0.35f))
    // Sleeping face.
    drawArc(Color(0xFF8C7A3A), 0f, 180f, false, Offset(c.x - r * 0.45f, c.y - r * 0.1f), Size(r * 0.3f, r * 0.2f), style = Stroke(r * 0.06f, cap = StrokeCap.Round))
    drawArc(Color(0xFF8C7A3A), 0f, 180f, false, Offset(c.x + r * 0.1f, c.y - r * 0.1f), Size(r * 0.3f, r * 0.2f), style = Stroke(r * 0.06f, cap = StrokeCap.Round))
}

/** A fluffy cloud made of overlapping circles; [w] is its width. */
fun DrawScope.drawCloud(c: Offset, w: Float, alpha: Float = 1f, tint: Color = Color.White) {
    val r = w / 4f
    val shadow = Color(0xFFD9CCF5).copy(alpha = 0.7f * alpha)
    val parts = listOf(Offset(-1.3f, 0.3f) to 0.75f, Offset(-0.5f, -0.3f) to 1.05f, Offset(0.5f, -0.45f) to 1.15f, Offset(1.35f, 0.25f) to 0.8f, Offset(0f, 0.35f) to 0.95f)
    for ((o, s) in parts) drawCircle(shadow, r * s, Offset(c.x + o.x * r, c.y + o.y * r + r * 0.12f))
    for ((o, s) in parts) drawCircle(tint.copy(alpha = alpha), r * s, Offset(c.x + o.x * r, c.y + o.y * r))
    drawCircle(Color.White.copy(alpha = 0.6f * alpha), r * 0.35f, Offset(c.x - r * 0.6f, c.y - r * 0.55f))
}

fun DrawScope.drawRainbow(c: Offset, radius: Float, band: Float, alpha: Float = 0.85f) {
    val cols = listOf(0xFFFF8A9A, 0xFFFFB48F, 0xFFFFE27A, 0xFF8EE08A, 0xFF8FD3FF, 0xFFB79CFF).map { Color(it).copy(alpha = alpha) }
    cols.forEachIndexed { i, col ->
        val rr = radius - i * band
        drawArc(col, 180f, 180f, false, Offset(c.x - rr, c.y - rr), Size(rr * 2f, rr * 2f), style = Stroke(band * 1.02f))
    }
}

/** A pastel fairy-tale castle standing on [base] (bottom-center), [h] tall. */
fun DrawScope.drawCastle(base: Offset, h: Float, t: Float, night: Boolean) {
    val wall = if (night) Color(0xFFC6A9E8) else Color(0xFFFFD1EA)
    val roof = if (night) Color(0xFF8A63F0) else Color(0xFFB79CFF)
    val window = if (night) Color(0xFFFFE27A) else Color(0xFF8A63F0)
    val u = h / 100f
    fun tower(cx: Float, w: Float, top: Float) {
        val wallTop = base.y - top * u
        drawRect(wall, Offset(cx - w * u / 2f, wallTop), Size(w * u, top * u))
        drawRect(wall.darker(0.1f), Offset(cx + w * u * 0.2f, wallTop), Size(w * u * 0.3f, top * u))
        val cone = Path().apply {
            moveTo(cx - w * u * 0.65f, wallTop + 1f)
            lineTo(cx, wallTop - w * u * 1.3f)
            lineTo(cx + w * u * 0.65f, wallTop + 1f)
            close()
        }
        drawPath(cone, roof)
        // Flag.
        val fy = wallTop - w * u * 1.3f
        drawLine(Color(0xFF7A5FA6), Offset(cx, fy), Offset(cx, fy - 9f * u), 1.2f * u)
        val wave = sin(t * 4f + cx) * 1.5f * u
        drawPath(Path().apply { moveTo(cx, fy - 9f * u); lineTo(cx + 7f * u, fy - 7f * u + wave); lineTo(cx, fy - 4.5f * u); close() }, Color(0xFFFF5FA8))
        drawRoundRect(window, Offset(cx - 2f * u, wallTop + top * u * 0.25f), Size(4f * u, 6f * u), androidx.compose.ui.geometry.CornerRadius(2f * u))
    }
    tower(base.x - 30f * u, 14f, 62f)
    tower(base.x + 30f * u, 14f, 62f)
    // Main keep.
    drawRect(wall, Offset(base.x - 24f * u, base.y - 48f * u), Size(48f * u, 48f * u))
    for (i in 0..4) drawRect(wall, Offset(base.x - 24f * u + i * 10.5f * u, base.y - 53f * u), Size(6f * u, 6f * u))
    tower(base.x, 18f, 78f)
    // Door.
    drawRoundRect(Color(0xFFB0789E), Offset(base.x - 7f * u, base.y - 18f * u), Size(14f * u, 18f * u), androidx.compose.ui.geometry.CornerRadius(7f * u))
    drawPath(heartPath(Offset(base.x, base.y - 25f * u), 3.2f * u), Color(0xFFFF5FA8))
    // Round windows on the keep (they glow at night).
    for (wx in listOf(-14f, 14f)) {
        val c = Offset(base.x + wx * u, base.y - 32f * u)
        if (night) drawCircle(Color(0x55FFE27A), 6f * u, c)
        drawCircle(window, 3f * u, c)
    }
}

/** Rolling hills, flowers and the path: the meadow floor from [horizon] (fraction of height) down. */
fun DrawScope.drawMeadowGround(horizon: Float, night: Boolean, t: Float, area: Area) {
    val h = size.height
    val w = size.width
    val far = when (area) {
        Area.CLOUDS -> Color(0xFFF3ECFF); Area.CRYSTAL -> Color(0xFF9C7BE0); Area.BEACH -> Color(0xFF7FD6E8)
        else -> if (night) Color(0xFF4E6A8F) else Color(0xFFB7E3A8)
    }
    val near = when (area) {
        Area.CLOUDS -> Color(0xFFFFFFFF); Area.CRYSTAL -> Color(0xFFB79CFF); Area.BEACH -> Color(0xFFFFE3B0)
        else -> if (night) Color(0xFF3F7A5E) else Color(0xFF8EE08A)
    }
    val y0 = h * horizon
    val farHill = Path().apply {
        moveTo(0f, y0 + h * 0.04f)
        cubicTo(w * 0.25f, y0 - h * 0.05f, w * 0.45f, y0 - h * 0.02f, w * 0.6f, y0 + h * 0.01f)
        cubicTo(w * 0.75f, y0 + h * 0.03f, w * 0.9f, y0 - h * 0.04f, w, y0)
        lineTo(w, h); lineTo(0f, h); close()
    }
    drawPath(farHill, far)
    val nearHill = Path().apply {
        moveTo(0f, y0 + h * 0.1f)
        cubicTo(w * 0.3f, y0 + h * 0.03f, w * 0.7f, y0 + h * 0.12f, w, y0 + h * 0.06f)
        lineTo(w, h); lineTo(0f, h); close()
    }
    drawPath(nearHill, Brush.verticalGradient(listOf(near, near.darker(if (night) 0.1f else 0.12f)), y0, h))
    if (area == Area.BEACH) {
        // Foamy scalloped shoreline.
        val foam = Path().apply {
            val yy = y0 + h * 0.085f
            moveTo(0f, yy)
            val n = 10
            for (i in 0 until n) {
                val x0 = i * w / n
                val x1 = (i + 1) * w / n
                quadraticTo((x0 + x1) / 2f, yy - h * 0.018f + sin(t * 1.5f + i) * 2f, x1, yy)
            }
        }
        drawPath(foam, Color.White.copy(alpha = 0.85f), style = Stroke(h * 0.008f, cap = StrokeCap.Round))
    }
    // Flowers / crystals / shells scattered over the near hill.
    for (i in 0 until 26) {
        val x = hash(i, 7) * w
        val y = y0 + h * 0.12f + hash(i, 8) * (h - y0 - h * 0.14f)
        val r = w * (0.012f + 0.012f * hash(i, 9)) * (0.6f + (y - y0) / (h - y0))
        when (area) {
            Area.CRYSTAL -> drawPath(Path().apply { moveTo(x, y - r * 2.4f); lineTo(x + r * 0.8f, y); lineTo(x - r * 0.8f, y); close() }, listOf(Color(0xFFE7DBFF), Color(0xFF8FD3FF), Color(0xFFFF8FC7))[i % 3].copy(alpha = 0.9f))
            Area.CLOUDS -> drawCircle(Color(0xFFE8E0FF), r * 1.3f, Offset(x, y))
            Area.BEACH -> drawArc(listOf(Color(0xFFFFB3C7), Color(0xFFFFFFFF), Color(0xFFFFD08A))[i % 3], 180f, 180f, true, Offset(x - r, y - r), Size(r * 2f, r * 2f))
            else -> {
                val petal = listOf(Color(0xFFFF8FC7), Color(0xFFFFFFFF), Color(0xFFFFE27A), Color(0xFFB79CFF), Color(0xFF8FD3FF))[i % 5]
                drawLine(Color(0xFF4FA35A), Offset(x, y), Offset(x, y + r * 1.6f), r * 0.3f)
                flower(Offset(x, y), r, if (night) petal.darker(0.25f) else petal, rot = sin(t + i) * 0.2f)
            }
        }
    }
}

/** Full hub background for an area. */
fun DrawScope.drawHome(area: Area, night: Boolean, t: Float) = clipRect { drawHomeInner(area, night, t) }

private fun DrawScope.drawHomeInner(area: Area, night: Boolean, t: Float) {
    drawSky(night, area, t)
    val w = size.width
    val h = size.height
    if (!night) drawRainbow(Offset(w * 0.62f, h * 0.5f), w * 0.55f, w * 0.035f, 0.7f)
    // Drifting clouds.
    for (i in 0..3) {
        val speed = 6f + i * 3f
        val x = ((hash(i, 11) * (w + 300f) + t * speed) % (w + 300f)) - 150f
        drawCloud(Offset(x, h * (0.08f + 0.09f * i)), w * (0.22f + 0.06f * hash(i, 12)), if (night) 0.35f else 0.95f)
    }
    when (area) {
        Area.MEADOW -> drawCastle(Offset(w * 0.78f, h * 0.47f), h * 0.2f, t, night)
        Area.CLOUDS -> for (i in 0..2) drawCloud(Offset(w * (0.2f + i * 0.33f), h * 0.47f), w * 0.4f)
        Area.CRYSTAL -> for (i in 0..4) {
            val x = w * (0.1f + i * 0.2f); val hh = h * (0.12f + 0.06f * hash(i, 5))
            drawPath(Path().apply { moveTo(x, h * 0.5f - hh); lineTo(x + w * 0.06f, h * 0.5f); lineTo(x - w * 0.06f, h * 0.5f); close() }, Color(0xFFE7DBFF).copy(alpha = 0.85f))
        }
        Area.BEACH -> drawRect(Brush.verticalGradient(listOf(Color(0xFF5EC8F0), Color(0xFF8FE3F5)), h * 0.44f, h * 0.52f), Offset(0f, h * 0.44f), Size(w, h * 0.08f))
    }
    drawMeadowGround(0.48f, night, t, area)
}

/** Twinkling sparkles around [c] within [radius]. */
fun DrawScope.drawSparkles(c: Offset, radius: Float, t: Float, count: Int = 8, color: Color = Color(0xFFFFE27A)) {
    for (i in 0 until count) {
        val a = hash(i, 21) * 2f * PI.toFloat() + t * 0.3f
        val d = radius * (0.5f + 0.5f * hash(i, 22))
        val tw = sin(t * (2f + hash(i, 23) * 3f) + i * 1.7f)
        if (tw < 0f) continue
        val p = Offset(c.x + cos(a) * d, c.y + sin(a) * d * 0.8f)
        drawPath(starPath(p, radius * 0.07f * tw + 2f, 0.3f, 4, 0f), if (i % 3 == 0) Color.White else color)
    }
}
