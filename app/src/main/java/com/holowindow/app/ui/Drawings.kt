package com.holowindow.app.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin

/** Canvas helpers for the illustrations in the splash, tutorial and permission screens. */
object Drawings {
    private val faces = arrayOf(
        intArrayOf(0, 2, 6, 4), intArrayOf(1, 3, 7, 5), intArrayOf(0, 1, 5, 4),
        intArrayOf(2, 3, 7, 6), intArrayOf(0, 1, 3, 2), intArrayOf(4, 5, 7, 6),
    )
    private val edges = arrayOf(
        0 to 1, 2 to 3, 4 to 5, 6 to 7, 0 to 2, 1 to 3, 4 to 6, 5 to 7, 0 to 4, 1 to 5, 2 to 6, 3 to 7,
    )

    /** A shaded, glowing cube rotated by [yaw]/[pitch] (radians), painter-sorted. */
    fun DrawScope.glowCube(center: Offset, size: Float, yaw: Float, pitch: Float, colors: List<Color>) {
        val pts = Array(8) { i ->
            var x = if (i and 1 == 0) -1f else 1f
            var y = if (i and 2 == 0) -1f else 1f
            var z = if (i and 4 == 0) -1f else 1f
            // Rotate around Y, then X.
            val x1 = x * cos(yaw) + z * sin(yaw)
            val z1 = -x * sin(yaw) + z * cos(yaw)
            x = x1; z = z1
            val y2 = y * cos(pitch) - z * sin(pitch)
            val z2 = y * sin(pitch) + z * cos(pitch)
            y = y2; z = z2
            floatArrayOf(x, y, z)
        }
        val proj = pts.map { p ->
            val s = size / (5f - p[2]) * 2.2f
            Offset(center.x + p[0] * s, center.y - p[1] * s)
        }
        val order = faces.indices.sortedBy { f -> faces[f].sumOf { pts[it][2].toDouble() } }
        for (f in order) {
            val q = faces[f]
            val depth = q.sumOf { pts[it][2].toDouble() }.toFloat() / 4f
            val shade = (0.55f + 0.45f * ((depth + 1.4f) / 2.8f)).coerceIn(0.3f, 1f)
            val c = colors[f % colors.size]
            val path = Path().apply {
                moveTo(proj[q[0]].x, proj[q[0]].y)
                for (k in 1..3) lineTo(proj[q[k]].x, proj[q[k]].y)
                close()
            }
            drawPath(path, Color(c.red * shade, c.green * shade, c.blue * shade, 0.92f))
        }
        for (glow in listOf(10f to 0.12f, 5f to 0.25f, 1.8f to 1f)) {
            for ((a, b) in edges) {
                drawLine(Color.White.copy(alpha = glow.second), proj[a], proj[b], strokeWidth = glow.first, cap = StrokeCap.Round)
            }
        }
    }

    /** A glowing rounded-rectangle frame (the "window"). */
    fun DrawScope.glowFrame(topLeft: Offset, size: Size, color: Color, radius: Float = 28f) {
        for ((w, a) in listOf(22f to 0.08f, 12f to 0.16f, 6f to 0.35f, 2.5f to 1f)) {
            drawRoundRect(color.copy(alpha = a), topLeft, size, CornerRadius(radius, radius), style = Stroke(width = w))
        }
    }

    /** Perspective grid receding toward a vanishing point (the room behind the window). */
    fun DrawScope.perspectiveGrid(topLeft: Offset, size: Size, vanish: Offset, color: Color) {
        val inner = Size(size.width * 0.38f, size.height * 0.38f)
        val innerTl = Offset(vanish.x - inner.width / 2, vanish.y - inner.height / 2)
        val corners = listOf(
            topLeft to innerTl,
            Offset(topLeft.x + size.width, topLeft.y) to Offset(innerTl.x + inner.width, innerTl.y),
            Offset(topLeft.x, topLeft.y + size.height) to Offset(innerTl.x, innerTl.y + inner.height),
            Offset(topLeft.x + size.width, topLeft.y + size.height) to Offset(innerTl.x + inner.width, innerTl.y + inner.height),
        )
        for ((a, b) in corners) drawLine(color, a, b, strokeWidth = 2f)
        for (k in 1..3) {
            val t = k / 4f
            val tl = Offset(topLeft.x + (innerTl.x - topLeft.x) * t, topLeft.y + (innerTl.y - topLeft.y) * t)
            val sz = Size(size.width + (inner.width - size.width) * t, size.height + (inner.height - size.height) * t)
            drawRect(color.copy(alpha = color.alpha * (1f - t * 0.5f)), tl, sz, style = Stroke(1.5f))
        }
        drawRect(color, innerTl, inner, style = Stroke(2f))
    }
}
