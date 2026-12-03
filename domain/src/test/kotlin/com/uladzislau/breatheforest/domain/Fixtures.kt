package com.uladzislau.breatheforest.domain

const val T0 = 1_700_000_000_000L

fun day(d: Double): Long = T0 + (d * MS_PER_DAY).toLong()

/** 10 € per pack of 20, 20 sticks a day: 10 € and 20 sticks per day, a tree (N=50) every 2.5 days. */
val basePrices = PriceHistory(listOf(PriceChange(T0, 1000, 20, 20)))

fun attempt(id: Long, start: Long, end: Long? = null, number: Int = id.toInt(), created: Long = start) =
    Attempt(id, number, start, end, created)

var nextRelapseId = 1L

fun relapse(
    at: Long,
    sticks: Int = 1,
    source: RelapseSource = RelapseSource.BUMMED,
    packs: Int = 0,
    attemptId: Long = 1,
    created: Long = at,
) = SoftRelapse(nextRelapseId++, attemptId, at, created, sticks, source, packs)

/** Growth/reach times are rounded up to whole milliseconds. */
fun assertNear(expected: Long, actual: Long, tolerance: Long = 2) =
    org.junit.Assert.assertTrue("expected $expected but was $actual", kotlin.math.abs(expected - actual) <= tolerance)
