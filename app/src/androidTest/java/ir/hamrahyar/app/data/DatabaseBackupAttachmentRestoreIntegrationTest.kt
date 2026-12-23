package ir.hamrahyar.app.data

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.hamrahyar.app.documents.DocumentAttachmentStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/**
 * Exercises archive restore with a real private attachment payload.
 * The source attachment is staged outside app-private storage so the test
 * proves restore actually materializes bytes from the archive.
 */
class DatabaseBackupAttachmentRestoreIntegrationTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun archiveRestoreReplacesAttachmentFilesAndRestoresExactContent() = runBlocking {
        closeAndDeleteTarget()
        val token = UUID.randomUUID().toString()
        val sourceDatabaseName = "attachment-source-$token.db"
        val archive = File(context.cacheDir, "attachment-restore-$token.hybackup")
        val sourceAttachmentDirectory = File(context.cacheDir, "attachment-source-files-$token")
        val privateAttachmentDirectory = File(
            context.filesDir,
            DocumentAttachmentStore.ATTACHMENT_DIRECTORY
        )
        val sourceBytes = "%PDF-1.7\nHamrahYar attachment restore integration test\n%%EOF\n"
            .toByteArray(Charsets.US_ASCII)
        val sourceStoredName = "$token.pdf"
        val sourceFile = File(sourceAttachmentDirectory, sourceStoredName)
        val oldStoredName = "${UUID.randomUUID()}.pdf"
        val oldFile = File(privateAttachmentDirectory, oldStoredName)
        val oldBytes = "%PDF-1.4\nOld live attachment\n%%EOF\n".toByteArray(Charsets.US_ASCII)
        val sourceDatabase = Room.databaseBuilder(
            context,
            HamrahYarDatabase::class.java,
            sourceDatabaseName
        ).build()

        try {
            assertTrue(sourceAttachmentDirectory.mkdirs() || sourceAttachmentDirectory.isDirectory)
            assertTrue(privateAttachmentDirectory.mkdirs() || privateAttachmentDirectory.isDirectory)
            sourceFile.writeBytes(sourceBytes)
            oldFile.writeBytes(oldBytes)

            val sourceDocumentId = sourceDatabase.documentDao().insert(
                DocumentEntity(title = "سند داخل آرشیو", category = "شخصی")
            )
            val sourceAttachment = DocumentAttachmentEntity(
                documentId = sourceDocumentId,
                displayName = "سند آرشیوی.pdf",
                mimeType = "application/pdf",
                sizeBytes = sourceBytes.size.toLong(),
                storedFileName = sourceStoredName,
                sha256 = sha256(sourceBytes)
            )
            sourceDatabase.documentAttachmentDao().insert(sourceAttachment)
            sourceDatabase.openHelper.writableDatabase
                .query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                    assertTrue(cursor.moveToFirst() && cursor.getInt(0) == 0)
                }
            sourceDatabase.close()

            BackupArchiveCodec.write(
                databaseFile = context.getDatabasePath(sourceDatabaseName),
                attachmentDirectory = sourceAttachmentDirectory,
                attachments = listOf(
                    BackupArchiveCodec.AttachmentRecord(
                        storedFileName = sourceStoredName,
                        mimeType = sourceAttachment.mimeType,
                        sizeBytes = sourceAttachment.sizeBytes,
                        sha256 = sourceAttachment.sha256
                    )
                ),
                destination = archive
            )

            // Remove the source payload before restore; only the archive now contains it.
            sourceAttachmentDirectory.deleteRecursively()

            val liveDatabase = HamrahYarDatabase.getInstance(context)
            val oldDocumentId = liveDatabase.documentDao().insert(
                DocumentEntity(title = "سند قدیمی", category = "شخصی")
            )
            liveDatabase.documentAttachmentDao().insert(
                DocumentAttachmentEntity(
                    documentId = oldDocumentId,
                    displayName = "پیوست قدیمی.pdf",
                    mimeType = "application/pdf",
                    sizeBytes = oldBytes.size.toLong(),
                    storedFileName = oldStoredName,
                    sha256 = sha256(oldBytes)
                )
            )

            DatabaseBackup.restore(
                context = context,
                database = liveDatabase,
                sourceUri = Uri.fromFile(archive),
                password = null
            )

            val restoredDatabase = HamrahYarDatabase.getInstance(context)
            val restoredAttachments = restoredDatabase.documentAttachmentDao().getAll()
            assertEquals("فقط پیوست داخل آرشیو باید در دیتابیس بازیابی‌شده باشد", 1, restoredAttachments.size)
            val restored = restoredAttachments.single()
            assertEquals("سند داخل آرشیو", restoredDatabase.documentDao().findById(restored.documentId)?.title)
            assertEquals(sourceStoredName, restored.storedFileName)
            assertEquals(sourceBytes.size.toLong(), restored.sizeBytes)

            val restoredFile = DocumentAttachmentStore.verifyPrivateFile(context, restored)
            assertArrayEquals("محتوای باینری پیوست باید دقیقاً از آرشیو بازیابی شود", sourceBytes, restoredFile.readBytes())
            assertFalse("فایل پیوست قدیمیِ مدیریت‌شده نباید پس از جایگزینی باقی بماند", oldFile.exists())
            assertTrue("فایل پیوست آرشیو باید در فضای خصوصی برنامه ایجاد شود", restoredFile.isFile)
        } finally {
            sourceDatabase.close()
            archive.delete()
            sourceAttachmentDirectory.deleteRecursively()
            oldFile.delete()
            File(privateAttachmentDirectory, sourceStoredName).delete()
            closeAndDeleteTarget()
            context.deleteDatabase(sourceDatabaseName)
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

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
}
