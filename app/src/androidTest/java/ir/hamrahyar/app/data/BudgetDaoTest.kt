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
class BudgetDaoTest {
    private lateinit var database: HamrahYarDatabase
    private lateinit var budgetDao: BudgetDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            HamrahYarDatabase::class.java
        ).allowMainThreadQueries().build()
        budgetDao = database.budgetDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun saveAndReplaceMonthlyBudget() = runBlocking {
        budgetDao.save(BudgetEntity(category = "خوراک", monthlyLimitToman = 5_000_000))
        budgetDao.save(BudgetEntity(category = "خوراک", monthlyLimitToman = 6_000_000))

        val budgets = budgetDao.observeAll().first()
        assertEquals(1, budgets.size)
        assertEquals(6_000_000L, budgets.single().monthlyLimitToman)
    }
}
