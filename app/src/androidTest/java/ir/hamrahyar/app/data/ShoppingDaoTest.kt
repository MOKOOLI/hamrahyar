package ir.hamrahyar.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class ShoppingDaoTest {
    @Test
    fun updatingShoppingItemPersistsAllEditableFields() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "shopping-edit-" + UUID.randomUUID() + ".db"
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            val listId = database.shoppingDao().insertList(ShoppingListEntity(name = "خرید روزانه"))
            val itemId = database.shoppingDao().insertItem(
                ShoppingItemEntity(listId = listId, name = "شیر", quantity = 1, unitPriceToman = 20_000)
            )
            val original = database.shoppingDao().getItems(listId).single()
            database.shoppingDao().updateItem(
                original.copy(
                    name = "شیر کم‌چرب",
                    quantity = 2,
                    unit = "بطری",
                    unitPriceToman = 25_000,
                    category = "لبنیات",
                    updatedAtMillis = 1234L
                )
            )
            val updated = database.shoppingDao().getItems(listId).single()
            assertEquals(itemId, updated.id)
            assertEquals("شیر کم‌چرب", updated.name)
            assertEquals(2L, updated.quantity)
            assertEquals("بطری", updated.unit)
            assertEquals(25_000L, updated.unitPriceToman)
            assertEquals("لبنیات", updated.category)
            assertEquals(1234L, updated.updatedAtMillis)
            assertEquals(listId, updated.listId)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun purchasedItemsCreateOneLinkedFinanceExpenseAtomically() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "shopping-finance-" + UUID.randomUUID() + ".db"
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            val listId = database.shoppingDao().insertList(ShoppingListEntity(name = "خرید هفتگی"))
            database.shoppingDao().insertItem(
                ShoppingItemEntity(listId = listId, name = "نان", quantity = 2, unitPriceToman = 15_000, isPurchased = true)
            )
            database.shoppingDao().insertItem(
                ShoppingItemEntity(listId = listId, name = "شیر", quantity = 1, unitPriceToman = 35_000, isPurchased = false)
            )

            assertTrue(database.recordShoppingExpense(listId))
            assertFalse("ثبت دوباره نباید هزینه تکراری بسازد", database.recordShoppingExpense(listId))

            val list = database.shoppingDao().findList(listId)
            assertTrue(list?.financialExpenseId != null)
            assertEquals(30_000L, database.expenseDao().observeTotalExpensesToman().first())
            val expenses = database.expenseDao().observeAll().first()
            assertEquals(1, expenses.size)
            assertEquals("خرید", expenses.single().category)
            assertEquals("خرید: خرید هفتگی", expenses.single().title)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun emptyOrUnpurchasedListDoesNotCreateFinanceExpense() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "shopping-empty-" + UUID.randomUUID() + ".db"
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            val listId = database.shoppingDao().insertList(ShoppingListEntity(name = "خرید"))
            database.shoppingDao().insertItem(
                ShoppingItemEntity(listId = listId, name = "کالای انجام‌نشده", unitPriceToman = 10_000)
            )
            assertFalse(database.recordShoppingExpense(listId))
            assertEquals(0L, database.expenseDao().observeTotalExpensesToman().first())
            assertEquals(null, database.shoppingDao().findList(listId)?.financialExpenseId)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun templatesAndArchivedListsCannotCreateFinanceExpenses() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "shopping-template-guard-" + UUID.randomUUID() + ".db"
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            val templateId = database.shoppingDao().insertList(
                ShoppingListEntity(name = "الگوی خرید", isTemplate = true)
            )
            database.shoppingDao().insertItem(
                ShoppingItemEntity(
                    listId = templateId,
                    name = "قلم الگو",
                    unitPriceToman = 12_000,
                    isPurchased = true
                )
            )

            val archivedId = database.shoppingDao().insertList(
                ShoppingListEntity(name = "فهرست بایگانی‌شده", isArchived = true)
            )
            database.shoppingDao().insertItem(
                ShoppingItemEntity(
                    listId = archivedId,
                    name = "قلم بایگانی",
                    unitPriceToman = 8_000,
                    isPurchased = true
                )
            )

            assertFalse("الگو نباید هزینه مالی بسازد", database.recordShoppingExpense(templateId))
            assertFalse("فهرست بایگانی‌شده نباید هزینه مالی بسازد", database.recordShoppingExpense(archivedId))
            assertEquals(0L, database.expenseDao().observeTotalExpensesToman().first())
            assertEquals(null, database.shoppingDao().findList(templateId)?.financialExpenseId)
            assertEquals(null, database.shoppingDao().findList(archivedId)?.financialExpenseId)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun overflowingPurchasedTotalCannotCreateFinanceExpense() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "shopping-overflow-" + UUID.randomUUID() + ".db"
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            val listId = database.shoppingDao().insertList(ShoppingListEntity(name = "خرید با مبلغ بیش از ظرفیت"))
            database.shoppingDao().insertItem(
                ShoppingItemEntity(
                    listId = listId,
                    name = "قلم با مقدار بسیار زیاد",
                    quantity = Long.MAX_VALUE,
                    unitPriceToman = 2L,
                    isPurchased = true
                )
            )

            assertFalse("مبلغ سرریز شده نباید به‌صورت عدد محدود ثبت شود", database.recordShoppingExpense(listId))
            assertEquals(0L, database.expenseDao().observeTotalExpensesToman().first())
            assertEquals(null, database.shoppingDao().findList(listId)?.financialExpenseId)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun partiallyPricedPurchasedItemsCannotCreateUnderstatedExpense() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "shopping-partial-price-" + UUID.randomUUID() + ".db"
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            val listId = database.shoppingDao().insertList(ShoppingListEntity(name = "خرید ناقص"))
            database.shoppingDao().insertItem(
                ShoppingItemEntity(
                    listId = listId,
                    name = "قلم قیمت‌دار",
                    unitPriceToman = 20_000,
                    isPurchased = true
                )
            )
            database.shoppingDao().insertItem(
                ShoppingItemEntity(
                    listId = listId,
                    name = "قلم بدون قیمت",
                    unitPriceToman = null,
                    isPurchased = true
                )
            )

            assertFalse("نباید فقط بخشی از هزینه خرید ثبت شود", database.recordShoppingExpense(listId))
            assertEquals(0L, database.expenseDao().observeTotalExpensesToman().first())
            assertEquals(null, database.shoppingDao().findList(listId)?.financialExpenseId)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}
