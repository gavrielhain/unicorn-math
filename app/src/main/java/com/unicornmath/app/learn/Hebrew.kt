package com.unicornmath.app.learn

/** Hebrew wording helpers (for text-to-speech and messages). */
object Hebrew {
    private val fem = arrayOf("", "אחת", "שתי", "שלוש", "ארבע", "חמש", "שש", "שבע", "שמונה", "תשע", "עשר", "אחת עשרה", "שתים עשרה")
    private val masc = arrayOf("", "אחד", "שני", "שלושה", "ארבעה", "חמישה", "שישה", "שבעה", "שמונה", "תשעה", "עשרה", "אחד עשר", "שנים עשר")
    private val singular = mapOf(2 to "חצי", 3 to "שליש", 4 to "רבע", 5 to "חמישית", 6 to "שישית", 7 to "שביעית", 8 to "שמינית", 9 to "תשיעית", 10 to "עשירית")
    private val plural = mapOf(2 to "חצאים", 3 to "שלישים", 4 to "רבעים", 5 to "חמישיות", 6 to "שישיות", 7 to "שביעיות", 8 to "שמיניות", 9 to "תשיעיות", 10 to "עשיריות")

    /** "שלוש שמיניות", "רבע", "שני חצאים", or "5 חלקים מתוך 12". */
    fun fraction(f: Frac): String {
        val n = f.n
        val d = f.d
        if (n == 0) return "אפס"
        val one = singular[d]
        val many = plural[d]
        if (one == null || many == null || n > 12) return "$n חלקים מתוך $d"
        if (n == 1) return one
        val masculine = d <= 4
        return (if (masculine) masc[n] else fem[n]) + " " + many
    }

    fun mixed(whole: Int, f: Frac): String = if (f.n == 0) "$whole" else "$whole ו${fraction(f)}"

    fun op(s: String): String = when (s) {
        "×" -> "כפול"; "+" -> "ועוד"; "−", "-" -> "פחות"; "=" -> "שווה"
        "<" -> "קטן מ"; ">" -> "גדול מ"; "□", "?" -> "כמה"; else -> s
    }

    fun speak(segs: List<Seg>): String = segs.joinToString(" ") {
        when (it) {
            is Seg.T -> it.s
            is Seg.N -> it.v.toString()
            is Seg.F -> fraction(it.f)
            is Seg.M -> mixed(it.whole, it.f)
            is Seg.O -> op(it.s)
            is Seg.Q -> when {
                it.n == null && it.d != null -> "כמה ${plural[it.d] ?: "חלקים מתוך ${it.d}"}"
                it.n != null && it.d != null -> fraction(Frac(it.n, it.d))
                else -> "${it.n ?: "כמה"} חלקים מתוך כמה"
            }
        }
    }.replace("  ", " ")

    fun answer(a: Ans): String = when (a) {
        is Ans.Num -> a.v.toString()
        is Ans.Fr -> fraction(a.f)
        is Ans.Mix -> mixed(a.whole, a.f)
        is Ans.Cmp -> op(a.sign)
        is Ans.Expr -> "${a.a} ${op(a.op)} ${a.b}"
    }
}

/** Story characters who ask the questions (drawn in code in the bakery and candy shop). */
object Characters {
    val names = listOf("הפיה", "הדובון", "החתלתולה", "הדרקונית", "הארנבונת")

    /** Only the teddy bear is masculine; used to pick the right verb form. */
    fun isMale(i: Int) = i == 1
    fun ate(i: Int) = if (isMale(i)) "אכל" else "אכלה"
}

/** Builds rich text: String -> text, Int -> number, Frac -> stacked fraction, Seg -> itself. */
fun segs(vararg parts: Any): List<Seg> = parts.map {
    when (it) {
        is Seg -> it
        is String -> Seg.T(it)
        is Int -> Seg.N(it)
        is Frac -> Seg.F(it)
        else -> Seg.T(it.toString())
    }
}

fun op(s: String) = Seg.O(s)
val BLANK = Seg.O("□")
