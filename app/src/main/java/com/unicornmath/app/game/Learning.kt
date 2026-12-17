package com.unicornmath.app.game

import com.unicornmath.app.learn.Ans
import com.unicornmath.app.learn.Category
import com.unicornmath.app.learn.Game
import com.unicornmath.app.learn.Generators
import com.unicornmath.app.learn.Island
import com.unicornmath.app.learn.Islands
import com.unicornmath.app.learn.Question
import com.unicornmath.app.learn.Skill
import kotlin.random.Random

/** Result of answering one question, for celebrations and feedback. */
data class Outcome(
    val correct: Boolean,
    val starsEarned: Int,
    val levelUp: Boolean = false,
    val levelDown: Boolean = false,
    val islandStarsBefore: Int = 0,
    val islandStarsAfter: Int = 0,
    val goalReachedNow: Boolean = false,
)

/** A chosen next question. */
data class Pick(val question: Question, val isReview: Boolean, val autoHint: Boolean)

/**
 * The adaptive learning engine (pure functions over [GameState]):
 * - per-skill level 1..5: 3 correct in a row (without hints, not too slow) -> level up;
 *   2 wrong in a row -> level down and automatic visual hints for the next questions;
 * - spaced repetition of wrong questions (Leitner boxes: again in ~3 questions, then 1, 3, 7 days);
 * - mixing in review of older skills (every 4th question);
 * - parents' focus topics get more weight.
 */
object Learning {
    const val UP_STREAK = 3
    const val DOWN_STREAK = 2
    const val AUTO_HINTS = 3
    private val reviewIntervals = longArrayOf(0L, DAY, 3 * DAY, 7 * DAY)
    const val DAY = 24L * 60 * 60 * 1000
    val stageThresholds = intArrayOf(0, 120, 400, 900)

    fun stageFor(totalStars: Int): Int = stageThresholds.indexOfLast { totalStars >= it }.coerceAtLeast(0)

    /** "Too slow" threshold for levelling up, by level (ms). */
    private fun slowMs(level: Int) = 9000f + level * 3000f

    fun islandUnlocked(s: GameState, id: Int): Boolean =
        id == 0 || Islands.stars(s.islands[id - 1] ?: 0) >= 2

    fun unlockedSkills(s: GameState): Set<Skill> {
        val out = mutableSetOf<Skill>()
        for (isl in Islands.all) if (islandUnlocked(s, isl.id)) out += isl.skills
        return out
    }

    /** Skills practiced in free play of a game: the unlocked ones (at least the game's first). */
    fun freePlaySkills(s: GameState, game: Game): List<Skill> {
        val unlocked = unlockedSkills(s)
        val list = Skill.forGame(game).filter { it in unlocked }
        return list.ifEmpty { listOf(Skill.forGame(game).first()) }
    }

    fun next(s: GameState, game: Game, targets: List<Skill>, recentKeys: List<String>, lastWasReview: Boolean, now: Long, rnd: Random): Pick {
        val counter = s.questionCounter
        // 1) A due review of something she got wrong.
        if (!lastWasReview) {
            val due = s.reviews
                .filter { it.question.skill.game == game && counter >= it.dueAfterQ && now >= it.dueAt && it.question.key !in recentKeys.takeLast(3) }
                .minByOrNull { it.dueAt }
            if (due != null) return Pick(due.question, isReview = true, autoHint = false)
        }
        // 2) Every 4th question: review an older skill of this game.
        val older = Skill.forGame(game).filter { it !in targets && s.skill(it).attempts > 0 }
        val skill = if (counter % 4 == 3L && older.isNotEmpty()) older.random(rnd) else weightedPick(s, targets, rnd)
        val stat = s.skill(skill)
        var q = Generators.generate(skill, stat.level, rnd)
        var tries = 0
        while (q.key in recentKeys.takeLast(6) && tries++ < 8) q = Generators.generate(skill, stat.level, rnd)
        return Pick(q, isReview = false, autoHint = stat.hintCredits > 0)
    }

    private fun weightedPick(s: GameState, targets: List<Skill>, rnd: Random): Skill {
        if (targets.size == 1) return targets[0]
        val weights = targets.map { sk ->
            val st = s.skill(sk)
            var w = 1f + (1f - st.ema) * 2f
            if (st.attempts == 0) w += 1f
            if (sk in s.settings.focusSkills || sk.category in s.settings.focus) w *= 3f
            w
        }
        var r = rnd.nextFloat() * weights.sum()
        for (i in targets.indices) {
            r -= weights[i]
            if (r <= 0f) return targets[i]
        }
        return targets.last()
    }

    /** Applies an answer to the state. [island] is the island being played, or null in free play. */
    fun record(
        s: GameState, q: Question, correct: Boolean, timeMs: Long, usedHint: Boolean,
        isReview: Boolean, island: Island?, now: Long, today: String,
    ): Pair<GameState, Outcome> {
        val st = s.skill(q.skill)
        var level = st.level
        var streak = st.streak
        var miss = st.missStreak
        var hintCredits = (st.hintCredits - 1).coerceAtLeast(0)
        var up = false
        var down = false
        val ema = st.ema * 0.8f + (if (correct) 1f else 0f) * 0.2f
        val emaTime = if (!correct) st.emaTimeMs else if (st.emaTimeMs == 0f) timeMs.toFloat() else st.emaTimeMs * 0.7f + timeMs * 0.3f
        if (isReview) {
            // Reviews only affect the review schedule and statistics, not the level.
        } else if (correct) {
            miss = 0
            if (!usedHint) streak++ else streak = 0
            if (streak >= UP_STREAK && level < Skill.MAX_LEVEL && (emaTime < slowMs(level) || level < 3)) {
                level++; streak = 0; up = true; hintCredits = 0
            }
        } else {
            streak = 0
            miss++
            if (miss >= DOWN_STREAK) {
                if (level > 1) { level--; down = true }
                miss = 0
                hintCredits = AUTO_HINTS
            }
        }
        val newStat = st.copy(
            level = level, attempts = st.attempts + 1, correct = st.correct + if (correct) 1 else 0,
            streak = streak, missStreak = miss, ema = ema, emaTimeMs = emaTime, hintCredits = hintCredits, lastSeen = now,
        )

        // Times-table grid.
        var facts = s.facts
        if (q.factA > 0) {
            val k = "${q.factA}x${q.factB}"
            val f = facts[k] ?: FactStat()
            facts = facts + (k to FactStat(f.attempts + 1, f.correct + if (correct) 1 else 0, f.ema * 0.6f + (if (correct) 0.4f else 0f)))
        }

        val reviews = updateReviews(s.reviews, q, correct, isReview, s.questionCounter, now)

        // Stars: 1 per correct answer, +1 at higher levels, +1 without a hint.
        val stars = if (!correct) 0 else 1 + (if (q.level >= 3) 1 else 0) + (if (!usedHint) 1 else 0)

        // Island progress.
        var islands = s.islands
        val before = island?.let { Islands.stars(islands[it.id] ?: 0) } ?: 0
        if (island != null && correct) islands = islands + (island.id to (islands[island.id] ?: 0) + 1)
        val after = island?.let { Islands.stars(islands[it.id] ?: 0) } ?: 0

        // Daily statistics, goal and streak.
        val d = s.day(today)
        val frac = q.skill.category == Category.FRAC
        val c = if (correct) 1 else 0
        val nd = d.copy(
            solved = d.solved + 1, correct = d.correct + c,
            fracSolved = d.fracSolved + if (frac) 1 else 0, fracCorrect = d.fracCorrect + if (frac) c else 0,
            multSolved = d.multSolved + if (!frac) 1 else 0, multCorrect = d.multCorrect + if (!frac) c else 0,
            stars = d.stars + stars,
        )
        val days = (s.days.filter { it.date != today } + nd).takeLast(120)
        var streakDays = s.streakDays
        var lastGoal = s.lastGoalDate
        var goalNow = false
        if (nd.solved >= s.settings.dailyGoal && lastGoal != today) {
            streakDays = if (lastGoal == Dates.yesterday(today)) streakDays + 1 else 1
            lastGoal = today
            goalNow = true
        }

        val ns = s.copy(
            skills = s.skills + (q.skill to newStat), facts = facts, reviews = reviews, islands = islands,
            days = days, streakDays = streakDays, lastGoalDate = lastGoal,
            stars = s.stars + stars, totalStars = s.totalStars + stars,
            questionCounter = s.questionCounter + 1, lastPlayedAt = now,
        )
        return ns to Outcome(correct, stars, up, down, before, after, goalNow)
    }

    /** Adds practice time to today's statistics. */
    fun addSeconds(s: GameState, today: String, secs: Int): GameState {
        val d = s.day(today)
        return s.copy(days = (s.days.filter { it.date != today } + d.copy(seconds = d.seconds + secs)).takeLast(120))
    }

    fun updateReviews(list: List<ReviewItem>, q: Question, correct: Boolean, isReview: Boolean, counter: Long, now: Long): List<ReviewItem> {
        val existing = list.firstOrNull { it.question.key == q.key }
        val rest = list.filter { it.question.key != q.key }
        return when {
            !correct -> (rest + ReviewItem(q, 0, now, counter + 3)).takeLast(60)
            existing != null -> {
                val box = existing.box + 1
                if (box >= reviewIntervals.size) rest
                else rest + existing.copy(box = box, dueAt = now + reviewIntervals[box], dueAfterQ = counter + 1)
            }
            else -> list
        }
    }
}

/** Calendar dates as "yyyy-MM-dd" strings (local time). */
object Dates {
    fun today(now: Long = System.currentTimeMillis()): String = java.time.Instant.ofEpochMilli(now)
        .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()

    fun yesterday(date: String): String = java.time.LocalDate.parse(date).minusDays(1).toString()

    fun daysBetween(a: String, b: String): Long = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(a), java.time.LocalDate.parse(b))
}

/** Answer helpers shared by the UI. */
fun Ans.sameAs(o: Ans) = this == o
