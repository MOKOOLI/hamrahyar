package ir.hamrahyar.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "obligation_payments")
data class ObligationPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val obligationId: Long,
    val amountToman: Long,
    val paidAtMillis: Long = System.currentTimeMillis(),
    val note: String = ""
)
