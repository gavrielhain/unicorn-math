package com.unicornmath.app.ui.question

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unicornmath.app.learn.Ans
import com.unicornmath.app.learn.Frac
import com.unicornmath.app.learn.Seg
import com.unicornmath.app.ui.theme.DisplayFont
import com.unicornmath.app.ui.theme.Magic

private fun style(size: TextUnit, color: Color) = TextStyle(fontFamily = DisplayFont, fontSize = size, color = color, textAlign = TextAlign.Center)

/**
 * Rich question text: Hebrew words flow right-to-left and wrap, while each run of math (numbers,
 * fractions, operators) is kept together left-to-right. Fractions are always stacked. [fill] is
 * shown inside the blank box (□ or an empty part of a fraction template).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RichText(
    segs: List<Seg>,
    modifier: Modifier = Modifier,
    size: TextUnit = 24.sp,
    color: Color = Magic.Ink,
    fill: String? = null,
    center: Boolean = true,
) {
    // Split into words and math runs.
    val tokens = mutableListOf<Any>()
    var run = mutableListOf<Seg>()
    fun flush() { if (run.isNotEmpty()) { tokens.add(run.toList()); run = mutableListOf() } }
    for (s in segs) {
        if (s is Seg.T) {
            val words = s.s.split(' ').filter { it.isNotEmpty() }
            if (words.isNotEmpty()) { flush(); tokens.addAll(words) }
        } else run += s
    }
    flush()
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy((size.value * 0.28f).dp, if (center) Alignment.CenterHorizontally else Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (t in tokens) {
            Box(Modifier.align(Alignment.CenterVertically)) {
                if (t is String) Text(t, style = style(size, color))
                else {
                    @Suppress("UNCHECKED_CAST")
                    MathRun(t as List<Seg>, size, color, fill)
                }
            }
        }
    }
}

@Composable
private fun MathRun(run: List<Seg>, size: TextUnit, color: Color, fill: String?) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((size.value * 0.2f).dp)) {
            for (s in run) when (s) {
                is Seg.N -> Text("${s.v}", style = style(size * 1.1f, color))
                is Seg.F -> FractionView(s.f.n.toString(), s.f.d.toString(), size, color)
                is Seg.M -> MixedView(s.whole, s.f, size, color)
                is Seg.Q -> FractionTemplate(s, size, color, fill)
                is Seg.O -> if (s.s == "□") BlankBox(fill, size) else Text(s.s, style = style(size * 1.1f, Magic.Purple))
                is Seg.T -> Text(s.s, style = style(size, color))
            }
        }
    }
}

/** A stacked fraction: numerator over a bar over the denominator. */
@Composable
fun FractionView(top: String, bottom: String, size: TextUnit = 24.sp, color: Color = Magic.Ink) {
    FractionLayout({ Text(top, style = style(size, color)) }, { Text(bottom, style = style(size, color)) }, size, color)
}

@Composable
private fun FractionLayout(top: @Composable () -> Unit, bottom: @Composable () -> Unit, size: TextUnit, color: Color) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.width(IntrinsicSize.Max), horizontalAlignment = Alignment.CenterHorizontally) {
            top()
            Box(
                Modifier
                    .padding(vertical = 1.dp)
                    .height((size.value * 0.11f).coerceAtLeast(2f).dp)
                    .widthIn(min = (size.value * 0.9f).dp)
                    .fillMaxWidth()
                    .background(color, RoundedCornerShape(50)),
            )
            bottom()
        }
    }
}

/** A mixed number: whole part followed by a stacked fraction. */
@Composable
fun MixedView(whole: Int, f: Frac, size: TextUnit = 24.sp, color: Color = Magic.Ink) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$whole", style = style(size * 1.3f, color))
            if (f.n != 0) FractionView(f.n.toString(), f.d.toString(), size, color)
        }
    }
}

@Composable
private fun FractionTemplate(q: Seg.Q, size: TextUnit, color: Color, fill: String?) {
    FractionLayout(
        { if (q.n != null) Text("${q.n}", style = style(size, color)) else BlankBox(fill, size * 0.9f) },
        { if (q.d != null) Text("${q.d}", style = style(size, color)) else BlankBox(fill, size * 0.9f) },
        size, color,
    )
}

/** The empty box she fills in (shows [fill] while typing). */
@Composable
fun BlankBox(fill: String?, size: TextUnit) {
    Box(
        Modifier
            .widthIn(min = (size.value * 1.4f).dp)
            .background(if (fill.isNullOrEmpty()) Color(0xFFFFF4FB) else Color.White, RoundedCornerShape(10.dp))
            .border(2.5.dp, Magic.HotPink, RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (fill.isNullOrEmpty()) "?" else fill, style = style(size, if (fill.isNullOrEmpty()) Magic.Pink else Magic.Ink))
    }
}

/** Shows an answer option (number, fraction, mixed number, sign or expression). */
@Composable
fun AnsView(a: Ans, size: TextUnit = 28.sp, color: Color = Magic.Ink) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        when (a) {
            is Ans.Num -> Text("${a.v}", style = style(size, color))
            is Ans.Fr -> FractionView("${a.f.n}", "${a.f.d}", size, color)
            is Ans.Mix -> MixedView(a.whole, a.f, size, color)
            is Ans.Cmp -> Text(a.sign, style = style(size * 1.3f, color))
            is Ans.Expr -> Text("${a.a} ${a.op} ${a.b}", style = style(size, color))
        }
    }
}
