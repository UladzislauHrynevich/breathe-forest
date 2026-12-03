package com.uladzislau.breatheforest.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InputTest {
    @Test fun prices() {
        assertEquals(950L, Input.priceCents("9.50"))
        assertEquals(950L, Input.priceCents(" 9,5 "))
        assertEquals(1200L, Input.priceCents("12"))
        assertNull(Input.priceCents("9.505"))
        assertNull(Input.priceCents("0"))
        assertNull(Input.priceCents("-3"))
        assertNull(Input.priceCents("abc"))
        assertNull(Input.priceCents(""))
    }

    @Test fun ints() {
        assertEquals(20, Input.intIn("20", 1..100))
        assertNull(Input.intIn("0", 1..100))
        assertNull(Input.intIn("1.5", 1..100))
    }
}
