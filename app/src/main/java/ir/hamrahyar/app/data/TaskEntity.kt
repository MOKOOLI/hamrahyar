package ir.hamrahyar.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val isDone: Boolean = false,
    val category: String = "شخصی",
    val priority: Int = 2,
    val dueAtMillis: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val reminderSound: String = "notification",
    val reminderVibration: String = "default",
    val customSoundUri: String? = null,
    val customSoundFileName: String? = null,
    val customSoundMimeType: String? = null,
    val customSoundSizeBytes: Long? = null,
    val customSoundSha256: String? = null
)
