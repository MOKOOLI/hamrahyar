package ir.hamrahyar.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ShoppingFilterTest {
    @Test
    fun filtersByNameOrCategoryAndReturnsAllForBlankQuery() {
        val items = listOf(
            item("شیر کم‌چرب", "لبنیات"),
            item("نان سنگک", "نان و غلات"),
            item("سیب", "میوه")
        )
        assertEquals(listOf(items[0]), ShoppingFilter.filter(items, "شیر"))
        assertEquals(listOf(items[2]), ShoppingFilter.filter(items, "میوه"))
        assertEquals(items, ShoppingFilter.filter(items, "  "))
    }

    @Test
    fun normalizesArabicLettersAndPersianSpacing() {
        val items = listOf(item("ماست پرچرب", "لبنیات"))
        assertEquals(items, ShoppingFilter.filter(items, "لبنيات"))
        assertEquals(items, ShoppingFilter.filter(items, "ماستپرچرب"))
        assertEquals(items, ShoppingFilter.filter(items, "ماست‌پرچرب"))
    }

    @Test
    fun supportsDeterministicPersianNameCategoryAndPriceSortingWithoutMutatingSource() {
        val expensive = item("شیر", "لبنیات").copy(unitPriceToman = 30_000L)
        val bread = item("نان", "نان").copy(unitPriceToman = 5_000L)
        val unspecified = item("چای", "نوشیدنی")
        val source = listOf(expensive, bread, unspecified)

        assertEquals(listOf(unspecified, expensive, bread), ShoppingFilter.sort(source, ShoppingSortOrder.NAME))
        assertEquals(listOf(expensive, bread, unspecified), ShoppingFilter.sort(source, ShoppingSortOrder.CATEGORY))
        assertEquals(listOf(bread, expensive, unspecified), ShoppingFilter.sort(source, ShoppingSortOrder.PRICE))
        assertEquals(source, ShoppingFilter.sort(source, ShoppingSortOrder.DEFAULT))
    }

    @Test
    fun unmatchedQueryReturnsEmptyList() {
        assertEquals(emptyList<ShoppingItemEntity>(), ShoppingFilter.filter(listOf(item("نان", "خوراک")), "دارو"))
    }

    private fun item(name: String, category: String) = ShoppingItemEntity(
        listId = 1L, name = name, category = category
    )
}
