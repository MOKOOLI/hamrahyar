package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ObligationPaymentDao {
    @Query("SELECT * FROM obligation_payments WHERE obligationId = :obligationId ORDER BY paidAtMillis DESC")
    fun observeForObligation(obligationId: Long): Flow<List<ObligationPaymentEntity>>

    @Query("SELECT COALESCE(SUM(amountToman), 0) FROM obligation_payments WHERE obligationId = :obligationId")
    suspend fun totalPaid(obligationId: Long): Long

    @Query("SELECT COALESCE(SUM(amountToman), 0) FROM obligation_payments WHERE obligationId = :obligationId")
    fun observeTotalPaid(obligationId: Long): Flow<Long>

    @Insert
    suspend fun insert(payment: ObligationPaymentEntity): Long

    @Query("DELETE FROM obligation_payments WHERE obligationId = :obligationId")
    suspend fun deleteForObligation(obligationId: Long)

    @Query("DELETE FROM obligation_payments WHERE id = :id")
    suspend fun delete(id: Long)
}
