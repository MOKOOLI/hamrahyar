package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentAttachmentDao {
    @Query("SELECT * FROM document_attachments ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<DocumentAttachmentEntity>>

    @Query("SELECT * FROM document_attachments WHERE documentId = :documentId ORDER BY createdAtMillis DESC")
    fun observeForDocument(documentId: Long): Flow<List<DocumentAttachmentEntity>>

    @Query("SELECT * FROM document_attachments WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): DocumentAttachmentEntity?

    @Query("SELECT * FROM document_attachments")
    suspend fun getAll(): List<DocumentAttachmentEntity>

    @Insert
    suspend fun insert(attachment: DocumentAttachmentEntity): Long

    @Query("DELETE FROM document_attachments WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM document_attachments WHERE documentId = :documentId")
    suspend fun deleteForDocument(documentId: Long): Int
}
