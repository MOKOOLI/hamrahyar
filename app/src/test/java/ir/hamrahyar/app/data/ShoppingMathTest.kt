package ir.hamrahyar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShoppingMathTest {
    @Test
    fun lineTotalMultipliesQuantityAndUnitPrice() {
        assertEquals(125_000L, ShoppingMath.lineTotal(5, 25_000L))
        assertEquals(0L, ShoppingMath.lineTotal(0, 25_000L))
        assertEquals(0L, ShoppingMath.lineTotal(2, null))
    }

    @Test
    fun lineTotalAndListTotalSaturateInsteadOfOverflowing() {
        assertEquals(Long.MAX_VALUE, ShoppingMath.lineTotal(Long.MAX_VALUE, 2L))
        val items = listOf(
            item(quantity = Long.MAX_VALUE, price = 2L),
            item(quantity = 1L, price = 1L)
        )
        assertEquals(Long.MAX_VALUE, ShoppingMath.total(items))
    }

    @Test
    fun purchasedOnlyTotalAndRemainingCountAreConsistent() {
        val items = listOf(
            item(name = "نان", quantity = 2, price = 10_000, purchased = true),
            item(name = "شیر", quantity = 1, price = 35_000, purchased = false)
        )
        assertEquals(55_000L, ShoppingMath.total(items))
        assertEquals(20_000L, ShoppingMath.total(items, purchasedOnly = true))
        assertEquals(1, ShoppingMath.remainingCount(items))
    }

    @Test
    fun exactTotalRejectsIncompleteAndOverflowingAmounts() {
        assertEquals(
            30_000L,
            ShoppingMath.totalOrNull(
                listOf(item(quantity = 2, price = 15_000, purchased = true)),
                purchasedOnly = true
            )
        )
        assertNull(
            ShoppingMath.totalOrNull(
                listOf(item(quantity = Long.MAX_VALUE, price = 2, purchased = true)),
                purchasedOnly = true
            )
        )
        assertNull(
            ShoppingMath.totalOrNull(
                listOf(item(quantity = 1, price = null, purchased = true)),
                purchasedOnly = true
            )
        )
    }

    @Test
    fun countsPurchasedItemsWithoutPositivePrices() {
        val items = listOf(
            item(name = "قیمت‌دار", quantity = 1, price = 12_000, purchased = true),
            item(name = "بدون قیمت", quantity = 2, price = null, purchased = true),
            item(name = "قیمت صفر", quantity = 1, price = 0, purchased = true),
            item(name = "خریداری‌نشده", quantity = 1, price = null, purchased = false)
        )
        assertEquals(2, ShoppingMath.unpricedPurchasedCount(items))
    }

    private fun item(
        name: String = "کالا",
        quantity: Long,
        price: Long?,
        purchased: Boolean = false
    ) = ShoppingItemEntity(
        listId = 1,
        name = name,
        quantity = quantity,
        unitPriceToman = price,
        isPurchased = purchased
    )
}
