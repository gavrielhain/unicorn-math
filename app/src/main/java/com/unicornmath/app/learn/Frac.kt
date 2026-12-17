package com.unicornmath.app.learn

import kotlinx.serialization.Serializable

tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) kotlin.math.abs(a) else gcd(b, a % b)

/** A fraction n/d (not automatically simplified, so 2/4 stays 2/4 for teaching). */
@Serializable
data class Frac(val n: Int, val d: Int) : Comparable<Frac> {
    init { require(d > 0) { "denominator must be positive" } }

    fun simplified(): Frac {
        val g = gcd(n, d).coerceAtLeast(1)
        return Frac(n / g, d / g)
    }

    fun sameValue(o: Frac): Boolean = n.toLong() * o.d == o.n.toLong() * d
    operator fun plus(o: Frac): Frac = if (o.d == d) Frac(n + o.n, d) else Frac(n * o.d + o.n * d, d * o.d)
    operator fun minus(o: Frac): Frac = if (o.d == d) Frac(n - o.n, d) else Frac(n * o.d - o.n * d, d * o.d)
    override fun compareTo(other: Frac): Int = (n.toLong() * other.d).compareTo(other.n.toLong() * d)

    /** Whole part and remainder for a mixed number (e.g. 7/4 -> 1 and 3/4). */
    val whole: Int get() = n / d
    val rest: Frac get() = Frac(n % d, d)
    val isProper: Boolean get() = n < d

    override fun toString() = "$n/$d"

    companion object {
        fun mixed(whole: Int, n: Int, d: Int) = Frac(whole * d + n, d)
    }
}
