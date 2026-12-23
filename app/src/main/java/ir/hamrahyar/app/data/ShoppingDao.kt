package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingDao {
    @Query("SELECT * FROM shopping_lists WHERE isArchived = 0 AND isTemplate = 0 ORDER BY updatedAtMillis DESC, id DESC")
    fun observeLists(): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_lists WHERE isArchived = 0 AND isTemplate = 1 ORDER BY updatedAtMillis DESC, id DESC")
    fun observeTemplates(): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_lists WHERE id = :listId LIMIT 1")
    suspend fun findList(listId: Long): ShoppingListEntity?

    @Query("SELECT * FROM shopping_items WHERE listId = :listId ORDER BY isPurchased ASC, category ASC, name COLLATE NOCASE ASC")
    fun observeItems(listId: Long): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items WHERE listId = :listId ORDER BY id ASC")
    suspend fun getItems(listId: Long): List<ShoppingItemEntity>

    @Insert
    suspend fun insertList(list: ShoppingListEntity): Long

    @Update
    suspend fun updateList(list: ShoppingListEntity)

    @Query("UPDATE shopping_lists SET isArchived = 1, updatedAtMillis = :updatedAt WHERE id = :listId")
    suspend fun archiveList(listId: Long, updatedAt: Long = System.currentTimeMillis()): Int

    @Query("DELETE FROM shopping_lists WHERE id = :listId")
    suspend fun deleteList(listId: Long): Int

    @Insert
    suspend fun insertItem(item: ShoppingItemEntity): Long

    @Update
    suspend fun updateItem(item: ShoppingItemEntity)

    @Query("DELETE FROM shopping_items WHERE id = :itemId AND listId = :listId")
    suspend fun deleteItem(listId: Long, itemId: Long): Int

    @Query("SELECT COUNT(*) FROM shopping_items WHERE listId = :listId AND isPurchased = 0")
    suspend fun countRemaining(listId: Long): Int
}
