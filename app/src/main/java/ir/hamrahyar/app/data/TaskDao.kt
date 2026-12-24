package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY isDone ASC, CASE priority WHEN 3 THEN 0 WHEN 2 THEN 1 ELSE 2 END ASC, CASE WHEN dueAtMillis IS NULL THEN 1 ELSE 0 END ASC, dueAtMillis ASC, createdAt DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun findById(taskId: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE isDone = 0 AND dueAtMillis IS NOT NULL")
    suspend fun getPendingReminders(): List<TaskEntity>

    @Query("SELECT * FROM tasks")
    suspend fun getAllForAudioMigration(): List<TaskEntity>

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun delete(taskId: Long)
}
