package ir.hamrahyar.app.data

import java.math.BigInteger

/** Overflow-safe integer arithmetic for monetary values stored as Long Toman. */
object MoneyMath {
    private val min = BigInteger.valueOf(Long.MIN_VALUE)
    private val max = BigInteger.valueOf(Long.MAX_VALUE)

    fun sum(values: Iterable<Long>): Long {
        val total = values.fold(BigInteger.ZERO) { acc, value ->
            acc.add(BigInteger.valueOf(value))
        }
        return total.coerceToLong()
    }

    fun subtract(left: Long, right: Long): Long =
        BigInteger.valueOf(left).subtract(BigInteger.valueOf(right)).coerceToLong()

    private fun BigInteger.coerceToLong(): Long = when {
        this > max -> Long.MAX_VALUE
        this < min -> Long.MIN_VALUE
        else -> toLong()
    }
}
