package ir.hamrahyar.app.data

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingMigrationTest {
    @Test
    fun migrationThirteenToFourteenAddsShoppingTablesWithoutChangingExistingRows() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-v13-shopping-test.db"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(13) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("""
                            CREATE TABLE tasks (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                title TEXT NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("INSERT INTO tasks (id, title) VALUES (19, 'کار موجود')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build()
        )
        try {
            val db = helper.writableDatabase
            HamrahYarDatabase.MIGRATION_13_14.migrate(db)

            db.query("SELECT id, title FROM tasks WHERE id = 19").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(19L, cursor.getLong(0))
                assertEquals("کار موجود", cursor.getString(1))
            }
            db.query("PRAGMA table_info(shopping_lists)").use { cursor ->
                val columns = mutableSetOf<String>()
                while (cursor.moveToNext()) columns += cursor.getString(1)
                assertTrue(columns.containsAll(setOf(
                    "id", "name", "isTemplate", "isArchived", "financialExpenseId", "createdAtMillis", "updatedAtMillis"
                )))
            }
            db.query("PRAGMA table_info(shopping_items)").use { cursor ->
                val columns = mutableSetOf<String>()
                while (cursor.moveToNext()) columns += cursor.getString(1)
                assertTrue(columns.containsAll(setOf(
                    "id", "listId", "name", "quantity", "unit", "unitPriceToman",
                    "category", "isPurchased", "createdAtMillis", "updatedAtMillis"
                )))
            }
            db.query("PRAGMA foreign_key_list(shopping_items)").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("shopping_lists", cursor.getString(2))
                assertEquals("CASCADE", cursor.getString(6))
            }
            db.query("PRAGMA foreign_key_list(shopping_lists)").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("expenses", cursor.getString(2))
                assertEquals("SET NULL", cursor.getString(6))
            }
            db.query("SELECT name FROM sqlite_master WHERE type='index' AND name='index_shopping_lists_financialExpenseId'").use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
            db.query("SELECT name FROM sqlite_master WHERE type='index' AND name='index_shopping_items_listId_isPurchased'").use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }
}
