package com.unicornmath.app.ui.play

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unicornmath.app.art.UnicornLook
import com.unicornmath.app.art.drawBakery
import com.unicornmath.app.art.drawCandyShop
import com.unicornmath.app.art.drawCharacter
import com.unicornmath.app.art.drawZoo
import com.unicornmath.app.learn.Game
import com.unicornmath.app.learn.Input
import com.unicornmath.app.learn.Question
import com.unicornmath.app.learn.Seg
import com.unicornmath.app.ui.Confetti
import com.unicornmath.app.ui.MagicButton
import com.unicornmath.app.ui.MagicCard
import com.unicornmath.app.ui.ScreenHeader
import com.unicornmath.app.ui.Speech
import com.unicornmath.app.ui.StarIcon
import com.unicornmath.app.ui.StarPill
import com.unicornmath.app.ui.UnicornView
import com.unicornmath.app.ui.question.AnsView
import com.unicornmath.app.ui.question.BlankBox
import com.unicornmath.app.ui.question.CakeInput
import com.unicornmath.app.ui.question.ChoiceButtons
import com.unicornmath.app.ui.question.NumberPad
import com.unicornmath.app.ui.question.RichText
import com.unicornmath.app.ui.question.TapGroupInput
import com.unicornmath.app.ui.question.VisualView
import com.unicornmath.app.ui.rememberTime
import com.unicornmath.app.ui.theme.Magic
import kotlinx.coroutines.delay

private val praise = listOf("כל הכבוד! 🌟", "מדהים! ✨", "את אלופה! 🏆", "יופי של עבודה! 💖", "וואו, צדקת! 🦄", "קסם של תשובה! 🪄", "בדיוק! 🎉")
private val gentle = listOf("כמעט! בואי נראה ביחד 🦄", "ניסיון יפה! בואי נבין ביחד 💜", "זה בסדר לטעות, ככה לומדים! בואי נראה 🌈")

/** Bakery, zoo and candy shop: the shared question flow inside each game's scene. */
@Composable
fun PlayScreen(session: Session, look: UnicornLook, onHome: () -> Unit, onAgain: () -> Unit) {
    val t = rememberTime()
    val q = session.question
    val ttsOk by Speech.available.collectAsState()
    var confettiAt by remember { mutableFloatStateOf(-100f) }

    LaunchedEffect(session.phase, session.questionId) {
        if (session.phase == Phase.RIGHT) {
            confettiAt = t
            val o = session.outcome
            delay(if (o != null && (o.levelUp || o.goalReachedNow || o.islandStarsAfter > o.islandStarsBefore)) 2600 else 1500)
            session.advance()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            when (session.game) {
                Game.BAKERY -> drawBakery(t)
                Game.ZOO -> drawZoo(t)
                else -> drawCandyShop(t)
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ScreenHeader(session.island?.title ?: session.game.title, onHome) { StarPill(session.stars) }
            ProgressDots(session.index, session.rounds)
            if (q != null && session.phase != Phase.DONE) {
                key(session.questionId) {
                    QuestionBody(session, q, t, ttsOk)
                }
            }
        }

        // Feedback layers.
        AnimatedVisibility(
            session.phase == Phase.RIGHT, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
        ) { RightBanner(session) }
        AnimatedVisibility(
            session.phase == Phase.WRONG, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(), exit = fadeOut(),
        ) { WrongCard(session, look) }
        if (session.phase == Phase.EXPLAIN && q != null) ExplainSheet(session, q)
        if (session.phase == Phase.DONE) RoundSummary(session, look, onHome, onAgain)
        Confetti(confettiAt, confettiAt, t, count = 40)
    }
}

@Composable
private fun key(id: Int, content: @Composable () -> Unit) = androidx.compose.runtime.key(id) { content() }

@Composable
fun ProgressDots(index: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(4.dp)) {
        for (i in 0 until total) {
            Box(
                Modifier
                    .size(if (i == index) 16.dp else 12.dp)
                    .background(if (i < index) Magic.HotPink else if (i == index) Magic.Purple else Color.White, CircleShape)
                    .border(2.dp, Magic.Lavender, CircleShape),
            )
        }
    }
}

private fun Question.hasBlank() = prompt.any { (it is Seg.O && it.s == "□") || (it is Seg.Q && (it.n == null || it.d == null)) }

@Composable
private fun QuestionBody(session: Session, q: Question, t: Float, ttsOk: Boolean) {
    var typed by remember { mutableStateOf("") }
    val answering = session.phase == Phase.ASK
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // The character asks the question.
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (session.game != Game.ZOO) {
                Canvas(Modifier.size(84.dp)) { drawCharacter(q.who, center, size.width, t) }
                Spacer(Modifier.width(6.dp))
            }
            MagicCard(Modifier.weight(1f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RichText(q.prompt, size = 24.sp, fill = if (q.input == Input.NUMBER) typed else null)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallChip("💡 רמז", enabled = answering && !session.hintShown && (q.hintText.isNotEmpty() || q.hintVisual != null)) { session.showHint() }
                        if (ttsOk) SmallChip("🔊 הקראה") { Speech.speak(q.speech) }
                    }
                }
            }
        }
        if (session.hintShown && (q.hintText.isNotEmpty() || q.hintVisual != null)) {
            MagicCard(Modifier.fillMaxWidth(), color = Color(0xFFFFFBE6)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (q.hintText.isNotEmpty()) RichText(listOf(Seg.T("💡")) + q.hintText, size = 20.sp)
                    q.hintVisual?.let { VisualView(it, maxHeight = 180.dp) }
                }
            }
        }
        val showVisual = q.visual != null && q.input != Input.CAKE && q.input != Input.TAP_GROUP
        if (showVisual) MagicCard(Modifier.fillMaxWidth(), color = Color.White.copy(alpha = 0.9f)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { VisualView(q.visual!!) }
        }
        when (q.input) {
            Input.NUMBER -> {
                if (!q.hasBlank()) BlankBox(typed, 34.sp)
                NumberPad(typed, { if (answering) typed = it }, { if (typed.isNotEmpty()) { session.submit(com.unicornmath.app.learn.Ans.Num(typed.toInt())); if (session.phase == Phase.WRONG) typed = "" } }, Modifier.padding(horizontal = 20.dp))
            }
            Input.CHOICE -> ChoiceButtons(q.choices, { if (answering) session.submit(it) }, disabled = session.tried)
            Input.CAKE -> CakeInput(q.food, { if (answering) session.submit(it) })
            Input.TAP_GROUP -> TapGroupInput(q.item, q.groupTotal, { if (answering) session.submit(it) })
        }
    }
}

@Composable
fun SmallChip(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = if (enabled) Magic.Purple else Magic.InkSoft.copy(alpha = 0.4f),
        modifier = Modifier
            .background(if (enabled) Color(0xFFF3ECFF) else Color(0xFFF5F2FA), RoundedCornerShape(50))
            .border(2.dp, if (enabled) Magic.Lavender else Color(0xFFE7E1F0), RoundedCornerShape(50))
            .clickable(enabled = enabled) { com.unicornmath.app.ui.Sfx.tap(); onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

@Composable
internal fun RightBanner(session: Session) {
    val o = session.outcome
    val line = remember(session.questionId) { praise.random() }
    MagicCard(Modifier.padding(16.dp).fillMaxWidth(), color = Color(0xFFF0FFF8)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(line, style = MaterialTheme.typography.headlineMedium, color = Magic.Ink)
            if (o != null && o.starsEarned > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("+${o.starsEarned}", style = MaterialTheme.typography.headlineSmall, color = Magic.Ink)
                StarIcon(Modifier.size(30.dp))
            }
            if (o?.levelUp == true) Text("עלית רמה! 🚀", style = MaterialTheme.typography.titleLarge, color = Magic.HotPink)
            if (o != null && o.islandStarsAfter > o.islandStarsBefore) Text("כוכב חדש באי! ${"⭐".repeat(o.islandStarsAfter)}", style = MaterialTheme.typography.titleLarge, color = Magic.Purple)
            if (o?.goalReachedNow == true) Text("השלמת את היעד היומי! 🎁", style = MaterialTheme.typography.titleLarge, color = Magic.Purple)
        }
    }
}

@Composable
internal fun WrongCard(session: Session, look: UnicornLook) {
    val line = remember(session.questionId, session.tried.size) { gentle.random() }
    MagicCard(Modifier.padding(16.dp).fillMaxWidth(), color = Color(0xFFFFF7FB)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            UnicornView(look, Modifier.size(90.dp), happy = 0.3f)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(line, style = MaterialTheme.typography.titleLarge, color = Magic.Ink)
                MagicButton("בואי נראה 👀", Modifier.fillMaxWidth(), color = Magic.Purple, height = 56.dp, fontSize = 20) { session.explain() }
            }
        }
    }
}

@Composable
internal fun ExplainSheet(session: Session, q: Question) {
    val steps = q.explain
    val i = session.explainStep.coerceIn(0, steps.lastIndex)
    val step = steps[i]
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x994B2A7B))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center,
    ) {
        MagicCard(Modifier.padding(16.dp).fillMaxWidth()) {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("בואי נבין ביחד 🦄", style = MaterialTheme.typography.headlineSmall, color = Magic.Ink)
                ProgressDots(i, steps.size)
                RichText(step.text, size = 22.sp)
                step.visual?.let { VisualView(it, maxHeight = 220.dp) }
                if (i == steps.lastIndex) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("התשובה:", style = MaterialTheme.typography.titleLarge, color = Magic.InkSoft)
                        Box(Modifier.background(Color(0xFFE9FFF4), RoundedCornerShape(16.dp)).border(2.dp, Magic.Mint, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                            AnsView(q.answer, 28.sp)
                        }
                    }
                    MagicButton("ננסה תרגיל דומה 💪", Modifier.fillMaxWidth(), color = Magic.HotPink) { session.trySimilar() }
                } else {
                    MagicButton("הבא ←", Modifier.fillMaxWidth(), color = Magic.Purple) { session.explainStep = i + 1 }
                }
            }
        }
    }
}

@Composable
fun RoundSummary(session: Session, look: UnicornLook, onHome: () -> Unit, onAgain: () -> Unit) {
    val t = rememberTime()
    Box(Modifier.fillMaxSize().background(Color(0xAA4B2A7B)).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
        Confetti("done${session.hashCode()}", 0f, t)
        MagicCard(Modifier.padding(20.dp).fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text("סיימת סיבוב! 🎉", style = MaterialTheme.typography.headlineMedium, color = Magic.Ink)
                UnicornView(look, Modifier.size(150.dp), happy = 1f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("הרווחת ${session.stars}", style = MaterialTheme.typography.titleLarge, color = Magic.Ink)
                    StarIcon(Modifier.size(30.dp))
                }
                Text("ענית נכון על ${session.correctCount} מתוך ${session.rounds}", style = MaterialTheme.typography.titleMedium, color = Magic.InkSoft, textAlign = TextAlign.Center)
                session.island?.let { isl ->
                    Text("${isl.emoji} ${isl.title}", style = MaterialTheme.typography.titleMedium, color = Magic.Purple)
                }
                MagicButton("עוד סיבוב 🔁", Modifier.fillMaxWidth(), color = Magic.HotPink, onClick = onAgain)
                MagicButton("הביתה 🏠", Modifier.fillMaxWidth(), color = Magic.Sky, onClick = onHome)
            }
        }
    }
}

