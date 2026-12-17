package com.unicornmath.app.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.unicornmath.app.learn.Animal
import com.unicornmath.app.learn.Food
import com.unicornmath.app.learn.Item
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val Ink = Color(0xFF4B2A7B)

/** Colors of a round food: base, colored slice, second colored slice, topping. */
private data class FoodPalette(val base: Color, val fill: Color, val extra: Color, val rim: Color)

private fun palette(f: Food) = when (f) {
    Food.CAKE -> FoodPalette(Color(0xFFFFF3E0), Color(0xFFFF8FC7), Color(0xFFB79CFF), Color(0xFFFFD6E8))
    Food.PIZZA -> FoodPalette(Color(0xFFFFE9B0), Color(0xFFFF7A59), Color(0xFF8EE08A), Color(0xFFE8B566))
    Food.PIE -> FoodPalette(Color(0xFFF4DDB8), Color(0xFFB79CFF), Color(0xFF8FD3FF), Color(0xFFD9A066))
}

/**
 * A round food seen from above, cut into [den] slices. Slices in [colored] get the main color
 * (as a set of indexes), [extra] slices after them the second color. [den] <= 1 draws a whole food.
 */
fun DrawScope.drawFood(food: Food, c: Offset, r: Float, den: Int, colored: Set<Int>, extra: Set<Int> = emptySet(), outline: Float = r * 0.04f) {
    val p = palette(food)
    // Plate.
    drawCircle(Color.White, r * 1.08f, c)
    drawCircle(Color(0xFFE9E1F7), r * 1.08f, c, style = Stroke(outline * 0.8f))
    drawCircle(p.rim, r, c)
    drawCircle(p.base, r * 0.9f, c)
    val n = den.coerceAtLeast(1)
    val sweep = 360f / n
    for (i in 0 until n) {
        val col = when (i) { in colored -> p.fill; in extra -> p.extra; else -> null } ?: continue
        drawArc(col, -90f + i * sweep, sweep, true, Offset(c.x - r * 0.9f, c.y - r * 0.9f), Size(r * 1.8f, r * 1.8f))
    }
    // Toppings: sprinkles / pepperoni / lattice dots, deterministic.
    for (k in 0 until 18) {
        val a = hash(k, 31) * 2f * PI.toFloat()
        val d = r * (0.2f + 0.62f * hash(k, 32))
        val q = Offset(c.x + cos(a) * d, c.y + sin(a) * d)
        when (food) {
            Food.CAKE -> drawLine(listOf(Color.White, Color(0xFFFFE27A), Color(0xFF8FD3FF))[k % 3].copy(alpha = 0.9f), q, q + Offset(r * 0.06f, r * 0.03f), r * 0.03f, StrokeCap.Round)
            Food.PIZZA -> if (k % 3 == 0) drawCircle(Color(0xFFD9483B).copy(alpha = 0.85f), r * 0.07f, q)
            Food.PIE -> if (k % 2 == 0) drawCircle(Color.White.copy(alpha = 0.45f), r * 0.04f, q)
        }
    }
    if (food == Food.CAKE) drawCircle(Color(0xFFE53961), r * 0.1f, c)
    // Cut lines.
    if (n > 1) for (i in 0 until n) {
        val a = Math.toRadians((-90.0 + i * sweep)).toFloat()
        drawLine(Ink.copy(alpha = 0.75f), c, Offset(c.x + cos(a) * r * 0.9f, c.y + sin(a) * r * 0.9f), outline, StrokeCap.Round)
    }
    drawCircle(Ink.copy(alpha = 0.75f), r * 0.9f, c, style = Stroke(outline))
}

/** Which slice (0-based, clockwise from 12 o'clock) a point falls in, or -1 if outside. */
fun sliceAt(c: Offset, r: Float, den: Int, p: Offset): Int {
    if (hypot(p.x - c.x, p.y - c.y) > r * 1.05f || den < 1) return -1
    var a = Math.toDegrees(atan2((p.y - c.y).toDouble(), (p.x - c.x).toDouble())).toFloat() + 90f
    if (a < 0) a += 360f
    return ((a / (360f / den)).toInt()).coerceIn(0, den - 1)
}

/** A small treat or object centered at [c], fitting in a square of side [s]. */
fun DrawScope.drawItem(item: Item, c: Offset, s: Float, dim: Boolean = false) {
    val a = if (dim) 0.35f else 1f
    val w = s * 0.03f
    when (item) {
        Item.CUPCAKE -> {
            val cup = Path().apply {
                moveTo(c.x - s * 0.3f, c.y); lineTo(c.x + s * 0.3f, c.y)
                lineTo(c.x + s * 0.22f, c.y + s * 0.38f); lineTo(c.x - s * 0.22f, c.y + s * 0.38f); close()
            }
            fillOutlined(cup, Color(0xFF8FD3FF).copy(alpha = a), width = w)
            for (i in -1..1) drawLine(Color.White.copy(alpha = 0.6f * a), Offset(c.x + i * s * 0.12f, c.y + s * 0.04f), Offset(c.x + i * s * 0.09f, c.y + s * 0.34f), w)
            val cream = Path().apply {
                moveTo(c.x - s * 0.36f, c.y + s * 0.02f)
                cubicTo(c.x - s * 0.45f, c.y - s * 0.25f, c.x - s * 0.1f, c.y - s * 0.22f, c.x - s * 0.05f, c.y - s * 0.3f)
                cubicTo(c.x + s * 0.05f, c.y - s * 0.45f, c.x + s * 0.2f, c.y - s * 0.28f, c.x + s * 0.2f, c.y - s * 0.2f)
                cubicTo(c.x + s * 0.45f, c.y - s * 0.2f, c.x + s * 0.45f, c.y + s * 0.02f, c.x + s * 0.36f, c.y + s * 0.02f)
                close()
            }
            fillOutlined(cream, Color(0xFFFFB3D1).copy(alpha = a), width = w)
            drawCircle(Color(0xFFE53961).copy(alpha = a), s * 0.07f, Offset(c.x + s * 0.02f, c.y - s * 0.38f))
        }
        Item.CANDY -> {
            val col = Color(0xFFFF8FC7).copy(alpha = a)
            val l = Path().apply { moveTo(c.x - s * 0.2f, c.y); lineTo(c.x - s * 0.42f, c.y - s * 0.16f); lineTo(c.x - s * 0.42f, c.y + s * 0.16f); close() }
            val r = Path().apply { moveTo(c.x + s * 0.2f, c.y); lineTo(c.x + s * 0.42f, c.y - s * 0.16f); lineTo(c.x + s * 0.42f, c.y + s * 0.16f); close() }
            fillOutlined(l, col, width = w); fillOutlined(r, col, width = w)
            drawCircle(Color(0xFFFFE27A).copy(alpha = a), s * 0.22f, c)
            drawArc(col, 200f, 80f, false, Offset(c.x - s * 0.15f, c.y - s * 0.15f), Size(s * 0.3f, s * 0.3f), style = Stroke(s * 0.05f, cap = StrokeCap.Round))
            drawCircle(Ink.copy(alpha = 0.7f * a), s * 0.22f, c, style = Stroke(w))
        }
        Item.COOKIE -> {
            drawCircle(Color(0xFFE5B378).copy(alpha = a), s * 0.4f, c)
            drawCircle(Ink.copy(alpha = 0.6f * a), s * 0.4f, c, style = Stroke(w))
            for (k in 0 until 6) {
                val ang = k * 1.1f + 0.3f
                drawCircle(Color(0xFF6B4226).copy(alpha = a), s * 0.055f, Offset(c.x + cos(ang) * s * 0.22f, c.y + sin(ang) * s * 0.22f))
            }
        }
        Item.STAR -> {
            fillOutlined(starPath(c, s * 0.44f, 0.48f, 5), Color(0xFFFFD54F).copy(alpha = a), width = w)
            drawCircle(Ink.copy(alpha = a), s * 0.03f, Offset(c.x - s * 0.08f, c.y))
            drawCircle(Ink.copy(alpha = a), s * 0.03f, Offset(c.x + s * 0.08f, c.y))
        }
        Item.BAG -> {
            val bag = Path().apply {
                moveTo(c.x - s * 0.3f, c.y - s * 0.15f); lineTo(c.x + s * 0.3f, c.y - s * 0.15f)
                lineTo(c.x + s * 0.36f, c.y + s * 0.4f); lineTo(c.x - s * 0.36f, c.y + s * 0.4f); close()
            }
            fillOutlined(bag, Color(0xFFB79CFF).copy(alpha = a), width = w)
            drawArc(Ink.copy(alpha = 0.7f * a), 180f, 180f, false, Offset(c.x - s * 0.15f, c.y - s * 0.35f), Size(s * 0.3f, s * 0.4f), style = Stroke(w * 1.5f))
            drawPath(heartPath(Offset(c.x, c.y + s * 0.12f), s * 0.1f), Color.White.copy(alpha = a))
        }
        Item.BOX -> {
            drawRoundRect(Color(0xFFFF8FC7).copy(alpha = a), Offset(c.x - s * 0.36f, c.y - s * 0.26f), Size(s * 0.72f, s * 0.62f), CornerRadius(s * 0.06f))
            drawRect(Color(0xFFFFE27A).copy(alpha = a), Offset(c.x - s * 0.06f, c.y - s * 0.26f), Size(s * 0.12f, s * 0.62f))
            drawRoundRect(Ink.copy(alpha = 0.6f * a), Offset(c.x - s * 0.36f, c.y - s * 0.26f), Size(s * 0.72f, s * 0.62f), CornerRadius(s * 0.06f), style = Stroke(w))
            drawCircle(Color(0xFFFFE27A).copy(alpha = a), s * 0.08f, Offset(c.x - s * 0.1f, c.y - s * 0.32f))
            drawCircle(Color(0xFFFFE27A).copy(alpha = a), s * 0.08f, Offset(c.x + s * 0.1f, c.y - s * 0.32f))
        }
        Item.CHOCOLATE -> {
            drawRoundRect(Color(0xFF8B5A3C).copy(alpha = a), Offset(c.x - s * 0.3f, c.y - s * 0.38f), Size(s * 0.6f, s * 0.76f), CornerRadius(s * 0.05f))
            for (i in 0..1) for (j in 0..2) drawRoundRect(Color(0xFFA0704A).copy(alpha = a), Offset(c.x - s * 0.26f + i * s * 0.27f, c.y - s * 0.34f + j * s * 0.24f), Size(s * 0.23f, s * 0.2f), CornerRadius(s * 0.03f))
        }
        Item.APPLE -> {
            drawCircle(Color(0xFFFF6F7D).copy(alpha = a), s * 0.34f, Offset(c.x, c.y + s * 0.05f))
            drawCircle(Ink.copy(alpha = 0.55f * a), s * 0.34f, Offset(c.x, c.y + s * 0.05f), style = Stroke(w))
            drawLine(Color(0xFF6B4226).copy(alpha = a), Offset(c.x, c.y - s * 0.25f), Offset(c.x + s * 0.04f, c.y - s * 0.4f), w * 1.5f, StrokeCap.Round)
            drawOval(Color(0xFF8EE08A).copy(alpha = a), Offset(c.x + s * 0.05f, c.y - s * 0.42f), Size(s * 0.2f, s * 0.1f))
            drawCircle(Color.White.copy(alpha = 0.5f * a), s * 0.07f, Offset(c.x - s * 0.13f, c.y - s * 0.07f))
        }
    }
}

/** A cute animal face (front view) centered at [c] in a square of side [s]. */
fun DrawScope.drawAnimal(animal: Animal, c: Offset, s: Float, blink: Boolean = false) {
    val r = s * 0.36f
    val w = s * 0.03f
    val (body, ear, inner) = when (animal) {
        Animal.BUNNY -> Triple(Color(0xFFFFFFFF), Color(0xFFFFFFFF), Color(0xFFFFB3D1))
        Animal.CHICK -> Triple(Color(0xFFFFE27A), Color(0xFFFFE27A), Color(0xFFFFB347))
        Animal.KITTEN -> Triple(Color(0xFFFFC796), Color(0xFFFFC796), Color(0xFFFFB3D1))
        Animal.PENGUIN -> Triple(Color(0xFF5B6B8C), Color(0xFF5B6B8C), Color.White)
        Animal.BEAR -> Triple(Color(0xFFC98E5C), Color(0xFFC98E5C), Color(0xFFF4DDB8))
        Animal.DUCKLING -> Triple(Color(0xFFFFF0A0), Color(0xFFFFF0A0), Color(0xFFFF9A3C))
    }
    // Ears.
    when (animal) {
        Animal.BUNNY -> for (sx in listOf(-1f, 1f)) {
            val e = ellipsePath(c.x + sx * r * 0.4f, c.y - r * 1.1f, r * 0.24f, r * 0.6f)
            fillOutlined(e, ear, width = w)
            drawPath(ellipsePath(c.x + sx * r * 0.4f, c.y - r * 1.05f, r * 0.11f, r * 0.42f), inner)
        }
        Animal.KITTEN -> for (sx in listOf(-1f, 1f)) {
            val e = Path().apply { moveTo(c.x + sx * r * 0.85f, c.y - r * 0.2f); lineTo(c.x + sx * r * 0.75f, c.y - r * 1.15f); lineTo(c.x + sx * r * 0.15f, c.y - r * 0.75f); close() }
            fillOutlined(e, ear, width = w)
        }
        Animal.BEAR -> for (sx in listOf(-1f, 1f)) {
            drawCircle(ear, r * 0.32f, Offset(c.x + sx * r * 0.72f, c.y - r * 0.72f))
            drawCircle(Ink.copy(alpha = 0.6f), r * 0.32f, Offset(c.x + sx * r * 0.72f, c.y - r * 0.72f), style = Stroke(w))
            drawCircle(inner, r * 0.17f, Offset(c.x + sx * r * 0.72f, c.y - r * 0.72f))
        }
        Animal.CHICK, Animal.DUCKLING -> drawPath(Path().apply {
            moveTo(c.x, c.y - r * 0.9f); quadraticTo(c.x - r * 0.1f, c.y - r * 1.35f, c.x + r * 0.15f, c.y - r * 1.3f)
            quadraticTo(c.x + r * 0.05f, c.y - r * 1.1f, c.x + r * 0.1f, c.y - r * 0.95f); close()
        }, body.darker(0.08f))
        else -> Unit
    }
    fillOutlined(ellipsePath(c.x, c.y, r, r * 0.94f), body, width = w)
    if (animal == Animal.PENGUIN) drawPath(ellipsePath(c.x, c.y + r * 0.12f, r * 0.72f, r * 0.72f), inner)
    // Eyes.
    for (sx in listOf(-1f, 1f)) {
        val e = Offset(c.x + sx * r * 0.36f, c.y - r * 0.1f)
        if (blink) drawArc(Ink, 20f, 140f, false, Offset(e.x - r * 0.12f, e.y - r * 0.12f), Size(r * 0.24f, r * 0.2f), style = Stroke(w * 1.2f, cap = StrokeCap.Round))
        else {
            drawCircle(Ink, r * 0.12f, e)
            drawCircle(Color.White, r * 0.045f, e + Offset(-r * 0.04f, -r * 0.04f))
        }
        drawCircle(Color(0xFFFF8FB3).copy(alpha = 0.55f), r * 0.13f, Offset(c.x + sx * r * 0.6f, c.y + r * 0.2f))
    }
    // Nose / beak and smile.
    when (animal) {
        Animal.CHICK, Animal.DUCKLING, Animal.PENGUIN -> {
            val beak = Path().apply { moveTo(c.x - r * 0.16f, c.y + r * 0.1f); lineTo(c.x + r * 0.16f, c.y + r * 0.1f); lineTo(c.x, c.y + r * 0.32f); close() }
            fillOutlined(beak, Color(0xFFFF9A3C), width = w * 0.7f)
        }
        Animal.BEAR -> {
            drawOval(inner, Offset(c.x - r * 0.3f, c.y + r * 0.02f), Size(r * 0.6f, r * 0.42f))
            drawOval(Ink, Offset(c.x - r * 0.1f, c.y + r * 0.06f), Size(r * 0.2f, r * 0.13f))
            drawArc(Ink, 20f, 140f, false, Offset(c.x - r * 0.14f, c.y + r * 0.1f), Size(r * 0.28f, r * 0.22f), style = Stroke(w, cap = StrokeCap.Round))
        }
        else -> {
            drawPath(heartPath(Offset(c.x, c.y + r * 0.12f), r * 0.08f), Color(0xFFFF8FB3))
            drawArc(Ink, 20f, 140f, false, Offset(c.x - r * 0.14f, c.y + r * 0.14f), Size(r * 0.28f, r * 0.2f), style = Stroke(w, cap = StrokeCap.Round))
            if (animal == Animal.KITTEN) for (sx in listOf(-1f, 1f)) for (k in 0..1) {
                drawLine(Ink.copy(alpha = 0.5f), Offset(c.x + sx * r * 0.45f, c.y + r * (0.18f + k * 0.12f)), Offset(c.x + sx * r * 0.95f, c.y + r * (0.12f + k * 0.2f)), w * 0.6f)
            }
        }
    }
}

/** A chocolate bar of [rows]×[cols] squares, [colored] of them (row by row) highlighted. */
fun DrawScope.drawBar(rect: Rect, rows: Int, cols: Int, colored: Int) {
    val gap = rect.width * 0.02f
    val cw = (rect.width - gap * (cols + 1)) / cols
    val ch = (rect.height - gap * (rows + 1)) / rows
    drawRoundRect(Color(0xFF6B4226), rect.topLeft, rect.size, CornerRadius(gap * 2))
    var k = 0
    for (rr in 0 until rows) for (cc in 0 until cols) {
        val on = k++ < colored
        val tl = Offset(rect.left + gap + cc * (cw + gap), rect.top + gap + rr * (ch + gap))
        drawRoundRect(if (on) Color(0xFFFF8FC7) else Color(0xFFA0704A), tl, Size(cw, ch), CornerRadius(gap))
        drawRoundRect(Color.White.copy(alpha = 0.18f), tl, Size(cw, ch * 0.3f), CornerRadius(gap))
    }
}

/** Soft background gradient helper for cards. */
fun pastel(c: Color) = Brush.verticalGradient(listOf(c.lighter(0.5f), c.lighter(0.2f)))
