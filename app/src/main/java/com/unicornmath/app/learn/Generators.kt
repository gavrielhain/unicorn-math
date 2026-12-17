package com.unicornmath.app.learn

import kotlin.random.Random

/**
 * Question generators for every skill and level (1 = easiest .. 5). Every question carries its
 * correct answer, a visual hint that does not reveal the answer, and a step-by-step explanation.
 */
object Generators {

    fun generate(skill: Skill, level: Int, rnd: Random = Random.Default): Question {
        val l = level.coerceIn(1, Skill.MAX_LEVEL)
        val q = when (skill) {
            Skill.MUL_GROUPS -> mulGroups(l, rnd)
            Skill.MUL_TABLE_EASY, Skill.MUL_TABLE_MID, Skill.MUL_TABLE_HARD -> mulTable(skill, l, rnd)
            Skill.MUL_COMMUTE -> mulCommute(l, rnd)
            Skill.MUL_10_100 -> mul10(l, rnd)
            Skill.MUL_2DIGIT -> mul2digit(l, rnd)
            Skill.MUL_WORD -> mulWord(l, rnd)
            Skill.FRAC_PART -> fracPart(l, rnd)
            Skill.FRAC_COMPARE_DEN -> fracCompareDen(l, rnd)
            Skill.FRAC_COMPARE_NUM -> fracCompareNum(l, rnd)
            Skill.FRAC_EQUIV -> fracEquiv(l, rnd)
            Skill.FRAC_OF_GROUP -> fracOfGroup(l, rnd)
            Skill.FRAC_MIXED -> fracMixed(l, rnd)
            Skill.FRAC_ADD_SUB -> fracAddSub(l, rnd)
            Skill.FRAC_WORD -> fracWord(l, rnd)
        }
        return q.copy(speech = Hebrew.speak(q.prompt))
    }

    /** A fresh question of the same kind, a little easier, to try again after an explanation. */
    fun similar(q: Question, rnd: Random = Random.Default): Question {
        var next = generate(q.skill, (q.level - 1).coerceAtLeast(1), rnd)
        repeat(6) { if (next.key == q.key) next = generate(q.skill, (q.level - 1).coerceAtLeast(1), rnd) }
        return next
    }

    // ---------------------------------------------------------------- helpers

    private fun IntRange.pick(rnd: Random) = random(rnd)

    /** [count] distinct positive number choices including [answer], from plausible mistakes first. */
    fun numChoices(answer: Int, rnd: Random, candidates: List<Int>, count: Int = 3): List<Ans> {
        val set = linkedSetOf(answer)
        for (c in candidates.shuffled(rnd)) {
            if (set.size >= count) break
            if (c > 0 && c != answer) set += c
        }
        var k = 1
        while (set.size < count) {
            val c = answer + if (rnd.nextBoolean()) k else -k
            if (c > 0) set += c
            k++
        }
        return set.toList().shuffled(rnd).map { Ans.Num(it) }
    }

    private fun fracChoices(answer: Frac, rnd: Random, candidates: List<Frac>, count: Int = 3): List<Ans> {
        val list = mutableListOf(answer)
        for (c in candidates.shuffled(rnd)) {
            if (list.size >= count) break
            if (c.n >= 0 && c.d > 0 && list.none { it == c || it.sameValue(c) }) list += c
        }
        var k = 1
        while (list.size < count) {
            val c = Frac(answer.n, answer.d + k)
            if (list.none { it.sameValue(c) }) list += c
            k++
        }
        return list.shuffled(rnd).map { Ans.Fr(it) }
    }

    private val animalWords = mapOf(
        Animal.BUNNY to Triple("משפחות", "משפחה", "ארנבים"),
        Animal.CHICK to Triple("קנים", "קן", "אפרוחים"),
        Animal.KITTEN to Triple("סלים", "סל", "חתלתולים"),
        Animal.PENGUIN to Triple("קבוצות", "קבוצה", "פינגווינים"),
        Animal.BEAR to Triple("מערות", "מערה", "דובונים"),
        Animal.DUCKLING to Triple("שורות", "שורה", "ברווזונים"),
    )

    private val foodWord = mapOf(Food.CAKE to "העוגה", Food.PIZZA to "הפיצה", Food.PIE to "הפאי")
    private val foodPlural = mapOf(Food.CAKE to "עוגות", Food.PIZZA to "פיצות", Food.PIE to "פאי")

    private fun itemWords(item: Item): String = when (item) {
        Item.CUPCAKE -> "הקאפקייקס"; Item.CANDY -> "הסוכריות"; Item.COOKIE -> "העוגיות"
        Item.STAR -> "הכוכבים"; Item.APPLE -> "התפוחים"; Item.BAG -> "השקיות"
        Item.BOX -> "הקופסאות"; Item.CHOCOLATE -> "קוביות השוקולד"
    }

    // ---------------------------------------------------------------- multiplication

    private fun mulGroups(level: Int, rnd: Random): Question {
        val range = when (level) { 1 -> 2..3; 2 -> 2..4; 3 -> 2..5; 4 -> 2..6; else -> 3..7 }
        val rows = range.pick(rnd)
        val cols = range.pick(rnd)
        val total = rows * cols
        val animal = Animal.entries.random(rnd)
        val (groupPl, groupSg, animalPl) = animalWords.getValue(animal)
        val arr = Visual.Arr(animal, rows, cols)
        val explain = listOf(
            Step(segs("יש ", rows, " $groupPl – אלה ", rows, " קבוצות שוות."), arr),
            Step(segs("בכל $groupSg יש ", cols, " $animalPl. סופרים בקפיצות של ", cols, ":"), arr.copy(skip = true)),
            Step(segs(rows, " קבוצות של ", cols, " זה ", rows, op("×"), cols, op("="), total, " 🦄"), arr.copy(skip = true, showTotal = true)),
        )
        val hint = segs("כל $groupSg היא קבוצה. הקישי על השורות וספרי בקפיצות של ", cols, "!")
        val variant = if (level == 1) rnd.nextInt(2) else rnd.nextInt(3)
        return when (variant) {
            1 -> Question(
                Skill.MUL_GROUPS, level, segs("איזה תרגיל מתאים לתמונה? ", rows, " $groupPl, ובכל $groupSg ", cols, " $animalPl."),
                Input.CHOICE, Ans.Expr(rows, "×", cols),
                choices = listOf(Ans.Expr(rows, "×", cols), Ans.Expr(rows, "+", cols), Ans.Expr(rows, "×", if (cols == rows) cols + 1 else rows)).distinct().shuffled(rnd),
                visual = arr, hintText = hint, hintVisual = arr, explain = explain, key = "grp-expr:${rows}x$cols",
            )
            else -> Question(
                Skill.MUL_GROUPS, level,
                if (variant == 0) segs(rows, " $groupPl, ובכל $groupSg ", cols, " $animalPl. כמה $animalPl יש בסך הכול?")
                else segs("בגן החיות יש ", rows, " $groupPl של ", cols, " $animalPl. כמה $animalPl יש?"),
                if (level <= 2) Input.CHOICE else Input.NUMBER, Ans.Num(total),
                choices = if (level <= 2) numChoices(total, rnd, listOf(rows + cols, total + cols, total - cols, total + rows)) else emptyList(),
                visual = arr, hintText = hint, hintVisual = arr, explain = explain, key = "grp:${rows}x$cols",
            )
        }
    }

    /** The two factors of a times-table fact for the skill and level; the first is the "table". */
    fun tableFact(skill: Skill, level: Int, rnd: Random): Pair<Int, Int> {
        val (tables, others) = when (skill) {
            Skill.MUL_TABLE_EASY -> when (level) {
                1 -> listOf(2, 5, 10) to 1..5
                2 -> listOf(2, 5, 10) to 1..10
                else -> listOf(1, 2, 5, 10, 2, 5) to 1..10
            }
            Skill.MUL_TABLE_MID -> when (level) {
                1 -> listOf(3, 4) to 1..5
                2 -> listOf(3, 4) to 1..10
                else -> listOf(3, 4) to 2..10
            }
            else -> when (level) {
                1 -> listOf(6, 9) to 1..5
                2 -> listOf(6, 7, 8, 9) to 1..6
                3 -> listOf(6, 7, 8, 9) to 1..10
                4 -> listOf(6, 7, 8, 9) to 4..10
                else -> listOf(6, 7, 8, 9) to 6..9
            }
        }
        return tables.random(rnd) to others.pick(rnd)
    }

    private fun trick(t: Int, k: Int): List<Seg> = when (t) {
        1 -> segs("כל מספר כפול 1 שווה לעצמו: ", k, op("×"), 1, op("="), k)
        2 -> segs("כפול 2 זה פעמיים אותו מספר: ", k, op("+"), k, op("="), 2 * k)
        3 -> segs("כפול 3 זה שלוש פעמים: ", k, op("+"), k, op("+"), k, op("="), 3 * k)
        4 -> segs("כפול 4 זה כפול 2 ועוד פעם כפול 2: ", 2 * k, op("+"), 2 * k, op("="), 4 * k)
        5 -> segs("כפול 5 זה חצי מכפול 10: ", k, op("×"), 10, op("="), 10 * k, ", והחצי שלו ", 5 * k)
        6 -> segs("כפול 6 זה כפול 5 ועוד פעם אחת: ", 5 * k, op("+"), k, op("="), 6 * k)
        7 -> segs("כפול 7 זה כפול 5 ועוד כפול 2: ", 5 * k, op("+"), 2 * k, op("="), 7 * k)
        8 -> segs("כפול 8 זה כפול 4 פעמיים: ", 4 * k, op("+"), 4 * k, op("="), 8 * k)
        9 -> segs("כפול 9 זה כפול 10 פחות פעם אחת: ", 10 * k, op("−"), k, op("="), 9 * k)
        else -> segs("כפול 10 – מוסיפים 0 בסוף: ", k, op("×"), 10, op("="), 10 * k)
    }

    private fun trickHint(t: Int): List<Seg> = when (t) {
        1 -> segs("רמז: כל מספר כפול 1 שווה לעצמו.")
        2 -> segs("רמז: כפול 2 זה פעמיים אותו מספר.")
        3 -> segs("רמז: כפול 3 זה כפול 2 ועוד פעם אחת.")
        4 -> segs("רמז: כפול 4 זה כפול 2, ואז עוד פעם כפול 2.")
        5 -> segs("רמז: כפול 5 זה חצי מכפול 10.")
        6 -> segs("רמז: כפול 6 זה כפול 5 ועוד פעם אחת.")
        7 -> segs("רמז: כפול 7 זה כפול 5 ועוד כפול 2.")
        8 -> segs("רמז: כפול 8 זה כפול 4, פעמיים.")
        9 -> segs("רמז: כפול 9 זה כפול 10 פחות פעם אחת.")
        else -> segs("רמז: כפול 10 – מוסיפים אפס בסוף.")
    }

    private fun mulTable(skill: Skill, level: Int, rnd: Random): Question {
        val (t, k) = tableFact(skill, level, rnd)
        val (a, b) = if (rnd.nextBoolean()) t to k else k to t
        val ans = a * b
        val wrong = listOf(ans + t, ans - t, ans + k, ans - k, a + b, ans + 1, ans - 1, ans + 10, ans - 10, (ans % 10) * 10 + ans / 10)
        val line = Visual.Line(t, k)
        return Question(
            skill, level, segs(a, op("×"), b, op("="), BLANK), Input.CHOICE, Ans.Num(ans),
            choices = numChoices(ans, rnd, wrong),
            hintText = trickHint(t), hintVisual = line.copy(showLabels = false),
            explain = listOf(
                Step(trick(t, k)),
                Step(segs("אפשר גם לקפוץ על ציר המספרים בקפיצות של ", t, ":"), line),
                Step(segs(a, op("×"), b, op("="), ans, " ✨")),
            ),
            key = "mul:${minOf(a, b)}x${maxOf(a, b)}", factA = minOf(a, b), factB = maxOf(a, b),
        )
    }

    private fun mulCommute(level: Int, rnd: Random): Question {
        val range = when (level) { 1 -> 2..5; 2 -> 2..6; 3 -> 2..9; 4 -> 3..10; else -> 4..12 }
        val a = range.pick(rnd)
        var b = range.pick(rnd)
        if (b == a) b = if (a < range.last) a + 1 else a - 1
        val ans = a * b
        val animal = Animal.entries.random(rnd)
        val arr = Visual.Arr(animal, a, b)
        val explain = listOf(
            Step(segs("זה ", a, " שורות של ", b, ":"), arr.copy(skip = true)),
            Step(segs("סובבנו את אותן חיות: עכשיו ", b, " שורות של ", a, ". לא הוספנו ולא הורדנו אף חיה!"), Visual.Arr(animal, b, a, skip = true)),
            Step(segs("לכן ", a, op("×"), b, op("="), b, op("×"), a, op("="), ans, " – בכפל מותר להחליף את הסדר 🔄")),
        )
        val hint = segs("רמז: אם מסובבים את המערך, מספר החיות משתנה?")
        return if (rnd.nextBoolean()) Question(
            Skill.MUL_COMMUTE, level, segs("יודעים ש-", a, op("×"), b, op("="), ans, ". כמה זה ", b, op("×"), a, "?"),
            if (level <= 2) Input.CHOICE else Input.NUMBER, Ans.Num(ans),
            choices = if (level <= 2) numChoices(ans, rnd, listOf(ans + a, ans - b, a + b, ans + 1)) else emptyList(),
            visual = arr, hintText = hint, hintVisual = Visual.Arr(animal, b, a), explain = explain, key = "com:${a}x$b",
        ) else Question(
            Skill.MUL_COMMUTE, level, segs("איזה תרגיל שווה ל-", a, op("×"), b, "?"), Input.CHOICE, Ans.Expr(b, "×", a),
            choices = listOf(Ans.Expr(b, "×", a), Ans.Expr(a, "+", b), Ans.Expr(a, "×", b + 1)).shuffled(rnd),
            visual = arr, hintText = hint, hintVisual = Visual.Arr(animal, b, a), explain = explain, key = "come:${a}x$b",
        )
    }

    private fun mul10(level: Int, rnd: Random): Question {
        val (a, b) = when (level) {
            1 -> (1..9).pick(rnd) to 10
            2 -> (1..20).pick(rnd) to 10
            3 -> (1..9).pick(rnd) to 100
            4 -> if (rnd.nextBoolean()) (11..99).pick(rnd) to 10 else (2..20).pick(rnd) to 100
            else -> ((2..9).pick(rnd) * 10) to (2..9).pick(rnd)
        }
        val ans = a * b
        val swap = level >= 2 && b >= 10 && rnd.nextInt(3) == 0
        val prompt = if (swap) segs(b, op("×"), a, op("="), BLANK) else segs(a, op("×"), b, op("="), BLANK)
        val explain: List<Step>
        val hintVisual: Visual?
        val hint: List<Seg>
        if (b == 10 || b == 100) {
            val unit = if (b == 10) "עשרות" else "מאות"
            val blocks = if (b == 10 && a <= 12) Visual.Blocks(0, a, 0) else if (b == 100 && a <= 9) Visual.Blocks(a, 0, 0) else null
            hint = segs(if (b == 10) "רמז: כל אחד הופך לעשרת. מה קורה למספר כשכופלים ב-10?" else "רמז: כל אחד הופך למאה – שני אפסים!")
            hintVisual = blocks
            explain = listOf(
                Step(segs(a, op("×"), b, " זה ", a, " $unit."), blocks),
                Step(segs(if (b == 10) "כשכופלים ב-10 מוסיפים 0 אחד בסוף המספר:" else "כשכופלים ב-100 מוסיפים 00 בסוף המספר:")),
                Step(segs(a, op("×"), b, op("="), ans, " 🎉")),
            )
        } else {
            val t = a / 10
            val blocks = Visual.Blocks(0, t, 0, times = b)
            hint = segs("רמז: ", a, " זה ", t, " עשרות. כמה עשרות יהיו כשכופלים ב-", b, "?")
            hintVisual = blocks
            explain = listOf(
                Step(segs(a, " זה ", t, " עשרות."), Visual.Blocks(0, t, 0)),
                Step(segs(t, " עשרות ", op("×"), b, op("="), t * b, " עשרות"), blocks),
                Step(segs(t * b, " עשרות = ", ans, ". אז ", a, op("×"), b, op("="), ans, " 🎉")),
            )
        }
        return Question(Skill.MUL_10_100, level, prompt, Input.NUMBER, Ans.Num(ans), hintText = hint, hintVisual = hintVisual, explain = explain, key = "x10:${a}x$b")
    }

    private fun mul2digit(level: Int, rnd: Random): Question {
        val (aRange, bRange) = when (level) {
            1 -> 11..14 to 2..3
            2 -> 11..29 to 2..4
            3 -> 11..49 to 2..5
            4 -> 11..99 to 2..6
            else -> 11..99 to 3..9
        }
        var a = aRange.pick(rnd)
        if (a % 10 == 0) a += 1
        val b = bRange.pick(rnd)
        val ans = a * b
        val tens = a / 10 * 10
        val ones = a % 10
        val blocks = Visual.Blocks(0, a / 10, ones, times = b)
        val animal = Animal.entries.random(rnd)
        val (groupPl, groupSg, animalPl) = animalWords.getValue(animal)
        val prompt = if (rnd.nextBoolean()) segs(a, op("×"), b, op("="), BLANK)
        else segs("בגן החיות ", b, " $groupPl, ובכל $groupSg ", a, " $animalPl. כמה $animalPl יש בסך הכול?")
        return Question(
            Skill.MUL_2DIGIT, level, prompt, Input.NUMBER, Ans.Num(ans),
            hintText = segs("רמז: פרקי את ", a, " לעשרות ויחידות: ", a, op("="), tens, op("+"), ones, ". כפלי כל חלק לחוד."),
            hintVisual = if (b <= 6 && a < 60) blocks else null,
            explain = listOf(
                Step(segs("מפרקים: ", a, op("="), tens, op("+"), ones), if (b <= 6 && a < 60) blocks else null),
                Step(segs("כופלים את העשרות: ", tens, op("×"), b, op("="), tens * b)),
                Step(segs("כופלים את היחידות: ", ones, op("×"), b, op("="), ones * b)),
                Step(segs("מחברים: ", tens * b, op("+"), ones * b, op("="), ans, ". אז ", a, op("×"), b, op("="), ans, " 🌟")),
            ),
            key = "2d:${a}x$b",
        )
    }

    private fun mulWord(level: Int, rnd: Random): Question {
        val (a, b) = when (level) {
            1 -> (2..4).pick(rnd) to (2..5).pick(rnd)
            2 -> (2..5).pick(rnd) to (2..10).pick(rnd)
            3 -> (2..10).pick(rnd) to (2..10).pick(rnd)
            4 -> (2..9).pick(rnd) to listOf(10, 20, 30, 40, 50).random(rnd)
            else -> (2..5).pick(rnd) to (11..25).pick(rnd)
        }
        val ans = a * b
        val story = rnd.nextInt(4)
        val (prompt, item) = when (story) {
            0 -> segs("ביקשו ", a, " שקיות, ובכל שקית ", b, " סוכריות. כמה סוכריות צריך להכין?") to Item.CANDY
            1 -> segs("בקופסה יש ", b, " עוגיות. קנינו ", a, " קופסאות. כמה עוגיות קנינו?") to Item.COOKIE
            2 -> segs("סוכרייה על מקל עולה ", b, " שקלים. כמה עולות ", a, " סוכריות על מקל?") to Item.CANDY
            else -> segs("על המדף יש ", a, " שורות של צנצנות, ובכל שורה ", b, " צנצנות. כמה צנצנות על המדף?") to Item.BOX
        }
        val picture = if (ans <= 40) Visual.Group(item, ans, groups = a) else null
        val steps = mutableListOf(
            Step(segs("יש ", a, " קבוצות שוות, ובכל קבוצה ", b, "."), picture),
            Step(segs(a, " קבוצות של ", b, " – זה כפל: ", a, op("×"), b)),
        )
        if (b > 10 && b % 10 != 0) {
            steps += Step(segs("מפרקים: ", b / 10 * 10, op("×"), a, op("="), b / 10 * 10 * a, " ועוד ", b % 10, op("×"), a, op("="), b % 10 * a))
        }
        steps += Step(segs(a, op("×"), b, op("="), ans, ". זו התשובה! 🍬"))
        return Question(
            Skill.MUL_WORD, level, prompt, Input.NUMBER, Ans.Num(ans),
            hintText = segs("רמז: כמה קבוצות יש, וכמה בכל קבוצה? איזה תרגיל זה?"), hintVisual = picture,
            explain = steps, key = "mw:$story:${a}x$b", who = rnd.nextInt(Characters.names.size), item = item,
        )
    }

    // ---------------------------------------------------------------- fractions

    private fun denRange(level: Int) = when (level) { 1 -> listOf(2, 4); 2 -> listOf(2, 3, 4); 3 -> (2..6).toList(); 4 -> (2..8).toList(); else -> (2..10).toList() + 12 }

    private fun fracPart(level: Int, rnd: Random): Question {
        val d = denRange(level).random(rnd)
        val n = if (level == 1 && d == 2) 1 else (1 until d).random(rnd)
        val f = Frac(n, d)
        val food = Food.entries.random(rnd)
        val who = rnd.nextInt(Characters.names.size)
        val fw = foodWord.getValue(food)
        val explain = listOf(
            Step(segs("המכנה (למטה) הוא ", d, ": חותכים את $fw ל-", d, " חלקים שווים."), Visual.Cake(food, d, 0)),
            Step(segs("המונה (למעלה) הוא ", n, ": צובעים ", n, " חלקים."), Visual.Cake(food, d, n)),
            Step(segs(n, " חלקים מתוך ", d, " זה ", f, " 🎂")),
        )
        return when (if (level == 1) 0 else rnd.nextInt(3)) {
            0 -> Question(
                Skill.FRAC_PART, level, segs("${Characters.names[who]} רוצה ", f, " מ$fw. חתכי וצבעי!"), Input.CAKE, Ans.Fr(f),
                hintText = segs("רמז: המכנה אומר לכמה חלקים שווים לחתוך, והמונה – כמה חלקים לצבוע."),
                hintVisual = Visual.Cake(food, d, 0), explain = explain, key = "part-cut:$n/$d", food = food, who = who,
            )
            1 -> Question(
                Skill.FRAC_PART, level, segs("איזה חלק מ$fw צבוע?"), Input.CHOICE, Ans.Fr(f),
                choices = fracChoices(f, rnd, listOf(Frac(d - n, d), Frac(n, d + 1), Frac(n + 1, d), Frac(minOf(n, d - 1), d - 1).takeIf { d > 2 } ?: Frac(n, d + 2))),
                visual = Visual.Cake(food, d, n),
                hintText = segs("רמז: ספרי לכמה חלקים חתכו את $fw (המכנה), וכמה מהם צבועים (המונה)."),
                explain = explain, key = "part-read:$n/$d", food = food, who = who,
            )
            else -> {
                val askDen = rnd.nextBoolean()
                Question(
                    Skill.FRAC_PART, level, segs("בשבר ", f, if (askDen) " – מה המכנה?" else " – מה המונה?"), Input.CHOICE,
                    Ans.Num(if (askDen) d else n), choices = listOf(Ans.Num(n), Ans.Num(d)).shuffled(rnd),
                    visual = Visual.Cake(food, d, n),
                    hintText = segs("רמז: המונה למעלה, המכנה למטה. המכנה – לכמה חלקים חילקנו."),
                    explain = listOf(
                        Step(segs("בשבר ", f, ": המונה הוא המספר למעלה – ", n, " – כמה חלקים לקחנו."), Visual.Cake(food, d, n)),
                        Step(segs("המכנה הוא המספר למטה – ", d, " – לכמה חלקים שווים חילקנו את השלם.")),
                    ),
                    key = "part-term:$n/$d:$askDen", food = food, who = who,
                )
            }
        }
    }

    private fun compareSign(a: Frac, b: Frac) = when { a > b -> ">"; a < b -> "<"; else -> "=" }

    private fun compareQuestion(skill: Skill, level: Int, a: Frac, b: Frac, rnd: Random, explain: List<Step>, hint: List<Seg>, showPics: Boolean): Question {
        val food = Food.entries.random(rnd)
        val pics = Visual.Cakes(listOf(Visual.Cake(food, a.d, a.n, label = segs(a)), Visual.Cake(food, b.d, b.n, label = segs(b))))
        val useSign = level >= 3 && rnd.nextInt(3) == 0 || a.sameValue(b)
        return if (useSign) Question(
            skill, level, segs("איזה סימן מתאים? ", a, BLANK, b), Input.CHOICE, Ans.Cmp(compareSign(a, b)),
            choices = listOf(Ans.Cmp("<"), Ans.Cmp("="), Ans.Cmp(">")),
            visual = if (showPics) pics else null, hintText = hint, hintVisual = pics, explain = explain,
            key = "cmp-s:$a:$b", food = food,
        ) else Question(
            skill, level, segs("איזו חתיכה גדולה יותר: ", a, " או ", b, "?"), Input.CHOICE, Ans.Fr(maxOf(a, b)),
            choices = listOf(Ans.Fr(a), Ans.Fr(b)),
            visual = if (showPics) pics else null, hintText = hint, hintVisual = pics, explain = explain,
            key = "cmp:$a:$b", food = food,
        )
    }

    private fun fracCompareDen(level: Int, rnd: Random): Question {
        val d = when (level) { 1 -> (2..4); 2 -> (3..6); 3 -> (3..8); 4 -> (4..10); else -> (4..12) }.pick(rnd)
        val n1 = (1 until d).random(rnd)
        var n2 = (1 until d).random(rnd)
        if (n2 == n1 && level < 5) n2 = if (n1 + 1 < d) n1 + 1 else n1 - 1
        if (n2 == 0) n2 = d
        val a = Frac(n1, d)
        val b = Frac(n2, d)
        val big = maxOf(a, b)
        val small = minOf(a, b)
        val food = Food.CAKE
        val explain = listOf(
            Step(segs("למכנה זהה (", d, ") – כל החתיכות באותו גודל."), Visual.Cakes(listOf(Visual.Cake(food, d, a.n, label = segs(a)), Visual.Cake(food, d, b.n, label = segs(b))))),
            Step(segs("משווים רק את המונים: מי לקח יותר חתיכות?")),
            Step(if (a.sameValue(b)) segs("יש אותו מספר חתיכות, לכן ", a, op("="), b) else segs(big.n, " חתיכות יותר מ-", small.n, " חתיכות, לכן ", big, op(">"), small, " 🍰")),
        )
        return compareQuestion(Skill.FRAC_COMPARE_DEN, level, a, b, rnd, explain, segs("רמז: המכנים שווים, אז החתיכות באותו גודל. איפה יש יותר חתיכות?"), level <= 1)
    }

    private fun fracCompareNum(level: Int, rnd: Random): Question {
        val n = when (level) { 1, 2 -> 1; 3 -> (2..3).pick(rnd); else -> (2..4).pick(rnd) }
        val maxD = when (level) { 1 -> 6; 2 -> 10; 3 -> 8; else -> 10 }
        val d1 = (n + 1..maxD).random(rnd)
        var d2 = (n + 1..maxD).random(rnd)
        if (d2 == d1) d2 = if (d1 + 1 <= maxD) d1 + 1 else d1 - 1
        val a = Frac(n, d1)
        val b = Frac(n, d2)
        val big = maxOf(a, b)
        val small = minOf(a, b)
        val explain = listOf(
            Step(segs("המונה זהה (", n, "), אבל העוגות חתוכות למספר שונה של חתיכות."), Visual.Cakes(listOf(Visual.Cake(Food.CAKE, d1, n, label = segs(a)), Visual.Cake(Food.CAKE, d2, n, label = segs(b))))),
            Step(segs("כשחותכים ליותר חתיכות – כל חתיכה קטנה יותר! חתיכה מתוך ", big.d, " גדולה מחתיכה מתוך ", small.d, ".")),
            Step(segs("לכן ", big, op(">"), small, " 🍕")),
        )
        return compareQuestion(Skill.FRAC_COMPARE_NUM, level, a, b, rnd, explain, segs("רמז: המונים שווים. כשמחלקים ליותר חלקים – החלקים גדלים או קטנים?"), level <= 1)
    }

    private fun fracEquiv(level: Int, rnd: Random): Question {
        val base = when (level) {
            1 -> Frac(1, 2)
            2 -> listOf(Frac(1, 2), Frac(1, 4), Frac(1, 3)).random(rnd)
            3 -> listOf(Frac(1, 2), Frac(1, 3), Frac(2, 3), Frac(1, 4), Frac(3, 4)).random(rnd)
            else -> { val d = (2..5).pick(rnd); Frac((1 until d).random(rnd), d) }
        }
        val k = when (level) { 1 -> 2; 2 -> (2..3).pick(rnd); 3 -> (2..3).pick(rnd); else -> (2..4).pick(rnd) }
        val big = Frac(base.n * k, base.d * k)
        val pics = Visual.Cakes(listOf(Visual.Cake(Food.CAKE, base.d, base.n, label = segs(base)), Visual.Cake(Food.CAKE, big.d, big.n, label = segs(big))), "=")
        val explain = listOf(
            Step(segs("חותכים כל חתיכה ל-", k, " חתיכות קטנות: המכנה ", base.d, op("×"), k, op("="), big.d), pics),
            Step(segs("גם מספר החתיכות הצבועות גדל פי ", k, ": ", base.n, op("×"), k, op("="), big.n)),
            Step(segs(base, op("="), big, " – אותה כמות עוגה בדיוק! 🍰")),
        )
        val hint = segs("רמז: במה כפלו את המכנה? כפלי גם את המונה באותו מספר.")
        return when (if (level >= 5) rnd.nextInt(3) else rnd.nextInt(2)) {
            0 -> Question(
                Skill.FRAC_EQUIV, level, segs(base, op("="), Seg.Q(null, big.d)), Input.NUMBER, Ans.Num(big.n),
                hintText = hint, hintVisual = Visual.Cake(Food.CAKE, base.d, base.n), explain = explain, key = "eq:$base:$k",
            )
            1 -> Question(
                Skill.FRAC_EQUIV, level, segs("איזה שבר שווה ל-", base, "?"), Input.CHOICE, Ans.Fr(big),
                choices = fracChoices(big, rnd, listOf(Frac(base.n + k, base.d + k), Frac(base.n * k, base.d), Frac(base.n, base.d * k), Frac(big.n + 1, big.d))),
                hintText = hint, hintVisual = Visual.Cake(Food.CAKE, base.d, base.n), explain = explain, key = "eqc:$base:$k",
            )
            else -> Question(
                Skill.FRAC_EQUIV, level, segs("צמצמי: ", big, op("="), Seg.Q(null, base.d)), Input.NUMBER, Ans.Num(base.n),
                hintText = segs("רמז: במה מחלקים את ", big.d, " כדי לקבל ", base.d, "? חלקי גם את המונה."),
                hintVisual = Visual.Cake(Food.CAKE, big.d, big.n),
                explain = listOf(
                    Step(segs(big.d, " חלקי ", k, op("="), base.d, ", אז גם ", big.n, " חלקי ", k, op("="), base.n), pics),
                    Step(segs(big, op("="), base, " 🍰")),
                ),
                key = "eqr:$big",
            )
        }
    }

    private fun fracOfGroup(level: Int, rnd: Random): Question {
        val (dRange, mult, unit) = when (level) {
            1 -> Triple(listOf(2, 3, 4), 2..3, true)
            2 -> Triple((2..5).toList(), 2..4, true)
            3 -> Triple((3..5).toList(), 2..4, false)
            4 -> Triple((2..6).toList(), 2..6, rnd.nextBoolean())
            else -> Triple((2..10).toList(), 2..6, false)
        }
        val d = dRange.random(rnd)
        val n = if (unit) 1 else (1 until d).random(rnd)
        val per = mult.pick(rnd)
        val total = d * per
        val ans = n * per
        val f = Frac(n, d)
        val item = listOf(Item.CUPCAKE, Item.COOKIE, Item.CANDY, Item.STAR, Item.APPLE).random(rnd)
        val iw = itemWords(item)
        val tap = level <= 3 && total <= 24
        val explain = listOf(
            Step(segs("מחלקים את ", total, " $iw ל-", d, " קבוצות שוות (המכנה)."), Visual.Group(item, total, groups = d)),
            Step(segs("בכל קבוצה יש ", total, " חלקי ", d, op("="), per, ".")),
            Step(segs("לוקחים ", n, " קבוצות (המונה): ", n, op("×"), per, op("="), ans, " 🧁"), Visual.Group(item, total, groups = d, picked = n)),
        )
        return Question(
            Skill.FRAC_OF_GROUP, level,
            segs(f, " מ-", total, " $iw בשביל ${Characters.names[rnd.nextInt(Characters.names.size)]}. ", if (!tap) "כמה זה?" else if (item == Item.COOKIE || item == Item.CANDY) "בחרי אותן!" else "בחרי אותם!"),
            if (tap) Input.TAP_GROUP else Input.NUMBER, Ans.Num(ans),
            visual = if (tap) null else Visual.Group(item, total),
            hintText = segs("רמז: חלקי את ", total, " ל-", d, " קבוצות שוות. כמה בכל קבוצה?"),
            hintVisual = Visual.Group(item, total, groups = d),
            explain = explain, key = "og:$f:$total", item = item, groupTotal = total,
        )
    }

    private fun fracMixed(level: Int, rnd: Random): Question {
        val (dRange, wRange) = when (level) {
            1 -> listOf(2, 4) to 1..1
            2 -> listOf(2, 3, 4) to 1..2
            3 -> (2..5).toList() to 1..2
            4 -> (2..6).toList() to 1..3
            else -> (2..8).toList() to 1..3
        }
        val d = dRange.random(rnd)
        val w = wRange.pick(rnd)
        val n = (1 until d).random(rnd)
        val rest = Frac(n, d)
        val improper = Frac.mixed(w, n, d)
        val food = Food.entries.random(rnd)
        val cakes = Visual.Cakes(List(w) { Visual.Cake(food, d, d) } + Visual.Cake(food, d, n))
        val explain = listOf(
            Step(segs("יש ", w, " שלמות, ועוד ", rest, "."), cakes),
            Step(segs("בכל שלם יש ", d, " חלקים, אז ב-", w, " שלמות: ", w, op("×"), d, op("="), w * d, " חלקים.")),
            Step(segs("ועוד ", n, ": ", w * d, op("+"), n, op("="), improper.n, ". לכן ", Seg.M(w, rest), op("="), improper, " 🥧")),
        )
        return when (if (level == 1) 0 else rnd.nextInt(3)) {
            0 -> Question(
                Skill.FRAC_MIXED, level, segs("כמה ${foodPlural.getValue(food)} יש כאן?"), Input.CHOICE, Ans.Mix(w, rest),
                choices = mixedChoices(w, rest, rnd),
                visual = cakes, hintText = segs("רמז: ספרי קודם כמה שלמות יש, ואז איזה חלק נשאר."),
                explain = explain, key = "mx-pic:$w:$rest", food = food,
            )
            1 -> Question(
                Skill.FRAC_MIXED, level, segs(Seg.M(w, rest), op("="), Seg.Q(null, d)), Input.NUMBER, Ans.Num(improper.n),
                hintText = segs("רמז: בכל שלם יש ", d, " חלקים."), hintVisual = cakes, explain = explain, key = "mx-imp:$w:$rest", food = food,
            )
            else -> Question(
                Skill.FRAC_MIXED, level, segs("איזה מספר מעורב שווה ל-", improper, "?"), Input.CHOICE, Ans.Mix(w, rest),
                choices = mixedChoices(w, rest, rnd),
                hintText = segs("רמז: כמה פעמים נכנס ", d, " בתוך ", improper.n, "?"), hintVisual = cakes,
                explain = explain, key = "mx-mix:$improper", food = food,
            )
        }
    }

    private fun mixedChoices(w: Int, rest: Frac, rnd: Random): List<Ans> {
        val n = rest.n
        val d = rest.d
        val other = when { n + 1 < d -> n + 1; n - 1 >= 1 -> n - 1; else -> -1 }
        val third = if (other > 0) Ans.Mix(w, Frac(other, d)) else Ans.Mix(w + 2, rest)
        return listOf(Ans.Mix(w, rest), Ans.Mix(w + 1, rest), third).shuffled(rnd)
    }

    private fun fracAddSub(level: Int, rnd: Random): Question {
        val d = when (level) { 1 -> (3..5); 2 -> (3..8); 3 -> (3..8); 4 -> (3..10); else -> (3..10) }.pick(rnd)
        val subtract = when (level) { 1, 2 -> false; 3 -> true; else -> rnd.nextBoolean() }
        val n1: Int
        val n2: Int
        if (subtract) {
            n1 = (2..d).random(rnd)
            n2 = (1 until n1).random(rnd)
        } else if (level >= 5) {
            n1 = (1 until d).random(rnd); n2 = (1 until d).random(rnd)
        } else {
            n1 = (1 until d).random(rnd)
            n2 = (1..(d - n1)).random(rnd)
        }
        val res = if (subtract) n1 - n2 else n1 + n2
        val a = Frac(n1, d)
        val b = Frac(n2, d)
        val sym = if (subtract) "−" else "+"
        val pic = if (subtract) Visual.Cake(Food.CAKE, d, n1) else Visual.Cake(Food.CAKE, d, n1, extra = minOf(n2, d - n1).coerceAtLeast(0))
        return Question(
            Skill.FRAC_ADD_SUB, level, segs(a, op(sym), b, op("="), Seg.Q(null, d)), Input.NUMBER, Ans.Num(res),
            hintText = segs("רמז: המכנה לא משתנה – החתיכות באותו גודל. מה עושים עם המונים?"), hintVisual = pic,
            explain = listOf(
                Step(segs("כל החתיכות בגודל של ", Frac(1, d), ", אז המכנה נשאר ", d, "."), pic),
                Step(segs(if (subtract) "מחסירים רק את המונים: " else "מחברים רק את המונים: ", n1, op(sym), n2, op("="), res)),
                Step(segs(a, op(sym), b, op("="), Frac(res, d), " ✨")),
            ),
            key = "as:$a$sym$b",
        )
    }

    private fun fracWord(level: Int, rnd: Random): Question {
        val who = rnd.nextInt(Characters.names.size)
        val name = Characters.names[who]
        when (level) {
            1 -> {
                val total = listOf(4, 6, 8, 10, 12).random(rnd)
                val bar = Visual.Bar(2, total / 2, 0)
                return Question(
                    Skill.FRAC_WORD, level, segs("בשוקולד יש ", total, " קוביות. תני חצי מהשוקולד ל$name. כמה קוביות תתני?"), Input.NUMBER, Ans.Num(total / 2),
                    visual = bar, hintText = segs("רמז: חצי זה לחלק ל-2 חלקים שווים."),
                    explain = listOf(
                        Step(segs("חצי זה ", Frac(1, 2), ": מחלקים את ", total, " הקוביות ל-2 חלקים שווים."), Visual.Bar(2, total / 2, total / 2)),
                        Step(segs(total, " חלקי ", 2, op("="), total / 2, ". תתני ", total / 2, " קוביות 🍫")),
                    ),
                    key = "fw-half:$total", who = who, item = Item.CHOCOLATE,
                )
            }
            2, 3 -> {
                val d = (3..5).pick(rnd)
                val n = if (level == 2) 1 else (2 until d).random(rnd)
                val per = (2..5).pick(rnd)
                val total = d * per
                val f = Frac(n, d)
                val ans = n * per
                val story = rnd.nextInt(2)
                val prompt = if (story == 0) segs("בקופסה יש ", total, " עוגיות. ", f, " מהן בטעם שוקולד. כמה עוגיות שוקולד יש?")
                else segs("ל$name יש ", total, " סוכריות. ", f, " מהן ורודות. כמה סוכריות ורודות?")
                val item = if (story == 0) Item.COOKIE else Item.CANDY
                return Question(
                    Skill.FRAC_WORD, level, prompt, Input.NUMBER, Ans.Num(ans),
                    hintText = segs("רמז: חלקי את ", total, " ל-", d, " קבוצות שוות."), hintVisual = Visual.Group(item, total, groups = d),
                    explain = listOf(
                        Step(segs("מחלקים ", total, " ל-", d, " קבוצות: בכל קבוצה ", per, "."), Visual.Group(item, total, groups = d)),
                        Step(segs("לוקחים ", n, " קבוצות: ", n, op("×"), per, op("="), ans, " 🍬"), Visual.Group(item, total, groups = d, picked = n)),
                    ),
                    key = "fw-of:$f:$total", who = who, item = item,
                )
            }
            else -> {
                val d = listOf(4, 5, 6, 8, 10).random(rnd)
                val subtract = level >= 5 && rnd.nextBoolean()
                val n1: Int
                val n2: Int
                if (subtract) { n1 = (2..d).random(rnd); n2 = (1 until n1).random(rnd) } else { n1 = (1 until d - 1).random(rnd); n2 = (1..(d - n1)).random(rnd) }
                val a = Frac(n1, d)
                val b = Frac(n2, d)
                val res = if (subtract) n1 - n2 else n1 + n2
                val ate = Characters.ate(who)
                val prompt = if (subtract) segs("היו ", a, " מהפיצה. $name $ate ", b, ". איזה חלק מהפיצה נשאר? ", Seg.Q(null, d))
                else segs("את אכלת ", a, " מהעוגה, ו$name $ate ", b, ". איזה חלק אכלתם ביחד? ", Seg.Q(null, d))
                val sym = if (subtract) "−" else "+"
                val pic = if (subtract) Visual.Cake(Food.PIZZA, d, n1) else Visual.Cake(Food.CAKE, d, n1, extra = n2)
                return Question(
                    Skill.FRAC_WORD, level, prompt, Input.NUMBER, Ans.Num(res),
                    hintText = segs(if (subtract) "רמז: כמה חתיכות היו, וכמה אכלו? המכנה לא משתנה." else "רמז: כמה חתיכות אכלתם כל אחד? המכנה לא משתנה."), hintVisual = pic,
                    explain = listOf(
                        Step(segs("המכנה נשאר ", d, " – החתיכות באותו גודל."), pic),
                        Step(segs(n1, op(sym), n2, op("="), res, ", אז התשובה ", Frac(res, d), " ✨")),
                    ),
                    key = "fw-as:$a$sym$b", who = who,
                )
            }
        }
    }
}
