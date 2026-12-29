package ir.hamrahyar.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "obligation_payments", indices = [Index(value = ["obligationId"])])
data class ObligationPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val obligationId: Long,
    val amountToman: Long,
    val paidAtMillis: Long = System.currentTimeMillis(),
    val note: String = ""
)
