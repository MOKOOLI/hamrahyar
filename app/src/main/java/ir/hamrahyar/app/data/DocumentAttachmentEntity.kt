package ir.hamrahyar.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Metadata for a file copied into app-private storage; no external URI is persisted. */
@Entity(
    tableName = "document_attachments",
    foreignKeys = [ForeignKey(
        entity = DocumentEntity::class,
        parentColumns = ["id"],
        childColumns = ["documentId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["documentId"]), Index(value = ["storedFileName"], unique = true)]
)
data class DocumentAttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    /** Random generated basename only; never a path supplied by a content provider. */
    val storedFileName: String,
    val sha256: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
