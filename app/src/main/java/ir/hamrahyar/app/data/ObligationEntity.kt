package ir.hamrahyar.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "obligations")
data class ObligationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val counterparty: String = "",
    val amountToman: Long,
    val kind: String,
    val dueAtMillis: Long? = null,
    val isSettled: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)
