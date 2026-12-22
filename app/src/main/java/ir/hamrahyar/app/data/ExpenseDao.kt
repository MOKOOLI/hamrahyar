package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY spentAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT COALESCE(SUM(amountToman), 0) FROM expenses WHERE transactionType = 'هزینه'")
    fun observeTotalExpensesToman(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amountToman), 0) FROM expenses WHERE transactionType = 'درآمد'")
    fun observeTotalIncomeToman(): Flow<Long>

    @Insert
    suspend fun insert(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :expenseId")
    suspend fun delete(expenseId: Long)
}
