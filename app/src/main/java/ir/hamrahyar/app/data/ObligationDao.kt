package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

@Dao
interface ObligationDao {
    @Query("SELECT * FROM obligations ORDER BY isSettled ASC, dueAtMillis ASC, createdAtMillis DESC")
    fun observeAll(): Flow<List<ObligationEntity>>

    @Query("SELECT * FROM obligations WHERE kind = 'بدهی' AND isSettled = 0")
    fun observeOpenDebts(): Flow<List<ObligationEntity>>

    @Query("SELECT * FROM obligations WHERE kind = 'طلب' AND isSettled = 0")
    fun observeOpenReceivables(): Flow<List<ObligationEntity>>

    @Query("SELECT * FROM obligation_payments")
    fun observeAllPayments(): Flow<List<ObligationPaymentEntity>>

    fun observeOpenDebtTotal(): Flow<Long> = combine(
        observeOpenDebts(), observeAllPayments()
    ) { obligations, payments -> MoneyMath.outstandingTotal(obligations, payments) }

    fun observeOpenReceivableTotal(): Flow<Long> = combine(
        observeOpenReceivables(), observeAllPayments()
    ) { obligations, payments -> MoneyMath.outstandingTotal(obligations, payments) }

    @Query("SELECT * FROM obligations WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ObligationEntity?

    @Insert
    suspend fun insert(item: ObligationEntity): Long

    @Update
    suspend fun update(item: ObligationEntity)

    @Query("DELETE FROM obligations WHERE id = :id")
    suspend fun delete(id: Long)
}
