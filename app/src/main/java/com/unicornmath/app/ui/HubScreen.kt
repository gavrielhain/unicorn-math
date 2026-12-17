package com.unicornmath.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unicornmath.app.art.drawDecor
import com.unicornmath.app.art.drawHome
import com.unicornmath.app.art.heartPath
import com.unicornmath.app.game.Catalog
import com.unicornmath.app.game.Dates
import com.unicornmath.app.game.GameState
import com.unicornmath.app.game.Learning
import com.unicornmath.app.game.Pet
import com.unicornmath.app.ui.theme.Magic

/** Is it night time for the unicorn (sleepy, moon and stars)? */
fun isNight(hour: Int) = hour >= 20 || hour < 7

/** What the unicorn says when she opens the app. */
fun greeting(s: GameState, night: Boolean, today: String): String {
    val name = s.profile.name.ifBlank { "חד הקרן" }
    val last = s.lastPlayedAt
    val missed = last > 0 && Dates.daysBetween(Dates.today(last), today) >= 2
    val solved = s.day(today).solved
    return when {
        night -> "זזז... 😴 גם חדי קרן הולכים לישון. נתראה מחר!"
        missed -> "התגעגעתי אלייך! 💜 בואי נשחק ביחד?"
        solved >= s.settings.dailyGoal -> "וואו! השלמת את היעד היומי! 🌟"
        Pet.happiness(s, System.currentTimeMillis()) < 40 -> "אני קצת רעב... 🍎 אפשר פינוק?"
        solved == 0 -> "היי! אני $name 🦄 בואי נצא להרפתקה!"
        else -> "עוד קצת ונגיע ליעד של היום! 💪"
    }
}

/**
 * The home screen: the unicorn on her meadow with the star wallet, daily goal, and big buttons to
 * the map, games and shop.
 */
@Composable
fun HubScreen(
    s: GameState,
    hour: Int,
    today: String,
    onMap: () -> Unit,
    onGames: () -> Unit,
    onShop: () -> Unit,
    onParents: () -> Unit,
    onClaimGift: () -> Unit,
    onCelebrated: (Int) -> Unit,
    actions: UnicornActions = remember { UnicornActions() },
) {
    val night = isNight(hour)
    val t = rememberTime()
    val area = Catalog.area(s)
    val decor = Catalog.ownedDecor(s)
    val look = Catalog.lookOf(s)
    val day = s.day(today)
    val goal = s.settings.dailyGoal
    val giftReady = day.solved >= goal && s.giftClaimedDate != today
    val stage = Learning.stageFor(s.totalStars)
    var bubble by remember(night) { mutableStateOf(greeting(s, night, today)) }
    var confettiAt by remember { mutableFloatStateOf(-10f) }

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawHome(area, night, t)
            drawDecor(decor, night, t)
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val side = minOf(maxWidth * 0.82f, maxHeight * 0.42f)
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 128.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SpeechBubble(bubble, Modifier.padding(horizontal = 28.dp))
                Spacer(Modifier.height(4.dp))
                UnicornView(
                    look, Modifier.size(side), sleeping = night, happy = if (Pet.happiness(s, System.currentTimeMillis()) > 70) 0.6f else 0.2f, actions = actions,
                    onTap = { bubble = tapLines.random() },
                )
                NameTag(s.profile.name, stage)
            }
        }

        TopBar(s, day.solved, goal, onParents, Modifier.align(Alignment.TopCenter))

        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MagicButton("🗺️\nמפה", Modifier.weight(1f), color = Magic.Sky, height = 96.dp, fontSize = 22, onClick = onMap)
            MagicButton("🎮\nמשחקים", Modifier.weight(1f), color = Magic.Purple, height = 96.dp, fontSize = 22, onClick = onGames)
            MagicButton("🛍️\nחנות", Modifier.weight(1f), color = Magic.HotPink, height = 96.dp, fontSize = 22, onClick = onShop)
        }

        if (giftReady) {
            GiftBox(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 18.dp),
                t,
            ) {
                Sfx.fanfare()
                confettiAt = t
                bubble = "קיבלת מתנה יומית! 🎁 +$GIFT_STARS כוכבים"
                actions.hop()
                onClaimGift()
            }
        }

        Confetti(confettiAt, confettiAt, t)

        if (stage > s.celebratedStage) GrowthCelebration(stage, look, t) { onCelebrated(stage) }
    }
}

const val GIFT_STARS = 10

private val tapLines = listOf(
    "היהי! זה מדגדג! 😄", "את החברה הכי טובה שלי! 💖", "בואי נפתור עוד תרגיל! ✨", "אני אוהבת קשתות! 🌈",
    "יש לך כוכבים? אני רוצה כתר! 👑", "קפיצה קסומה! 🦄",
)

@Composable
private fun NameTag(name: String, stage: Int) {
    if (name.isBlank()) return
    val stageName = listOf("תינוקת", "צעירה", "בוגרת", "מלכותית 👑")[stage]
    Column(
        Modifier
            .shadow(4.dp, RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.92f), RoundedCornerShape(50))
            .padding(horizontal = 18.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(name, style = MaterialTheme.typography.titleLarge, color = Magic.Ink)
        Text(stageName, style = MaterialTheme.typography.bodySmall, color = Magic.InkSoft)
    }
}

@Composable
private fun TopBar(s: GameState, solved: Int, goal: Int, onParents: () -> Unit, modifier: Modifier) {
    var hold by remember { mutableFloatStateOf(0f) }
    Row(
        modifier
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StarPill(s.stars)
        Spacer(Modifier.width(8.dp))
        GoalRing(solved, goal, s.streakDays)
        Spacer(Modifier.weight(1f))
        HappinessHearts(Pet.happiness(s, System.currentTimeMillis()))
        Spacer(Modifier.width(8.dp))
        // Parents' gear: hold for 3 seconds (a ring fills up).
        Box(
            Modifier
                .size(48.dp)
                .shadow(4.dp, CircleShape)
                .background(Color.White, CircleShape)
                .holdToActivate(3000, onProgress = { hold = it }, onDone = onParents),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(44.dp)) {
                if (hold > 0f) drawArc(Magic.Purple, -90f, 360f * hold, false, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
            }
            Text("⚙️", fontSize = 22.sp)
        }
    }
}

@Composable
private fun GoalRing(solved: Int, goal: Int, streak: Int) {
    val p = (solved.toFloat() / goal).coerceIn(0f, 1f)
    Row(
        Modifier
            .shadow(4.dp, RoundedCornerShape(50))
            .background(Color.White, RoundedCornerShape(50))
            .padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 5.dp.toPx()
                drawArc(Magic.Lavender.copy(alpha = 0.35f), 0f, 360f, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w))
                drawArc(Magic.Mint, -90f, 360f * p, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
            }
            Text(if (p >= 1f) "✓" else "${minOf(solved, goal)}", style = MaterialTheme.typography.labelMedium, color = Magic.Ink)
        }
        if (streak > 0) {
            Spacer(Modifier.width(6.dp))
            Text("🔥$streak", style = MaterialTheme.typography.titleMedium, color = Magic.Ink)
        }
    }
}

@Composable
private fun HappinessHearts(h: Int) {
    Row(
        Modifier
            .shadow(4.dp, RoundedCornerShape(50))
            .background(Color.White, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        for (i in 0 until 3) {
            val full = h >= (i + 1) * 30
            Canvas(Modifier.size(20.dp)) {
                drawPath(heartPath(Offset(size.width / 2, size.height / 2), size.minDimension * 0.5f), if (full) Color(0xFFFF5FA8) else Color(0xFFF1D9E8))
            }
        }
    }
}

@Composable
private fun GiftBox(modifier: Modifier, t: Float, onOpen: () -> Unit) {
    val wobble = kotlin.math.sin(t * 6f) * 8f
    Column(modifier.clickable(onClick = onOpen), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🎁", fontSize = 56.sp, modifier = Modifier.offset(y = (kotlin.math.abs(wobble) * -0.6f).dp))
        Text("מתנה!", style = MaterialTheme.typography.labelLarge, color = Magic.Ink,
            modifier = Modifier.background(Color.White, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 2.dp))
    }
}

/** Full-screen party when the unicorn grows to a new stage. */
@Composable
fun GrowthCelebration(stage: Int, look: com.unicornmath.app.art.UnicornLook, t: Float, onDone: () -> Unit) {
    val start = remember { t }
    val title = when (stage) {
        1 -> "חד הקרן שלך גדל! 🎉"
        2 -> "חד הקרן שלך בוגר עכשיו! 🌟"
        else -> "חד הקרן שלך מלכותי! יש לו כנפיים! 👑"
    }
    remember { Sfx.fanfare(); 0 }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xCC4B2A7B))
            .clickable { },
        contentAlignment = Alignment.Center,
    ) {
        Confetti("grow$stage", start, t)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            UnicornView(look, Modifier.size(260.dp), happy = 1f)
            Spacer(Modifier.height(12.dp))
            MagicButton("איזה כיף! 💖", color = Magic.HotPink, onClick = onDone)
        }
    }
}
