package ir.hamrahyar.app.data

import android.content.Context
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Covers the early Room transitions that predate the feature-specific migration suites.
 * Each migration runs against a minimal database at its declared starting version.
 */
class LegacyMigrationCoverageTest {
    @Test
    fun migrationOneToTwoPreservesTasksAndAddsTaskSchedulingFields() = migrate(
        version = 1,
        name = "migration-v1-coverage.db",
        setup = { db ->
            db.execSQL("CREATE TABLE tasks (id INTEGER PRIMARY KEY NOT NULL, title TEXT NOT NULL)")
            db.execSQL("INSERT INTO tasks (id, title) VALUES (11, 'کار قدیمی')")
        },
        migration = HamrahYarDatabase.MIGRATION_1_2
    ) { db ->
        assertTrue(columns(db, "tasks").containsAll(setOf("category", "priority", "dueAtMillis")))
        db.query("SELECT title, category, priority, dueAtMillis FROM tasks WHERE id = 11").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("کار قدیمی", cursor.getString(0))
            assertEquals("شخصی", cursor.getString(1))
            assertEquals(2, cursor.getInt(2))
            assertTrue(cursor.isNull(3))
        }
    }

    @Test
    fun migrationTwoToThreeCreatesExpenseTableWithoutDroppingTasks() = migrate(
        version = 2,
        name = "migration-v2-coverage.db",
        setup = { db ->
            db.execSQL("CREATE TABLE tasks (id INTEGER PRIMARY KEY NOT NULL, title TEXT NOT NULL)")
            db.execSQL("INSERT INTO tasks (id, title) VALUES (12, 'کار حفظ‌شده')")
        },
        migration = HamrahYarDatabase.MIGRATION_2_3
    ) { db ->
        assertTrue(tableExists(db, "expenses"))
        db.query("SELECT title FROM tasks WHERE id = 12").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("کار حفظ‌شده", cursor.getString(0))
        }
    }

    @Test
    fun migrationThreeToFourPreservesExpenseAndAddsTransactionType() = migrate(
        version = 3,
        name = "migration-v3-coverage.db",
        setup = { db ->
            db.execSQL(
                "CREATE TABLE expenses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, amountToman INTEGER NOT NULL, category TEXT NOT NULL, spentAtMillis INTEGER NOT NULL)"
            )
            db.execSQL("INSERT INTO expenses (id, title, amountToman, category, spentAtMillis) VALUES (31, 'هزینه قدیمی', 9000, 'عمومی', 100)")
        },
        migration = HamrahYarDatabase.MIGRATION_3_4
    ) { db ->
        assertTrue(columns(db, "expenses").contains("transactionType"))
        db.query("SELECT title, amountToman, transactionType FROM expenses WHERE id = 31").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("هزینه قدیمی", cursor.getString(0))
            assertEquals(9000L, cursor.getLong(1))
            assertEquals("هزینه", cursor.getString(2))
        }
    }

    @Test
    fun migrationFourToFiveCreatesBudgetsTable() = migrate(
        version = 4,
        name = "migration-v4-coverage.db",
        setup = { db -> db.execSQL("CREATE TABLE tasks (id INTEGER PRIMARY KEY NOT NULL, title TEXT NOT NULL)") },
        migration = HamrahYarDatabase.MIGRATION_4_5
    ) { db ->
        assertTrue(tableExists(db, "budgets"))
        assertTrue(columns(db, "budgets").containsAll(setOf("category", "monthlyLimitToman")))
    }

    @Test
    fun migrationFiveToSixCreatesObligationsTable() = migrate(
        version = 5,
        name = "migration-v5-coverage.db",
        setup = { db -> db.execSQL("CREATE TABLE tasks (id INTEGER PRIMARY KEY NOT NULL, title TEXT NOT NULL)") },
        migration = HamrahYarDatabase.MIGRATION_5_6
    ) { db ->
        assertTrue(tableExists(db, "obligations"))
        assertTrue(columns(db, "obligations").containsAll(setOf("title", "counterparty", "amountToman", "kind", "dueAtMillis", "isSettled", "createdAtMillis")))
    }

    @Test
    fun migrationSixToSevenCreatesPaymentAndLifeEntryTablesAndPreservesObligations() = migrate(
        version = 6,
        name = "migration-v6-coverage.db",
        setup = { db ->
            db.execSQL("CREATE TABLE obligations (id INTEGER PRIMARY KEY NOT NULL, title TEXT NOT NULL)")
            db.execSQL("INSERT INTO obligations (id, title) VALUES (61, 'تعهد قبلی')")
        },
        migration = HamrahYarDatabase.MIGRATION_6_7
    ) { db ->
        assertTrue(tableExists(db, "obligation_payments"))
        assertTrue(tableExists(db, "life_entries"))
        assertTrue(columns(db, "obligation_payments").containsAll(setOf("obligationId", "amountToman", "paidAtMillis", "note")))
        db.query("SELECT title FROM obligations WHERE id = 61").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("تعهد قبلی", cursor.getString(0))
        }
    }

    @Test
    fun migrationSevenToEightPreservesLifeEntriesAndAddsNullableRepeatInterval() = migrate(
        version = 7,
        name = "migration-v7-coverage.db",
        setup = { db ->
            db.execSQL(
                "CREATE TABLE life_entries (id INTEGER PRIMARY KEY NOT NULL, module TEXT NOT NULL, title TEXT NOT NULL, details TEXT NOT NULL, amountToman INTEGER, dueAtMillis INTEGER, isDone INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL)"
            )
            db.execSQL("INSERT INTO life_entries (id, module, title, details, isDone, createdAtMillis) VALUES (71, 'خانه', 'کار قدیمی', '', 0, 100)")
        },
        migration = HamrahYarDatabase.MIGRATION_7_8
    ) { db ->
        assertTrue(columns(db, "life_entries").contains("repeatIntervalDays"))
        db.query("SELECT title, repeatIntervalDays FROM life_entries WHERE id = 71").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("کار قدیمی", cursor.getString(0))
            assertTrue(cursor.isNull(1))
        }
    }

    @Test
    fun migrationFifteenToSixteenPreservesTasksAndAddsDefaultReminderPreferences() = migrate(
        version = 15,
        name = "migration-v15-coverage.db",
        setup = { db ->
            db.execSQL(
                "CREATE TABLE tasks (id INTEGER PRIMARY KEY NOT NULL, title TEXT NOT NULL, isDone INTEGER NOT NULL, category TEXT NOT NULL, priority INTEGER NOT NULL, dueAtMillis INTEGER, createdAt INTEGER NOT NULL)"
            )
            db.execSQL("INSERT INTO tasks (id, title, isDone, category, priority, createdAt) VALUES (151, 'یادآور قدیمی', 0, 'شخصی', 2, 100)")
        },
        migration = HamrahYarDatabase.MIGRATION_15_16
    ) { db ->
        assertTrue(columns(db, "tasks").containsAll(setOf("reminderSound", "reminderVibration")))
        db.query("SELECT title, reminderSound, reminderVibration FROM tasks WHERE id = 151").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("یادآور قدیمی", cursor.getString(0))
            assertEquals("notification", cursor.getString(1))
            assertEquals("default", cursor.getString(2))
        }
    }

    private fun migrate(
        version: Int,
        name: String,
        setup: (SupportSQLiteDatabase) -> Unit,
        migration: Migration,
        verify: (SupportSQLiteDatabase) -> Unit
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = object : SupportSQLiteOpenHelper.Callback(version) {
            override fun onCreate(db: SupportSQLiteDatabase) = setup(db)
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(callback)
                .build()
        )
        try {
            val db = helper.writableDatabase
            migration.migrate(db)
            verify(db)
        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }

    private fun columns(db: SupportSQLiteDatabase, table: String): Set<String> =
        db.query("PRAGMA table_info($table)").use { cursor ->
            buildSet {
                while (cursor.moveToNext()) add(cursor.getString(1))
            }
        }

    private fun tableExists(db: SupportSQLiteDatabase, table: String): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table)).use {
            it.moveToFirst()
        }
}
