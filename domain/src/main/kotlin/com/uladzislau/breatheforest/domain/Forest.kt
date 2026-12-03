package com.uladzislau.breatheforest.domain

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

enum class TreeState { HEALTHY, SICK, WITHERED }

enum class Species { SPRUCE, OAK, BIRCH, PINE, MAPLE }

data class Tree(
    /** 1-based, counted across all attempts. Also decides species and position. */
    val number: Int,
    val species: Species,
    val attemptNumber: Int,
    val grownAt: Long,
    val state: TreeState,
    /** When the current state began (for the change animation). */
    val stateSince: Long,
    /** Only for SICK trees. */
    val recoversAt: Long?,
)

data class Forest(
    val trees: List<Tree>,
    /** A soft relapse happened with no healthy tree: the next tree will grow sick. */
    val penaltyPending: Boolean,
    /** Sticks still needed for the next tree of the current attempt (0 when there is no current attempt). */
    val sticksToNext: Int,
    /** 0..1 progress toward the next tree. */
    val progress: Double,
) {
    val healthy get() = trees.count { it.state == TreeState.HEALTHY }
    val sick get() = trees.count { it.state == TreeState.SICK }
    val withered get() = trees.count { it.state == TreeState.WITHERED }
}

/**
 * The forest is never stored: it is replayed from attempts, soft relapses and price history.
 */
object ForestEngine {
    const val RECOVERY_MS = 72 * MS_PER_HOUR
    const val MIN_STICKS_PER_TREE = 50
    const val MAX_STICKS_PER_TREE = 100

    /** Deterministic pseudo-random species by tree number. */
    fun species(number: Int): Species {
        var x = number * -0x61c88647 // golden-ratio hash
        x = x xor (x ushr 15)
        return Species.entries[Math.floorMod(x, Species.entries.size)]
    }

    private class Growth(val times: List<Long>, val sticksNow: Double)

    /**
     * Growth times of the trees of one attempt. A relapse counts from the moment it was recorded,
     * and the tree count is the maximum ever reached, so trees never disappear.
     */
    private fun growth(attempt: Attempt, relapses: List<SoftRelapse>, prices: PriceHistory, n: Int, now: Long): Growth {
        val start = attempt.startAt
        val end = Savings.attemptEnd(attempt, now)
        val drops = relapses.filter { it.attemptId == attempt.id && it.createdAt <= end }
            .groupBy { max(it.createdAt, start) }
            .mapValues { (_, rs) -> rs.sumOf { it.sticks } }
        val times = mutableListOf<Long>()
        var v = -(drops[start] ?: 0).toDouble()
        var t = start
        for (p in (prices.cutsIn(start, end) + drops.keys + end).filter { it > start }.toSortedSet()) {
            val rate = prices.at(t).sticksPerMs
            while (rate > 0) {
                val need = (times.size + 1).toDouble() * n - v
                if (need > rate * (p - t)) break
                times += min(p, t + ceil(need / rate - 1e-9).toLong())
            }
            v += rate * (p - t)
            t = p
            v -= drops[p] ?: 0
        }
        return Growth(times, v)
    }

    fun compute(
        attempts: List<Attempt>,
        relapses: List<SoftRelapse>,
        prices: PriceHistory,
        sticksPerTree: Int,
        now: Long,
    ): Forest {
        val sorted = attempts.sortedBy { it.startAt }
        // Event kinds in processing order at equal times: tree grows, relapse, attempt ends.
        data class Event(val at: Long, val kind: Int, val tree: Int = -1)

        val grownAt = mutableListOf<Long>()
        val attemptOf = mutableListOf<Int>()
        val events = mutableListOf<Event>()
        var current: Growth? = null
        for (a in sorted) {
            val g = growth(a, relapses, prices, sticksPerTree, now)
            for (t in g.times) {
                events += Event(t, 0, grownAt.size)
                grownAt += t
                attemptOf += a.number
            }
            val end = Savings.attemptEnd(a, now)
            relapses.filter { it.attemptId == a.id && it.occurredAt in a.startAt..end }
                .forEach { events += Event(it.occurredAt, 1) }
            if (a.endAt != null) events += Event(a.endAt, 2) else current = g
        }
        events.sortWith(compareBy({ it.at }, { it.kind }))

        val count = grownAt.size
        val state = arrayOfNulls<TreeState>(count)
        val since = LongArray(count)
        val recovers = arrayOfNulls<Long>(count)
        var sick = -1
        var pending = false

        fun recoverIfDue(t: Long) {
            if (sick >= 0 && recovers[sick]!! <= t) {
                state[sick] = TreeState.HEALTHY
                since[sick] = recovers[sick]!!
                recovers[sick] = null
                sick = -1
            }
        }

        fun makeSick(i: Int, t: Long) {
            state[i] = TreeState.SICK
            since[i] = t
            recovers[i] = t + RECOVERY_MS
            sick = i
        }

        for (e in events) {
            recoverIfDue(e.at)
            when (e.kind) {
                0 -> {
                    state[e.tree] = TreeState.HEALTHY
                    since[e.tree] = e.at
                    if (pending) {
                        makeSick(e.tree, e.at)
                        pending = false
                    }
                }
                1 -> {
                    if (sick >= 0) {
                        state[sick] = TreeState.WITHERED
                        since[sick] = e.at
                        recovers[sick] = null
                        sick = -1
                    }
                    val last = (count - 1 downTo 0).firstOrNull { state[it] == TreeState.HEALTHY }
                    if (last != null) makeSick(last, e.at) else pending = true
                }
                2 -> {
                    for (i in 0 until count) if (state[i] != null && state[i] != TreeState.WITHERED) {
                        state[i] = TreeState.WITHERED
                        since[i] = e.at
                        recovers[i] = null
                    }
                    sick = -1
                    pending = false // the full relapse already punishes; a new attempt starts clean
                }
            }
        }
        recoverIfDue(now)

        val trees = (0 until count).map {
            Tree(it + 1, species(it + 1), attemptOf[it], grownAt[it], state[it]!!, since[it], recovers[it])
        }
        val cur = current
        val toNext: Int
        val progress: Double
        if (cur == null) {
            toNext = 0
            progress = 0.0
        } else {
            val target = (cur.times.size + 1).toDouble() * sticksPerTree
            toNext = max(1, ceil(target - cur.sticksNow - 1e-9).toInt())
            progress = ((cur.sticksNow - (target - sticksPerTree)) / sticksPerTree).coerceIn(0.0, 1.0)
        }
        return Forest(trees, pending, toNext, progress)
    }
}
