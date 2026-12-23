package ir.hamrahyar.app.data

import android.content.Context
import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import ir.hamrahyar.app.data.TestDocumentsProvider.Companion.AUTHORITY
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * End-to-end SAF stream test using an exported DocumentsProvider in the test APK.
 * No file:// URI or direct file stream is used by the backup API.
 */
class DatabaseBackupSafIntegrationTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun backupExportAndRestoreUseDocumentsProviderContentUris() = runBlocking {
        closeAndDeleteTarget()
        val rootDocumentUri = DocumentsContract.buildDocumentUri(AUTHORITY, "root")
        val backupUri = DocumentsContract.createDocument(
            context.contentResolver,
            rootDocumentUri,
            "application/octet-stream",
            "hamrahyar-saf-test.hybackup"
        )
        assertNotNull("Test DocumentsProvider must create a SAF document", backupUri)
        val uri = requireNotNull(backupUri)

        try {
            val database = HamrahYarDatabase.getInstance(context)
            val snapshotTaskId = database.taskDao().insert(
                TaskEntity(title = "رکورد پیش از پشتیبان SAF")
            )

            DatabaseBackup.export(
                context = context,
                database = database,
                destination = uri,
                password = null
            )

            context.contentResolver.openInputStream(uri).use { input ->
                assertNotNull("SAF provider must expose exported bytes", input)
                val header = ByteArray(4)
                val read = requireNotNull(input).read(header)
                assertTrue("Exported archive must be a ZIP archive", read == 4 &&
                    header.contentEquals(byteArrayOf(0x50, 0x4b, 0x03, 0x04)))
            }

            val current = HamrahYarDatabase.getInstance(context)
            val postExportTaskId = current.taskDao().insert(
                TaskEntity(title = "رکوردی که نباید پس از بازیابی بماند")
            )

            DatabaseBackup.restore(
                context = context,
                database = current,
                sourceUri = uri,
                password = null
            )

            val restored = HamrahYarDatabase.getInstance(context)
            assertNotNull(
                "Snapshot row must be restored from the provider URI",
                restored.taskDao().findById(snapshotTaskId)
            )
            assertFalse(
                "Post-export row must be absent after restore",
                restored.taskDao().findById(postExportTaskId) != null
            )

            val roots = context.contentResolver.query(
                DocumentsContract.buildRootsUri(AUTHORITY), null, null, null, null
            )
            assertNotNull("Provider root must be queryable through ContentResolver", roots)
            requireNotNull(roots).use { assertTrue(it.moveToFirst()) }
            assertTrue("The test URI must use the DocumentsProvider authority", uri.authority == AUTHORITY)
        } finally {
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
            closeAndDeleteTarget()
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
}
