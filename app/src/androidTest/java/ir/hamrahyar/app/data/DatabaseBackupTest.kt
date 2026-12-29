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
                    customSoundFileName = "${UUID.randomUUID()}.mp3",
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
    fun archiveAudioMetadataMustExactlyMatchTaskAndLifeEntryRows() = runBlocking {
        val name = "archive-audio-metadata-${UUID.randomUUID()}.db"
        val backup = File(context.cacheDir, "archive-audio-metadata-copy-${UUID.randomUUID()}.db")
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            val taskAudio = BackupArchiveCodec.AudioRecord(
                storedFileName = "${UUID.randomUUID()}.mp3",
                mimeType = "audio/mpeg",
                sizeBytes = 128L,
                sha256 = "b".repeat(64)
            )
            val lifeAudio = BackupArchiveCodec.AudioRecord(
                storedFileName = "${UUID.randomUUID()}.m4a",
                mimeType = "audio/mp4",
                sizeBytes = 256L,
                sha256 = "c".repeat(64)
            )
            database.taskDao().insert(
                TaskEntity(
                    title = "صدای یادآور آزمون",
                    customSoundFileName = taskAudio.storedFileName,
                    customSoundMimeType = taskAudio.mimeType,
                    customSoundSizeBytes = taskAudio.sizeBytes,
                    customSoundSha256 = taskAudio.sha256
                )
            )
            database.openHelper.writableDatabase.execSQL(
                "INSERT INTO life_entries (module, title, details, isDone, reminderType, createdAtMillis, reminderSound, reminderVibration, customSoundFileName, customSoundMimeType, customSoundSizeBytes, customSoundSha256) " +
                    "VALUES (?, ?, '', 0, 'general', 1, 'notification', 'default', ?, ?, ?, ?)",
                arrayOf("خانه", "صدای هاب", lifeAudio.storedFileName, lifeAudio.mimeType, lifeAudio.sizeBytes, lifeAudio.sha256)
            )
            database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                assertTrue(cursor.moveToFirst() && cursor.getInt(0) == 0)
            }
            database.close()
            context.getDatabasePath(name).copyTo(backup, overwrite = true)

            DatabaseBackup.validateBackup(context, backup)
            DatabaseBackup.validateArchiveAudioMetadata(backup, listOf(taskAudio, lifeAudio))

            val mismatch = runCatching {
                DatabaseBackup.validateArchiveAudioMetadata(
                    backup,
                    listOf(taskAudio.copy(sizeBytes = taskAudio.sizeBytes + 1), lifeAudio)
                )
            }
            assertTrue("تغییر اندازه صدای ثبت‌شده باید رد شود", mismatch.isFailure)

            val missing = runCatching {
                DatabaseBackup.validateArchiveAudioMetadata(backup, listOf(taskAudio))
            }
            assertTrue("حذف صدای ثبت‌شده از manifest باید رد شود", missing.isFailure)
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
    fun rejectsBackupWithFutureDatabaseVersionTwentyOne() {
        val file = File(context.cacheDir, "backup-future-${UUID.randomUUID()}.db")
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.version = 21
        db.close()

        try {
            val result = runCatching { DatabaseBackup.validateBackup(context, file) }
            assertTrue("نسخه دیتابیس ۲۱ که از نسخه فعلی ۲۰ جدیدتر است نباید پذیرفته شود", result.isFailure)
        } finally {
            file.delete()
        }
    }

    @Test
    fun archiveRestorePreservesOrphanedUuidAttachmentsAndPrefersIncomingArchiveFiles() {
        val token = UUID.randomUUID().toString()
        val current = File(context.cacheDir, "attachments-current-$token")
        val staged = File(context.cacheDir, "attachments-staged-$token")
        val orphanedUuidName = "${UUID.randomUUID()}.pdf"
        val unknownName = "legacy-unindexed-document.bin"
        val archivedName = "${UUID.randomUUID()}.pdf"
        try {
            assertTrue(current.mkdirs())
            assertTrue(staged.mkdirs())
            File(current, orphanedUuidName).writeText("orphaned-user-document")
            File(current, unknownName).writeText("legacy-user-document")
            File(current, archivedName).writeText("old-local-copy")
            File(staged, archivedName).writeText("incoming-archive-copy")

            DatabaseBackup.preserveUnmanagedAttachmentFiles(
                currentDirectory = current,
                stagedDirectory = staged,
                archivedFileNames = setOf(archivedName)
            )

            assertEquals("orphaned-user-document", File(staged, orphanedUuidName).readText())
            assertEquals("legacy-user-document", File(staged, unknownName).readText())
            assertEquals("incoming-archive-copy", File(staged, archivedName).readText())
        } finally {
            current.deleteRecursively()
            staged.deleteRecursively()
        }
    }

    @Test
    fun archiveRestorePreservesOrphanedAudioFilesAndPrefersIncomingArchiveFiles() {
        val token = UUID.randomUUID().toString()
        val current = File(context.cacheDir, "audio-current-$token")
        val staged = File(context.cacheDir, "audio-staged-$token")
        val orphanedName = "${UUID.randomUUID()}.mp3"
        val legacyName = "legacy-unindexed-audio.bin"
        val archivedName = "${UUID.randomUUID()}.m4a"
        try {
            assertTrue(current.mkdirs())
            assertTrue(staged.mkdirs())
            File(current, orphanedName).writeText("orphaned-private-audio")
            File(current, legacyName).writeText("legacy-private-audio")
            File(current, archivedName).writeText("old-local-audio")
            File(staged, archivedName).writeText("incoming-archive-audio")

            DatabaseBackup.preserveUnmanagedAudioFiles(
                currentDirectory = current,
                stagedDirectory = staged,
                archivedNames = setOf(archivedName)
            )

            assertEquals("orphaned-private-audio", File(staged, orphanedName).readText())
            assertEquals("legacy-private-audio", File(staged, legacyName).readText())
            assertEquals("incoming-archive-audio", File(staged, archivedName).readText())
        } finally {
            current.deleteRecursively()
            staged.deleteRecursively()
        }
    }
}
