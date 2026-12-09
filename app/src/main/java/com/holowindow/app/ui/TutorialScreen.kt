package com.holowindow.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holowindow.app.ui.Drawings.glowCube
import com.holowindow.app.ui.Drawings.glowFrame
import com.holowindow.app.ui.Drawings.perspectiveGrid
import kotlinx.coroutines.launch
import kotlin.math.sin

private class TutorialPage(val title: String, val body: String, val art: @Composable () -> Unit)

/** Short animated tutorial shown on first launch. */
@Composable
fun TutorialScreen(onDone: () -> Unit) {
    val pages = listOf(
        TutorialPage(
            "ברוכים הבאים ל-HoloWindow",
            "המסך של הטלפון הופך לחלון לעולם תלת-ממדי. חלק מהדברים נמצאים עמוק מאחורי הזכוכית – וחלק בולטים החוצה!",
        ) { WindowArt() },
        TutorialPage(
            "זוז – והעולם זז איתך",
            "המצלמה הקדמית עוקבת אחרי הראש שלך. זוז שמאלה, ימינה, למעלה ולמטה, והתמונה תשתנה בדיוק כמו כשמסתכלים דרך חלון אמיתי.",
        ) { HeadArt() },
        TutorialPage(
            "טיפ קסם 👁️",
            "עצום עין אחת – האפקט התלת-ממדי הכי חזק ככה! המוח מפסיק להתווכח עם המסך השטוח ומאמין לעומק.",
        ) { EyeArt() },
        TutorialPage(
            "שליטה",
            "↔️  החלקה – מעבר לסצנה הבאה\n👆  הקשה על אובייקט – קופץ או מתפוצץ\n👆👆  הקשה כפולה – מרכוז מחדש\n✋  לחיצה ארוכה – הגדרות מהירות",
        ) { SwipeArt() },
    )
    val state = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xF2070816), Color(0xF2120A24)))),
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp)) {
            HorizontalPager(state = state, modifier = Modifier.weight(1f)) { i ->
                val p = pages[i]
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) { p.art() }
                    Spacer(Modifier.height(28.dp))
                    Text(p.title, color = HoloColors.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        p.body, color = HoloColors.TextDim, fontSize = 17.sp, lineHeight = 26.sp,
                        textAlign = if (i == pages.size - 1) TextAlign.Start else TextAlign.Center,
                    )
                }
            }
            PageDots(pages.size, state.currentPage, Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val last = state.currentPage == pages.size - 1
                GlowButton(if (last) "בואו נתחיל!" else "הבא", Modifier.weight(1f)) {
                    if (last) onDone() else scope.launch { state.animateScrollToPage(state.currentPage + 1) }
                }
                if (!last) {
                    Spacer(Modifier.width(12.dp))
                    GhostButton("דלג") { onDone() }
                }
            }
        }
    }
}

@Composable
private fun WindowArt() {
    val t = rememberInfiniteTransition(label = "w")
    val a by t.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "a")
    Canvas(Modifier.fillMaxSize()) {
        val s = size.minDimension * 0.8f
        val tl = Offset((size.width - s * 0.62f) / 2, (size.height - s) / 2)
        val fs = Size(s * 0.62f, s)
        val vanish = Offset(size.width / 2 + sin(a) * 18f, size.height / 2 + sin(a * 0.7f) * 12f)
        perspectiveGrid(tl, fs, vanish, HoloColors.Cyan.copy(alpha = 0.35f))
        glowFrame(tl, fs, HoloColors.Cyan)
        glowCube(Offset(vanish.x, vanish.y), s * 0.12f, a, 0.45f, listOf(HoloColors.Violet, HoloColors.Cyan, HoloColors.Magenta))
    }
}

@Composable
private fun HeadArt() {
    val t = rememberInfiniteTransition(label = "h")
    val p by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "p")
    Canvas(Modifier.fillMaxSize()) {
        val cx = size.width / 2
        // Phone (the window) with a scene shifting opposite to the head.
        val pw = size.width * 0.42f
        val ph = size.height * 0.62f
        val tl = Offset(cx - pw / 2, size.height * 0.34f)
        val shift = -p * 20f
        perspectiveGrid(tl, Size(pw, ph), Offset(cx + shift, tl.y + ph / 2), HoloColors.Cyan.copy(alpha = 0.35f))
        glowCube(Offset(cx + shift * 1.4f, tl.y + ph * 0.55f), pw * 0.13f, 0.6f + p * 0.35f, 0.35f, listOf(HoloColors.Violet, HoloColors.Cyan, HoloColors.Magenta))
        glowFrame(tl, Size(pw, ph), HoloColors.Cyan, 22f)
        // Head above, moving side to side.
        val head = Offset(cx + p * size.width * 0.28f, size.height * 0.14f)
        drawCircle(HoloColors.Yellow.copy(alpha = 0.25f), 46f, head)
        drawCircle(HoloColors.Yellow, 34f, head, style = Stroke(4f))
        drawCircle(HoloColors.Yellow, 4.5f, Offset(head.x - 12f, head.y - 4f))
        drawCircle(HoloColors.Yellow, 4.5f, Offset(head.x + 12f, head.y - 4f))
        // Sight lines into the window.
        drawLine(HoloColors.Yellow.copy(alpha = 0.35f), head, Offset(tl.x, tl.y), 2f)
        drawLine(HoloColors.Yellow.copy(alpha = 0.35f), head, Offset(tl.x + pw, tl.y), 2f)
    }
}

@Composable
private fun EyeArt() {
    val t = rememberInfiniteTransition(label = "e")
    val blink by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2600), RepeatMode.Restart), label = "b")
    Canvas(Modifier.fillMaxSize()) {
        val cy = size.height / 2
        val r = size.minDimension * 0.16f
        // Open eye.
        val left = Offset(size.width * 0.3f, cy)
        drawOval(Color.White, Offset(left.x - r * 1.3f, cy - r * 0.8f), Size(r * 2.6f, r * 1.6f))
        drawCircle(HoloColors.Cyan, r * 0.6f, left)
        drawCircle(Color.Black, r * 0.3f, left)
        drawCircle(Color.White, r * 0.12f, Offset(left.x - r * 0.2f, cy - r * 0.2f))
        // Closed eye (with a little blink of uncertainty).
        val right = Offset(size.width * 0.7f, cy)
        val open = if (blink in 0.45f..0.55f) 0.5f else 0f
        if (open > 0f) {
            drawOval(Color.White.copy(alpha = 0.6f), Offset(right.x - r * 1.3f, cy - r * 0.4f), Size(r * 2.6f, r * 0.8f))
        }
        drawArc(HoloColors.Magenta, 20f, 140f, false, Offset(right.x - r * 1.3f, cy - r * 1.2f), Size(r * 2.6f, r * 2.2f), style = Stroke(8f))
        for (k in -2..2) {
            val x = right.x + k * r * 0.45f
            drawLine(HoloColors.Magenta, Offset(x, cy + r * 0.95f), Offset(x + k * 4f, cy + r * 1.35f), 5f)
        }
    }
}

@Composable
private fun SwipeArt() {
    val t = rememberInfiniteTransition(label = "s")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "p")
    Canvas(Modifier.fillMaxSize()) {
        val pw = size.width * 0.46f
        val ph = size.height * 0.85f
        val tl = Offset((size.width - pw) / 2, (size.height - ph) / 2)
        drawRoundRect(HoloColors.Cyan.copy(alpha = 0.06f), tl, Size(pw, ph), CornerRadius(26f, 26f))
        glowFrame(tl, Size(pw, ph), HoloColors.Cyan, 26f)
        // Finger swiping across.
        val x = tl.x + pw * (0.85f - 0.7f * p)
        val y = tl.y + ph * 0.6f
        val a = if (p < 0.85f) 1f else (1f - (p - 0.85f) / 0.15f)
        drawCircle(HoloColors.Yellow.copy(alpha = 0.3f * a), 34f, Offset(x, y))
        drawCircle(HoloColors.Yellow.copy(alpha = a), 18f, Offset(x, y))
        for (k in 1..4) drawCircle(HoloColors.Yellow.copy(alpha = 0.15f * a / k), 12f, Offset(x + k * 22f, y))
    }
}
