package ir.hamrahyar.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class DatabaseBackupTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun acceptsCurrentRoomSchemaVersionNineBackup() {
        val file = createDatabaseFile("backup-v9.db", 9)
        try {
            DatabaseBackup.validateBackup(file)
        } finally {
            file.delete()
        }
    }

    @Test
    fun rejectsBackupFromFutureUnknownSchemaVersion() {
        val file = createDatabaseFile("backup-v10.db", 10)
        try {
            assertThrows(IllegalArgumentException::class.java) {
                DatabaseBackup.validateBackup(file)
            }
        } finally {
            file.delete()
        }
    }

    private fun createDatabaseFile(name: String, version: Int): File {
        val file = File(context.cacheDir, name)
        file.delete()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.version = version
        db.close()
        return file
    }
}
