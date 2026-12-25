package com.androgent.nova.system

import org.junit.Assert.assertEquals
import org.junit.Test

class SafeCalculatorTest {
    @Test
    fun evaluatesPrecedenceAndParens() {
        assertEquals(60.0, SafeCalculator.evaluate("(12 + 8) * 3"), 0.0001)
        assertEquals(14.0, SafeCalculator.evaluate("2 + 3 * 4"), 0.0001)
    }
}
