package com.unicornmath.app.ui.question

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unicornmath.app.art.drawFood
import com.unicornmath.app.art.drawItem
import com.unicornmath.app.art.lighter
import com.unicornmath.app.art.sliceAt
import com.unicornmath.app.learn.Ans
import com.unicornmath.app.learn.Food
import com.unicornmath.app.learn.Item
import com.unicornmath.app.ui.MagicButton
import com.unicornmath.app.ui.Sfx
import com.unicornmath.app.ui.theme.DisplayFont
import com.unicornmath.app.ui.theme.Magic
import kotlin.math.hypot

/** A rounded square key that squishes when pressed. */
@Composable
fun PadKey(label: String, modifier: Modifier = Modifier, color: Color = Color.White, textColor: Color = Magic.Ink, height: Dp = 58.dp, enabled: Boolean = true, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(0.45f, 600f), label = "key")
    Box(
        modifier
            .height(height)
            .scale(scale)
            .shadow(3.dp, RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(color.lighter(0.3f), color)), RoundedCornerShape(18.dp))
            .border(2.dp, Magic.Lavender.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .clickable(src, null, enabled = enabled) { Sfx.tap(); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = TextStyle(fontFamily = DisplayFont, fontSize = 28.sp, color = if (enabled) textColor else textColor.copy(alpha = 0.35f)))
    }
}

/** Phone-style number pad (always left-to-right) with delete and a big check key. */
@Composable
fun NumberPad(value: String, onChange: (String) -> Unit, onSubmit: () -> Unit, modifier: Modifier = Modifier, maxDigits: Int = 4) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (k in row) PadKey(k, Modifier.weight(1f)) { if (value.length < maxDigits) onChange(if (value == "0") k else value + k) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PadKey("⌫", Modifier.weight(1f), color = Color(0xFFFFF0F7)) { onChange(value.dropLast(1)) }
                PadKey("0", Modifier.weight(1f)) { if (value.isNotEmpty() && value != "0" && value.length < maxDigits) onChange(value + "0") else if (value.isEmpty()) onChange("0") }
                PadKey("✓", Modifier.weight(1f), color = Magic.Mint, textColor = Color.White, enabled = value.isNotEmpty(), onClick = onSubmit)
            }
        }
    }
}

/** Big answer buttons. [disabled] options were already tried. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceButtons(choices: List<Ans>, onPick: (Ans) -> Unit, modifier: Modifier = Modifier, disabled: Set<Ans> = emptySet()) {
    val colors = listOf(Magic.Pink, Magic.Sky, Magic.Lemon, Magic.Mint)
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        choices.forEachIndexed { i, a ->
            val off = a in disabled
            val src = remember { MutableInteractionSource() }
            val pressed by src.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(0.45f, 600f), label = "choice")
            Box(
                Modifier
                    .scale(scale)
                    .heightIn(min = 84.dp)
                    .width(if (choices.size == 2) 140.dp else 100.dp)
                    .shadow(if (off) 0.dp else 5.dp, RoundedCornerShape(24.dp))
                    .background(if (off) Color(0xFFEDE8F5) else colors[i % colors.size].lighter(0.45f), RoundedCornerShape(24.dp))
                    .border(3.dp, if (off) Color(0xFFDCD3F0) else colors[i % colors.size], RoundedCornerShape(24.dp))
                    .clickable(src, null, enabled = !off) { Sfx.tap(); onPick(a) }
                    .padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnsView(a, 30.sp, if (off) Magic.InkSoft.copy(alpha = 0.4f) else Magic.Ink)
            }
        }
    }
}

/**
 * Cut the food into slices (swipe across it, or use − / +) and tap slices to color them.
 * The answer is colored/slices.
 */
@Composable
fun CakeInput(food: Food, onSubmit: (Ans) -> Unit, modifier: Modifier = Modifier, maxSlices: Int = 12) {
    var slices by remember { mutableIntStateOf(1) }
    var colored by remember { mutableStateOf(setOf<Int>()) }
    var cutProgress by remember { mutableStateOf<Pair<Offset, Offset>?>(null) }
    fun setSlices(n: Int) {
        val v = n.coerceIn(1, maxSlices)
        if (v != slices) { slices = v; colored = emptySet(); Sfx.whoosh() }
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            if (slices == 1) "החליקי אצבע על העוגה כדי לחתוך ✂️" else "הקישי על חתיכות כדי לצבוע 🎨",
            style = TextStyle(fontFamily = DisplayFont, fontSize = 18.sp, color = Magic.InkSoft),
        )
        Canvas(
            Modifier
                .size(230.dp)
                .pointerInput(slices) {
                    detectTapGestures { p ->
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.width * 0.44f
                        val i = sliceAt(c, r, slices, p)
                        if (i >= 0 && slices > 1) {
                            colored = if (i in colored) colored - i else colored + i
                            Sfx.pop()
                        }
                    }
                }
                .pointerInput(slices) {
                    var start = Offset.Zero
                    var last = Offset.Zero
                    detectDragGestures(
                        onDragStart = { start = it; last = it },
                        onDragEnd = {
                            // A long swipe across the food adds one more cut.
                            if (hypot(last.x - start.x, last.y - start.y) > size.width * 0.35f) setSlices(slices + 1)
                            cutProgress = null
                        },
                        onDragCancel = { cutProgress = null },
                    ) { change, _ -> last = change.position; cutProgress = start to last }
                },
        ) {
            val r = size.minDimension * 0.44f
            drawFood(food, center, r, slices, colored)
            cutProgress?.let { (a, b) -> drawLine(Color.White, a, b, 6.dp.toPx(), StrokeCap.Round); drawLine(Magic.HotPink, a, b, 3.dp.toPx(), StrokeCap.Round) }
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PadKey("−", Modifier.width(64.dp), enabled = slices > 1) { setSlices(slices - 1) }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(110.dp)) {
                    if (slices > 1) FractionView("${colored.size}", "$slices", 26.sp)
                    else Text("עוגה שלמה", style = TextStyle(fontFamily = DisplayFont, fontSize = 18.sp, color = Magic.InkSoft))
                }
                PadKey("+", Modifier.width(64.dp), enabled = slices < maxSlices) { setSlices(slices + 1) }
            }
        }
        MagicButton("✓ הגשה", Modifier.fillMaxWidth(0.7f), color = Magic.Mint, enabled = slices > 1 && colored.isNotEmpty()) {
            onSubmit(Ans.Fr(com.unicornmath.app.learn.Frac(colored.size, slices)))
        }
    }
}

/** Tap items to pick them; the answer is how many were picked. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TapGroupInput(item: Item, total: Int, onSubmit: (Ans) -> Unit, modifier: Modifier = Modifier) {
    var picked by remember { mutableStateOf(setOf<Int>()) }
    val itemDp = when { total <= 12 -> 52.dp; total <= 24 -> 42.dp; else -> 34.dp }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("הקישי כדי לבחור 👆  (${picked.size})", style = TextStyle(fontFamily = DisplayFont, fontSize = 18.sp, color = Magic.InkSoft))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until total) {
                    val on = i in picked
                    Box(
                        Modifier
                            .size(itemDp)
                            .background(if (on) Color(0xFFFFE0F0) else Color.White.copy(alpha = 0.7f), CircleShape)
                            .border(if (on) 3.dp else 1.dp, if (on) Magic.HotPink else Magic.Lavender.copy(alpha = 0.5f), CircleShape)
                            .clickable { picked = if (on) picked - i else picked + i; Sfx.pop() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(Modifier.size(itemDp * 0.8f)) { drawItem(item, center, size.width) }
                    }
                }
            }
        }
        MagicButton("✓ הגשה", Modifier.fillMaxWidth(0.7f), color = Magic.Mint, enabled = picked.isNotEmpty()) { onSubmit(Ans.Num(picked.size)) }
    }
}

