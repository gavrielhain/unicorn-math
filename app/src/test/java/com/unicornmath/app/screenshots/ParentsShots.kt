package com.unicornmath.app.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.unicornmath.app.game.DayStat
import com.unicornmath.app.game.FactStat
import com.unicornmath.app.game.GameState
import com.unicornmath.app.game.SkillStat
import com.unicornmath.app.learn.Skill
import com.unicornmath.app.ui.ParentsGate
import com.unicornmath.app.ui.ParentsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class ParentsShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val today = "2026-12-17"
    private val s = GameState(
        streakDays = 4,
        days = (0..6).map { b ->
            val n = listOf(12, 8, 0, 15, 10, 6, 11)[b]
            DayStat(LocalDate.parse(today).minusDays((6 - b).toLong()).toString(), seconds = n * 55, solved = n, correct = n * 4 / 5, fracSolved = n / 2, fracCorrect = n / 3, multSolved = n - n / 2, multCorrect = n - n / 2)
        },
        skills = mapOf(
            Skill.MUL_TABLE_EASY to SkillStat(level = 4, attempts = 30, correct = 27, ema = 0.9f),
            Skill.MUL_TABLE_HARD to SkillStat(level = 2, attempts = 14, correct = 7, ema = 0.45f),
            Skill.FRAC_PART to SkillStat(level = 3, attempts = 20, correct = 17, ema = 0.85f),
            Skill.FRAC_EQUIV to SkillStat(level = 1, attempts = 8, correct = 3, ema = 0.4f),
        ),
        facts = buildMap { for (a in 1..10) for (b in a..10) if ((a * b) % 3 != 1) put("${a}x$b", FactStat(3, 2, ((a + b) % 10) / 10f)) },
    )

    @Test fun gate() = rule.shot("parents_gate", 300) { ParentsGate(null, {}, {}) }
    @Test fun summary() = rule.shot("parents_summary", 300) { ParentsScreen(s, {}, {}, {}, today, 0) }
    @Test fun topics() = rule.shot("parents_topics", 300) { ParentsScreen(s, {}, {}, {}, today, 1) }
    @Test fun grid() = rule.shot("parents_grid", 300) { ParentsScreen(s, {}, {}, {}, today, 2) }
    @Test fun settings() = rule.shot("parents_settings", 300) { ParentsScreen(s, {}, {}, {}, today, 3) }
}
