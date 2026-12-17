package com.unicornmath.app.game

import com.unicornmath.app.learn.Category
import com.unicornmath.app.learn.Question
import com.unicornmath.app.learn.Skill
import kotlinx.serialization.Serializable

@Serializable
data class UnicornProfile(
    val name: String = "",
    val body: Long = 0xFFFFFFFF,
    val mane: List<Long> = listOf(0xFFFF8FC7, 0xFFB79CFF, 0xFF8FD3FF),
    val horn: Long = 0xFFFFC83D,
    val hatched: Boolean = false,
)

/** What the adaptive engine knows about one skill. */
@Serializable
data class SkillStat(
    val level: Int = 1,
    val attempts: Int = 0,
    val correct: Int = 0,
    /** Correct answers in a row (without hints). */
    val streak: Int = 0,
    /** Wrong answers in a row. */
    val missStreak: Int = 0,
    /** Exponential moving average of correctness (0..1). */
    val ema: Float = 0.5f,
    /** Exponential moving average of the time for correct answers (ms). */
    val emaTimeMs: Float = 0f,
    /** Questions left that automatically show a visual hint (after struggling). */
    val hintCredits: Int = 0,
    val lastSeen: Long = 0,
) {
    val accuracy: Float get() = if (attempts == 0) 0f else correct.toFloat() / attempts
    val mastered: Boolean get() = level >= 4 && ema >= 0.8f && attempts >= 10
}

/** One times-table fact (e.g. 7 x 8) for the parents' grid. */
@Serializable
data class FactStat(val attempts: Int = 0, val correct: Int = 0, val ema: Float = 0.5f)

/** A question she got wrong, coming back later until she masters it (Leitner boxes). */
@Serializable
data class ReviewItem(val question: Question, val box: Int, val dueAt: Long, val dueAfterQ: Long)

@Serializable
data class DayStat(
    val date: String,
    val seconds: Int = 0,
    val solved: Int = 0,
    val correct: Int = 0,
    val fracSolved: Int = 0,
    val fracCorrect: Int = 0,
    val multSolved: Int = 0,
    val multCorrect: Int = 0,
    val stars: Int = 0,
)

@Serializable
data class Settings(
    val dailyGoal: Int = 10,
    val raceTimer: Boolean = false,
    val sound: Boolean = true,
    val music: Boolean = true,
    val haptics: Boolean = true,
    /** Topics the parents asked to focus on (empty = balanced). */
    val focus: Set<Category> = emptySet(),
    val focusSkills: Set<Skill> = emptySet(),
    /** Optional 4-digit parents' PIN. */
    val pin: String? = null,
    val lastUpdateCheck: Long = 0,
)

@Serializable
data class GameState(
    val profile: UnicornProfile = UnicornProfile(),
    val stars: Int = 0,
    val totalStars: Int = 0,
    val celebratedStage: Int = 0,
    val owned: Set<String> = emptySet(),
    /** Slot -> item id (hat, glasses, neck, saddle, wings). */
    val equipped: Map<String, String> = emptyMap(),
    val area: String = "MEADOW",
    val happiness: Int = 80,
    val lastFedAt: Long = 0,
    val lastPlayedAt: Long = 0,
    val skills: Map<Skill, SkillStat> = emptyMap(),
    val facts: Map<String, FactStat> = emptyMap(),
    val reviews: List<ReviewItem> = emptyList(),
    /** Island id -> correct answers there. */
    val islands: Map<Int, Int> = emptyMap(),
    val days: List<DayStat> = emptyList(),
    val streakDays: Int = 0,
    val lastGoalDate: String? = null,
    val giftClaimedDate: String? = null,
    val settings: Settings = Settings(),
    /** Total questions answered (drives in-session spaced repetition). */
    val questionCounter: Long = 0,
) {
    fun skill(s: Skill) = skills[s] ?: SkillStat()
    fun day(date: String) = days.lastOrNull { it.date == date } ?: DayStat(date)
}
