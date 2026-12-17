package com.unicornmath.app.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unicornmath.app.art.drawCloud
import com.unicornmath.app.art.drawItem
import com.unicornmath.app.art.drawAnimal
import com.unicornmath.app.art.drawFood
import com.unicornmath.app.art.drawRainbow
import com.unicornmath.app.art.drawUnicorn
import com.unicornmath.app.art.UnicornLook
import com.unicornmath.app.art.UnicornPose
import com.unicornmath.app.game.GameState
import com.unicornmath.app.game.Learning
import com.unicornmath.app.learn.Animal
import com.unicornmath.app.learn.Food
import com.unicornmath.app.learn.Game
import com.unicornmath.app.learn.Island
import com.unicornmath.app.learn.Islands
import com.unicornmath.app.learn.Item
import com.unicornmath.app.ui.theme.Magic
import kotlin.math.sin

private val xPattern = floatArrayOf(0.28f, 0.5f, 0.72f, 0.5f)
private const val STEP_DP = 132

/** The magic map: islands from easy (top) to hard, joined by a dotted path. */
@Composable
fun MapScreen(s: GameState, onIsland: (Island) -> Unit, onBack: () -> Unit) {
    val t = rememberTime()
    val scroll = rememberScrollState()
    val current = Islands.all.lastOrNull { Learning.islandUnlocked(s, it.id) }?.id ?: 0
    val density = LocalDensity.current
    LaunchedEffect(Unit) { scroll.scrollTo(with(density) { ((current - 1).coerceAtLeast(0) * STEP_DP).dp.roundToPx() }) }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF9FDCF5), Color(0xFFC4B5FF), Color(0xFFFFC7E5))))) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("מפת האיים הקסומה 🗺️", onBack)
            BoxWithConstraints(Modifier.fillMaxSize().verticalScroll(scroll)) {
                val n = Islands.all.size
                val total = (STEP_DP * n + 120).dp
                val w = maxWidth
                Canvas(Modifier.fillMaxWidth().height(total)) {
                    val step = STEP_DP.dp.toPx()
                    // Sea sparkles and clouds.
                    for (k in 0 until n * 2) {
                        val y = k * step / 2f + 40f
                        drawCloud(Offset(((k * 0.37f) % 1f) * size.width, y), size.width * 0.18f, 0.35f)
                    }
                    val pts = (0 until n).map { i -> Offset(xPattern[i % 4] * size.width, 70.dp.toPx() + i * step) }
                    val path = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        for (i in 1 until pts.size) {
                            val a = pts[i - 1]; val b = pts[i]
                            cubicTo(a.x, (a.y + b.y) / 2f, b.x, (a.y + b.y) / 2f, b.x, b.y)
                        }
                    }
                    drawPath(path, Color.White.copy(alpha = 0.85f), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 16.dp.toPx()))))
                    drawRainbow(Offset(size.width * 0.5f, pts.last().y + 90.dp.toPx()), size.width * 0.35f, 10.dp.toPx(), 0.5f)
                }
                for (isl in Islands.all) {
                    val unlocked = Learning.islandUnlocked(s, isl.id)
                    val stars = Islands.stars(s.islands[isl.id] ?: 0)
                    val cx = w * xPattern[isl.id % 4]
                    val cy = (70 + isl.id * STEP_DP).dp
                    IslandNode(isl, unlocked, stars, isl.id == current, t, Modifier.offset(x = cx - 70.dp, y = cy - 50.dp)) { if (unlocked) onIsland(isl) else Sfx.wrong() }
                }
            }
        }
    }
}

@Composable
private fun IslandNode(isl: Island, unlocked: Boolean, stars: Int, current: Boolean, t: Float, modifier: Modifier, onClick: () -> Unit) {
    val bob = if (current) (sin(t * 3f) * 4f).dp else 0.dp
    Column(modifier.width(140.dp).offset(y = bob).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(84.dp)
                .shadow(if (unlocked) 8.dp else 0.dp, CircleShape)
                .background(
                    if (unlocked) Brush.radialGradient(listOf(Color(0xFFFFFFFF), gameColor(isl.game))) else Brush.radialGradient(listOf(Color(0xFFEDE8F5), Color(0xFFC9C0DA))),
                    CircleShape,
                )
                .border(if (current) 4.dp else 3.dp, if (current) Magic.HotPink else Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (unlocked) isl.emoji else "🔒", fontSize = 34.sp)
        }
        Text(
            isl.title, style = MaterialTheme.typography.labelLarge, color = if (unlocked) Magic.Ink else Magic.InkSoft.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp).background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp),
        )
        if (unlocked) Text("⭐".repeat(stars) + "☆".repeat(3 - stars), fontSize = 16.sp, color = Magic.Gold)
    }
}

fun gameColor(g: Game) = when (g) {
    Game.BAKERY -> Color(0xFFFF8FC7)
    Game.ZOO -> Color(0xFF8EE08A)
    Game.RACE -> Color(0xFF8FD3FF)
    Game.CANDY -> Color(0xFFFFD54F)
}

/** The four mini-games as big cards (free play with the unlocked topics). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamesScreen(look: UnicornLook, onGame: (Game) -> Unit, onBack: () -> Unit) {
    val t = rememberTime()
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Magic.SkyTop, Magic.Lavender.copy(alpha = 0.6f), Magic.Pink.copy(alpha = 0.6f))))) {
        Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            ScreenHeader("משחקים 🎮", onBack)
            FlowRow(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                maxItemsInEachRow = 2,
            ) {
                for (g in Game.entries) {
                    Column(
                        Modifier
                            .weight(1f)
                            .shadow(8.dp, RoundedCornerShape(28.dp))
                            .background(Brush.verticalGradient(listOf(Color.White, gameColor(g).copy(alpha = 0.55f))), RoundedCornerShape(28.dp))
                            .border(3.dp, Color.White, RoundedCornerShape(28.dp))
                            .clickable { Sfx.tap(); onGame(g) }
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Canvas(Modifier.size(130.dp)) {
                            val c = center
                            val sz = size.width
                            when (g) {
                                Game.BAKERY -> drawFood(Food.CAKE, c, sz * 0.4f, 8, setOf(0, 1, 2), setOf(3))
                                Game.ZOO -> for (i in 0..1) for (j in 0..1) drawAnimal(listOf(Animal.BUNNY, Animal.CHICK, Animal.KITTEN, Animal.BEAR)[i * 2 + j], Offset(sz * (0.28f + j * 0.44f), sz * (0.3f + i * 0.44f)), sz * 0.44f, blink = ((t * 0.7f).toInt() + i + j) % 5 == 0)
                                Game.RACE -> {
                                    drawRainbow(Offset(c.x, sz * 0.8f), sz * 0.45f, sz * 0.05f)
                                    drawUnicorn(look, UnicornPose(time = t, hop = kotlin.math.abs(sin(t * 6f)) * 10f), Offset(sz * 0.12f, sz * 0.12f), sz * 0.76f)
                                }
                                Game.CANDY -> for (i in 0..1) for (j in 0..1) drawItem(listOf(Item.CANDY, Item.CUPCAKE, Item.STAR, Item.CHOCOLATE)[i * 2 + j], Offset(sz * (0.28f + j * 0.44f), sz * (0.3f + i * 0.44f)), sz * 0.4f)
                            }
                        }
                        Text(g.title, style = MaterialTheme.typography.titleLarge, color = Magic.Ink, textAlign = TextAlign.Center)
                        Text(gameSubtitle(g), style = MaterialTheme.typography.bodyMedium, color = Magic.InkSoft, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

private fun gameSubtitle(g: Game) = when (g) {
    Game.BAKERY -> "שברים עם עוגות ופיצות"
    Game.ZOO -> "כפל עם חיות חמודות"
    Game.RACE -> "לוח הכפל בריצה"
    Game.CANDY -> "סיפורים מתוקים"
}
