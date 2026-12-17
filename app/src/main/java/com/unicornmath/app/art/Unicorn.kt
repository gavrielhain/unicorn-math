package com.unicornmath.app.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What the unicorn looks like (colors, growth stage and worn accessories). */
data class UnicornLook(
    val body: Color = Color(0xFFFFFFFF),
    val mane: List<Color> = listOf(Color(0xFFFF8FC7), Color(0xFFB79CFF), Color(0xFF8FD3FF)),
    val horn: Color = Color(0xFFFFC83D),
    /** 0 baby, 1 young, 2 adult, 3 royal (with wings). */
    val stage: Int = 0,
    val hat: String? = null,
    val glasses: String? = null,
    val neck: String? = null,
    val saddle: String? = null,
    val wings: Boolean = false,
)

/** Animation state for one frame. */
data class UnicornPose(
    val time: Float = 0f,
    /** 0 = eyes open, 1 = closed. */
    val blink: Float = 0f,
    /** Vertical hop in units of the drawing box (0 = on the ground). */
    val hop: Float = 0f,
    /** Squash (-) / stretch (+) for jumps. */
    val squash: Float = 0f,
    /** Head tilt in degrees (positive = nod down). */
    val headTilt: Float = 0f,
    val sleeping: Boolean = false,
    /** 0..1 big smile and blush. */
    val happy: Float = 0f,
    /** 0..1 chewing. */
    val eating: Float = 0f,
)

private class Dims(stage: Int) {
    val headR = floatArrayOf(36f, 33f, 30f, 30f)[stage]
    val bodyRx = floatArrayOf(40f, 45f, 50f, 50f)[stage]
    val bodyRy = floatArrayOf(28f, 30f, 32f, 32f)[stage]
    val legLen = floatArrayOf(22f, 29f, 36f, 36f)[stage]
    val hornLen = floatArrayOf(16f, 26f, 36f, 40f)[stage]
    val eyeScale = floatArrayOf(1.18f, 1.08f, 1f, 1f)[stage]
}

/**
 * Draws the unicorn facing left inside a square of side [boxSize] whose top-left is [topLeft].
 * Internal design units: a 200 x 200 box with the ground at y = 190.
 */
fun DrawScope.drawUnicorn(look: UnicornLook, pose: UnicornPose, topLeft: Offset, boxSize: Float) {
    val k = boxSize / 200f
    translate(topLeft.x, topLeft.y) {
        scale(k, k, pivot = Offset.Zero) {
            drawUnicornUnits(look, pose)
        }
    }
}

private fun DrawScope.drawUnicornUnits(look: UnicornLook, pose: UnicornPose) {
    val stage = look.stage.coerceIn(0, 3)
    val d = Dims(stage)
    val ground = 190f
    val t = pose.time
    val line = 2.2f
    val body = look.body
    val shade = body.darker(0.13f)
    val farShade = body.darker(0.22f)
    val hoof = look.horn.lighter(0.25f)
    val breathe = sin(t * 2.1f) * 0.012f

    // Shadow on the ground shrinks while hopping.
    val shadowScale = (1f - pose.hop / 60f).coerceIn(0.4f, 1f)
    drawOval(Color(0x33000000), topLeft = Offset(118f - 55f * shadowScale, ground - 5f), size = Size(110f * shadowScale, 12f * shadowScale))

    val bodyCx = 118f
    val bodyCy0 = ground - d.legLen - d.bodyRy * 0.55f
    val sy = 1f + pose.squash * 0.08f + breathe
    val sx = 1f - pose.squash * 0.05f
    translate(0f, -pose.hop) {
        scale(sx, sy, pivot = Offset(bodyCx, ground)) {
            val bodyCy = bodyCy0
            val headCx = bodyCx - d.bodyRx - 2f
            val headCy = bodyCy - d.bodyRy - d.headR * 0.55f + (if (pose.sleeping) 6f else 0f)

            // Tail (behind everything).
            val tailBase = Offset(bodyCx + d.bodyRx * 0.88f, bodyCy - d.bodyRy * 0.35f)
            look.mane.forEachIndexed { i, c ->
                val a = (0.15f + i * 0.32f) + sin(t * 1.7f + i) * 0.12f
                val p = strandPath(tailBase, a, 42f + i * 4f + d.bodyRx * 0.2f, 15f, 1.4f, 0.35f, t * 2.4f + i)
                fillOutlined(p, c, width = line)
            }

            // Wings (far wing behind the body).
            val wingsOn = look.wings || stage == 3
            val wingBase = Offset(bodyCx - d.bodyRx * 0.05f, bodyCy - d.bodyRy * 0.7f)
            if (wingsOn) drawWing(wingBase + Offset(10f, -4f), t, far = true, tint = look.mane.first())

            // Far legs (shaded).
            val legW = 14f
            val legTop = bodyCy + d.bodyRy * 0.2f
            val legXs = floatArrayOf(bodyCx - d.bodyRx * 0.55f, bodyCx + d.bodyRx * 0.5f)
            for (x in legXs) drawLeg(x + 9f, legTop, ground, legW, farShade, hoof, line)

            // Body with soft top light.
            val bodyPath = ellipsePath(bodyCx, bodyCy, d.bodyRx, d.bodyRy)
            drawPath(bodyPath, Brush.verticalGradient(listOf(body.lighter(0.4f), body, shade), bodyCy - d.bodyRy, bodyCy + d.bodyRy))
            drawPath(bodyPath, body.outline(), style = Stroke(line))
            // Belly shading.
            drawOval(shade.copy(alpha = 0.35f), Offset(bodyCx - d.bodyRx * 0.6f, bodyCy + d.bodyRy * 0.2f), Size(d.bodyRx * 1.2f, d.bodyRy * 0.6f))

            // Saddle / blanket.
            look.saddle?.let { drawSaddle(it, bodyCx, bodyCy, d, line) }

            // Near legs.
            for (x in legXs) drawLeg(x, legTop + 2f, ground, legW, body, hoof, line)

            // Neck.
            val neck = Path().apply {
                moveTo(bodyCx - d.bodyRx * 0.72f, bodyCy - d.bodyRy * 0.45f)
                cubicTo(headCx - 4f, headCy + d.headR * 0.9f, headCx, headCy + d.headR * 0.5f, headCx + d.headR * 0.2f, headCy + d.headR * 0.55f)
                lineTo(headCx + d.headR * 0.85f, headCy + d.headR * 0.1f)
                cubicTo(bodyCx - d.bodyRx * 0.45f, headCy + d.headR * 0.6f, bodyCx - d.bodyRx * 0.2f, bodyCy - d.bodyRy * 1.05f, bodyCx - d.bodyRx * 0.05f, bodyCy - d.bodyRy * 0.95f)
                close()
            }
            drawPath(neck, body)
            drawPath(neck, body.outline(), style = Stroke(line))
            // Repaint the body top over the neck seam.
            drawOval(body, Offset(bodyCx - d.bodyRx * 0.8f, bodyCy - d.bodyRy * 0.82f), Size(d.bodyRx * 0.7f, d.bodyRy * 0.9f))

            // Back mane: layered strands flowing back along the neck crest (bottom layers first).
            val maneStart = Offset(headCx + d.headR * 0.5f, headCy - d.headR * 0.8f)
            val maneEnd = Offset(bodyCx - d.bodyRx * 0.3f, bodyCy - d.bodyRy * 0.95f)
            val strands = 7
            for (i in strands - 1 downTo 0) {
                val f = i / (strands - 1f)
                val s0 = Offset(maneStart.x + (maneEnd.x - maneStart.x) * f, maneStart.y + (maneEnd.y - maneStart.y) * f)
                val c = look.mane[i % look.mane.size]
                val a = 0.25f + f * 0.55f + sin(t * 2f + i * 0.9f) * 0.07f
                val len = 30f + (1f - f) * 18f + d.headR * 0.3f
                fillOutlined(strandPath(s0, a, len, 19f - f * 4f, 1.25f, 0.25f, t * 2.6f + i), c, width = line)
            }

            // Necklace sits on the neck.
            look.neck?.let { drawNeckItem(it, headCx, headCy, d, line) }

            // Head (tilts around the neck joint).
            rotate(pose.headTilt + sin(t * 1.3f) * 1.5f, pivot = Offset(headCx + d.headR * 0.4f, headCy + d.headR * 0.5f)) {
                drawHead(look, pose, headCx, headCy, d, line)
            }

            if (wingsOn) drawWing(wingBase, t, far = false, tint = look.mane.first())
        }
    }
}

private fun DrawScope.drawLeg(x: Float, top: Float, ground: Float, w: Float, color: Color, hoof: Color, line: Float) {
    val r = w / 2f
    val leg = Path().apply {
        addRoundRect(androidx.compose.ui.geometry.RoundRect(x - r, top, x + r, ground, r, r))
    }
    drawPath(leg, color)
    // Hoof.
    drawRoundRect(hoof, Offset(x - r, ground - 8f), Size(w, 8f), androidx.compose.ui.geometry.CornerRadius(r, r))
    drawPath(leg, color.outline(), style = Stroke(line))
}

private fun DrawScope.drawHead(look: UnicornLook, pose: UnicornPose, cx: Float, cy: Float, d: Dims, line: Float) {
    val r = d.headR
    val t = pose.time
    val body = look.body

    // Ear (behind the horn).
    val ear = Path().apply {
        moveTo(cx + r * 0.25f, cy - r * 0.7f)
        quadraticTo(cx + r * 0.55f, cy - r * 1.55f, cx + r * 0.85f, cy - r * 0.95f)
        quadraticTo(cx + r * 0.75f, cy - r * 0.6f, cx + r * 0.25f, cy - r * 0.7f)
        close()
    }
    fillOutlined(ear, body, width = line)
    val earIn = Path().apply {
        moveTo(cx + r * 0.38f, cy - r * 0.78f)
        quadraticTo(cx + r * 0.56f, cy - r * 1.3f, cx + r * 0.72f, cy - r * 0.95f)
        close()
    }
    drawPath(earIn, Color(0xFFFFB3D9))

    // Head and muzzle.
    val head = ellipsePath(cx, cy, r, r * 0.94f)
    drawPath(head, Brush.verticalGradient(listOf(body.lighter(0.45f), body, body.darker(0.08f)), cy - r, cy + r))
    drawPath(head, body.outline(), style = Stroke(line))
    val mCx = cx - r * 0.62f
    val mCy = cy + r * 0.36f
    val muzzleColor = lerp(body, Color(0xFFFFC2E0), 0.35f)
    val muzzle = ellipsePath(mCx, mCy, r * 0.55f, r * 0.44f)
    drawPath(muzzle, muzzleColor)
    drawPath(muzzle, body.outline(), style = Stroke(line))
    // Hide the head outline inside the muzzle overlap.
    drawOval(muzzleColor, Offset(mCx - r * 0.15f, mCy - r * 0.38f), Size(r * 0.6f, r * 0.72f))
    // Nostril and mouth.
    drawOval(muzzleColor.darker(0.35f), Offset(mCx - r * 0.36f, mCy - r * 0.12f), Size(r * 0.13f, r * 0.09f))
    val mouthOpen = pose.eating * (0.5f + 0.5f * sin(t * 18f))
    if (mouthOpen > 0.05f) {
        drawOval(Color(0xFFB44A7A), Offset(mCx - r * 0.22f, mCy + r * 0.12f), Size(r * 0.26f, r * 0.12f + r * 0.14f * mouthOpen))
    } else {
        val smile = Path().apply {
            moveTo(mCx - r * 0.25f, mCy + r * 0.17f)
            quadraticTo(mCx - r * 0.05f, mCy + r * (0.28f + 0.12f * pose.happy), mCx + r * 0.12f, mCy + r * 0.12f)
        }
        drawPath(smile, body.outline(), style = Stroke(line * 0.9f, cap = StrokeCap.Round))
    }

    // Cheek blush.
    drawOval(Color(0xFFFF8FC7).copy(alpha = 0.35f + 0.3f * pose.happy), Offset(cx - r * 0.42f, cy + r * 0.2f), Size(r * 0.36f, r * 0.22f))

    // Eye.
    val ex = cx - r * 0.1f
    val ey = cy - r * 0.05f
    val erx = r * 0.2f * d.eyeScale
    val ery = r * 0.27f * d.eyeScale
    val closed = pose.sleeping || pose.blink > 0.5f
    if (closed) {
        val lid = Path().apply {
            moveTo(ex - erx * 1.1f, ey)
            quadraticTo(ex, ey + ery * 0.7f, ex + erx * 1.1f, ey)
        }
        drawPath(lid, Color(0xFF3A2160), style = Stroke(line * 1.3f, cap = StrokeCap.Round))
    } else {
        val open = 1f - pose.blink * 1.6f
        val eyeTop = ey - ery * open
        drawOval(Brush.verticalGradient(listOf(Color(0xFF2B1650), Color(0xFF7C4DDB)), eyeTop, ey + ery * open), Offset(ex - erx, eyeTop), Size(erx * 2f, ery * 2f * open))
        drawCircle(Color.White, erx * 0.42f, Offset(ex - erx * 0.25f, ey - ery * 0.35f * open))
        drawCircle(Color.White.copy(alpha = 0.85f), erx * 0.2f, Offset(ex + erx * 0.35f, ey + ery * 0.4f * open))
    }
    // Lashes (toward the back of the head).
    for (i in 0..2) {
        val a = (-0.9f + i * 0.4f)
        val sx = ex + erx * 0.8f * cos(a)
        val sy = ey - ery * 0.85f * (if (closed) 0f else 1f) + erx * 0.8f * sin(a) * 0.3f
        drawLine(Color(0xFF3A2160), Offset(sx, sy), Offset(sx + cos(a) * r * 0.16f + r * 0.06f, sy + sin(a) * r * 0.16f - r * 0.06f), line, cap = StrokeCap.Round)
    }

    // Horn with spiral stripes and a soft glow.
    val hb = Offset(cx + r * 0.05f, cy - r * 0.86f)
    val hw = r * 0.34f
    val tip = Offset(hb.x - r * 0.2f, hb.y - d.hornLen)
    drawCircle(Brush.radialGradient(listOf(look.horn.copy(alpha = 0.35f), Color.Transparent), center = tip + Offset(0f, d.hornLen * 0.35f), radius = d.hornLen * 0.9f), d.hornLen * 0.9f, tip + Offset(0f, d.hornLen * 0.35f))
    val horn = Path().apply {
        moveTo(hb.x - hw / 2f, hb.y + 2f)
        quadraticTo(hb.x - hw * 0.5f, hb.y - d.hornLen * 0.5f, tip.x, tip.y)
        quadraticTo(hb.x + hw * 0.3f, hb.y - d.hornLen * 0.45f, hb.x + hw / 2f, hb.y + 2f)
        close()
    }
    drawPath(horn, Brush.verticalGradient(listOf(look.horn.lighter(0.55f), look.horn, look.horn.darker(0.1f)), tip.y, hb.y))
    val stripes = 3 + d.hornLen.toInt() / 14
    for (i in 1..stripes) {
        val f = i / (stripes + 1f)
        val y = hb.y - d.hornLen * f
        val half = hw / 2f * (1f - f) + 0.5f
        val xc = hb.x + (tip.x - hb.x) * f
        drawLine(look.horn.darker(0.25f), Offset(xc - half, y + 2.5f), Offset(xc + half, y - 2.5f), line * 0.8f, cap = StrokeCap.Round)
    }
    drawPath(horn, look.horn.outline(), style = Stroke(line))
    drawPath(starPath(tip + Offset(0f, -2f), 5f + 2f * sin(t * 3f), rotation = t), Color.White.copy(alpha = 0.9f))

    // Forelock over the forehead.
    val fl = Offset(cx + r * 0.25f, cy - r * 0.85f)
    look.mane.take(2).forEachIndexed { i, c ->
        fillOutlined(strandPath(fl + Offset(i * 5f, 0f), 2.3f + i * 0.25f, r * 0.75f, 13f, -0.9f, 0.2f, t * 2.3f + i), c, width = line)
    }

    // Accessories on the head.
    look.hat?.let { drawHat(it, cx, cy, r, t, line) }
    look.glasses?.let { drawGlasses(it, ex, ey, erx, ery, r, line) }
}

private fun DrawScope.drawWing(base: Offset, t: Float, far: Boolean, tint: Color) {
    val flap = sin(t * 3.5f) * 9f
    val fill = if (far) lerp(Color.White, tint, 0.35f).darker(0.08f) else lerp(Color.White, tint, 0.12f)
    rotate(-12f + flap * (if (far) 0.7f else 1f), pivot = base) {
        // Wing outline: a rounded top edge sweeping back, and a scalloped feather edge underneath.
        val w = Path().apply {
            moveTo(base.x, base.y)
            cubicTo(base.x - 6f, base.y - 30f, base.x + 30f, base.y - 52f, base.x + 62f, base.y - 46f)
            // Feather scallops from the tip back to the base.
            val tips = listOf(Offset(56f, -30f), Offset(46f, -14f), Offset(33f, -2f), Offset(18f, 6f))
            var prev = Offset(base.x + 62f, base.y - 46f)
            for (tp in tips) {
                val p = Offset(base.x + tp.x, base.y + tp.y)
                quadraticTo(prev.x + 6f, (prev.y + p.y) / 2f + 6f, p.x, p.y)
                prev = p
            }
            quadraticTo(base.x + 8f, base.y + 10f, base.x, base.y)
            close()
        }
        drawPath(w, Brush.linearGradient(listOf(fill.lighter(0.5f), fill), base + Offset(0f, -40f), base + Offset(40f, 10f)))
        drawPath(w, fill.outline(), style = Stroke(2f))
        // Inner feather lines.
        for (i in 0..2) {
            val s0 = base + Offset(6f + i * 6f, -10f - i * 6f)
            drawLine(fill.outline().copy(alpha = 0.45f), s0, s0 + Offset(28f - i * 3f, 6f + i * 2f), 1.6f, cap = StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawSaddle(kind: String, cx: Float, cy: Float, d: Dims, line: Float) {
    val main = when (kind) { "gold" -> Color(0xFFFFC83D); "star" -> Color(0xFF8A63F0); else -> Color(0xFFFF8FC7) }
    val blanket = Path().apply {
        moveTo(cx - d.bodyRx * 0.45f, cy - d.bodyRy * 0.9f)
        quadraticTo(cx, cy - d.bodyRy * 1.12f, cx + d.bodyRx * 0.45f, cy - d.bodyRy * 0.9f)
        lineTo(cx + d.bodyRx * 0.4f, cy + d.bodyRy * 0.15f)
        quadraticTo(cx, cy + d.bodyRy * 0.3f, cx - d.bodyRx * 0.4f, cy + d.bodyRy * 0.15f)
        close()
    }
    fillOutlined(blanket, main, width = line)
    // Trim and a star.
    drawLine(Color(0xFFFFE27A), Offset(cx - d.bodyRx * 0.4f, cy + d.bodyRy * 0.1f), Offset(cx + d.bodyRx * 0.4f, cy + d.bodyRy * 0.1f), 3f)
    drawPath(starPath(Offset(cx, cy - d.bodyRy * 0.35f), 8f, 0.45f, 5), Color(0xFFFFE27A))
}

private fun DrawScope.drawNeckItem(kind: String, hx: Float, hy: Float, d: Dims, line: Float) {
    val c = Offset(hx + d.headR * 0.55f, hy + d.headR * 0.85f)
    when (kind) {
        "bell" -> {
            drawLine(Color(0xFFFF5FA8), c + Offset(-14f, -6f), c + Offset(10f, 6f), 5f, cap = StrokeCap.Round)
            drawCircle(Color(0xFFFFC83D), 6f, c + Offset(-2f, 7f))
            drawCircle(Color(0xFFFFC83D).outline(), 6f, c + Offset(-2f, 7f), style = Stroke(line))
        }
        else -> for (i in 0..6) {
            val a = 0.3f + i * 0.33f
            val p = Offset(c.x - cos(a) * 16f + 6f, c.y - 10f + sin(a) * 12f)
            val col = if (kind == "pearls") Color(0xFFFFF7FF) else listOf(Color(0xFFFF8FC7), Color(0xFF8FD3FF), Color(0xFFFFE27A))[i % 3]
            drawCircle(col, 3.6f, p)
            drawCircle(col.outline(), 3.6f, p, style = Stroke(1.2f))
        }
    }
}

private fun DrawScope.drawHat(kind: String, cx: Float, cy: Float, r: Float, t: Float, line: Float) {
    val top = Offset(cx + r * 0.42f, cy - r * 0.95f)
    when (kind) {
        "crown" -> {
            val w = r * 0.9f
            val crown = Path().apply {
                moveTo(top.x - w / 2f, top.y + 4f)
                lineTo(top.x - w / 2f, top.y - r * 0.38f)
                lineTo(top.x - w / 4f, top.y - r * 0.16f)
                lineTo(top.x, top.y - r * 0.5f)
                lineTo(top.x + w / 4f, top.y - r * 0.16f)
                lineTo(top.x + w / 2f, top.y - r * 0.38f)
                lineTo(top.x + w / 2f, top.y + 4f)
                close()
            }
            fillOutlined(crown, Color(0xFFFFC83D), width = line)
            drawCircle(Color(0xFFFF5FA8), r * 0.07f, Offset(top.x, top.y - r * 0.08f))
            drawCircle(Color(0xFF8FD3FF), r * 0.05f, Offset(top.x - w * 0.3f, top.y - r * 0.05f))
            drawCircle(Color(0xFF7FE3C4), r * 0.05f, Offset(top.x + w * 0.3f, top.y - r * 0.05f))
        }
        "flowers" -> {
            val cols = listOf(Color(0xFFFF8FC7), Color(0xFFFFE27A), Color(0xFFB79CFF), Color(0xFF8FD3FF), Color(0xFFFFB48F))
            for (i in 0..4) {
                val a = PI.toFloat() * (1.05f + i * 0.2f)
                flower(Offset(cx + cos(a) * r * 0.95f + r * 0.2f, cy + sin(a) * r * 0.85f + r * 0.05f), r * 0.2f, cols[i], rot = t * 0.3f)
            }
        }
        "bow" -> {
            val b = Offset(cx + r * 0.85f, cy - r * 0.55f)
            val wing = r * 0.3f
            fillOutlined(Path().apply { moveTo(b.x, b.y); lineTo(b.x - wing, b.y - wing * 0.8f); lineTo(b.x - wing, b.y + wing * 0.8f); close() }, Color(0xFFFF5FA8), width = line)
            fillOutlined(Path().apply { moveTo(b.x, b.y); lineTo(b.x + wing, b.y - wing * 0.8f); lineTo(b.x + wing, b.y + wing * 0.8f); close() }, Color(0xFFFF5FA8), width = line)
            drawCircle(Color(0xFFFF8FC7), wing * 0.3f, b)
        }
        "party" -> {
            val cone = Path().apply {
                moveTo(top.x - r * 0.32f, top.y + 2f)
                lineTo(top.x + r * 0.1f, top.y - r * 0.85f)
                lineTo(top.x + r * 0.38f, top.y + 2f)
                close()
            }
            fillOutlined(cone, Color(0xFF8FD3FF), width = line)
            drawLine(Color(0xFFFF8FC7), Offset(top.x - r * 0.2f, top.y - r * 0.2f), Offset(top.x + r * 0.3f, top.y - r * 0.2f), 3f)
            drawLine(Color(0xFFFFE27A), Offset(top.x - r * 0.08f, top.y - r * 0.5f), Offset(top.x + r * 0.22f, top.y - r * 0.5f), 3f)
            drawCircle(Color(0xFFFF5FA8), r * 0.1f, Offset(top.x + r * 0.1f, top.y - r * 0.88f))
        }
        "tiara" -> {
            val arc = Path().apply {
                moveTo(top.x - r * 0.45f, top.y + 4f)
                quadraticTo(top.x, top.y - r * 0.35f, top.x + r * 0.45f, top.y + 4f)
            }
            drawPath(arc, Color(0xFFDDE7FF), style = Stroke(5f, cap = StrokeCap.Round))
            drawPath(starPath(Offset(top.x, top.y - r * 0.22f), r * 0.17f, 0.45f, 5), Color(0xFFB9E2FF))
            drawPath(starPath(Offset(top.x, top.y - r * 0.22f), r * 0.17f, 0.45f, 5), Color(0xFF7A9BD6), style = Stroke(1.5f))
        }
    }
}

private fun DrawScope.drawGlasses(kind: String, ex: Float, ey: Float, erx: Float, ery: Float, r: Float, line: Float) {
    val c = Offset(ex, ey + 1f)
    val frame = Color(0xFF8A63F0)
    when (kind) {
        "heart" -> {
            val p = heartPath(c, erx * 1.55f)
            drawPath(p, Color(0x66FF5FA8))
            drawPath(p, Color(0xFFFF5FA8), style = Stroke(line * 1.4f))
        }
        "star" -> {
            val p = starPath(c, erx * 1.9f, 0.55f, 5)
            drawPath(p, Color(0x55FFE27A))
            drawPath(p, Color(0xFFFFC83D), style = Stroke(line * 1.4f))
        }
        else -> {
            drawCircle(Color(0x338FD3FF), erx * 1.5f, c)
            drawCircle(frame, erx * 1.5f, c, style = Stroke(line * 1.4f))
        }
    }
    // Arm toward the ear.
    drawLine(frame, Offset(ex + erx * 1.4f, ey - ery * 0.2f), Offset(ex + r * 0.75f, ey - ery * 0.5f), line * 1.2f, cap = StrokeCap.Round)
}
