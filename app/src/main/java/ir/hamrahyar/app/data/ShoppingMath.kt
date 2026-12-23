package ir.hamrahyar.app.data

import java.math.BigInteger

/** Overflow-safe totals for integer Toman prices and item quantities. */
object ShoppingMath {
    private val max = BigInteger.valueOf(Long.MAX_VALUE)

    fun lineTotal(quantity: Long, unitPriceToman: Long?): Long {
        if (quantity <= 0L || unitPriceToman == null || unitPriceToman <= 0L) return 0L
        return BigInteger.valueOf(quantity)
            .multiply(BigInteger.valueOf(unitPriceToman))
            .coerceAtMost(max)
            .toLong()
    }

    fun total(items: Iterable<ShoppingItemEntity>, purchasedOnly: Boolean = false): Long {
        val sum = items.asSequence()
            .filter { !purchasedOnly || it.isPurchased }
            .fold(BigInteger.ZERO) { acc, item ->
                acc.add(BigInteger.valueOf(lineTotal(item.quantity, item.unitPriceToman)))
            }
        return sum.coerceAtMost(max).toLong()
    }

    fun remainingCount(items: Iterable<ShoppingItemEntity>): Int =
        items.count { !it.isPurchased }

    /** Purchased items without a positive unit price cannot be fully posted to finance. */
    fun unpricedPurchasedCount(items: Iterable<ShoppingItemEntity>): Int =
        items.count { it.isPurchased && (it.unitPriceToman == null || it.unitPriceToman <= 0L) }
}
