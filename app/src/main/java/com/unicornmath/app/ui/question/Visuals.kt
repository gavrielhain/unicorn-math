package com.unicornmath.app.ui.question

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.unicornmath.app.art.drawAnimal
import com.unicornmath.app.art.drawBar
import com.unicornmath.app.art.drawFood
import com.unicornmath.app.art.drawItem
import com.unicornmath.app.learn.Visual
import com.unicornmath.app.ui.Sfx
import com.unicornmath.app.ui.theme.DisplayFont
import com.unicornmath.app.ui.theme.Magic

/** Draws any question picture. Arrays are interactive: tap a row to skip-count. */
@Composable
fun VisualView(v: Visual, modifier: Modifier = Modifier, maxHeight: Dp = 220.dp) {
    when (v) {
        is Visual.Cake -> CakeView(v, modifier.size(min(maxHeight, 200.dp)))
        is Visual.Cakes -> CakesView(v, modifier, maxHeight)
        is Visual.Group -> GroupView(v, modifier)
        is Visual.Arr -> ArrayView(v, modifier, maxHeight)
        is Visual.Line -> LineView(v, modifier)
        is Visual.Blocks -> BlocksView(v, modifier)
        is Visual.Bar -> Canvas(modifier.fillMaxWidth(0.8f).aspectRatio(v.cols.toFloat() / v.rows * 0.9f)) {
            drawBar(Rect(Offset.Zero, size), v.rows, v.cols, v.colored)
        }
    }
}

@Composable
private fun CakeView(v: Visual.Cake, modifier: Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(modifier) {
            val r = size.minDimension * 0.44f
            drawFood(v.food, center, r, v.den, (0 until v.colored).toSet(), (v.colored until v.colored + v.extra).toSet())
        }
        if (v.label.isNotEmpty()) RichText(v.label, size = 22.sp)
    }
}

@Composable
private fun CakesView(v: Visual.Cakes, modifier: Modifier, maxHeight: Dp) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val n = v.items.size
        val gapW = if (v.between.isNotEmpty()) 36.dp else 8.dp
        val each = min(min((maxWidth - gapW * (n - 1)) / n, maxHeight * 0.8f), 160.dp)
        // Wholes come first when reading left to right (math order), so lay out LTR.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                v.items.forEachIndexed { i, c ->
                    if (i > 0) Box(Modifier.width(gapW), contentAlignment = Alignment.Center) {
                        if (v.between.isNotEmpty()) Text(v.between, style = TextStyle(fontFamily = DisplayFont, fontSize = 28.sp, color = Magic.Purple))
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { CakeView(c, Modifier.size(each)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupView(v: Visual.Group, modifier: Modifier) {
    val groups = v.groups.coerceAtLeast(1)
    val per = v.total / groups
    val itemDp = when {
        v.total <= 8 -> 40.dp; v.total <= 16 -> 32.dp; v.total <= 30 -> 26.dp; else -> 20.dp
    }
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        var idx = 0
        for (g in 0 until groups) {
            val picked = !v.pickItems && g < v.picked
            val cols = when { per <= 3 -> per; per <= 6 -> (per + 1) / 2; else -> 4 }.coerceAtLeast(1)
            val rows = (per + cols - 1) / cols
            val start = idx
            idx += per
            Box(
                Modifier
                    .background(if (picked) Color(0xFFFFE0F0) else Color.White.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                    .border(if (picked) 3.dp else 2.dp, if (picked) Magic.HotPink else Magic.Lavender, RoundedCornerShape(16.dp))
                    .padding(6.dp),
            ) {
                Canvas(Modifier.size(itemDp * cols, itemDp * rows)) {
                    val s = size.width / cols
                    for (k in 0 until per) {
                        val c = Offset(s * (k % cols) + s / 2, s * (k / cols) + s / 2)
                        val dim = v.pickItems && v.picked > 0 && start + k >= v.picked
                        drawItem(v.item, c, s * 0.92f, dim)
                    }
                }
            }
        }
    }
}

@Composable
private fun ArrayView(v: Visual.Arr, modifier: Modifier, maxHeight: Dp) {
    var revealed by remember(v) { mutableIntStateOf(if (v.skip) v.rows else 0) }
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val labelW = 54.dp
        val cell = min(min((maxWidth - labelW) / v.cols, maxHeight / v.rows), 44.dp)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column {
                for (r in 0 until v.rows) {
                    Row(
                        Modifier
                            .clickable {
                                if (r == revealed) { revealed++; Sfx.pop() } else if (r > revealed) Sfx.tap()
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Canvas(Modifier.size(cell * v.cols, cell)) {
                            val s = size.height
                            if (r < revealed) drawRoundRect(Color(0xFFFFE0F0), Offset.Zero, size, CornerRadius(s / 2))
                            for (c in 0 until v.cols) drawAnimal(v.animal, Offset(s * c + s / 2, s / 2 + s * 0.06f), s * 0.98f, blink = (r + c) % 7 == 3)
                        }
                        Box(Modifier.width(labelW), contentAlignment = Alignment.Center) {
                            if (r < revealed) Text("${(r + 1) * v.cols}", style = TextStyle(fontFamily = DisplayFont, fontSize = 20.sp, color = Magic.HotPink))
                        }
                    }
                }
                if (v.showTotal || (revealed == v.rows && v.rows > 0 && !v.skip)) {
                    Text(
                        "${v.rows} × ${v.cols} = ${v.rows * v.cols}",
                        style = TextStyle(fontFamily = DisplayFont, fontSize = 22.sp, color = Magic.Ink),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        }
        @Suppress("UNUSED_EXPRESSION") measurer
    }
}

@Composable
private fun LineView(v: Visual.Line, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier.fillMaxWidth().height(110.dp)) {
        val pad = 22.dp.toPx()
        val y = size.height * 0.72f
        val max = v.step * v.jumps
        val unit = (size.width - pad * 2) / max.coerceAtLeast(1)
        // In math the number line goes left to right.
        drawLine(Magic.Ink, Offset(pad, y), Offset(size.width - pad, y), 3.dp.toPx(), StrokeCap.Round)
        val ts = TextStyle(fontFamily = DisplayFont, fontSize = 13.sp, color = Magic.Ink)
        for (j in 0..v.jumps) {
            val x = pad + j * v.step * unit
            drawLine(Magic.Ink, Offset(x, y - 8.dp.toPx()), Offset(x, y + 8.dp.toPx()), 2.dp.toPx())
            if (v.showLabels || j == 0) {
                val tl = measurer.measure("${j * v.step}", ts)
                drawText(tl, topLeft = Offset(x - tl.size.width / 2f, y + 10.dp.toPx()))
            }
            if (j > 0) {
                val x0 = pad + (j - 1) * v.step * unit
                drawArc(Magic.HotPink, 180f, 180f, false, Offset(x0, y - (x - x0) * 0.45f), Size(x - x0, (x - x0) * 0.9f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
private fun BlocksView(v: Visual.Blocks, modifier: Modifier) {
    val rows = v.times.coerceAtLeast(1)
    val unit = when { rows > 6 -> 4.dp; rows > 3 -> 5.dp; else -> 7.dp }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            repeat(rows) {
                Canvas(Modifier.size(width = unit * (v.hundreds * 11 + v.tens * 2 + v.ones * 2 + 2), height = unit * if (v.hundreds > 0) 10 else 10)) {
                    val u = unit.toPx()
                    var x = 0f
                    repeat(v.hundreds) {
                        drawRect(Color(0xFFB79CFF), Offset(x, 0f), Size(u * 10, u * 10))
                        for (k in 1 until 10) {
                            drawLine(Color.White, Offset(x + k * u, 0f), Offset(x + k * u, u * 10), 1f)
                            drawLine(Color.White, Offset(x, k * u), Offset(x + u * 10, k * u), 1f)
                        }
                        x += u * 11
                    }
                    repeat(v.tens) {
                        drawRect(Color(0xFF8FD3FF), Offset(x, 0f), Size(u * 1.4f, u * 10))
                        for (k in 1 until 10) drawLine(Color.White, Offset(x, k * u), Offset(x + u * 1.4f, k * u), 1f)
                        x += u * 2
                    }
                    repeat(v.ones) {
                        drawRect(Color(0xFFFFB3D1), Offset(x, u * 8.6f), Size(u * 1.4f, u * 1.4f))
                        x += u * 2
                    }
                }
            }
        }
    }
}
