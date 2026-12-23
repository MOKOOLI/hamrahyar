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
    fun remainingBalanceNeverWrapsAround() {
        assertEquals(0L, MoneyMath.remainingBalance(Long.MIN_VALUE, Long.MAX_VALUE))
        assertEquals(10L, MoneyMath.remainingBalance(20L, 10L))
    }

    @Test
    fun outstandingTotalIncludesPaymentsWithoutIntermediateOverflow() {
        val obligations = listOf(
            ObligationEntity(id = 1, title = "بدهی اول", amountToman = Long.MAX_VALUE, kind = "بدهی"),
            ObligationEntity(id = 2, title = "بدهی دوم", amountToman = 20L, kind = "بدهی")
        )
        val payments = listOf(
            ObligationPaymentEntity(id = 1, obligationId = 1, amountToman = Long.MAX_VALUE - 10L, paidAtMillis = 1L)
        )
        assertEquals(30L, MoneyMath.outstandingTotal(obligations, payments))
    }

    @Test
    fun outstandingTotalDoesNotBecomeNegativeForOverpaidObligation() {
        val obligations = listOf(
            ObligationEntity(id = 7, title = "تعهد", amountToman = 100L, kind = "بدهی")
        )
        val payments = listOf(
            ObligationPaymentEntity(id = 1, obligationId = 7, amountToman = 120L, paidAtMillis = 1L)
        )
        assertEquals(0L, MoneyMath.outstandingTotal(obligations, payments))
    }

    @Test
    fun outstandingTotalSaturatesOnlyAfterExactAggregate() {
        val obligations = listOf(
            ObligationEntity(id = 1, title = "بدهی اول", amountToman = Long.MAX_VALUE, kind = "بدهی"),
            ObligationEntity(id = 2, title = "بدهی دوم", amountToman = 1L, kind = "بدهی")
        )
        assertEquals(Long.MAX_VALUE, MoneyMath.outstandingTotal(obligations, emptyList()))
    }

    @Test
    fun subtractSaturatesWhenResultExceedsLongRange() {
        assertEquals(Long.MAX_VALUE, MoneyMath.subtract(Long.MAX_VALUE, -1L))
        assertEquals(Long.MIN_VALUE, MoneyMath.subtract(Long.MIN_VALUE, 1L))
    }
}
