package com.uladzislau.breatheforest.domain

import com.uladzislau.breatheforest.domain.ClockGuard.Anchor
import com.uladzislau.breatheforest.domain.ClockGuard.Warning
import com.uladzislau.breatheforest.domain.RelapseSource.BUMMED
import com.uladzislau.breatheforest.domain.RelapseSource.OWN
import com.uladzislau.breatheforest.domain.RelapseSource.PACK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RestartRuleTest {
    private fun check(rs: List<SoftRelapse>) = RestartRule.check(rs.dropLast(1), rs.last(), basePrices)

    @Test fun `two packs is fine, three packs triggers`() {
        val two = listOf(relapse(day(1.0), source = PACK, packs = 1), relapse(day(3.0), source = PACK, packs = 1))
        assertNull(check(two))
        val three = two + relapse(day(6.0), sticks = 2, source = PACK, packs = 1)
        assertEquals(RestartRule.WindowStats(packs = 3, sticks = 4), check(three))
    }

    @Test fun `more than two packs worth of sticks via bummed triggers`() {
        val rs = (0 until 41).map { relapse(day(1.0 + it * 0.1), source = BUMMED) } // 41 sticks > 40
        assertEquals(RestartRule.WindowStats(packs = 0, sticks = 41), check(rs))
        assertNull(check(rs.dropLast(1)))
    }

    @Test fun `own and bummed sticks are counted together`() {
        val rs = listOf(relapse(day(1.0), sticks = 20, source = OWN), relapse(day(2.0), sticks = 21, source = BUMMED))
        assertEquals(41, check(rs)!!.sticks)
    }

    @Test fun `rolling window crosses calendar weeks`() {
        // Sat, Sun, Mon, Tue of two different calendar weeks: still within 7 days
        val rs = listOf(
            relapse(day(5.0), source = PACK, packs = 1),
            relapse(day(6.0), source = PACK, packs = 1),
            relapse(day(8.0), source = PACK, packs = 1),
        )
        assertEquals(3, check(rs)!!.packs)
    }

    @Test fun `packs further apart than 7 days do not trigger`() {
        val rs = listOf(
            relapse(day(0.0), source = PACK, packs = 1),
            relapse(day(4.0), source = PACK, packs = 1),
            relapse(day(7.0), source = PACK, packs = 1), // exactly 7 days after the first
        )
        assertNull(check(rs))
    }

    @Test fun `a backdated relapse is checked against windows around its own time`() {
        val rs = listOf(
            relapse(day(1.0), source = PACK, packs = 2),
            relapse(day(9.0), source = PACK, packs = 2),
            relapse(day(7.5), source = PACK, packs = 1, created = day(8.0)),
        )
        assertEquals(3, check(rs)!!.packs)
    }
}

class MilestonesTest {
    @Test fun `milestone ladder`() {
        assertEquals(
            listOf(10L, 25, 50, 100, 200, 300, 500, 750, 1000, 1500, 2000, 2500).map { it * 100 },
            (0 until 12).map(Milestones::amountCents),
        )
    }

    @Test fun `due and next`() {
        assertEquals(listOf(1000L, 2500L), Milestones.due(3000, emptySet()))
        assertEquals(5000L, Milestones.next(3000, emptySet()))
    }

    @Test fun `milestones do not fire twice after dropping below and rising again`() {
        val sent = setOf(1000L, 2500L)
        // a relapse dropped savings to 20 €, then they grew back to 30 €
        assertEquals(emptyList<Long>(), Milestones.due(3000, sent))
        assertEquals(5000L, Milestones.next(2000, sent))
    }

    @Test fun `reach time`() {
        val perMs = basePrices.at(T0).moneyPerMs // 10 €/day
        assertNear(day(1.0), Milestones.reachTime(1000, 0.0, perMs, T0)!!)
        assertNear(day(4.0), Milestones.reachTime(2500, -15.0, perMs, T0)!!)
        assertNull(Milestones.reachTime(1000, 0.0, 0.0, T0))
    }
}

class EquivalentsTest {
    private val a = attempt(1, T0)
    private fun item(vararg prices: Pair<Long, Long>) =
        Equivalents.ItemPrices(prices.map { EquivalentPrice(1, it.first, it.second) })

    @Test fun `piece item shows whole count and progress`() {
        val nutella = item(T0 to 400) // 4 € a jar
        val v = Equivalents.forAttempt(a, emptyList(), basePrices, nutella, day(1.5)) // 15 €
        assertEquals(3.75, v, 1e-9)
        val (whole, progress) = Equivalents.pieces(v)
        assertEquals(3L, whole)
        assertEquals(0.75, progress, 1e-9)
    }

    @Test fun `weight item is fractional`() {
        val bananas = item(T0 to 240) // 2.40 €/kg
        assertEquals(4.1666, Equivalents.forAttempt(a, emptyList(), basePrices, bananas, day(1.0)), 1e-3)
    }

    @Test fun `item price change does not recalculate what was already saved`() {
        val nutella = item(T0 to 500, day(2.0) to 1000)
        assertEquals(4.0, Equivalents.forAttempt(a, emptyList(), basePrices, nutella, day(2.0)), 1e-9)
        // the next 2 days at the new price add 2 jars, the first 4 stay
        assertEquals(6.0, Equivalents.forAttempt(a, emptyList(), basePrices, nutella, day(4.0)), 1e-9)
    }

    @Test fun `item added mid attempt converts earlier savings at its first price`() {
        val ticket = item(day(3.0) to 1000)
        assertEquals(3.0, Equivalents.forAttempt(a, emptyList(), basePrices, ticket, day(3.0)), 1e-9)
    }

    @Test fun `relapse subtracts at the item price at the relapse time`() {
        val nutella = item(T0 to 500, day(2.0) to 1000)
        val rs = listOf(relapse(day(3.0), source = PACK, packs = 1)) // 10 € at 10 €/jar = 1 jar
        assertEquals(5.0, Equivalents.forAttempt(a, rs, basePrices, nutella, day(4.0)), 1e-9)
    }

    @Test fun `negative savings show zero`() {
        val rs = listOf(relapse(day(0.1), source = PACK, packs = 3))
        assertEquals(0.0, Equivalents.forAttempt(a, rs, basePrices, item(T0 to 400), day(1.0)), 0.0)
    }
}

class EditRulesTest {
    private val a = attempt(1, T0)

    @Test fun `relapse is editable for 24 hours`() {
        val r = relapse(day(1.0))
        assertEquals(5 * MS_PER_HOUR, EditRules.relapseEditableFor(r, day(1.0) + 19 * MS_PER_HOUR))
        assertTrue(EditRules.relapseEditableFor(r, day(2.0)) <= 0)
    }

    @Test fun `relapse time limits`() {
        val now = day(5.0)
        assertTrue(EditRules.isValidRelapseTime(day(4.5), a, now, now))
        assertFalse(EditRules.isValidRelapseTime(now + 1, a, now, now)) // future
        assertFalse(EditRules.isValidRelapseTime(day(3.9), a, now, now)) // more than 24 h back
        assertFalse(EditRules.isValidRelapseTime(T0 - 1, attempt(1, T0, created = T0), T0 + 1, T0 + 1)) // before attempt
        assertFalse(EditRules.isValidRelapseTime(day(4.5), attempt(1, T0, end = day(4.8)), now, now)) // ended attempt
    }

    @Test fun `attempt start editable for 24 hours, not before previous end, not in future`() {
        val cur = attempt(2, day(3.0), created = day(3.0))
        assertTrue(EditRules.canEditAttemptStart(cur, day(3.9)))
        assertFalse(EditRules.canEditAttemptStart(cur, day(4.1)))
        assertFalse(EditRules.isValidAttemptStart(day(2.9), day(3.0), null, day(3.5)))
        assertFalse(EditRules.isValidAttemptStart(day(3.6), day(3.0), null, day(3.5)))
        assertFalse(EditRules.isValidAttemptStart(day(3.4), day(3.0), day(3.2), day(3.5)))
        assertTrue(EditRules.isValidAttemptStart(day(3.1), day(3.0), day(3.2), day(3.5)))
    }
}

class ClockGuardTest {
    private val h = MS_PER_HOUR

    @Test fun `normal run`() {
        val r = ClockGuard.check(Anchor(T0, 1000), T0 + 5 * h, 1000 + 5 * h)
        assertEquals(T0 + 5 * h, r.trustedNow)
        assertNull(r.warning)
    }

    @Test fun `clock moved back in the same boot keeps real elapsed time`() {
        val r = ClockGuard.check(Anchor(T0, 1000), T0 - 48 * h, 1000 + 2 * h)
        assertEquals(Warning.MOVED_BACK, r.warning)
        assertEquals(T0 + 2 * h, r.trustedNow)
    }

    @Test fun `clock moved back after reboot freezes at the last trusted moment`() {
        val r = ClockGuard.check(Anchor(T0, 50 * h), T0 - 48 * h, 10)
        assertEquals(Warning.MOVED_BACK, r.warning)
        assertEquals(T0, r.trustedNow)
    }

    @Test fun `small backward drift is not a warning and does not go back`() {
        val r = ClockGuard.check(Anchor(T0, 1000), T0 - 10 * MS_PER_MINUTE, 1000)
        assertNull(r.warning)
        assertEquals(T0, r.trustedNow)
    }

    @Test fun `clock moved forward is warned`() {
        val r = ClockGuard.check(Anchor(T0, 1000), T0 + 30 * 24 * h, 1000 + h)
        assertEquals(Warning.MOVED_FORWARD, r.warning)
    }

    @Test fun `savings do not jump when the clock goes back`() {
        val a = attempt(1, T0)
        val before = Savings.attemptMoney(a, emptyList(), basePrices, day(2.0))
        val r = ClockGuard.check(Anchor(day(2.0), 0), day(1.0), 0)
        assertEquals(before, Savings.attemptMoney(a, emptyList(), basePrices, r.trustedNow), 1e-9)
    }
}
