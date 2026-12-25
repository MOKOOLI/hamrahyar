package ir.hamrahyar.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseDaoTest {
    private lateinit var database: HamrahYarDatabase
    private lateinit var dao: ExpenseDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            HamrahYarDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.expenseDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun incomeAndExpenseTotalsAreSeparated() = runBlocking {
        dao.insert(ExpenseEntity(title = "حقوق", amountToman = 20_000_000, transactionType = "درآمد"))
        dao.insert(ExpenseEntity(title = "خرید", amountToman = 2_500_000, transactionType = "هزینه"))

        assertEquals(20_000_000L, dao.observeTotalIncomeToman().first())
        assertEquals(2_500_000L, dao.observeTotalExpensesToman().first())
        assertEquals(2, dao.observeAll().first().size)
    }

    @Test
    fun deletingTransactionUpdatesTotals() = runBlocking {
        dao.insert(ExpenseEntity(title = "قبض", amountToman = 500_000))
        val inserted = dao.observeAll().first().single()
        dao.delete(inserted.id)

        assertEquals(0L, dao.observeTotalExpensesToman().first())
        assertEquals(0, dao.observeAll().first().size)
    }
}
