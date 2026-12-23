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
    fun normalizesArabicLettersAndPersianHalfSpace() {
        val items = listOf(item("ماست پرچرب", "لبنیات"))
        assertEquals(items, ShoppingFilter.filter(items, "لبنيات"))
        assertEquals(items, ShoppingFilter.filter(items, "ماستپرچرب"))
    }

    @Test
    fun unmatchedQueryReturnsEmptyList() {
        assertEquals(emptyList<ShoppingItemEntity>(), ShoppingFilter.filter(listOf(item("نان", "خوراک")), "دارو"))
    }

    private fun item(name: String, category: String) = ShoppingItemEntity(
        listId = 1L, name = name, category = category
    )
}
