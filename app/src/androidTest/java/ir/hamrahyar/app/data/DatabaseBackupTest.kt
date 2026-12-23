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
    fun acceptsBackupCreatedFromRealRoomDatabase() = runBlocking {
        val databaseName = "backup-valid-${UUID.randomUUID()}.db"
        val backupFile = File(context.cacheDir, "backup-valid-${UUID.randomUUID()}.db")
        val database = Room.databaseBuilder(
            context,
            HamrahYarDatabase::class.java,
            databaseName
        ).build()

        try {
            database.openHelper.writableDatabase
            database.taskDao().insert(TaskEntity(title = "آزمون پشتیبان واقعی"))
            database.close()

            val source = context.getDatabasePath(databaseName)
            assertTrue("دیتابیس Room باید ساخته شده باشد", source.isFile && source.length() > 0L)
            source.copyTo(backupFile, overwrite = true)

            val result = runCatching {
                DatabaseBackup.validateBackup(context, backupFile)
            }
            assertTrue(
                "فایل ساخته‌شده توسط Room باید پس از اعتبارسنجی schema پذیرفته شود: ${result.exceptionOrNull()}",
                result.isSuccess
            )
            SQLiteDatabase.openDatabase(
                backupFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            ).use { backup ->
                backup.rawQuery(
                    "SELECT title FROM tasks WHERE title = ?",
                    arrayOf("آزمون پشتیبان واقعی")
                ).use { cursor ->
                    assertTrue("رکورد نمونه باید در فایل پشتیبان باقی مانده باشد", cursor.moveToFirst())
                }
            }
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
            backupFile.delete()
        }
    }

    @Test
    fun rejectsCurrentVersionSqliteFileWithoutRoomSchema() {
        val file = createDatabaseFile("backup-v9-empty.db", 9)
        try {
            val result = runCatching { DatabaseBackup.validateBackup(context, file) }
            assertTrue("فایل SQLite بدون جداول همراه‌یار نباید پذیرفته شود", result.isFailure)
        } finally {
            file.delete()
        }
    }

    @Test
    fun rejectsBackupFromFutureUnknownSchemaVersion() {
        val file = createDatabaseFile("backup-v10.db", 10)
        try {
            val result = runCatching { DatabaseBackup.validateBackup(context, file) }
            assertTrue("نسخه ناشناخته باید رد شود", result.isFailure)
        } finally {
            file.delete()
        }
    }

    private fun createDatabaseFile(name: String, version: Int): File {
        val file = File(context.cacheDir, name)
        file.delete()
        val db = SQLiteDatabase.openOrCreateDatabase(file.absolutePath, null)
        db.version = version
        db.close()
        return file
    }
}
