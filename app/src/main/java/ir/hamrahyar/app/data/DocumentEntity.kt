package ir.hamrahyar.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Metadata for a personal/family document. Binary attachments are intentionally
 * stored separately in app-private files and are not represented by a public URI.
 */
@Entity(
    tableName = "documents",
    indices = [
        Index(value = ["category", "updatedAtMillis"]),
        Index(value = ["expirationAtMillis"]),
        Index(value = ["ownerLocalId"])
    ]
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val issuer: String = "",
    val documentNumber: String = "",
    val ownerLocalId: Long? = null,
    val issueAtMillis: Long? = null,
    val expirationAtMillis: Long? = null,
    val notes: String = "",
    val reminderDaysBefore: Int = 30,
    /** Expiration timestamp for which a local reminder has already been delivered. */
    val expirationReminderNotifiedForMillis: Long? = null,
    val isArchived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
