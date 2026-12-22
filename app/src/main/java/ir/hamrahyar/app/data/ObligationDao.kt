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

    @Query("SELECT COALESCE(SUM(amountToman), 0) FROM obligations WHERE kind = 'بدهی' AND isSettled = 0")
    fun observeOpenDebtTotal(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amountToman), 0) FROM obligations WHERE kind = 'طلب' AND isSettled = 0")
    fun observeOpenReceivableTotal(): Flow<Long>

    @Insert
    suspend fun insert(item: ObligationEntity): Long

    @Update
    suspend fun update(item: ObligationEntity)

    @Query("DELETE FROM obligations WHERE id = :id")
    suspend fun delete(id: Long)
}
