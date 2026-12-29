package ir.hamrahyar.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "life_entries")
data class LifeEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val module: String,
    val title: String,
    val details: String = "",
    val amountToman: Long? = null,
    val dueAtMillis: Long? = null,
    val isDone: Boolean = false,
    val repeatIntervalDays: Int? = null,
    @ColumnInfo(defaultValue = "'general'") val reminderType: String = "general",
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "'notification'") val reminderSound: String = "notification",
    @ColumnInfo(defaultValue = "'default'") val reminderVibration: String = "default",
    val customSoundUri: String? = null,
    val customSoundFileName: String? = null,
    val customSoundMimeType: String? = null,
    val customSoundSizeBytes: Long? = null,
    val customSoundSha256: String? = null
)
