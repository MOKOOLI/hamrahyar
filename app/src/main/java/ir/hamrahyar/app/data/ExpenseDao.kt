package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY spentAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT amountToman FROM expenses WHERE transactionType = 'هزینه'")
    fun observeExpenseAmounts(): Flow<List<Long>>

    @Query("SELECT amountToman FROM expenses WHERE transactionType = 'درآمد'")
    fun observeIncomeAmounts(): Flow<List<Long>>

    fun observeTotalExpensesToman(): Flow<Long> = observeExpenseAmounts().map(MoneyMath::sum)

    fun observeTotalIncomeToman(): Flow<Long> = observeIncomeAmounts().map(MoneyMath::sum)

    @Query("SELECT amountToman FROM expenses WHERE transactionType = 'هزینه' AND category = :category AND spentAtMillis >= :fromMillis AND spentAtMillis < :untilMillis")
    fun observeCategoryExpenseAmountsBetween(category: String, fromMillis: Long, untilMillis: Long): Flow<List<Long>>

    fun observeCategoryExpensesBetween(category: String, fromMillis: Long, untilMillis: Long): Flow<Long> =
        observeCategoryExpenseAmountsBetween(category, fromMillis, untilMillis).map(MoneyMath::sum)

    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :expenseId")
    suspend fun delete(expenseId: Long)
}
