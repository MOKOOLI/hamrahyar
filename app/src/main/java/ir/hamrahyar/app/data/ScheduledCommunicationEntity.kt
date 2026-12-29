package ir.hamrahyar.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A locally scheduled communication draft. The app never sends it silently:
 * the due worker only reminds the user and a foreground action opens a target app.
 */
@Entity(
    tableName = "scheduled_communications",
    indices = [
        Index(value = ["scheduledAtMillis"]),
        Index(value = ["status", "scheduledAtMillis"])
    ]
)
data class ScheduledCommunicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipientName: String,
    val destination: String,
    /** sms, email, or call */
    val channel: String,
    val subject: String = "",
    val body: String = "",
    val scheduledAtMillis: Long,
    val timeZoneId: String,
    /** scheduled, due, opened, completed, cancelled */
    val status: String = STATUS_SCHEDULED,
    val relatedLifeEntryId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val CHANNEL_SMS = "sms"
        const val CHANNEL_EMAIL = "email"
        const val CHANNEL_CALL = "call"

        const val STATUS_SCHEDULED = "scheduled"
        const val STATUS_DUE = "due"
        const val STATUS_OPENED = "opened"
        const val STATUS_COMPLETED = "completed"
        const val STATUS_CANCELLED = "cancelled"

        val SUPPORTED_CHANNELS = setOf(CHANNEL_SMS, CHANNEL_EMAIL, CHANNEL_CALL)
        val SUPPORTED_STATUSES = setOf(
            STATUS_SCHEDULED, STATUS_DUE, STATUS_OPENED, STATUS_COMPLETED, STATUS_CANCELLED
        )
    }
}
