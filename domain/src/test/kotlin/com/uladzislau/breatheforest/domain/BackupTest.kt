package com.uladzislau.breatheforest.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BackupTest {
    private val KEY = "test-key".toByteArray()

    private val data = BackupData(
        exportedAt = day(40.0),
        settings = BackupSettings("Vlad", "EUR", 80, "SYSTEM", true),
        attempts = listOf(
            Attempt(1, 1, T0, day(10.0), T0),
            Attempt(2, 2, day(10.0), null, day(10.0)),
        ),
        prices = listOf(PriceChange(T0, 1000, 20, 20), PriceChange(day(5.0), 1100, 20, 15)),
        relapses = listOf(
            SoftRelapse(1, 2, day(12.0), day(12.0), 3, RelapseSource.BUMMED, 0, RelapseReason.STRESS, "party \"quoted\" ✓"),
            SoftRelapse(2, 2, day(13.0), day(13.0), 20, RelapseSource.PACK, 1, null, null),
        ),
        declined = listOf(DeclinedProposal(1, 2, day(13.0), 3, 20)),
        items = listOf(EquivalentItem(1, "Nutella", EquivalentUnit.PIECE, true, 0, T0)),
        itemPrices = listOf(EquivalentPrice(1, T0, 450), EquivalentPrice(1, day(20.0), 500)),
        sentMilestones = listOf(SentMilestone(2, 1000, day(15.0))),
    )

    @Test fun exportThenImportGivesTheSameState() {
        assertEquals(data, Backup.decode(Backup.encode(data, KEY), KEY))
    }

    @Test fun sameStateGivesSameDerivedResults() {
        val back = Backup.decode(Backup.encode(data, KEY), KEY)!!
        val now = day(40.0)
        val p1 = PriceHistory(data.prices)
        val p2 = PriceHistory(back.prices)
        assertEquals(Savings.totalMoney(data.attempts, data.relapses, p1, now), Savings.totalMoney(back.attempts, back.relapses, p2, now), 0.0)
        assertEquals(
            ForestEngine.compute(data.attempts, data.relapses, p1, 80, now),
            ForestEngine.compute(back.attempts, back.relapses, p2, 80, now),
        )
    }

    @Test fun changedFileIsRejected() {
        val text = Backup.encode(data, KEY)
        // Move the quit date one day earlier by hand.
        val tampered = text.replaceFirst("\"startAt\": $T0", "\"startAt\": ${day(-1.0)}")
        check(tampered != text)
        assertNull(Backup.decode(tampered, KEY))
        assertNull(Backup.decode(text.replace("\"Vlad\"", "\"Vlad2\""), KEY))
    }

    @Test fun fileSignedWithAnotherKeyIsRejected() {
        assertNull(Backup.decode(Backup.encode(data, "other-key".toByteArray()), KEY))
    }

    @Test fun garbageIsRejected() {
        assertNull(Backup.decode("not json", KEY))
        assertNull(Backup.decode("{}", KEY))
        assertNull(Backup.decode("", KEY))
    }

    @Test fun inconsistentDataIsRejectedEvenWhenSigned() {
        val orphan = data.copy(relapses = data.relapses + data.relapses[0].copy(id = 9, attemptId = 99))
        assertNull(Backup.decode(Backup.encode(orphan, KEY), KEY))
        val twoOpen = data.copy(attempts = data.attempts.map { it.copy(endAt = null) })
        assertNull(Backup.decode(Backup.encode(twoOpen, KEY), KEY))
        assertNotNull(Backup.decode(Backup.encode(data, KEY), KEY))
    }
}
