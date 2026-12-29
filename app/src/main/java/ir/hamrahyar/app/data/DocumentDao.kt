package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents WHERE isArchived = 0 ORDER BY CASE WHEN expirationAtMillis IS NULL THEN 1 ELSE 0 END, expirationAtMillis ASC, updatedAtMillis DESC")
    fun observeActive(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): DocumentEntity?

    @Query("SELECT * FROM documents WHERE isArchived = 0 AND expirationAtMillis IS NOT NULL ORDER BY expirationAtMillis ASC")
    suspend fun getActiveWithExpiration(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE isArchived = 0 AND (title LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%' OR issuer LIKE '%' || :query || '%' OR documentNumber LIKE '%' || :query || '%') ORDER BY updatedAtMillis DESC")
    fun search(query: String): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isArchived = 0 AND expirationAtMillis IS NOT NULL AND expirationAtMillis <= :untilMillis ORDER BY expirationAtMillis ASC")
    fun observeExpiring(untilMillis: Long): Flow<List<DocumentEntity>>

    @Insert
    suspend fun insert(document: DocumentEntity): Long

    @Update
    suspend fun update(document: DocumentEntity)

    @Query("UPDATE documents SET expirationReminderNotifiedForMillis = :expirationAtMillis WHERE id = :id AND isArchived = 0 AND expirationAtMillis = :expirationAtMillis AND (expirationReminderNotifiedForMillis IS NULL OR expirationReminderNotifiedForMillis != :expirationAtMillis)")
    suspend fun markExpirationReminderNotified(id: Long, expirationAtMillis: Long): Int

    @Query("UPDATE documents SET expirationReminderNotifiedForMillis = NULL WHERE id = :id AND expirationAtMillis = :expirationAtMillis AND expirationReminderNotifiedForMillis = :expirationAtMillis")
    suspend fun clearExpirationReminderNotified(id: Long, expirationAtMillis: Long): Int

    @Query("UPDATE documents SET isArchived = 1, updatedAtMillis = :nowMillis WHERE id = :id AND isArchived = 0")
    suspend fun archive(id: Long, nowMillis: Long = System.currentTimeMillis()): Int
}
