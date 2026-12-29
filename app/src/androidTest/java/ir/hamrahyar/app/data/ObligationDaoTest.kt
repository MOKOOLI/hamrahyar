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
class ObligationDaoTest {
    private lateinit var database: HamrahYarDatabase
    private lateinit var dao: ObligationDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context, HamrahYarDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.obligationDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun openDebtAndReceivableTotalsAreSeparatedAndSettlementRemovesFromOpenTotal() = runBlocking {
        dao.insert(ObligationEntity(title = "وام", amountToman = 12_000_000, kind = "بدهی"))
        dao.insert(ObligationEntity(title = "طلب", amountToman = 3_000_000, kind = "طلب"))
        assertEquals(12_000_000L, dao.observeOpenDebtTotal().first())
        assertEquals(3_000_000L, dao.observeOpenReceivableTotal().first())

        val debt = dao.observeAll().first().first { it.kind == "بدهی" }
        dao.update(debt.copy(isSettled = true))
        assertEquals(0L, dao.observeOpenDebtTotal().first())
        assertEquals(3_000_000L, dao.observeOpenReceivableTotal().first())
    }
}
