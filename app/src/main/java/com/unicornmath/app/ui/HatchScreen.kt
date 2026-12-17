package com.unicornmath.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.unicornmath.app.art.Area
import com.unicornmath.app.art.UnicornLook
import com.unicornmath.app.art.drawHome
import com.unicornmath.app.art.drawSparkles
import com.unicornmath.app.art.ellipsePath
import com.unicornmath.app.game.UnicornProfile
import com.unicornmath.app.ui.theme.Magic
import kotlinx.coroutines.launch
import kotlin.math.sin

val BodyColors = listOf(0xFFFFFFFF, 0xFFFFE4F1, 0xFFEDE4FF, 0xFFE2F4FF, 0xFFFFF4D6, 0xFFE3FFF1)
val StarterManes = listOf(
    listOf(0xFFFF8FC7, 0xFFB79CFF, 0xFF8FD3FF),
    listOf(0xFFFFB48F, 0xFFFF8FC7, 0xFFFFE27A),
    listOf(0xFF7FE3C4, 0xFF8FD3FF, 0xFFB79CFF),
)
val StarterHorns = listOf(0xFFFFC83D, 0xFFFF8FC7, 0xFFA8E6FF)

/** First run: tap the egg until it hatches, then name the unicorn and choose its colors. */
@Composable
fun HatchScreen(onDone: (UnicornProfile) -> Unit, startHatched: Boolean = false) {
    val t = rememberTime()
    var taps by remember { mutableIntStateOf(if (startHatched) 3 else 0) }
    var hatchedAt by remember { mutableFloatStateOf(-100f) }
    val wobble = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var body by remember { mutableStateOf(BodyColors[0]) }
    var mane by remember { mutableStateOf(StarterManes[0]) }
    var horn by remember { mutableStateOf(StarterHorns[0]) }
    val hatched = taps >= 3

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) { drawHome(Area.MEADOW, false, t) }
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SpeechBubble(
                when {
                    !hatched && taps == 0 -> "מצאת ביצה קסומה! 🥚✨\nהקישי עליה כדי לבקוע אותה"
                    !hatched -> "היא זזה! עוד קצת... 💫"
                    else -> "נולד לך חד קרן! 🦄💖\nאיך נקרא לו?"
                },
            )
            Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                if (!hatched) {
                    Canvas(
                        Modifier
                            .size(220.dp)
                            .pointerInput(Unit) {
                                detectTapGestures {
                                    Sfx.pop()
                                    taps++
                                    if (taps >= 3) { hatchedAt = t; Sfx.fanfare() }
                                    scope.launch {
                                        wobble.animateTo(1f, tween(80)); wobble.animateTo(-1f, tween(120))
                                        wobble.animateTo(0.5f, tween(100)); wobble.animateTo(0f, tween(100))
                                    }
                                }
                            },
                    ) {
                        drawSparkles(Offset(size.width / 2, size.height / 2), size.minDimension * 0.5f, t, 10)
                        val idle = sin(t * 2.5f) * 3f
                        rotate(wobble.value * 14f + idle, Offset(size.width / 2, size.height * 0.9f)) { drawEgg(taps) }
                    }
                } else {
                    val look = UnicornLook(body = Color(body), mane = mane.map { Color(it) }, horn = Color(horn), stage = 0)
                    UnicornView(look, Modifier.size(250.dp), happy = 0.8f)
                }
                Confetti("hatch", hatchedAt, t)
            }
            if (hatched) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 14) name = it },
                    placeholder = { Text("שם לחד הקרן", style = MaterialTheme.typography.titleLarge) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center, color = Magic.Ink),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    shape = RoundedCornerShape(50),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                        focusedBorderColor = Magic.HotPink, unfocusedBorderColor = Magic.Lavender,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Picker("צבע גוף", BodyColors.map { listOf(it) }, listOf(body)) { body = it[0] }
                Picker("צבע רעמה", StarterManes, mane) { mane = it }
                Picker("צבע קרן", StarterHorns.map { listOf(it) }, listOf(horn)) { horn = it[0] }
                MagicButton(
                    "זהו! בואי נתחיל 💖", Modifier.fillMaxWidth(), color = Magic.HotPink, enabled = name.isNotBlank(),
                ) { onDone(UnicornProfile(name.trim(), body, mane, horn, hatched = true)) }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun Picker(title: String, options: List<List<Long>>, selected: List<Long>, onPick: (List<Long>) -> Unit) {
    MagicCard(Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Magic.Ink)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (o in options) ColorDot(o, o == selected) { Sfx.pop(); onPick(o) }
            }
        }
    }
}

@Composable
fun ColorDot(colors: List<Long>, selected: Boolean, size: Int = 44, onClick: () -> Unit) {
    val brush = if (colors.size == 1) Brush.linearGradient(listOf(Color(colors[0]), Color(colors[0])))
    else Brush.sweepGradient(colors.map { Color(it) } + Color(colors[0]))
    Box(
        Modifier
            .size(size.dp)
            .background(brush, CircleShape)
            .border(if (selected) 4.dp else 2.dp, if (selected) Magic.HotPink else Color(0xFFDCD3F0), CircleShape)
            .clickable(onClick = onClick),
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawEgg(cracks: Int) {
    val cx = size.width / 2
    val cy = size.height * 0.55f
    val rx = size.width * 0.32f
    val ry = size.height * 0.4f
    val egg = ellipsePath(cx, cy, rx, ry)
    drawPath(egg, Brush.radialGradient(listOf(Color.White, Color(0xFFF6E8FF), Color(0xFFE4D2FA)), Offset(cx - rx * 0.3f, cy - ry * 0.4f), rx * 1.6f))
    // Rainbow spots.
    val spots = listOf(Offset(-0.4f, -0.2f) to Color(0xFFFF8FC7), Offset(0.35f, -0.45f) to Color(0xFF8FD3FF), Offset(0.3f, 0.3f) to Color(0xFFFFE27A), Offset(-0.25f, 0.45f) to Color(0xFF7FE3C4), Offset(0f, -0.7f) to Color(0xFFB79CFF))
    for ((o, c) in spots) drawCircle(c.copy(alpha = 0.75f), rx * 0.16f, Offset(cx + o.x * rx, cy + o.y * ry))
    drawPath(egg, Color(0xFFB79CFF), style = Stroke(size.width * 0.018f))
    if (cracks > 0) {
        val crack = Path().apply {
            moveTo(cx - rx * 0.6f, cy - ry * 0.05f)
            val n = 2 + cracks * 2
            for (i in 1..n) lineTo(cx - rx * 0.6f + i * rx * 1.2f / n, cy - ry * 0.05f + if (i % 2 == 0) -ry * 0.1f else ry * 0.08f)
        }
        drawPath(crack, Color(0xFF8A63F0), style = Stroke(size.width * 0.014f, cap = StrokeCap.Round))
    }
}
