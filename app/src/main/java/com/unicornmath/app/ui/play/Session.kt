package com.unicornmath.app.ui.play

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.unicornmath.app.game.Dates
import com.unicornmath.app.game.GameState
import com.unicornmath.app.game.Learning
import com.unicornmath.app.game.Outcome
import com.unicornmath.app.game.Pick
import com.unicornmath.app.learn.Ans
import com.unicornmath.app.learn.Game
import com.unicornmath.app.learn.Generators
import com.unicornmath.app.learn.Island
import com.unicornmath.app.learn.Question
import com.unicornmath.app.learn.Skill
import com.unicornmath.app.learn.isCorrect
import com.unicornmath.app.ui.Sfx
import kotlin.random.Random

enum class Phase { ASK, RIGHT, WRONG, EXPLAIN, DONE }

/**
 * One round of a mini-game: picks adaptive questions, checks answers, records progress, and walks
 * through hint -> kind feedback -> explanation -> a similar question.
 */
class Session(
    val game: Game,
    val island: Island?,
    private val state: () -> GameState,
    private val edit: ((GameState) -> GameState) -> Unit,
    val rounds: Int = 8,
    private val rnd: Random = Random.Default,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    var pick by mutableStateOf<Pick?>(null); private set
    var index by mutableIntStateOf(0); private set
    var phase by mutableStateOf(Phase.ASK); private set
    var outcome by mutableStateOf<Outcome?>(null); private set
    var hintShown by mutableStateOf(false); private set
    var tried by mutableStateOf(setOf<Ans>()); private set
    var lastGiven by mutableStateOf<Ans?>(null); private set
    var stars by mutableIntStateOf(0); private set
    var correctCount by mutableIntStateOf(0); private set
    var explainStep by mutableIntStateOf(0)
    /** Changes for every new question, so input widgets reset. */
    var questionId by mutableIntStateOf(0); private set

    private var usedHint = false
    private var recorded = false
    private var startedAt = 0L
    private val recentKeys = ArrayDeque<String>()
    private var nextOverride: Question? = null
    private var lastWasReview = false

    val question: Question? get() = pick?.question

    private fun targets(): List<Skill> = island?.skills ?: Learning.freePlaySkills(state(), game)

    /** Starts the round; [first] forces the first question (used by previews and tests). */
    fun start(first: Question? = null) {
        index = 0; stars = 0; correctCount = 0
        nextOverride = first
        nextQuestion()
    }

    private fun nextQuestion() {
        val forced = nextOverride
        nextOverride = null
        val p = if (forced != null) Pick(forced, isReview = false, autoHint = false)
        else Learning.next(state(), game, targets(), recentKeys.toList(), lastWasReview, clock(), rnd)
        lastWasReview = p.isReview
        pick = p
        recentKeys.addLast(p.question.key)
        while (recentKeys.size > 10) recentKeys.removeFirst()
        phase = Phase.ASK
        outcome = null
        tried = emptySet()
        lastGiven = null
        recorded = false
        explainStep = 0
        usedHint = p.autoHint
        hintShown = p.autoHint
        startedAt = clock()
        questionId++
    }

    fun showHint() {
        if (hintShown) return
        hintShown = true
        usedHint = true
    }

    fun submit(given: Ans) {
        val p = pick ?: return
        if (phase != Phase.ASK) return
        val q = p.question
        val ok = q.isCorrect(given)
        lastGiven = given
        val elapsed = clock() - startedAt
        if (!recorded) {
            recorded = true
            record(p, ok, elapsed)
        }
        if (ok) {
            correctCount++
            phase = Phase.RIGHT
            Sfx.correct()
        } else {
            tried = tried + given
            phase = Phase.WRONG
            Sfx.wrong()
        }
    }

    private fun record(p: Pick, ok: Boolean, elapsed: Long) {
        val now = clock()
        val today = Dates.today(now)
        val s = state()
        val (_, out) = Learning.record(s, p.question, ok, elapsed, usedHint, p.isReview, island, now, today)
        outcome = out
        stars += out.starsEarned
        val secs = (elapsed / 1000).coerceIn(1, 60).toInt()
        edit { cur ->
            val (ns, _) = Learning.record(cur, p.question, ok, elapsed, usedHint, p.isReview, island, now, today)
            Learning.addSeconds(ns, today, secs)
        }
    }

    fun explain() {
        val q = question ?: return
        if (q.explain.isEmpty()) { trySimilar(); return }
        explainStep = 0
        phase = Phase.EXPLAIN
    }

    /** After an explanation: a similar (slightly easier) question. */
    fun trySimilar() {
        val q = question ?: return
        nextOverride = Generators.similar(q, rnd)
        advance()
    }

    /** Next question, or the end of the round. */
    fun advance() {
        index++
        if (index >= rounds) {
            phase = Phase.DONE
            Sfx.fanfare()
        } else nextQuestion()
    }
}
