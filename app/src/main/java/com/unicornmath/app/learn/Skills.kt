package com.unicornmath.app.learn

enum class Category(val title: String) { MULT("כפל"), FRAC("שברים") }

/** The four mini-games. */
enum class Game(val title: String) {
    BAKERY("המאפייה הקסומה"),
    ZOO("גן החיות של הכפל"),
    RACE("מרוץ חדי הקרן"),
    CANDY("חנות הממתקים"),
}

/** A specific thing to learn. Order roughly follows the 4th-grade curriculum. */
enum class Skill(val category: Category, val game: Game, val title: String) {
    MUL_GROUPS(Category.MULT, Game.ZOO, "משמעות הכפל: קבוצות ומערכים"),
    MUL_TABLE_EASY(Category.MULT, Game.RACE, "לוח הכפל: 1, 2, 5, 10"),
    MUL_TABLE_MID(Category.MULT, Game.RACE, "לוח הכפל: 3, 4"),
    MUL_TABLE_HARD(Category.MULT, Game.RACE, "לוח הכפל: 6, 7, 8, 9"),
    MUL_COMMUTE(Category.MULT, Game.ZOO, "חוק החילוף בכפל"),
    MUL_10_100(Category.MULT, Game.ZOO, "כפל ב-10 וב-100"),
    MUL_2DIGIT(Category.MULT, Game.ZOO, "דו-ספרתי כפול חד-ספרתי"),
    MUL_WORD(Category.MULT, Game.CANDY, "בעיות מילוליות בכפל"),
    FRAC_PART(Category.FRAC, Game.BAKERY, "שבר כחלק משלם, מונה ומכנה"),
    FRAC_COMPARE_DEN(Category.FRAC, Game.BAKERY, "השוואת שברים: מכנה שווה"),
    FRAC_COMPARE_NUM(Category.FRAC, Game.BAKERY, "השוואת שברים: מונה שווה"),
    FRAC_EQUIV(Category.FRAC, Game.BAKERY, "שברים שווים"),
    FRAC_OF_GROUP(Category.FRAC, Game.BAKERY, "שבר מכמות"),
    FRAC_MIXED(Category.FRAC, Game.BAKERY, "מספרים מעורבים"),
    FRAC_ADD_SUB(Category.FRAC, Game.BAKERY, "חיבור וחיסור שברים"),
    FRAC_WORD(Category.FRAC, Game.CANDY, "בעיות מילוליות בשברים");

    companion object {
        const val MAX_LEVEL = 5
        fun forGame(g: Game) = entries.filter { it.game == g }
    }
}

/** An island on the magic map: a stage of learning, from easy to harder. */
data class Island(val id: Int, val title: String, val game: Game, val skills: List<Skill>, val emoji: String)

object Islands {
    val all = listOf(
        Island(0, "אי הקבוצות", Game.ZOO, listOf(Skill.MUL_GROUPS), "🐰"),
        Island(1, "אי החצאים והרבעים", Game.BAKERY, listOf(Skill.FRAC_PART), "🎂"),
        Island(2, "מרוץ ה-2, 5 ו-10", Game.RACE, listOf(Skill.MUL_TABLE_EASY), "🌈"),
        Island(3, "מגדל ההשוואות", Game.BAKERY, listOf(Skill.FRAC_COMPARE_DEN), "⚖️"),
        Island(4, "מרוץ ה-3 וה-4", Game.RACE, listOf(Skill.MUL_TABLE_MID), "⭐"),
        Island(5, "אי ההחלפות", Game.ZOO, listOf(Skill.MUL_COMMUTE, Skill.MUL_10_100), "🔄"),
        Island(6, "חלק מקבוצה", Game.BAKERY, listOf(Skill.FRAC_OF_GROUP), "🧁"),
        Island(7, "חנות הממתקים", Game.CANDY, listOf(Skill.MUL_WORD), "🍬"),
        Island(8, "מרוץ הגדולים: 6 עד 9", Game.RACE, listOf(Skill.MUL_TABLE_HARD), "🦄"),
        Island(9, "אי השברים השווים", Game.BAKERY, listOf(Skill.FRAC_EQUIV), "🍰"),
        Island(10, "חלקים קטנים וגדולים", Game.BAKERY, listOf(Skill.FRAC_COMPARE_NUM), "🍕"),
        Island(11, "הר הכפל הגדול", Game.ZOO, listOf(Skill.MUL_2DIGIT), "⛰️"),
        Island(12, "סיפורי שברים מתוקים", Game.CANDY, listOf(Skill.FRAC_WORD), "🍫"),
        Island(13, "עוגות שלמות ועוד", Game.BAKERY, listOf(Skill.FRAC_MIXED), "🥧"),
        Island(14, "אי החיבור והחיסור", Game.BAKERY, listOf(Skill.FRAC_ADD_SUB), "➕"),
        Island(15, "ארמון האלופות", Game.BAKERY, Skill.entries.filter { it.category == Category.FRAC }, "👑"),
        Island(16, "ארמון הכפל המלכותי", Game.RACE, listOf(Skill.MUL_TABLE_EASY, Skill.MUL_TABLE_MID, Skill.MUL_TABLE_HARD), "🏰"),
    )

    /** Correct answers needed on an island for 1, 2 and 3 stars. Two stars unlock the next island. */
    val starThresholds = intArrayOf(5, 12, 24)

    fun stars(correct: Int): Int = starThresholds.count { correct >= it }
}
