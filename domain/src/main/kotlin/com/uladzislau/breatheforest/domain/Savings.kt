package com.uladzislau.breatheforest.domain

import kotlin.math.floor

/** Sorted history of pack price / sticks per pack / sticks per day. Changes never apply retroactively. */
class PriceHistory(changes: List<PriceChange>) {
    val changes: List<PriceChange> = changes.sortedBy { it.effectiveAt }

    init {
        require(this.changes.isNotEmpty()) { "price history is empty" }
    }

    /** Values in force at [t]. Times before the first entry use the first entry (the onboarding values). */
    fun at(t: Long): PriceChange = changes.lastOrNull { it.effectiveAt <= t } ?: changes.first()

    /** Change moments strictly inside (from, to). */
    fun cutsIn(from: Long, to: Long): List<Long> = changes.map { it.effectiveAt }.filter { it > from && it < to }
}

/**
 * Integrates over [from, to], split at [cuts], calling [segment] for each piece with constant rates.
 */
internal inline fun integrate(from: Long, to: Long, cuts: Collection<Long>, segment: (Long, Long) -> Double): Double {
    if (to <= from) return 0.0
    var sum = 0.0
    var t = from
    for (c in (cuts.filter { it > from && it < to } + to).toSortedSet()) {
        sum += segment(t, c)
        t = c
    }
    return sum
}

object Savings {
    /** Money spent on one soft relapse, using prices at the moment it happened. */
    fun relapseCost(r: SoftRelapse, prices: PriceHistory): Double {
        val p = prices.at(r.occurredAt)
        return when (r.source) {
            RelapseSource.BUMMED -> 0.0
            RelapseSource.OWN -> r.sticks * p.stickPrice
            RelapseSource.PACK -> r.packs * p.packPrice
        }
    }

    /** Money not spent in [from, to] if nothing was smoked. */
    fun earned(prices: PriceHistory, from: Long, to: Long): Double =
        integrate(from, to, prices.cutsIn(from, to)) { a, b -> (b - a) * prices.at(a).moneyPerMs }

    /** Sticks not smoked in [from, to] if nothing was smoked. */
    fun sticksAvoided(prices: PriceHistory, from: Long, to: Long): Double =
        integrate(from, to, prices.cutsIn(from, to)) { a, b -> (b - a) * prices.at(a).sticksPerMs }

    fun attemptEnd(attempt: Attempt, now: Long): Long = attempt.endAt ?: now

    private fun relapsesOf(attempt: Attempt, relapses: List<SoftRelapse>, end: Long) =
        relapses.filter { it.attemptId == attempt.id && it.occurredAt <= end }

    /** Saved money of one attempt at [now] (or at its end). May be negative. */
    fun attemptMoney(attempt: Attempt, relapses: List<SoftRelapse>, prices: PriceHistory, now: Long): Double {
        val end = attemptEnd(attempt, now)
        return earned(prices, attempt.startAt, end) -
            relapsesOf(attempt, relapses, end).sumOf { relapseCost(it, prices) }
    }

    /** Sticks not smoked in one attempt at [now], soft relapses subtracted. */
    fun attemptSticks(attempt: Attempt, relapses: List<SoftRelapse>, prices: PriceHistory, now: Long): Double {
        val end = attemptEnd(attempt, now)
        return sticksAvoided(prices, attempt.startAt, end) - relapsesOf(attempt, relapses, end).sumOf { it.sticks }
    }

    fun totalMoney(attempts: List<Attempt>, relapses: List<SoftRelapse>, prices: PriceHistory, now: Long): Double =
        attempts.sumOf { attemptMoney(it, relapses, prices, now) }

    fun totalSticks(attempts: List<Attempt>, relapses: List<SoftRelapse>, prices: PriceHistory, now: Long): Double =
        attempts.sumOf { attemptSticks(it, relapses, prices, now) }

    /** Whole cents for display, rounded down (never shows money not yet saved). */
    fun toCents(money: Double): Long = floor(money * 100 + 1e-6).toLong()
}
