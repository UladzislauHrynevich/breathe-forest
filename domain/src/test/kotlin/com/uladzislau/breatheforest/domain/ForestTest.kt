package com.uladzislau.breatheforest.domain

import com.uladzislau.breatheforest.domain.TreeState.HEALTHY
import com.uladzislau.breatheforest.domain.TreeState.SICK
import com.uladzislau.breatheforest.domain.TreeState.WITHERED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForestTest {
    private val a = attempt(1, T0)
    private fun forest(rs: List<SoftRelapse>, now: Long, attempts: List<Attempt> = listOf(a)) =
        ForestEngine.compute(attempts, rs, basePrices, 50, now)

    private fun Forest.states() = trees.map { it.state }

    @Test fun `a tree grows every N sticks`() {
        val f = forest(emptyList(), day(7.6)) // 152 sticks
        assertEquals(3, f.trees.size)
        assertEquals(48, f.sticksToNext)
        assertEquals(0.04, f.progress, 1e-6)
        assertNear(day(2.5), f.trees[0].grownAt)
        assertTrue(f.trees.all { it.state == HEALTHY && it.attemptNumber == 1 })
    }

    @Test fun `relapse below the threshold keeps the grown tree`() {
        val f = forest(listOf(relapse(day(2.6), sticks = 10)), day(2.6)) // 52 - 10 = 42 sticks
        assertEquals(1, f.trees.size)
        assertEquals(58, f.sticksToNext)
        assertEquals(0.0, f.progress, 1e-9)
        assertEquals(SICK, f.trees[0].state)
    }

    @Test fun `backdated relapse cannot remove a tree that already grew`() {
        // occurred just before the tree, recorded after it: the tree stays, and gets sick by chronology
        val f = forest(listOf(relapse(day(2.45), sticks = 10, created = day(2.6))), day(2.6))
        assertEquals(1, f.trees.size)
        assertEquals(listOf(SICK), f.states())
        // at 2.45 there was no healthy tree, so the penalty went to the next tree: tree 1
        assertEquals(f.trees[0].grownAt + ForestEngine.RECOVERY_MS, f.trees[0].recoversAt)
    }

    @Test fun `sick tree recovers after 72 hours without relapses`() {
        val rs = listOf(relapse(day(2.6)))
        assertEquals(SICK, forest(rs, day(5.59)).trees[0].state)
        val f = forest(rs, day(2.6) + ForestEngine.RECOVERY_MS)
        assertEquals(HEALTHY, f.trees[0].state)
        assertEquals(day(2.6) + ForestEngine.RECOVERY_MS, f.trees[0].stateSince)
        assertNull(f.trees[0].recoversAt)
    }

    @Test fun `relapse while sick withers it and the next healthy gets sick`() {
        val rs = listOf(relapse(day(5.2)), relapse(day(6.0)))
        assertEquals(listOf(HEALTHY, SICK), forest(rs.take(1), day(5.3)).states())
        val f = forest(rs, day(6.1))
        assertEquals(listOf(SICK, WITHERED), f.states())
        assertEquals(day(6.0) + ForestEngine.RECOVERY_MS, f.trees[0].recoversAt)
    }

    @Test fun `sick then recovered then sick again`() {
        val rs = listOf(relapse(day(2.6)), relapse(day(10.0)))
        val f = forest(rs, day(10.1))
        // tree 1 recovered at 5.6; at day 10 the last healthy (tree 3) gets sick
        assertEquals(listOf(HEALTHY, HEALTHY, SICK, HEALTHY).take(f.trees.size), f.states())
    }

    @Test fun `relapse with no healthy trees makes the next tree grow sick`() {
        val f = forest(listOf(relapse(day(1.0))), day(3.0)) // 51 sticks needed => grows at 2.55
        assertEquals(1, f.trees.size)
        assertEquals(SICK, f.trees[0].state)
        assertEquals(f.trees[0].grownAt + ForestEngine.RECOVERY_MS, f.trees[0].recoversAt)
        assertTrue(forest(listOf(relapse(day(1.0))), day(2.0)).penaltyPending)
    }

    @Test fun `penalties without healthy trees do not stack`() {
        val f = forest(listOf(relapse(day(0.5)), relapse(day(1.0))), day(5.5)) // 2 sticks lost
        assertEquals(listOf(SICK, HEALTHY), f.states())
    }

    @Test fun `last healthy sick tree withers on relapse and the penalty moves forward`() {
        val rs = listOf(relapse(day(2.6)), relapse(day(3.0)))
        val f = forest(rs, day(3.1))
        assertEquals(listOf(WITHERED), f.states())
        assertTrue(f.penaltyPending)
    }

    @Test fun `full relapse withers everything and the next attempt continues numbering`() {
        val attempts = listOf(attempt(1, T0, day(5.2)), attempt(2, day(5.2)))
        val rs = listOf(relapse(day(5.0)))
        val f = forest(rs, day(8.0), attempts)
        assertEquals(listOf(WITHERED, WITHERED, HEALTHY), f.states())
        assertEquals(3, f.trees[2].number)
        assertEquals(2, f.trees[2].attemptNumber)
        assertFalse(f.penaltyPending)
    }

    @Test fun `several full relapses in a row keep all withered trees`() {
        val attempts = listOf(attempt(1, T0, day(3.0)), attempt(2, day(3.0), day(6.0)), attempt(3, day(6.0)))
        val f = forest(emptyList(), day(9.0), attempts)
        assertEquals(listOf(WITHERED, WITHERED, HEALTHY), f.states())
        assertEquals(listOf(1, 2, 3), f.trees.map { it.attemptNumber })
    }

    @Test fun `price change of sticks per day changes growth speed`() {
        val prices = PriceHistory(basePrices.changes + PriceChange(day(1.0), 1000, 20, 40))
        // 20 sticks on day 1, then 40/day: 50 reached at day 1.75
        val f = ForestEngine.compute(listOf(a), emptyList(), prices, 50, day(2.0))
        assertNear(day(1.75), f.trees.single().grownAt)
    }

    @Test fun `species are deterministic and varied`() {
        val first = (1..20).map(ForestEngine::species)
        assertEquals(first, (1..20).map(ForestEngine::species))
        assertEquals(Species.entries.toSet(), first.toSet())
    }

    @Test fun `forest is the same whatever order the history comes in`() {
        val rs = listOf(relapse(day(5.2)), relapse(day(6.0)), relapse(day(2.6)))
        assertEquals(forest(rs, day(9.0)), forest(rs.reversed(), day(9.0)))
    }
}
