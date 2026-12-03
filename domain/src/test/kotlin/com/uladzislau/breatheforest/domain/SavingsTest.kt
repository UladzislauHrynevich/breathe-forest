package com.uladzislau.breatheforest.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SavingsTest {
    private val a = attempt(1, T0)

    @Test fun `two days without smoking`() {
        assertEquals(20.0, Savings.attemptMoney(a, emptyList(), basePrices, day(2.0)), 1e-6)
        assertEquals(40.0, Savings.attemptSticks(a, emptyList(), basePrices, day(2.0)), 1e-6)
    }

    @Test fun `pack price change mid attempt applies only from the change`() {
        val prices = PriceHistory(basePrices.changes + PriceChange(day(2.0), 1200, 20, 20))
        // 2 days at 10 €/day + 2 days at 12 €/day
        assertEquals(44.0, Savings.attemptMoney(a, emptyList(), prices, day(4.0)), 1e-6)
        // money before the change is not recalculated
        assertEquals(20.0, Savings.attemptMoney(a, emptyList(), prices, day(2.0)), 1e-6)
    }

    @Test fun `relapse costs by source`() {
        val rs = listOf(
            relapse(day(1.0), sticks = 2, source = RelapseSource.BUMMED),
            relapse(day(1.0), sticks = 3, source = RelapseSource.OWN),
            relapse(day(1.0), sticks = 5, source = RelapseSource.PACK, packs = 2),
        )
        assertEquals(listOf(0.0, 1.5, 20.0), rs.map { Savings.relapseCost(it, basePrices) })
        assertEquals(20.0 - 21.5, Savings.attemptMoney(a, rs, basePrices, day(2.0)), 1e-6)
        assertEquals(40.0 - 10, Savings.attemptSticks(a, rs, basePrices, day(2.0)), 1e-6)
    }

    @Test fun `relapse cost uses the price at the moment it happened`() {
        val prices = PriceHistory(basePrices.changes + PriceChange(day(2.0), 1200, 20, 20))
        assertEquals(10.0, Savings.relapseCost(relapse(day(1.0), source = RelapseSource.PACK, packs = 1), prices), 1e-9)
        assertEquals(12.0, Savings.relapseCost(relapse(day(3.0), source = RelapseSource.PACK, packs = 1), prices), 1e-9)
    }

    @Test fun `savings can be negative`() {
        val rs = listOf(relapse(day(0.5), sticks = 1, source = RelapseSource.PACK, packs = 3))
        assertEquals(10.0 - 30.0, Savings.attemptMoney(a, rs, basePrices, day(1.0)), 1e-6)
        assertEquals(-2000, Savings.toCents(Savings.attemptMoney(a, rs, basePrices, day(1.0))))
    }

    @Test fun `backdated relapse is subtracted`() {
        val rs = listOf(relapse(day(2.5), sticks = 4, source = RelapseSource.OWN, created = day(3.0)))
        assertEquals(30.0 - 2.0, Savings.attemptMoney(a, rs, basePrices, day(3.0)), 1e-6)
    }

    @Test fun `several full relapses in a row`() {
        val attempts = listOf(
            attempt(1, T0, day(1.0)),
            attempt(2, day(1.0), day(1.1)),
            attempt(3, day(1.1), day(1.2)),
            attempt(4, day(1.2)),
        )
        assertEquals(10.0, Savings.attemptMoney(attempts[0], emptyList(), basePrices, day(5.0)), 1e-6)
        assertEquals(1.0, Savings.attemptMoney(attempts[1], emptyList(), basePrices, day(5.0)), 1e-6)
        assertEquals(8.0, Savings.attemptMoney(attempts[3], emptyList(), basePrices, day(2.0)), 1e-6)
        assertEquals(20.0, Savings.totalMoney(attempts, emptyList(), basePrices, day(2.0)), 1e-6)
    }

    @Test fun `cents round down`() {
        assertEquals(1247, Savings.toCents(12.4799))
        assertEquals(1250, Savings.toCents(12.5))
    }
}
