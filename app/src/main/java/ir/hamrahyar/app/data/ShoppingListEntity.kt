package ir.hamrahyar.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "shopping_lists",
    foreignKeys = [ForeignKey(
        entity = ExpenseEntity::class,
        parentColumns = ["id"],
        childColumns = ["financialExpenseId"],
        onDelete = ForeignKey.SET_NULL
    )],
    indices = [Index(value = ["financialExpenseId"])]
)
data class ShoppingListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isTemplate: Boolean = false,
    val isArchived: Boolean = false,
    val financialExpenseId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
