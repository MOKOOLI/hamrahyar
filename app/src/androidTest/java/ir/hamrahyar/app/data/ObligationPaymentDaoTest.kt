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
class ObligationPaymentDaoTest {
    private lateinit var database: HamrahYarDatabase

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, HamrahYarDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }


    @Test
    fun atomicPaymentRejectsOverpaymentAndPreservesOutstandingBalance() = runBlocking {
        val id = database.obligationDao().insert(
            ObligationEntity(title = "بدهی آزمون", amountToman = 500_000, kind = "بدهی")
        )
        assertEquals(true, database.recordPayment(id, 200_000))
        assertEquals(false, database.recordPayment(id, 400_000))
        assertEquals(200_000L, database.obligationPaymentDao().totalPaid(id))
        assertEquals(300_000L, database.obligationDao().observeOpenDebtTotal().first())
    }

    @Test
    fun exactFinalPaymentSettlesObligationAndFurtherPaymentsAreRejected() = runBlocking {
        val id = database.obligationDao().insert(
            ObligationEntity(title = "تسویه آزمون", amountToman = 300_000, kind = "بدهی")
        )
        assertEquals(true, database.recordPayment(id, 300_000))
        assertEquals(false, database.recordPayment(id, 1))
        assertEquals(300_000L, database.obligationPaymentDao().totalPaid(id))
        assertEquals(0L, database.obligationDao().observeOpenDebtTotal().first())
    }

    @Test
    fun settleObligationRecordsOnlyRemainingBalance() = runBlocking {
        val id = database.obligationDao().insert(
            ObligationEntity(title = "تسویه مرحله‌ای", amountToman = 900_000, kind = "بدهی")
        )
        assertEquals(true, database.recordPayment(id, 350_000))
        assertEquals(true, database.settleObligation(id))
        assertEquals(false, database.settleObligation(id))
        assertEquals(900_000L, database.obligationPaymentDao().totalPaid(id))
        assertEquals(0L, database.obligationDao().observeOpenDebtTotal().first())
    }

    @Test
    fun partialPaymentsReduceOutstandingBalanceAndFullSettlementClosesIt() = runBlocking {
        val id = database.obligationDao().insert(
            ObligationEntity(title = "قسط", amountToman = 1_000_000, kind = "بدهی")
        )
        assertEquals(1_000_000L, database.obligationDao().observeOpenDebtTotal().first())
        database.obligationPaymentDao().insert(
            ObligationPaymentEntity(obligationId = id, amountToman = 250_000)
        )
        assertEquals(750_000L, database.obligationDao().observeOpenDebtTotal().first())
        database.obligationPaymentDao().insert(
            ObligationPaymentEntity(obligationId = id, amountToman = 750_000)
        )
        val item = database.obligationDao().observeAll().first().single()
        database.obligationDao().update(item.copy(isSettled = true))
        assertEquals(0L, database.obligationDao().observeOpenDebtTotal().first())
    }
}
