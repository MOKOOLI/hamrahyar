package ir.hamrahyar.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
            val shoppingListId = database.shoppingDao().insertList(
                ShoppingListEntity(name = "فهرست نسخه ۱۵")
            )
            database.shoppingDao().insertItem(
                ShoppingItemEntity(
                    listId = shoppingListId,
                    name = "کالای پشتیبان",
                    quantity = 3,
                    unitPriceToman = 12_000
                )
            )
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
                db.rawQuery(
                    "SELECT name, quantity, unitPriceToman FROM shopping_items WHERE name = ?",
                    arrayOf("کالای پشتیبان")
                ).use { cursor ->
                    assertTrue("داده هاب خرید باید در پشتیبان نسخه ۱۵ حفظ شود", cursor.moveToFirst())
                    assertEquals(3L, cursor.getLong(1))
                    assertEquals(12_000L, cursor.getLong(2))
                }
            }
        } finally {
            database.close()
            context.deleteDatabase(name)
            backup.delete()
        }
    }

    @Test
    fun archiveAttachmentMetadataMustExactlyMatchRoomRows() = runBlocking {
        val name = "archive-metadata-${UUID.randomUUID()}.db"
        val backup = File(context.cacheDir, "archive-metadata-copy-${UUID.randomUUID()}.db")
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            val documentId = database.documentDao().insert(
                DocumentEntity(title = "سند آزمون", category = "شخصی")
            )
            val attachment = BackupArchiveCodec.AttachmentRecord(
                storedFileName = "${UUID.randomUUID()}.pdf",
                mimeType = "application/pdf",
                sizeBytes = 12L,
                sha256 = "a".repeat(64)
            )
            database.documentAttachmentDao().insert(
                DocumentAttachmentEntity(
                    documentId = documentId,
                    displayName = "آزمون.pdf",
                    mimeType = attachment.mimeType,
                    sizeBytes = attachment.sizeBytes,
                    storedFileName = attachment.storedFileName,
                    sha256 = attachment.sha256
                )
            )
            database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                assertTrue(cursor.moveToFirst() && cursor.getInt(0) == 0)
            }
            database.close()
            context.getDatabasePath(name).copyTo(backup, overwrite = true)

            DatabaseBackup.validateBackup(context, backup)
            DatabaseBackup.validateArchiveAttachmentMetadata(backup, listOf(attachment))

            val rawRestoreRejected = runCatching {
                DatabaseBackup.rejectRawBackupWithMissingAttachments(backup)
            }
            assertTrue(
                "بازیابی SQLite خام دارای metadata پیوست باید رد شود چون فایل ضمیمه داخل آن نیست",
                rawRestoreRejected.isFailure
            )

            val mismatch = attachment.copy(sizeBytes = attachment.sizeBytes + 1)
            val rejected = runCatching {
                DatabaseBackup.validateArchiveAttachmentMetadata(backup, listOf(mismatch))
            }
            assertTrue("تفاوت اندازه پیوست باید رد شود", rejected.isFailure)

            val missing = runCatching {
                DatabaseBackup.validateArchiveAttachmentMetadata(backup, emptyList())
            }
            assertTrue("حذف پیوست ثبت‌شده از manifest باید رد شود", missing.isFailure)
        } finally {
            database.close()
            context.deleteDatabase(name)
            backup.delete()
        }
    }

    @Test
    fun rejectsRawSqliteBackupWhenPrivateReminderAudioIsReferenced() = runBlocking {
        val name = "backup-audio-${UUID.randomUUID()}.db"
        val backup = File(context.cacheDir, "backup-audio-copy-${UUID.randomUUID()}.db")
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            database.taskDao().insert(
                TaskEntity(
                    title = "یادآور دارای صدای خصوصی",
                    customSoundFileName = ""${UUID.randomUUID()}.mp3"",
                    customSoundMimeType = "audio/mpeg",
                    customSoundSizeBytes = 128L,
                    customSoundSha256 = "a".repeat(64)
                )
            )
            database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                assertTrue(cursor.moveToFirst() && cursor.getInt(0) == 0)
            }
            database.close()
            context.getDatabasePath(name).copyTo(backup, overwrite = true)

            val rejected = runCatching {
                DatabaseBackup.rejectRawBackupWithMissingAttachments(backup)
            }
            assertTrue(
                "SQLite خام نباید وقتی صدای خصوصی یادآور به آن ارجاع دارد پذیرفته شود",
                rejected.isFailure
            )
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
    fun rejectsBackupWithFutureDatabaseVersionSixteen() {
        val file = File(context.cacheDir, "backup-future-${UUID.randomUUID()}.db")
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.version = 16
        db.close()

        try {
            val result = runCatching { DatabaseBackup.validateBackup(context, file) }
            assertTrue("نسخه دیتابیس ۱۶ که هنوز پشتیبانی نمی‌شود نباید پذیرفته شود", result.isFailure)
        } finally {
            file.delete()
        }
    }
}
