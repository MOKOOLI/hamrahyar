package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduledCommunicationDao {
    @Query("SELECT * FROM scheduled_communications ORDER BY scheduledAtMillis ASC, createdAtMillis DESC")
    fun observeAll(): Flow<List<ScheduledCommunicationEntity>>

    @Query("SELECT * FROM scheduled_communications WHERE status IN ('scheduled', 'due') ORDER BY scheduledAtMillis ASC")
    fun observePending(): Flow<List<ScheduledCommunicationEntity>>

    @Query("SELECT * FROM scheduled_communications WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): ScheduledCommunicationEntity?

    @Query("SELECT * FROM scheduled_communications WHERE status = 'scheduled' AND scheduledAtMillis <= :nowMillis ORDER BY scheduledAtMillis ASC")
    suspend fun findDue(nowMillis: Long): List<ScheduledCommunicationEntity>

    @Query("SELECT * FROM scheduled_communications WHERE status = 'scheduled' ORDER BY scheduledAtMillis ASC")
    suspend fun getPendingScheduled(): List<ScheduledCommunicationEntity>

    @Insert
    suspend fun insert(item: ScheduledCommunicationEntity): Long

    @Update
    suspend fun update(item: ScheduledCommunicationEntity)

    @Query("UPDATE scheduled_communications SET status = 'cancelled', updatedAtMillis = :updatedAtMillis WHERE id = :id AND status IN ('scheduled', 'due')")
    suspend fun cancel(id: Long, updatedAtMillis: Long = System.currentTimeMillis()): Int

    @Query("UPDATE scheduled_communications SET status = 'due', updatedAtMillis = :updatedAtMillis WHERE id = :id AND status = 'scheduled'")
    suspend fun markDue(id: Long, updatedAtMillis: Long = System.currentTimeMillis()): Int

    @Query("UPDATE scheduled_communications SET status = 'opened', updatedAtMillis = :updatedAtMillis WHERE id = :id AND status = 'due'")
    suspend fun markOpened(id: Long, updatedAtMillis: Long = System.currentTimeMillis()): Int

    @Query("UPDATE scheduled_communications SET status = 'completed', updatedAtMillis = :updatedAtMillis WHERE id = :id AND status IN ('due', 'opened')")
    suspend fun markCompleted(id: Long, updatedAtMillis: Long = System.currentTimeMillis()): Int

    @Query("DELETE FROM scheduled_communications WHERE id = :id AND status = 'scheduled'")
    suspend fun deleteUnscheduled(id: Long): Int
}
