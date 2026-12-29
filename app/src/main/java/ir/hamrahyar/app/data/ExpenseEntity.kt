package ir.hamrahyar.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amountToman: Long,
    val category: String = "متفرقه",
    val spentAtMillis: Long = System.currentTimeMillis(),
    val transactionType: String = "هزینه"
)
