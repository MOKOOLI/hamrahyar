package ir.hamrahyar.app.data

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.UUID

/**
 * Exercises the public restore path, not only the cryptographic helper.
 * These tests use file:// URIs as a deterministic stand-in for SAF documents.
 */
class DatabaseBackupEncryptionIntegrationTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun encryptedRestoreWithCorrectPasswordRestoresRoomSnapshot() = runBlocking {
        val archive = createValidArchive("encrypted-success")
        val encrypted = File(context.cacheDir, "encrypted-success-${UUID.randomUUID()}.hyenc")
        val target = freshTargetDatabase()
        try {
            target.taskDao().insert(TaskEntity(title = "رکورد قبلی"))
            BackupEncryption.encryptFile(archive, encrypted, "correct-password".toCharArray())

            DatabaseBackup.restore(
                context = context,
                database = target,
                sourceUri = Uri.fromFile(encrypted),
                password = "correct-password".toCharArray()
            )

            val restored = HamrahYarDatabase.getInstance(context)
            assertTrue("باید رکورد داخل آرشیو رمزدار بازیابی شود", hasTask(restored, "رکورد داخل آرشیو"))
            assertTrue("رکورد قدیمی نباید باقی بماند", !hasTask(restored, "رکورد قبلی"))
        } finally {
            encrypted.delete()
            archive.delete()
            closeAndDeleteTarget()
        }
    }

    @Test
    fun wrongPasswordLeavesLiveRoomDatabaseUntouched() = runBlocking {
        val archive = createValidArchive("encrypted-wrong-password")
        val encrypted = File(context.cacheDir, "encrypted-wrong-${UUID.randomUUID()}.hyenc")
        val target = freshTargetDatabase()
        try {
            target.taskDao().insert(TaskEntity(title = "داده‌ای که باید حفظ شود"))
            BackupEncryption.encryptFile(archive, encrypted, "correct-password".toCharArray())

            val failure = runCatching {
                DatabaseBackup.restore(
                    context = context,
                    database = target,
                    sourceUri = Uri.fromFile(encrypted),
                    password = "incorrect-password".toCharArray()
                )
            }

            assertTrue("رمز اشتباه باید بازیابی را متوقف کند", failure.isFailure)
            assertTrue(
                "پس از رمز اشتباه، دیتابیس زنده باید همچنان قابل خواندن و بدون تغییر باشد",
                hasTask(target, "داده‌ای که باید حفظ شود")
            )
        } finally {
            encrypted.delete()
            archive.delete()
            closeAndDeleteTarget()
        }
    }

    @Test
    fun legacyUnencryptedArchiveStillRestoresSuccessfully() = runBlocking {
        val archive = createValidArchive("legacy-restore")
        val target = freshTargetDatabase()
        try {
            target.taskDao().insert(TaskEntity(title = "رکورد موقت"))
            DatabaseBackup.restore(
                context = context,
                database = target,
                sourceUri = Uri.fromFile(archive),
                password = null
            )

            val restored = HamrahYarDatabase.getInstance(context)
            assertTrue("بکاپ قدیمی بدون رمز باید بازیابی شود", hasTask(restored, "رکورد داخل آرشیو"))
            assertTrue("رکورد موقت نباید باقی بماند", !hasTask(restored, "رکورد موقت"))
        } finally {
            archive.delete()
            closeAndDeleteTarget()
        }
    }

    private suspend fun createValidArchive(prefix: String): File {
        val name = "backup-source-$prefix-${UUID.randomUUID()}.db"
        val archive = File(context.cacheDir, "$prefix-${UUID.randomUUID()}.hybackup")
        val source = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            source.taskDao().insert(TaskEntity(title = "رکورد داخل آرشیو"))
            source.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                check(cursor.moveToFirst() && cursor.getInt(0) == 0) {
                    "Checkpoint دیتابیس مبدأ ناموفق بود."
                }
            }
            source.close()
            DatabaseBackup.validateBackup(context, context.getDatabasePath(name))

            BackupArchiveCodec.write(
                databaseFile = context.getDatabasePath(name),
                attachmentDirectory = File(context.filesDir, "document-attachments"),
                attachments = emptyList(),
                destination = archive
            )
            return archive
        } catch (failure: Throwable) {
            archive.delete()
            throw failure
        } finally {
            source.close()
            context.deleteDatabase(name)
        }
    }

    private fun freshTargetDatabase(): HamrahYarDatabase {
        closeAndDeleteTarget()
        return HamrahYarDatabase.getInstance(context).also {
            it.openHelper.writableDatabase
        }
    }

    private fun closeAndDeleteTarget() {
        runCatching { HamrahYarDatabase.getInstance(context).close() }
        HamrahYarDatabase.clearInstance()
        context.deleteDatabase("hamrahyar.db")
        val target = context.getDatabasePath("hamrahyar.db")
        File(target.path + "-wal").delete()
        File(target.path + "-shm").delete()
        File(target.path + "-journal").delete()
    }

    private fun hasTask(database: HamrahYarDatabase, title: String): Boolean =
        database.openHelper.readableDatabase.query(
            "SELECT COUNT(*) FROM tasks WHERE title = ?",
            arrayOf(title)
        ).use { cursor ->
            cursor.moveToFirst() && cursor.getLong(0) == 1L
        }
}
