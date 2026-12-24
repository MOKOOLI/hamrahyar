package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LifeEntryDao {
    @Query("SELECT * FROM life_entries WHERE module = :module ORDER BY isDone ASC, dueAtMillis ASC, createdAtMillis DESC")
    fun observeModule(module: String): Flow<List<LifeEntryEntity>>

    @Query("SELECT * FROM life_entries WHERE isDone = 0 AND dueAtMillis IS NOT NULL ORDER BY dueAtMillis ASC LIMIT 6")
    fun observePendingDue(): Flow<List<LifeEntryEntity>>

    @Query("SELECT * FROM life_entries ORDER BY isDone ASC, dueAtMillis ASC, createdAtMillis DESC")
    fun observeAll(): Flow<List<LifeEntryEntity>>

    @Query("SELECT * FROM life_entries WHERE isDone = 0 AND dueAtMillis IS NOT NULL")
    suspend fun getPendingReminders(): List<LifeEntryEntity>

    @Query("SELECT * FROM life_entries WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): LifeEntryEntity?

    @Query("SELECT * FROM life_entries")
    suspend fun getAllForAudioMigration(): List<LifeEntryEntity>

    @Insert
    suspend fun insert(entry: LifeEntryEntity): Long

    @Update
    suspend fun update(entry: LifeEntryEntity)

    @Query("DELETE FROM life_entries WHERE id = :id")
    suspend fun delete(id: Long)
}
