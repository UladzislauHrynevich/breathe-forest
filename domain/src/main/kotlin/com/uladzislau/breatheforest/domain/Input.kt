package com.uladzislau.breatheforest.domain

import java.math.BigDecimal

/** Parsing of what the user types. Returns null for anything invalid. */
object Input {
    const val MAX_PRICE_CENTS = 1_000_000_00L

    /** "9.50", "9,5", " 12 " -> cents. Positive, at most 2 decimals. */
    fun priceCents(text: String): Long? {
        val n = text.trim().replace(',', '.').toBigDecimalOrNull() ?: return null
        if (n.signum() <= 0 || n.scale() > 2) return null
        val cents = n.multiply(BigDecimal(100)).toLong()
        return cents.takeIf { it in 1..MAX_PRICE_CENTS }
    }

    fun intIn(text: String, range: IntRange): Int? = text.trim().toIntOrNull()?.takeIf { it in range }
}
