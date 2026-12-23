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
}
