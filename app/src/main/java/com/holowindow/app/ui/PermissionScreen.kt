package com.holowindow.app.ui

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

/** Explains why the camera is needed before the system permission dialog appears. */
@Composable
fun PermissionScreen(onAllow: () -> Unit, onSkip: () -> Unit) {
    val t = rememberInfiniteTransition(label = "cam")
    val pulse by t.animateFloat(0.4f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "p")
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFA070816), Color(0xFA120A24))))) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Canvas(Modifier.size(170.dp)) {
                val c = Offset(size.width / 2, size.height / 2)
                val bw = size.width * 0.7f
                val bh = size.height * 0.46f
                val tl = Offset(c.x - bw / 2, c.y - bh / 2 + 10f)
                for ((w, a) in listOf(18f to 0.1f, 8f to 0.25f, 3f to 1f)) {
                    drawRoundRect(HoloColors.Cyan.copy(alpha = a), tl, Size(bw, bh), CornerRadius(26f, 26f), style = Stroke(w))
                    drawRoundRect(HoloColors.Cyan.copy(alpha = a), Offset(c.x - bw * 0.16f, tl.y - 22f), Size(bw * 0.32f, 24f), CornerRadius(8f, 8f), style = Stroke(w))
                }
                drawCircle(HoloColors.Magenta.copy(alpha = 0.25f * pulse), bh * 0.42f, Offset(c.x, tl.y + bh / 2))
                drawCircle(HoloColors.Magenta, bh * 0.28f, Offset(c.x, tl.y + bh / 2), style = Stroke(6f))
                drawCircle(Color.White.copy(alpha = 0.8f), bh * 0.07f, Offset(c.x - bh * 0.09f, tl.y + bh / 2 - bh * 0.09f))
            }
            Spacer(Modifier.height(24.dp))
            Text("גישה למצלמה הקדמית", color = HoloColors.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Text(
                "כדי שהמסך יתנהג כמו חלון אמיתי, HoloWindow צריכה לדעת איפה הראש שלך נמצא. " +
                    "המצלמה הקדמית מזהה את מיקום העיניים שלך בכל רגע.",
                color = HoloColors.TextDim, fontSize = 17.sp, lineHeight = 26.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "🔒 הכל מעובד בתוך הטלפון בלבד. שום תמונה לא נשמרת ולא נשלחת לשום מקום – גם בלי אינטרנט.",
                color = HoloColors.Green, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(36.dp))
            GlowButton("אפשר גישה למצלמה", Modifier.fillMaxWidth()) { onAllow() }
            Spacer(Modifier.height(12.dp))
            GhostButton("המשך בלי מצלמה (מצב ג'ירוסקופ)", Modifier.fillMaxWidth()) { onSkip() }
        }
    }
}
