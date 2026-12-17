package com.unicornmath.app.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.unicornmath.app.learn.Food
import com.unicornmath.app.learn.Item
import kotlin.math.sin

/** Little triangle flags strung across the top. */
fun DrawScope.drawBunting(y: Float, t: Float, colors: List<Color>) {
    val w = size.width
    val n = 9
    val sag = size.height * 0.02f
    for (i in 0 until n) {
        val x0 = i * w / n
        val x1 = (i + 1) * w / n
        val yy = y + sag * sin((i + 0.5f) / n * Math.PI.toFloat())
        val sway = sin(t * 1.5f + i) * w * 0.004f
        drawPath(Path().apply { moveTo(x0 + w * 0.01f, yy); lineTo(x1 - w * 0.01f, yy); lineTo((x0 + x1) / 2f + sway, yy + w * 0.07f); close() }, colors[i % colors.size])
    }
    drawLine(Color.White, Offset(0f, y), Offset(w, y), w * 0.005f)
}

private fun DrawScope.stripes(a: Color, b: Color, n: Int = 12) {
    val w = size.width / n
    for (i in 0 until n) drawRect(if (i % 2 == 0) a else b, Offset(i * w, 0f), Size(w, size.height))
}

/** The magic bakery: striped wallpaper, shelves with cakes, bunting. */
fun DrawScope.drawBakery(t: Float) {
    stripes(Color(0xFFFFF0F6), Color(0xFFFFE4EF))
    val w = size.width
    val h = size.height
    for (shelf in 0..0) {
        val y = h * 0.965f
        drawRoundRect(Color(0xFFE5B378), Offset(-10f, y), Size(w + 20f, h * 0.014f), CornerRadius(8f))
        for (k in 0 until 5) {
            val x = w * (0.1f + k * 0.2f)
            val s = w * 0.1f
            if ((k + shelf) % 2 == 0) drawItem(Item.CUPCAKE, Offset(x, y - s * 0.4f), s)
            else drawFood(listOf(Food.CAKE, Food.PIE, Food.PIZZA)[(k + shelf) % 3], Offset(x, y - s * 0.3f), s * 0.38f, 1, emptySet(), emptySet(), s * 0.02f)
        }
    }
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x22FF8FC7)), h * 0.5f, h), Offset(0f, h * 0.5f), Size(w, h * 0.5f))
    drawBunting(h * 0.03f, t, listOf(Color(0xFFFF8FC7), Color(0xFFFFE27A), Color(0xFF8FD3FF), Color(0xFFB79CFF)))
}

/** The multiplication zoo: sky, grass, a wooden fence and round trees. */
fun DrawScope.drawZoo(t: Float) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFFB9E2FF), Color(0xFFE8F6FF)), 0f, h * 0.35f), Offset.Zero, Size(w, h * 0.35f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFFA8E6A0), Color(0xFFD4F5C9)), h * 0.35f, h), Offset(0f, h * 0.35f), Size(w, h * 0.65f))
    for (i in 0..3) drawCloud(Offset(((hash(i, 3) * w + t * (5f + i * 2f)) % (w + 200f)) - 100f, h * (0.06f + i * 0.05f)), w * 0.2f)
    for (k in 0 until 5) {
        val x = w * (0.08f + k * 0.23f)
        drawRect(Color(0xFFA0704A), Offset(x - w * 0.012f, h * 0.24f), Size(w * 0.024f, h * 0.1f))
        drawCircle(Color(0xFF7FCB7A), w * 0.07f, Offset(x, h * 0.23f))
        drawCircle(Color(0xFF8EE08A), w * 0.05f, Offset(x - w * 0.02f, h * 0.21f))
    }
    val fy = h * 0.34f
    drawRect(Color(0xFFE5B378), Offset(0f, fy), Size(w, h * 0.01f))
    drawRect(Color(0xFFE5B378), Offset(0f, fy + h * 0.025f), Size(w, h * 0.01f))
    for (i in 0..14) drawRoundRect(Color(0xFFD9A066), Offset(i * w / 14f - w * 0.01f, fy - h * 0.015f), Size(w * 0.02f, h * 0.055f), CornerRadius(w * 0.01f))
    drawBunting(h * 0.0f, t, listOf(Color(0xFF8EE08A), Color(0xFFFFE27A), Color(0xFFFF8FC7)))
}

/** The candy shop: mint stripes, jars of sweets, lollipops. */
fun DrawScope.drawCandyShop(t: Float) {
    stripes(Color(0xFFE9FFF6), Color(0xFFFFF0F8), 10)
    val w = size.width
    val h = size.height
    val y = h * 0.975f
    drawRoundRect(Color(0xFFFFB3D1), Offset(-10f, y), Size(w + 20f, h * 0.014f), CornerRadius(8f))
    for (k in 0 until 4) {
        val x = w * (0.13f + k * 0.25f)
        val jw = w * 0.15f
        val jh = h * 0.1f
        drawRoundRect(Color(0xCCFFFFFF), Offset(x - jw / 2, y - jh), Size(jw, jh), CornerRadius(jw * 0.2f))
        val item = listOf(Item.CANDY, Item.STAR, Item.COOKIE, Item.CHOCOLATE)[k]
        for (j in 0 until 4) drawItem(item, Offset(x - jw * 0.22f + (j % 2) * jw * 0.44f, y - jh * 0.3f - (j / 2) * jh * 0.38f), jw * 0.42f)
        drawRoundRect(Color(0xFFB79CFF), Offset(x - jw * 0.4f, y - jh - h * 0.012f), Size(jw * 0.8f, h * 0.014f), CornerRadius(6f))
    }
    for (k in 0..1) {
        val x = if (k == 0) w * 0.06f else w * 0.94f
        drawLine(Color.White, Offset(x, h * 0.42f), Offset(x, h * 0.3f), w * 0.012f)
        drawCircle(listOf(Color(0xFFFF8FC7), Color(0xFF8FD3FF))[k], w * 0.045f, Offset(x, h * 0.3f))
        drawCircle(Color.White.copy(alpha = 0.6f), w * 0.02f, Offset(x - w * 0.012f, h * 0.295f))
    }
    drawBunting(h * 0.03f, t, listOf(Color(0xFF7FE3C4), Color(0xFFFF8FC7), Color(0xFFFFE27A)))
}
