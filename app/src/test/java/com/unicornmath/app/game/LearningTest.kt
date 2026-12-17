package com.unicornmath.app.game

import com.unicornmath.app.learn.Game
import com.unicornmath.app.learn.Generators
import com.unicornmath.app.learn.Islands
import com.unicornmath.app.learn.Skill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LearningTest {
    private val rnd = Random(1)
    private val today = "2026-12-17"
    private var now = 1_000_000_000L

    private fun answer(s: GameState, skill: Skill, correct: Boolean, hint: Boolean = false, review: Boolean = false, timeMs: Long = 4000): Pair<GameState, Outcome> {
        val q = Generators.generate(skill, s.skill(skill).level, rnd)
        now += 10_000
        return Learning.record(s, q, correct, timeMs, hint, review, null, now, today)
    }

    @Test fun threeInARowLevelsUp() {
        var s = GameState()
        repeat(2) { s = answer(s, Skill.MUL_GROUPS, true).first }
        assertEquals(1, s.skill(Skill.MUL_GROUPS).level)
        val (s2, out) = answer(s, Skill.MUL_GROUPS, true)
        assertTrue(out.levelUp)
        assertEquals(2, s2.skill(Skill.MUL_GROUPS).level)
    }

    @Test fun hintedAnswersDoNotLevelUp() {
        var s = GameState()
        repeat(5) { s = answer(s, Skill.FRAC_PART, true, hint = true).first }
        assertEquals(1, s.skill(Skill.FRAC_PART).level)
    }

    @Test fun strugglingStepsBackAndTurnsOnHints() {
        var s = GameState(skills = mapOf(Skill.FRAC_EQUIV to SkillStat(level = 3)))
        s = answer(s, Skill.FRAC_EQUIV, false).first
        assertEquals(3, s.skill(Skill.FRAC_EQUIV).level)
        val (s2, out) = answer(s, Skill.FRAC_EQUIV, false)
        assertTrue(out.levelDown)
        assertEquals(2, s2.skill(Skill.FRAC_EQUIV).level)
        assertEquals(Learning.AUTO_HINTS, s2.skill(Skill.FRAC_EQUIV).hintCredits)
        val pick = Learning.next(s2, Game.BAKERY, listOf(Skill.FRAC_EQUIV), emptyList(), true, now, rnd)
        assertTrue(pick.autoHint)
    }

    @Test fun levelNeverLeavesRange() {
        var s = GameState()
        repeat(40) { s = answer(s, Skill.MUL_TABLE_EASY, true).first }
        assertEquals(Skill.MAX_LEVEL, s.skill(Skill.MUL_TABLE_EASY).level)
        repeat(40) { s = answer(s, Skill.MUL_TABLE_EASY, false).first }
        assertEquals(1, s.skill(Skill.MUL_TABLE_EASY).level)
    }

    @Test fun wrongQuestionsComeBackUntilMastered() {
        val q = Generators.generate(Skill.MUL_TABLE_HARD, 3, rnd)
        var s = GameState(questionCounter = 10)
        s = Learning.record(s, q, false, 3000, false, false, null, now, today).first
        assertEquals(1, s.reviews.size)
        // Not due right away...
        var pick = Learning.next(s, Game.RACE, listOf(Skill.MUL_TABLE_HARD), emptyList(), false, now, rnd)
        assertFalse(pick.isReview)
        // ...but after 3 more questions.
        s = s.copy(questionCounter = s.questionCounter + 3)
        pick = Learning.next(s, Game.RACE, listOf(Skill.MUL_TABLE_HARD), emptyList(), false, now, rnd)
        assertTrue(pick.isReview)
        assertEquals(q.key, pick.question.key)
        // Correct reviews push it further away (1, 3, 7 days) and finally remove it.
        var t = now
        for (box in 1..3) {
            s = Learning.record(s, pick.question, true, 2000, false, true, null, t, today).first
            val item = s.reviews.single()
            assertEquals(box, item.box)
            assertTrue(item.dueAt > t + Learning.DAY / 2)
            t = item.dueAt + 1
            s = s.copy(questionCounter = s.questionCounter + 5)
        }
        s = Learning.record(s, pick.question, true, 2000, false, true, null, t, today).first
        assertTrue(s.reviews.isEmpty())
    }

    @Test fun reviewOfOlderSkillsIsMixedIn() {
        var s = GameState(skills = mapOf(Skill.FRAC_PART to SkillStat(attempts = 10, level = 4)))
        val skills = mutableSetOf<Skill>()
        repeat(40) {
            val p = Learning.next(s, Game.BAKERY, listOf(Skill.FRAC_EQUIV), emptyList(), false, now, rnd)
            skills += p.question.skill
            s = s.copy(questionCounter = s.questionCounter + 1)
        }
        assertTrue(Skill.FRAC_PART in skills)
        assertTrue(Skill.FRAC_EQUIV in skills)
    }

    @Test fun focusGetsMoreQuestions() {
        val targets = listOf(Skill.FRAC_PART, Skill.FRAC_COMPARE_DEN)
        val s = GameState(settings = Settings(focusSkills = setOf(Skill.FRAC_COMPARE_DEN)), questionCounter = 0)
        var focus = 0
        repeat(300) { i ->
            val p = Learning.next(s.copy(questionCounter = (i * 4).toLong()), Game.BAKERY, targets, emptyList(), false, now, rnd)
            if (p.question.skill == Skill.FRAC_COMPARE_DEN) focus++
        }
        assertTrue("focus picked $focus/300", focus > 180)
    }

    @Test fun dailyGoalAndStreak() {
        var s = GameState(settings = Settings(dailyGoal = 3), lastGoalDate = "2026-12-16", streakDays = 4)
        var reached = false
        repeat(3) { val (ns, o) = answer(s, Skill.MUL_GROUPS, true); s = ns; reached = reached || o.goalReachedNow }
        assertTrue(reached)
        assertEquals(5, s.streakDays)
        assertEquals(today, s.lastGoalDate)
        assertEquals(3, s.day(today).solved)
        // A missed day resets the streak to 1.
        var s2 = GameState(settings = Settings(dailyGoal = 1), lastGoalDate = "2026-12-10", streakDays = 9)
        s2 = answer(s2, Skill.MUL_GROUPS, false).first
        assertEquals(1, s2.streakDays)
    }

    @Test fun islandsUnlockAfterTwoStars() {
        val isl = Islands.all[0]
        var s = GameState()
        assertTrue(Learning.islandUnlocked(s, 0))
        assertFalse(Learning.islandUnlocked(s, 1))
        repeat(Islands.starThresholds[1]) {
            val q = Generators.generate(Skill.MUL_GROUPS, 1, rnd)
            s = Learning.record(s, q, true, 3000, false, false, isl, now, today).first
        }
        assertTrue(Learning.islandUnlocked(s, 1))
        assertTrue(Skill.FRAC_PART in Learning.unlockedSkills(s))
    }

    @Test fun starsAndGrowth() {
        val (_, good) = answer(GameState(), Skill.MUL_GROUPS, true)
        assertEquals(2, good.starsEarned)
        val (_, bad) = answer(GameState(), Skill.MUL_GROUPS, false)
        assertEquals(0, bad.starsEarned)
        assertEquals(0, Learning.stageFor(0))
        assertEquals(1, Learning.stageFor(120))
        assertEquals(3, Learning.stageFor(5000))
    }

    @Test fun timesTableGridIsTracked() {
        var s = GameState()
        repeat(10) { s = answer(s, Skill.MUL_TABLE_HARD, true).first }
        assertTrue(s.facts.isNotEmpty())
        assertTrue(s.facts.keys.all { k -> k.split("x").let { it[0].toInt() <= it[1].toInt() } })
    }
}
