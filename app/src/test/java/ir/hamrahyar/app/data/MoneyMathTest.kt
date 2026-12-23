package ir.hamrahyar.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyMathTest {
    @Test
    fun sumsOrdinaryAmountsExactly() {
        assertEquals(125_000L, MoneyMath.sum(listOf(50_000L, 25_000L, 50_000L)))
    }

    @Test
    fun sumSaturatesAtLongMaximumInsteadOfWrapping() {
        assertEquals(Long.MAX_VALUE, MoneyMath.sum(listOf(Long.MAX_VALUE, 1L)))
    }

    @Test
    fun sumSaturatesAtLongMinimumInsteadOfWrapping() {
        assertEquals(Long.MIN_VALUE, MoneyMath.sum(listOf(Long.MIN_VALUE, -1L)))
    }

    @Test
    fun subtractSaturatesWhenResultExceedsLongRange() {
        assertEquals(Long.MAX_VALUE, MoneyMath.subtract(Long.MAX_VALUE, -1L))
        assertEquals(Long.MIN_VALUE, MoneyMath.subtract(Long.MIN_VALUE, 1L))
    }
}
