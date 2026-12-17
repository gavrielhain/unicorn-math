package com.unicornmath.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unicornmath.app.art.lighter
import com.unicornmath.app.art.starPath
import com.unicornmath.app.ui.theme.Magic

/** A big, bouncy, rounded button sized for small fingers. */
@Composable
fun MagicButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Magic.Purple,
    textColor: Color = Color.White,
    height: Dp = 64.dp,
    fontSize: Int = 22,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "press")
    val c = if (enabled) color else Color(0xFFCFC6DE)
    Box(
        modifier
            .scale(scale)
            .shadow(if (enabled) 6.dp else 0.dp, RoundedCornerShape(height / 2), ambientColor = c, spotColor = c)
            .background(Brush.verticalGradient(listOf(c.lighter(0.25f), c)), RoundedCornerShape(height / 2))
            .border(3.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(height / 2))
            .clickable(src, indication = null, enabled = enabled) { Sfx.tap(); onClick() }
            .padding(horizontal = 20.dp)
            .size(height = height, width = Dp.Unspecified),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = textColor, style = MaterialTheme.typography.labelLarge.copy(fontSize = fontSize.sp), textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** Gold star with a count, e.g. the star wallet. */
@Composable
fun StarPill(count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier
            .shadow(4.dp, RoundedCornerShape(50))
            .background(Color.White, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StarIcon(Modifier.size(26.dp))
        Spacer(Modifier.width(6.dp))
        Text("$count", style = MaterialTheme.typography.titleLarge, color = Magic.Ink)
    }
}

@Composable
fun StarIcon(modifier: Modifier = Modifier, color: Color = Magic.Gold) {
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f + size.height * 0.04f)
        drawPath(starPath(c, size.minDimension * 0.5f, 0.48f, 5), color)
        drawPath(starPath(c - Offset(size.width * 0.06f, size.height * 0.06f), size.minDimension * 0.2f, 0.48f, 5), Color.White.copy(alpha = 0.5f))
    }
}

/** A white speech bubble. */
@Composable
fun SpeechBubble(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .shadow(6.dp, RoundedCornerShape(24.dp))
            .background(Color.White, RoundedCornerShape(24.dp))
            .border(3.dp, Magic.Lavender, RoundedCornerShape(24.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = Magic.Ink, textAlign = TextAlign.Center)
    }
}

/** A soft rounded card. */
@Composable
fun MagicCard(modifier: Modifier = Modifier, color: Color = Magic.Card, content: @Composable () -> Unit) {
    Box(
        modifier
            .shadow(8.dp, RoundedCornerShape(28.dp))
            .background(color, RoundedCornerShape(28.dp))
            .border(3.dp, Color.White, RoundedCornerShape(28.dp))
            .padding(18.dp),
    ) { content() }
}

val Spacing = Arrangement.spacedBy(12.dp)
