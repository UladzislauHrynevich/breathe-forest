package com.uladzislau.breatheforest.domain

import kotlin.math.ceil
import kotlin.math.max

/** "Maybe start over?" rule: any rolling 7 days with more than 2 packs bought or smoked. */
object RestartRule {
    const val WINDOW_MS = 7 * MS_PER_DAY
    const val MAX_PACKS = 2

    data class WindowStats(val packs: Int, val sticks: Int)

    /**
     * Checks every 7-day window that contains [newRelapse]. Returns the worst violating window, or null.
     * Smoked sticks count all sources (bummed, own, pack) so the rule cannot be dodged.
     */
    fun check(attemptRelapses: List<SoftRelapse>, newRelapse: SoftRelapse, prices: PriceHistory): WindowStats? {
        val all = (attemptRelapses.filter { it.id != newRelapse.id } + newRelapse)
        val sticksLimit = MAX_PACKS * prices.at(newRelapse.occurredAt).sticksPerPack
        // The worst window containing the new relapse starts at one of the relapses in (new - 7d, new].
        return all.map { it.occurredAt }
            .filter { it <= newRelapse.occurredAt && it > newRelapse.occurredAt - WINDOW_MS }
            .map { s ->
                val inWindow = all.filter { it.occurredAt >= s && it.occurredAt < s + WINDOW_MS }
                WindowStats(
                    packs = inWindow.filter { it.source == RelapseSource.PACK }.sumOf { it.packs },
                    sticks = inWindow.sumOf { it.sticks },
                )
            }
            .filter { it.packs > MAX_PACKS || it.sticks > sticksLimit }
            .maxWithOrNull(compareBy({ it.packs }, { it.sticks }))
    }
}

/** Money milestones: 10, 25, 50, 100, 200, 300, 500, 750, 1000, then every 500. */
object Milestones {
    private val fixed = listOf(10L, 25, 50, 100, 200, 300, 500, 750, 1000)

    /** Amount of milestone [i] in cents. */
    fun amountCents(i: Int): Long =
        100 * if (i < fixed.size) fixed[i] else 1000 + 500L * (i - fixed.size + 1)

    private fun all() = generateSequence(0) { it + 1 }.map(::amountCents)

    /** Reached but not yet sent milestones, ascending. Notify about the last one, mark all as sent. */
    fun due(savedCents: Long, sent: Set<Long>): List<Long> =
        all().takeWhile { it <= savedCents }.filter { it !in sent }.toList()

    /** The next milestone above the current amount that was not sent in this attempt. */
    fun next(savedCents: Long, sent: Set<Long>): Long =
        all().first { it > savedCents && it !in sent }

    /** When [targetCents] will be reached if nothing changes, or null if money does not grow. */
    fun reachTime(targetCents: Long, savedNow: Double, moneyPerMs: Double, now: Long): Long? {
        if (moneyPerMs <= 0) return null
        val need = targetCents / 100.0 - savedNow
        return now + max(0L, ceil(need / moneyPerMs).toLong())
    }
}

/** Equivalents ("you saved = 3 jars of Nutella") with item price history. */
object Equivalents {
    class ItemPrices(prices: List<EquivalentPrice>) {
        val prices = prices.sortedBy { it.effectiveAt }

        init {
            require(this.prices.isNotEmpty()) { "item has no price" }
        }

        /** Money saved before the item existed converts at its first price. */
        fun at(t: Long): Double = (prices.lastOrNull { it.effectiveAt <= t } ?: prices.first()).priceCents / 100.0

        fun cutsIn(from: Long, to: Long) = prices.map { it.effectiveAt }.filter { it > from && it < to }
    }

    /** Units of the item for one attempt. Each period converts at the price of that period. Never below 0. */
    fun forAttempt(
        attempt: Attempt,
        relapses: List<SoftRelapse>,
        prices: PriceHistory,
        item: ItemPrices,
        now: Long,
    ): Double {
        val start = attempt.startAt
        val end = Savings.attemptEnd(attempt, now)
        val earned = integrate(start, end, prices.cutsIn(start, end) + item.cutsIn(start, end)) { a, b ->
            Savings.earned(prices, a, b) / item.at(a)
        }
        val spent = relapses.filter { it.attemptId == attempt.id && it.occurredAt <= end }
            .sumOf { Savings.relapseCost(it, prices) / item.at(it.occurredAt) }
        return max(0.0, earned - spent)
    }

    /** All-time total: sum of what each attempt showed. */
    fun total(
        attempts: List<Attempt>,
        relapses: List<SoftRelapse>,
        prices: PriceHistory,
        item: ItemPrices,
        now: Long,
    ): Double = attempts.sumOf { forAttempt(it, relapses, prices, item, now) }

    /** Piece items: whole count and progress to the next piece. */
    fun pieces(value: Double): Pair<Long, Double> {
        val whole = (value + 1e-9).toLong()
        return whole to (value - whole).coerceIn(0.0, 1.0)
    }
}

/** Anti-abuse limits on editing history. */
object EditRules {
    const val EDIT_WINDOW_MS = 24 * MS_PER_HOUR
    const val BACKDATE_MS = 24 * MS_PER_HOUR

    /** Remaining time to edit/delete a soft relapse; <= 0 means locked. */
    fun relapseEditableFor(r: SoftRelapse, now: Long): Long = r.createdAt + EDIT_WINDOW_MS - now

    /**
     * A soft relapse time must be inside the current attempt, not in the future,
     * and at most 24 h before the moment it is recorded ([recordedAt]).
     */
    fun isValidRelapseTime(t: Long, attempt: Attempt, recordedAt: Long, now: Long): Boolean =
        t <= now && t >= attempt.startAt && t >= recordedAt - BACKDATE_MS && attempt.endAt == null

    fun canEditAttemptStart(attempt: Attempt, now: Long): Boolean =
        attempt.endAt == null && now - attempt.createdAt < EDIT_WINDOW_MS

    /** New start: not before the previous attempt ended, not in the future, not after its own relapses. */
    fun isValidAttemptStart(newStart: Long, previousEnd: Long?, earliestRelapse: Long?, now: Long): Boolean =
        newStart <= now && (previousEnd == null || newStart >= previousEnd) &&
            (earliestRelapse == null || newStart <= earliestRelapse)
}

/** Detects the phone clock being moved, so the timer and savings cannot jump. */
object ClockGuard {
    const val TOLERANCE_MS = MS_PER_HOUR

    enum class Warning { MOVED_BACK, MOVED_FORWARD }

    /** Last trusted wall time and the elapsedRealtime read at the same moment. */
    data class Anchor(val wall: Long, val elapsed: Long)

    data class Result(val trustedNow: Long, val warning: Warning?, val anchor: Anchor)

    fun check(prev: Anchor?, wallNow: Long, elapsedNow: Long): Result {
        if (prev == null) return Result(wallNow, null, Anchor(wallNow, elapsedNow))
        // elapsedRealtime restarts at boot, so a smaller value means the phone rebooted.
        val sameBoot = elapsedNow >= prev.elapsed
        val expected = if (sameBoot) prev.wall + (elapsedNow - prev.elapsed) else null
        val trusted: Long
        val warning: Warning?
        when {
            expected != null && wallNow < expected - TOLERANCE_MS -> {
                trusted = expected
                warning = Warning.MOVED_BACK
            }
            expected == null && wallNow < prev.wall - TOLERANCE_MS -> {
                trusted = prev.wall
                warning = Warning.MOVED_BACK
            }
            expected != null && wallNow > expected + TOLERANCE_MS -> {
                trusted = wallNow
                warning = Warning.MOVED_FORWARD
            }
            else -> {
                trusted = max(wallNow, prev.wall)
                warning = null
            }
        }
        return Result(trusted, warning, Anchor(trusted, elapsedNow))
    }
}
