package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ObligationDao {
    @Query("SELECT * FROM obligations ORDER BY isSettled ASC, dueAtMillis ASC, createdAtMillis DESC")
    fun observeAll(): Flow<List<ObligationEntity>>

    @Query("SELECT COALESCE(SUM(o.amountToman - COALESCE((SELECT SUM(p.amountToman) FROM obligation_payments p WHERE p.obligationId = o.id), 0)), 0) FROM obligations o WHERE o.kind = 'بدهی' AND o.isSettled = 0")
    fun observeOpenDebtTotal(): Flow<Long>

    @Query("SELECT COALESCE(SUM(o.amountToman - COALESCE((SELECT SUM(p.amountToman) FROM obligation_payments p WHERE p.obligationId = o.id), 0)), 0) FROM obligations o WHERE o.kind = 'طلب' AND o.isSettled = 0")
    fun observeOpenReceivableTotal(): Flow<Long>

    @Query("SELECT * FROM obligations WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ObligationEntity?

    @Insert
    suspend fun insert(item: ObligationEntity): Long

    @Update
    suspend fun update(item: ObligationEntity)

    @Query("DELETE FROM obligations WHERE id = :id")
    suspend fun delete(id: Long)
}
