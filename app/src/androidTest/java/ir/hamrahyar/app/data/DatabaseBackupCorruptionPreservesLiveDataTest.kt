package ir.hamrahyar.app.data

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.hamrahyar.app.documents.DocumentAttachmentStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Verifies that a checksum-invalid attachment archive is rejected before the
 * live Room database is closed or any private attachment is replaced.
 */
class DatabaseBackupCorruptionPreservesLiveDataTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun corruptedAttachmentArchiveLeavesLiveDatabaseAndFilesUntouched() = runBlocking {
        closeAndDeleteTarget()
        val token = UUID.randomUUID().toString()
        val sourceName = "corrupt-source-$token.db"
        val sourceDbFile = context.getDatabasePath(sourceName)
        val sourceAttachmentDir = File(context.cacheDir, "corrupt-source-files-$token")
        val archive = File(context.cacheDir, "corrupt-archive-$token.hybackup")
        val rewritten = File(context.cacheDir, "corrupt-rewritten-$token.hybackup")
        val sourceStoredName = "$token.pdf"
        val sourceBytes = "%PDF-1.7\nOriginal archive attachment\n%%EOF\n"
            .toByteArray(Charsets.US_ASCII)
        val tamperedBytes = "%PDF-1.7\nTampered archive attachment\n%%EOF\n"
            .toByteArray(Charsets.US_ASCII)
        val sourceFile = File(sourceAttachmentDir, sourceStoredName)
        val sourceDatabase = Room.databaseBuilder(
            context, HamrahYarDatabase::class.java, sourceName
        ).build()

        val liveStoredName = "${UUID.randomUUID()}.pdf"
        val liveBytes = "%PDF-1.7\nExisting live attachment\n%%EOF\n"
            .toByteArray(Charsets.US_ASCII)
        val liveFile = File(
            context.filesDir,
            "${DocumentAttachmentStore.ATTACHMENT_DIRECTORY}/$liveStoredName"
        )

        try {
            assertTrue(sourceAttachmentDir.mkdirs() || sourceAttachmentDir.isDirectory)
            assertTrue(liveFile.parentFile?.mkdirs() == true || liveFile.parentFile?.isDirectory == true)
            sourceFile.writeBytes(sourceBytes)
            liveFile.writeBytes(liveBytes)

            val sourceDocumentId = sourceDatabase.documentDao().insert(
                DocumentEntity(title = "سند آرشیو خراب", category = "شخصی")
            )
            val sourceAttachment = DocumentAttachmentEntity(
                documentId = sourceDocumentId,
                displayName = "آرشیو.pdf",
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
                databaseFile = sourceDbFile,
                attachmentDirectory = sourceAttachmentDir,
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
            rewriteArchiveWithTamperedAttachment(
                source = archive,
                destination = rewritten,
                attachmentEntry = "attachments/$sourceStoredName",
                tamperedBytes = tamperedBytes
            )
            assertTrue(rewritten.isFile && rewritten.length() > 0L)

            val liveDatabase = HamrahYarDatabase.getInstance(context)
            val liveTaskId = liveDatabase.taskDao().insert(
                TaskEntity(title = "اطلاعات زنده باید حفظ شود")
            )
            val liveDocumentId = liveDatabase.documentDao().insert(
                DocumentEntity(title = "سند زنده", category = "شخصی")
            )
            liveDatabase.documentAttachmentDao().insert(
                DocumentAttachmentEntity(
                    documentId = liveDocumentId,
                    displayName = "پیوست زنده.pdf",
                    mimeType = "application/pdf",
                    sizeBytes = liveBytes.size.toLong(),
                    storedFileName = liveStoredName,
                    sha256 = sha256(liveBytes)
                )
            )

            val restoreFailure = runCatching {
                DatabaseBackup.restore(
                    context = context,
                    database = liveDatabase,
                    sourceUri = Uri.fromFile(rewritten),
                    password = null
                )
            }.exceptionOrNull()

            assertNotNull("آرشیو دارای پیوست دستکاری‌شده باید رد شود", restoreFailure)
            assertTrue(
                "خطا باید به دلیل checksum یا صحت پیوست باشد: $restoreFailure",
                restoreFailure?.message.orEmpty().contains("checksum", ignoreCase = true) ||
                    restoreFailure?.message.orEmpty().contains("پیوست", ignoreCase = true)
            )

            // The same live Room instance must remain usable because extraction fails
            // before restoreArchive reaches checkpoint/close/transactional replacement.
            assertEquals(
                "رکورد زنده باید پس از رد آرشیو خراب باقی بماند",
                "اطلاعات زنده باید حفظ شود",
                liveDatabase.taskDao().findById(liveTaskId)?.title
            )
            val liveAttachment = liveDatabase.documentAttachmentDao().getAll()
                .single { it.storedFileName == liveStoredName }
            assertEquals("سند زنده", liveDatabase.documentDao().findById(liveAttachment.documentId)?.title)
            val verifiedFile = DocumentAttachmentStore.verifyPrivateFile(context, liveAttachment)
            assertArrayEquals("بایت‌های پیوست زنده نباید تغییر کنند", liveBytes, verifiedFile.readBytes())
            assertTrue("فایل پیوست زنده باید در محل خصوصی باقی بماند", liveFile.isFile)
        } finally {
            sourceDatabase.close()
            archive.delete()
            rewritten.delete()
            sourceAttachmentDir.deleteRecursively()
            liveFile.delete()
            closeAndDeleteTarget()
            context.deleteDatabase(sourceName)
        }
    }

    private fun rewriteArchiveWithTamperedAttachment(
        source: File,
        destination: File,
        attachmentEntry: String,
        tamperedBytes: ByteArray
    ) {
        ZipInputStream(FileInputStream(source).buffered()).use { input ->
            ZipOutputStream(FileOutputStream(destination).buffered()).use { output ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    val bytes = ByteArrayOutputStream().use { buffer ->
                        input.copyTo(buffer)
                        buffer.toByteArray()
                    }
                    output.putNextEntry(ZipEntry(entry.name))
                    output.write(if (entry.name == attachmentEntry) tamperedBytes else bytes)
                    output.closeEntry()
                    input.closeEntry()
                }
            }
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
