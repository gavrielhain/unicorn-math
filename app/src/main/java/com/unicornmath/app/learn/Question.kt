package com.unicornmath.app.learn

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A piece of rich question text. Numbers and fractions are rendered specially (fractions stacked). */
@Serializable
sealed interface Seg {
    @Serializable @SerialName("t") data class T(val s: String) : Seg
    @Serializable @SerialName("n") data class N(val v: Int) : Seg
    @Serializable @SerialName("f") data class F(val f: Frac) : Seg
    @Serializable @SerialName("m") data class M(val whole: Int, val f: Frac) : Seg
    /** A stacked fraction template where a null part is shown as a blank box to fill in. */
    @Serializable @SerialName("q") data class Q(val n: Int?, val d: Int?) : Seg
    /** An operator or symbol such as ×, +, −, =, <, >, or a blank box "□". */
    @Serializable @SerialName("o") data class O(val s: String) : Seg
}

/** How the answer is given. */
@Serializable
enum class Input {
    /** Number pad. */
    NUMBER,
    /** Pick one of [Question.choices]. */
    CHOICE,
    /** Cut the cake into slices and color the right number of slices. */
    CAKE,
    /** Tap items of a group (e.g. cupcakes) to select the right number. */
    TAP_GROUP,
}

@Serializable
sealed interface Ans {
    @Serializable @SerialName("num") data class Num(val v: Int) : Ans
    @Serializable @SerialName("frac") data class Fr(val f: Frac) : Ans
    @Serializable @SerialName("mix") data class Mix(val whole: Int, val f: Frac) : Ans
    /** A comparison sign: "<", ">" or "=". */
    @Serializable @SerialName("cmp") data class Cmp(val sign: String) : Ans
    /** An expression such as "4 × 6". */
    @Serializable @SerialName("expr") data class Expr(val a: Int, val op: String, val b: Int) : Ans
}

/** Food drawn for fraction pictures. */
@Serializable enum class Food { CAKE, PIZZA, PIE }

/** Small things drawn in groups. */
@Serializable enum class Item { CUPCAKE, CANDY, COOKIE, STAR, BAG, BOX, CHOCOLATE, APPLE }

/** Cute animals drawn in arrays. */
@Serializable enum class Animal { BUNNY, CHICK, KITTEN, PENGUIN, BEAR, DUCKLING }

/** Pictures used for the question scene, hints and explanations. */
@Serializable
sealed interface Visual {
    /** A round food cut into [den] slices with [colored] slices colored (and [extra] in a second color). */
    @Serializable @SerialName("cake") data class Cake(val food: Food, val den: Int, val colored: Int, val extra: Int = 0, val label: List<Seg> = emptyList()) : Visual
    /** Several foods side by side, e.g. for comparing or for mixed numbers. */
    @Serializable @SerialName("cakes") data class Cakes(val items: List<Cake>, val between: String = "") : Visual
    /** [total] items arranged in [groups] groups; [picked] groups (or items when [pickItems]) highlighted. */
    @Serializable @SerialName("group") data class Group(val item: Item, val total: Int, val groups: Int = 1, val picked: Int = 0, val pickItems: Boolean = false) : Visual
    /** [rows] rows of [cols] animals; [skip] shows skip-count labels at the end of each row. */
    @Serializable @SerialName("array") data class Arr(val animal: Animal, val rows: Int, val cols: Int, val skip: Boolean = false, val showTotal: Boolean = false) : Visual
    /** Jumps of [step] on a number line, [jumps] times. */
    @Serializable @SerialName("line") data class Line(val step: Int, val jumps: Int, val showLabels: Boolean = true) : Visual
    /** Place-value blocks: hundreds squares, tens bars, ones cubes, repeated [times] rows. */
    @Serializable @SerialName("blocks") data class Blocks(val hundreds: Int, val tens: Int, val ones: Int, val times: Int = 1) : Visual
    /** A chocolate bar of [rows] x [cols] squares with [colored] squares colored. */
    @Serializable @SerialName("bar") data class Bar(val rows: Int, val cols: Int, val colored: Int) : Visual
}

/** One step of a friendly explanation. */
@Serializable
data class Step(val text: List<Seg>, val visual: Visual? = null)

@Serializable
data class Question(
    val skill: Skill,
    val level: Int,
    val prompt: List<Seg>,
    val input: Input,
    val answer: Ans,
    val choices: List<Ans> = emptyList(),
    /** Picture shown with the question. */
    val visual: Visual? = null,
    /** Visual hint that helps without giving the answer. */
    val hintText: List<Seg> = emptyList(),
    val hintVisual: Visual? = null,
    /** Step-by-step explanation shown after a mistake. */
    val explain: List<Step> = emptyList(),
    /** Identity used to avoid repeats and for spaced repetition (e.g. "mul:7x8"). */
    val key: String,
    /** For times-table facts: the two factors (smaller first), else 0. */
    val factA: Int = 0,
    val factB: Int = 0,
    /** For CAKE input: the food to cut. For TAP_GROUP: the item to tap. */
    val food: Food = Food.CAKE,
    val item: Item = Item.CUPCAKE,
    /** For TAP_GROUP: how many items are shown. */
    val groupTotal: Int = 0,
    /** Which story character asks (index into [Characters]). */
    val who: Int = 0,
    /** Text read aloud by the "הקראה" button. */
    val speech: String = "",
)

/** Checks an answer, accepting equivalent forms where that is mathematically right. */
fun Question.isCorrect(given: Ans): Boolean {
    val a = answer
    return when {
        a is Ans.Num && given is Ans.Num -> a.v == given.v
        a is Ans.Fr && given is Ans.Fr -> if (input == Input.CAKE) a.f.sameValue(given.f) else a.f == given.f
        a is Ans.Mix && given is Ans.Mix -> a.whole == given.whole && a.f == given.f
        a is Ans.Cmp && given is Ans.Cmp -> a.sign == given.sign
        a is Ans.Expr && given is Ans.Expr -> a == given
        else -> false
    }
}
