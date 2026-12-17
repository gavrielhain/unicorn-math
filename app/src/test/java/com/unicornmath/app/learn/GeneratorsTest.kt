package com.unicornmath.app.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.random.Random

class GeneratorsTest {

    private fun all(skill: Skill, level: Int, n: Int = 300): List<Question> {
        val rnd = Random(skill.ordinal * 100 + level)
        return List(n) { Generators.generate(skill, level, rnd) }
    }

    private fun nums(q: Question) = q.prompt.filterIsInstance<Seg.N>().map { it.v }
    private fun fracs(q: Question) = q.prompt.filterIsInstance<Seg.F>().map { it.f }
    private fun numAns(q: Question) = (q.answer as Ans.Num).v

    @Test fun everyQuestionIsWellFormed() {
        for (skill in Skill.entries) for (level in 1..Skill.MAX_LEVEL) for (q in all(skill, level)) {
            assertEquals(skill, q.skill)
            assertTrue("prompt empty $q", q.prompt.isNotEmpty())
            assertTrue("no explanation $q", q.explain.isNotEmpty())
            assertTrue("no hint $q", q.hintText.isNotEmpty())
            assertTrue("no speech", q.speech.isNotBlank())
            if (q.input == Input.CHOICE) {
                assertTrue("answer not among choices: $q", q.choices.contains(q.answer))
                assertEquals("duplicate choices: ${q.choices}", q.choices.size, q.choices.distinct().size)
                assertTrue(q.choices.size >= 2)
                // Fraction choices must not be equal in value (two right answers).
                val fr = q.choices.filterIsInstance<Ans.Fr>().map { it.f }
                for (i in fr.indices) for (j in i + 1 until fr.size) assertFalse("equal choices $fr", fr[i].sameValue(fr[j]))
            }
            when (val a = q.answer) {
                is Ans.Num -> assertTrue("non-positive answer $q", a.v >= 0)
                is Ans.Fr -> assertTrue(a.f.d > 0 && a.f.n >= 0)
                else -> {}
            }
            // Fractions are never written as plain "3/8" text: they are stacked segments.
            for (seg in q.prompt) if (seg is Seg.T) assertFalse("plain fraction in '${seg.s}'", Regex("\\d\\s*/\\s*\\d").containsMatchIn(seg.s))
        }
    }

    @Test fun timesTableAnswersAreProducts() {
        for (skill in listOf(Skill.MUL_TABLE_EASY, Skill.MUL_TABLE_MID, Skill.MUL_TABLE_HARD, Skill.MUL_10_100)) for (level in 1..5) for (q in all(skill, level)) {
            val n = nums(q)
            assertEquals(n[0] * n[1], numAns(q))
        }
    }

    @Test fun groupsAndWordProblemsMultiply() {
        for (level in 1..5) {
            for (q in all(Skill.MUL_GROUPS, level)) if (q.answer is Ans.Num) assertEquals(nums(q)[0] * nums(q)[1], numAns(q))
            for (q in all(Skill.MUL_WORD, level)) assertEquals(nums(q)[0] * nums(q)[1], numAns(q))
            for (q in all(Skill.MUL_2DIGIT, level)) assertEquals(nums(q)[0] * nums(q)[1], numAns(q))
            for (q in all(Skill.MUL_COMMUTE, level)) {
                val n = nums(q)
                when (val a = q.answer) {
                    is Ans.Num -> assertEquals(n[0] * n[1], a.v)
                    is Ans.Expr -> assertEquals(n[0] * n[1], a.a * a.b)
                    else -> fail()
                }
            }
        }
    }

    @Test fun fractionPartAndCompare() {
        for (level in 1..5) {
            for (q in all(Skill.FRAC_PART, level)) {
                val f = fracs(q).firstOrNull()
                when (q.input) {
                    Input.CAKE -> assertEquals(f, (q.answer as Ans.Fr).f)
                    else -> {}
                }
                if (q.answer is Ans.Fr) assertTrue((q.answer as Ans.Fr).f.isProper)
            }
            for (skill in listOf(Skill.FRAC_COMPARE_DEN, Skill.FRAC_COMPARE_NUM)) for (q in all(skill, level)) {
                val (a, b) = fracs(q)
                when (val ans = q.answer) {
                    is Ans.Fr -> assertEquals(maxOf(a, b), ans.f)
                    is Ans.Cmp -> assertEquals(when { a > b -> ">"; a < b -> "<"; else -> "=" }, ans.sign)
                    else -> fail()
                }
                if (skill == Skill.FRAC_COMPARE_DEN) assertEquals(a.d, b.d) else assertEquals(a.n, b.n)
            }
        }
    }

    @Test fun equivalentFractionsAreEqual() {
        for (level in 1..5) for (q in all(Skill.FRAC_EQUIV, level)) {
            val given = fracs(q).first()
            when (val a = q.answer) {
                is Ans.Num -> {
                    val tmpl = q.prompt.filterIsInstance<Seg.Q>().single()
                    assertTrue("not equal: $given vs ${a.v}/${tmpl.d}", given.sameValue(Frac(a.v, tmpl.d!!)))
                }
                is Ans.Fr -> assertTrue(given.sameValue(a.f))
                else -> fail()
            }
        }
    }

    @Test fun fractionOfGroupMixedAndAddSub() {
        for (level in 1..5) {
            for (q in all(Skill.FRAC_OF_GROUP, level)) {
                val f = fracs(q).single()
                val total = nums(q).first()
                assertEquals(0, total * f.n % f.d)
                assertEquals(total * f.n / f.d, numAns(q))
            }
            for (q in all(Skill.FRAC_MIXED, level)) when (val a = q.answer) {
                is Ans.Num -> {
                    val m = q.prompt.filterIsInstance<Seg.M>().single()
                    assertEquals(m.whole * m.f.d + m.f.n, a.v)
                }
                is Ans.Mix -> {
                    assertTrue(a.f.isProper && a.f.n > 0)
                    fracs(q).firstOrNull()?.let { assertEquals(Frac.mixed(a.whole, a.f.n, a.f.d), it) }
                }
                else -> fail()
            }
            for (q in all(Skill.FRAC_ADD_SUB, level)) {
                val (a, b) = fracs(q)
                val plus = q.prompt.any { it is Seg.O && it.s == "+" }
                assertEquals(if (plus) a.n + b.n else a.n - b.n, numAns(q))
                assertTrue(numAns(q) >= 0)
            }
            for (q in all(Skill.FRAC_WORD, level)) {
                val f = fracs(q)
                val n = nums(q)
                val expected = when {
                    f.size == 2 -> if (q.prompt.any { it is Seg.T && it.s.contains("נשאר") }) f[0].n - f[1].n else f[0].n + f[1].n
                    f.size == 1 -> n[0] * f[0].n / f[0].d
                    else -> n[0] / 2
                }
                assertEquals(expected, numAns(q))
            }
        }
    }

    @Test fun difficultyGrowsWithLevel() {
        fun maxDen(level: Int) = all(Skill.FRAC_PART, level).flatMap { fracs(it) + listOfNotNull((it.answer as? Ans.Fr)?.f) }.maxOf { it.d }
        assertTrue(maxDen(1) <= 4)
        assertTrue(maxDen(5) >= 10)
        fun meanProduct(skill: Skill, level: Int) = all(skill, level).map { nums(it).take(2).fold(1) { a, b -> a * b } }.average()
        for (skill in listOf(Skill.MUL_GROUPS, Skill.MUL_TABLE_HARD, Skill.MUL_2DIGIT)) {
            val means = (1..5).map { meanProduct(skill, it) }
            assertTrue("$skill not harder: $means", means.last() > means.first())
        }
        // Level 1 of the hard table stays within x5.
        for (q in all(Skill.MUL_TABLE_HARD, 1)) assertTrue(nums(q).min() <= 5)
    }

    @Test fun simplification() {
        assertEquals(Frac(1, 2), Frac(4, 8).simplified())
        assertEquals(Frac(3, 4), Frac(9, 12).simplified())
        assertEquals(Frac(5, 7), Frac(5, 7).simplified())
        assertEquals(Frac(0, 1), Frac(0, 5).simplified())
        val rnd = Random(7)
        repeat(500) {
            val f = Frac(rnd.nextInt(0, 50), rnd.nextInt(1, 50))
            val s = f.simplified()
            assertTrue(f.sameValue(s))
            assertEquals(1, gcd(s.n, s.d).coerceAtLeast(1).let { if (s.n == 0) 1 else it })
        }
        assertTrue(Frac(3, 4) > Frac(2, 4))
        assertTrue(Frac(1, 3) > Frac(1, 5))
        assertEquals(Frac(7, 4), Frac.mixed(1, 3, 4))
        assertEquals(1, Frac(7, 4).whole)
        assertEquals(Frac(3, 4), Frac(7, 4).rest)
    }

    @Test fun cakeAcceptsEquivalentSlicing() {
        val q = Question(Skill.FRAC_PART, 1, segs("x"), Input.CAKE, Ans.Fr(Frac(1, 2)), key = "k")
        assertTrue(q.isCorrect(Ans.Fr(Frac(2, 4))))
        assertFalse(q.isCorrect(Ans.Fr(Frac(1, 4))))
    }

    @Test fun similarQuestionsKeepTheSkill() {
        val rnd = Random(3)
        for (skill in Skill.entries) {
            val q = Generators.generate(skill, 4, rnd)
            val s = Generators.similar(q, rnd)
            assertEquals(skill, s.skill)
            assertTrue(s.level <= q.level)
        }
    }
}
