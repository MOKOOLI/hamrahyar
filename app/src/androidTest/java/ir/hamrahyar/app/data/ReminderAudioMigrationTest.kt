package ir.hamrahyar.app.data

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderAudioMigrationTest {
    @Test
    fun migrationNineteenToTwentyPreservesRowsAndAddsNullablePrivateAudioMetadata() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("reminder-audio-v19-test.db")
                .callback(object : SupportSQLiteOpenHelper.Callback(19) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE tasks (id INTEGER PRIMARY KEY NOT NULL, title TEXT NOT NULL, customSoundUri TEXT)")
                        db.execSQL("CREATE TABLE life_entries (id INTEGER PRIMARY KEY NOT NULL, title TEXT NOT NULL, customSoundUri TEXT)")
                        db.execSQL("INSERT INTO tasks (id, title, customSoundUri) VALUES (7, 'کار قبلی', 'content://legacy/task')")
                        db.execSQL("INSERT INTO life_entries (id, title, customSoundUri) VALUES (9, 'یادآور قبلی', 'content://legacy/life')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            HamrahYarDatabase.MIGRATION_19_20.migrate(db)
            db.query("SELECT title, customSoundUri, customSoundFileName, customSoundMimeType, customSoundSizeBytes, customSoundSha256 FROM tasks WHERE id = 7").use { cursor ->
                assertTrue("رکورد قبلی کار باید حفظ شود", cursor.moveToFirst())
                assertEquals("کار قبلی", cursor.getString(0))
                assertEquals("content://legacy/task", cursor.getString(1))
                for (column in 2..5) assertTrue(cursor.isNull(column))
            }
            db.query("SELECT title, customSoundUri, customSoundFileName, customSoundMimeType, customSoundSizeBytes, customSoundSha256 FROM life_entries WHERE id = 9").use { cursor ->
                assertTrue("رکورد قبلی یادآور باید حفظ شود", cursor.moveToFirst())
                assertEquals("یادآور قبلی", cursor.getString(0))
                assertEquals("content://legacy/life", cursor.getString(1))
                for (column in 2..5) assertTrue(cursor.isNull(column))
            }
        } finally {
            helper.close()
            context.deleteDatabase("reminder-audio-v19-test.db")
        }
    }
}
