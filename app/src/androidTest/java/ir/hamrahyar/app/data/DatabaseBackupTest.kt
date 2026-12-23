package ir.hamrahyar.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.UUID

class DatabaseBackupTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun acceptsBackupCreatedByCurrentRoomSchemaAndPreservesRows() = runBlocking {
        val name = "backup-source-${UUID.randomUUID()}.db"
        val backup = File(context.cacheDir, "backup-copy-${UUID.randomUUID()}.db")
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()

        try {
            database.openHelper.writableDatabase
            database.taskDao().insert(TaskEntity(title = "رکورد آزمایشی پشتیبان"))
            database.close()

            val source = context.getDatabasePath(name)
            assertTrue("فایل دیتابیس Room باید ساخته شده باشد", source.isFile && source.length() > 0L)
            source.copyTo(backup, overwrite = true)

            val validation = runCatching { DatabaseBackup.validateBackup(context, backup) }
            assertTrue(
                "پشتیبان واقعی Room باید پذیرفته شود: ${validation.exceptionOrNull()}",
                validation.isSuccess
            )

            SQLiteDatabase.openDatabase(
                backup.absolutePath, null, SQLiteDatabase.OPEN_READONLY
            ).use { db ->
                db.rawQuery(
                    "SELECT title FROM tasks WHERE title = ?",
                    arrayOf("رکورد آزمایشی پشتیبان")
                ).use { cursor ->
                    assertTrue("رکورد آزمایشی باید در نسخه پشتیبان موجود باشد", cursor.moveToFirst())
                }
            }
        } finally {
            database.close()
            context.deleteDatabase(name)
            backup.delete()
        }
    }

    @Test
    fun rejectsSqliteFileWithoutHamrahYarRoomTables() {
        val file = File(context.cacheDir, "backup-invalid-${UUID.randomUUID()}.db")
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.version = 8
        db.close()

        try {
            val result = runCatching { DatabaseBackup.validateBackup(context, file) }
            assertTrue("فایل SQLite بدون schema همراه‌یار نباید پذیرفته شود", result.isFailure)
        } finally {
            file.delete()
        }
    }

    @Test
    fun rejectsBackupWithFutureDatabaseVersionThirteen() {
        val file = File(context.cacheDir, "backup-future-${UUID.randomUUID()}.db")
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.version = 13
        db.close()

        try {
            val result = runCatching { DatabaseBackup.validateBackup(context, file) }
            assertTrue("نسخه دیتابیس ۱۳ که هنوز پشتیبانی نمی‌شود نباید پذیرفته شود", result.isFailure)
        } finally {
            file.delete()
        }
    }
}
