package com.unicornmath.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unicornmath.app.BuildConfig
import com.unicornmath.app.game.Dates
import com.unicornmath.app.game.GameState
import com.unicornmath.app.game.Settings
import com.unicornmath.app.learn.Category
import com.unicornmath.app.learn.Skill
import com.unicornmath.app.ui.question.BlankBox
import com.unicornmath.app.ui.question.NumberPad
import com.unicornmath.app.ui.theme.BodyFont
import com.unicornmath.app.ui.theme.Magic
import kotlin.random.Random

/** The grown-ups' lock: the PIN if one is set, otherwise a multiplication only adults know. */
@Composable
fun ParentsGate(pin: String?, onOpen: () -> Unit, onBack: () -> Unit) {
    val (a, b) = remember { Random.nextInt(12, 19) to Random.nextInt(13, 19) }
    var typed by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(Color(0xFFF6F2FC)).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ScreenHeader("אזור הורים 🔒", onBack)
        Spacer(Modifier.height(16.dp))
        Text(
            if (pin != null) "הקלידו את הקוד של ההורים" else "שאלה להורים בלבד:",
            style = MaterialTheme.typography.titleLarge, color = Magic.Ink,
        )
        Spacer(Modifier.height(12.dp))
        if (pin == null) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$a × $b = ", style = MaterialTheme.typography.displaySmall, color = Magic.Ink)
                    BlankBox(typed, 34.sp)
                }
            }
        } else {
            BlankBox("•".repeat(typed.length), 34.sp)
        }
        if (wrong) Text("לא נכון, נסו שוב", style = MaterialTheme.typography.bodyLarge, color = Magic.HotPink)
        Spacer(Modifier.height(16.dp))
        NumberPad(typed, { typed = it; wrong = false }, {
            val ok = if (pin != null) typed == pin else typed.toIntOrNull() == a * b
            if (ok) onOpen() else { wrong = true; typed = "" }
        }, Modifier.padding(horizontal = 40.dp))
    }
}

private enum class Tab(val title: String) { SUMMARY("סיכום"), TOPICS("נושאים"), TABLE("לוח הכפל"), SETTINGS("הגדרות") }

/** Statistics and settings for parents. */
@Composable
fun ParentsScreen(
    s: GameState,
    onSettings: ((Settings) -> Settings) -> Unit,
    onCheckUpdates: () -> Unit,
    onBack: () -> Unit,
    today: String = Dates.today(),
    startTab: Int = 0,
) {
    var tab by remember { mutableIntStateOf(startTab) }
    Column(Modifier.fillMaxSize().background(Color(0xFFF6F2FC)).navigationBarsPadding()) {
        ScreenHeader("אזור הורים", onBack)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tab.entries.forEachIndexed { i, t ->
                val on = i == tab
                Text(
                    t.title, style = MaterialTheme.typography.titleMedium, color = if (on) Color.White else Magic.Ink,
                    modifier = Modifier.background(if (on) Magic.Purple else Color.White, RoundedCornerShape(50)).clickable { tab = i }.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (Tab.entries[tab]) {
                Tab.SUMMARY -> Summary(s, today)
                Tab.TOPICS -> Topics(s)
                Tab.TABLE -> TimesGrid(s)
                Tab.SETTINGS -> SettingsPanel(s.settings, onSettings, onCheckUpdates)
            }
        }
    }
}

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(20.dp)).border(1.dp, Color(0xFFE7E1F0), RoundedCornerShape(20.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Magic.Ink)
        content()
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier.background(Color(0xFFF6F2FC), RoundedCornerShape(16.dp)).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = Magic.Purple)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Magic.InkSoft, textAlign = TextAlign.Center)
    }
}

private fun pct(c: Int, n: Int) = if (n == 0) "—" else "${c * 100 / n}%"

@Composable
private fun Summary(s: GameState, today: String) {
    val d = s.day(today)
    val week = (6 downTo 0).map { back -> java.time.LocalDate.parse(today).minusDays(back.toLong()).toString() }.map { s.day(it) }
    val weekSolved = week.sumOf { it.solved }
    val weekCorrect = week.sumOf { it.correct }
    Card("היום") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("${d.seconds / 60} דק׳", "זמן תרגול", Modifier.weight(1f))
            Stat("${d.solved}", "תרגילים", Modifier.weight(1f))
            Stat(pct(d.correct, d.solved), "הצלחה", Modifier.weight(1f))
        }
        Text("יעד יומי: ${s.settings.dailyGoal} תרגילים · רצף ימים: ${s.streakDays} 🔥", style = MaterialTheme.typography.bodyMedium, color = Magic.InkSoft)
    }
    Card("השבוע") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("${week.sumOf { it.seconds } / 60} דק׳", "זמן", Modifier.weight(1f))
            Stat("$weekSolved", "תרגילים", Modifier.weight(1f))
            Stat(pct(weekCorrect, weekSolved), "הצלחה", Modifier.weight(1f))
        }
        Text("דקות תרגול ביום", style = MaterialTheme.typography.bodyMedium, color = Magic.InkSoft)
        BarChart(week.map { it.seconds / 60f }, week.map { dayLetter(it.date) }, Magic.Purple)
        Text("תרגילים ביום (ורוד = נכון)", style = MaterialTheme.typography.bodyMedium, color = Magic.InkSoft)
        BarChart(week.map { it.solved.toFloat() }, week.map { dayLetter(it.date) }, Magic.Lavender, week.map { it.correct.toFloat() }, Magic.HotPink)
    }
    Card("כפל מול שברים (השבוע)") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(pct(week.sumOf { it.multCorrect }, week.sumOf { it.multSolved }), "כפל · ${week.sumOf { it.multSolved }} תרגילים", Modifier.weight(1f))
            Stat(pct(week.sumOf { it.fracCorrect }, week.sumOf { it.fracSolved }), "שברים · ${week.sumOf { it.fracSolved }} תרגילים", Modifier.weight(1f))
        }
    }
    val weak = weakSkills(s)
    Card("כדאי לתרגל 💡") {
        if (weak.isEmpty()) Text("אין כרגע נושאים חלשים. כל הכבוד! 🌟", style = MaterialTheme.typography.bodyLarge, color = Magic.InkSoft)
        for (sk in weak) Text("• ${sk.title} (${(s.skill(sk).ema * 100).toInt()}% לאחרונה)", style = MaterialTheme.typography.bodyLarge, color = Magic.Ink)
    }
}

fun weakSkills(s: GameState): List<Skill> = Skill.entries.filter { s.skill(it).attempts >= 5 && s.skill(it).ema < 0.6f }.sortedBy { s.skill(it).ema }

private fun dayLetter(date: String): String = when (java.time.LocalDate.parse(date).dayOfWeek) {
    java.time.DayOfWeek.SUNDAY -> "א"; java.time.DayOfWeek.MONDAY -> "ב"; java.time.DayOfWeek.TUESDAY -> "ג"
    java.time.DayOfWeek.WEDNESDAY -> "ד"; java.time.DayOfWeek.THURSDAY -> "ה"; java.time.DayOfWeek.FRIDAY -> "ו"
    else -> "ש"
}

/** A small bar chart for the last 7 days (oldest on the right, as Hebrew reads). */
@Composable
private fun BarChart(values: List<Float>, labels: List<String>, color: Color, inner: List<Float>? = null, innerColor: Color = color) {
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxWidth().height(130.dp)) {
        val max = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
        val n = values.size
        val slot = size.width / n
        val bottom = size.height - 22.dp.toPx()
        val ts = TextStyle(fontFamily = BodyFont, fontSize = 12.sp, color = Magic.InkSoft)
        drawLine(Color(0xFFE7E1F0), Offset(0f, bottom), Offset(size.width, bottom), 2f)
        for (i in 0 until n) {
            // RTL: the oldest day is on the right.
            val x = size.width - (i + 0.5f) * slot
            val h = values[i] / max * (bottom - 16.dp.toPx())
            val bw = slot * 0.5f
            drawRoundRect(color, Offset(x - bw / 2, bottom - h), Size(bw, h), CornerRadius(8f))
            inner?.let { val ih = it[i] / max * (bottom - 16.dp.toPx()); drawRoundRect(innerColor, Offset(x - bw / 2, bottom - ih), Size(bw, ih), CornerRadius(8f)) }
            val l = measurer.measure(labels[i], ts)
            drawText(l, topLeft = Offset(x - l.size.width / 2f, bottom + 3.dp.toPx()))
            if (values[i] > 0) {
                val v = measurer.measure(values[i].toInt().toString(), ts)
                drawText(v, topLeft = Offset(x - v.size.width / 2f, bottom - h - v.size.height))
            }
        }
    }
}

@Composable
private fun Topics(s: GameState) {
    for (cat in Category.entries) {
        Card(cat.title) {
            for (sk in Skill.entries.filter { it.category == cat }) {
                val st = s.skill(sk)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(sk.title, style = MaterialTheme.typography.bodyLarge, color = Magic.Ink)
                        Text(
                            if (st.attempts == 0) "עוד לא תורגל" else "${st.attempts} תרגילים · הצלחה ${pct(st.correct, st.attempts)}",
                            style = MaterialTheme.typography.bodySmall, color = Magic.InkSoft,
                        )
                    }
                    // Level 1..5 as dots.
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (l in 1..Skill.MAX_LEVEL) Box(Modifier.size(10.dp).background(if (l <= st.level && st.attempts > 0) Magic.Purple else Color(0xFFE7E1F0), CircleShape))
                    }
                }
            }
        }
    }
}

/** 10×10 times-table grid colored by how well each fact is known. */
@Composable
private fun TimesGrid(s: GameState) {
    val measurer = rememberTextMeasurer()
    Card("לוח הכפל – מה כבר ידוע") {
        Text("ירוק = ידוע היטב · צהוב = בדרך · ורוד = כדאי לתרגל · אפור = עוד לא תורגל", style = MaterialTheme.typography.bodySmall, color = Magic.InkSoft)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
                val cell = size.width / 11f
                val ts = TextStyle(fontFamily = BodyFont, fontSize = 12.sp, color = Magic.Ink)
                for (i in 0..10) for (j in 0..10) {
                    val tl = Offset(j * cell, i * cell)
                    if (i == 0 && j == 0) continue
                    if (i == 0 || j == 0) {
                        val l = measurer.measure("${i + j}", ts.copy(color = Magic.Purple))
                        drawText(l, topLeft = tl + Offset((cell - l.size.width) / 2, (cell - l.size.height) / 2))
                        continue
                    }
                    val f = s.facts["${minOf(i, j)}x${maxOf(i, j)}"]
                    val col = when {
                        f == null || f.attempts == 0 -> Color(0xFFEDEAF2)
                        else -> lerp(lerp(Color(0xFFFFB3C7), Color(0xFFFFE27A), (f.ema * 2f).coerceIn(0f, 1f)), Color(0xFF8EE08A), ((f.ema - 0.5f) * 2f).coerceIn(0f, 1f))
                    }
                    drawRoundRect(col, tl + Offset(1.5f, 1.5f), Size(cell - 3f, cell - 3f), CornerRadius(6f))
                    val l = measurer.measure("${i * j}", ts.copy(fontSize = 10.sp))
                    drawText(l, topLeft = tl + Offset((cell - l.size.width) / 2, (cell - l.size.height) / 2))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsPanel(set: Settings, onSettings: ((Settings) -> Settings) -> Unit, onCheckUpdates: () -> Unit) {
    Card("יעד יומי (תרגילים)") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (g in listOf(5, 10, 15, 20)) Choice("$g", set.dailyGoal == g, Modifier.weight(1f)) { onSettings { it.copy(dailyGoal = g) } }
        }
    }
    Card("משחק ומשוב") {
        Toggle("טיימר במרוץ חדי הקרן (כבוי = מצב רגוע)", set.raceTimer) { v -> onSettings { it.copy(raceTimer = v) } }
        Toggle("צלילים", set.sound) { v -> onSettings { it.copy(sound = v) } }
        Toggle("מוזיקת רקע", set.music) { v -> onSettings { it.copy(music = v) } }
        Toggle("רטט קל", set.haptics) { v -> onSettings { it.copy(haptics = v) } }
    }
    Card("נושאים לחיזוק (יופיעו יותר)") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (c in Category.entries) Choice(c.title, c in set.focus, Modifier.weight(1f)) {
                onSettings { it.copy(focus = if (c in it.focus) it.focus - c else it.focus + c) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (sk in Skill.entries) {
                val on = sk in set.focusSkills
                Text(
                    sk.title, style = MaterialTheme.typography.bodySmall, color = if (on) Color.White else Magic.Ink,
                    modifier = Modifier.background(if (on) Magic.HotPink else Color(0xFFF6F2FC), RoundedCornerShape(50))
                        .clickable { onSettings { it.copy(focusSkills = if (sk in it.focusSkills) it.focusSkills - sk else it.focusSkills + sk) } }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
    PinCard(set.pin) { p -> onSettings { it.copy(pin = p) } }
    Card("עדכונים") {
        Text("גרסה ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge, color = Magic.InkSoft)
        MagicButton("בדוק עדכונים", Modifier.fillMaxWidth(), color = Magic.Purple, height = 56.dp, fontSize = 20, onClick = onCheckUpdates)
    }
    Card("פרטיות") {
        Text(
            "האפליקציה לא אוספת מידע, אין בה פרסומות, חשבונות או צ׳אט. כל ההתקדמות נשמרת רק בטלפון. האינטרנט משמש רק לבדיקת עדכונים.",
            style = MaterialTheme.typography.bodyMedium, color = Magic.InkSoft,
        )
    }
}

@Composable
private fun PinCard(pin: String?, onPin: (String?) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    Card("קוד הורים") {
        if (!editing) {
            Text(if (pin == null) "ללא קוד – הכניסה עם שאלת כפל קשה" else "יש קוד בן 4 ספרות", style = MaterialTheme.typography.bodyMedium, color = Magic.InkSoft)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice(if (pin == null) "הגדרת קוד" else "שינוי קוד", false, Modifier.weight(1f)) { editing = true; typed = "" }
                if (pin != null) Choice("הסרת קוד", false, Modifier.weight(1f)) { onPin(null) }
            }
        } else {
            BlankBox("•".repeat(typed.length), 30.sp)
            NumberPad(typed, { typed = it }, { if (typed.length == 4) { onPin(typed); editing = false } }, maxDigits = 4)
        }
    }
}

@Composable
private fun Choice(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Text(
        text, style = MaterialTheme.typography.titleMedium, color = if (on) Color.White else Magic.Ink, textAlign = TextAlign.Center,
        modifier = modifier.background(if (on) Magic.Purple else Color(0xFFF6F2FC), RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 10.dp),
    )
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Magic.Ink, modifier = Modifier.weight(1f))
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Magic.Purple))
    }
}

