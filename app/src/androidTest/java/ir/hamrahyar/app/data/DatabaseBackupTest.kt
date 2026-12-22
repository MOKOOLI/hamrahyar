package ir.hamrahyar.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DatabaseBackupTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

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
