package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Dao
interface ObligationPaymentDao {
    @Query("SELECT * FROM obligation_payments WHERE obligationId = :obligationId ORDER BY paidAtMillis DESC")
    fun observeForObligation(obligationId: Long): Flow<List<ObligationPaymentEntity>>

    @Query("SELECT amountToman FROM obligation_payments WHERE obligationId = :obligationId")
    suspend fun paymentAmounts(obligationId: Long): List<Long>

    @Query("SELECT amountToman FROM obligation_payments WHERE obligationId = :obligationId")
    fun observePaymentAmounts(obligationId: Long): Flow<List<Long>>

    suspend fun totalPaid(obligationId: Long): Long = MoneyMath.sum(paymentAmounts(obligationId))

    fun observeTotalPaid(obligationId: Long): Flow<Long> =
        observePaymentAmounts(obligationId).map(MoneyMath::sum)

    @Insert
    suspend fun insert(payment: ObligationPaymentEntity): Long

    @Query("DELETE FROM obligation_payments WHERE obligationId = :obligationId")
    suspend fun deleteForObligation(obligationId: Long)

    @Query("DELETE FROM obligation_payments WHERE id = :id")
    suspend fun delete(id: Long)
}
