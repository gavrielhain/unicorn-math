package com.unicornmath.app.learn

import org.junit.Assert.assertEquals
import org.junit.Test

class HebrewTest {
    @Test fun fractionWords() {
        assertEquals("חצי", Hebrew.fraction(Frac(1, 2)))
        assertEquals("שלושה רבעים", Hebrew.fraction(Frac(3, 4)))
        assertEquals("שלוש שמיניות", Hebrew.fraction(Frac(3, 8)))
        assertEquals("שני שלישים", Hebrew.fraction(Frac(2, 3)))
        assertEquals("חמישית", Hebrew.fraction(Frac(1, 5)))
        assertEquals("5 חלקים מתוך 12", Hebrew.fraction(Frac(5, 12)))
    }

    @Test fun speech() {
        assertEquals("7 כפול 8 שווה כמה", Hebrew.speak(segs(7, op("×"), 8, op("="), BLANK)))
    }
}
