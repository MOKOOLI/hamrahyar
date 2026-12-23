package ir.hamrahyar.app.data

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsProvider
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import java.io.File

/**
 * Minimal exported DocumentsProvider installed only in the instrumentation APK.
 * It exercises the same ContentResolver streams used by Android's system picker.
 */
class TestDocumentsProvider : DocumentsProvider() {
    companion object {
        const val AUTHORITY = "ir.hamrahyar.app.test.documents"
        private const val ROOT_ID = "test-root"
        private const val ROOT_DOCUMENT_ID = "root"
    }

    private lateinit var root: File

    override fun onCreate(): Boolean {
        root = File(requireNotNull(context).filesDir, "documents-provider-fixture")
        root.mkdirs()
        return true
    }

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val columns = projection ?: arrayOf(
            Root.COLUMN_ROOT_ID,
            Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_TITLE,
            Root.COLUMN_FLAGS,
            Root.COLUMN_MIME_TYPES,
            Root.COLUMN_AVAILABLE_BYTES
        )
        return MatrixCursor(columns).apply {
            newRow().apply {
                add(Root.COLUMN_ROOT_ID, ROOT_ID)
                add(Root.COLUMN_DOCUMENT_ID, ROOT_DOCUMENT_ID)
                add(Root.COLUMN_TITLE, "HamrahYar test documents")
                add(Root.COLUMN_FLAGS, Root.FLAG_SUPPORTS_CREATE)
                add(Root.COLUMN_MIME_TYPES, "*/*")
                add(Root.COLUMN_AVAILABLE_BYTES, root.usableSpace)
            }
        }
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        require(documentId == ROOT_DOCUMENT_ID || safeFile(documentId).isFile)
        val columns = projection ?: documentColumns()
        return MatrixCursor(columns).apply {
            newRow().apply {
                if (documentId == ROOT_DOCUMENT_ID) {
                    add(Document.COLUMN_DOCUMENT_ID, ROOT_DOCUMENT_ID)
                    add(Document.COLUMN_DISPLAY_NAME, "Test documents")
                    add(Document.COLUMN_MIME_TYPE, Document.MIME_TYPE_DIR)
                    add(Document.COLUMN_FLAGS, Document.FLAG_DIR_SUPPORTS_CREATE)
                    add(Document.COLUMN_SIZE, 0L)
                    add(Document.COLUMN_LAST_MODIFIED, 0L)
                } else {
                    val file = safeFile(documentId)
                    add(Document.COLUMN_DOCUMENT_ID, file.name)
                    add(Document.COLUMN_DISPLAY_NAME, file.name)
                    add(Document.COLUMN_MIME_TYPE, "application/octet-stream")
                    add(Document.COLUMN_FLAGS, Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_WRITE)
                    add(Document.COLUMN_SIZE, file.length())
                    add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
                }
            }
        }
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        require(parentDocumentId == ROOT_DOCUMENT_ID)
        val columns = projection ?: documentColumns()
        return MatrixCursor(columns).apply {
            root.listFiles().orEmpty().filter { it.isFile }.forEach { file ->
                newRow().apply {
                    add(Document.COLUMN_DOCUMENT_ID, file.name)
                    add(Document.COLUMN_DISPLAY_NAME, file.name)
                    add(Document.COLUMN_MIME_TYPE, "application/octet-stream")
                    add(Document.COLUMN_FLAGS, Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_WRITE)
                    add(Document.COLUMN_SIZE, file.length())
                    add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
                }
            }
        }
    }

    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        require(parentDocumentId == ROOT_DOCUMENT_ID)
        require(displayName.isNotBlank() && displayName.none { it == '/' || it == '\\' })
        val file = safeFile(displayName)
        check(!file.exists()) { "Document already exists" }
        check(file.createNewFile()) { "Could not create document" }
        return file.name
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?
    ): ParcelFileDescriptor {
        val file = safeFile(documentId)
        val flags = when (mode) {
            "r" -> ParcelFileDescriptor.MODE_READ_ONLY
            "w", "wt" -> ParcelFileDescriptor.MODE_WRITE_ONLY or
                ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE
            "wa" -> ParcelFileDescriptor.MODE_WRITE_ONLY or
                ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_APPEND
            else -> throw IllegalArgumentException("Unsupported mode: $mode")
        }
        return ParcelFileDescriptor.open(file, flags)
    }

    override fun deleteDocument(documentId: String) {
        check(safeFile(documentId).delete()) { "Could not delete test document" }
    }

    override fun getDocumentType(documentId: String): String =
        if (documentId == ROOT_DOCUMENT_ID) Document.MIME_TYPE_DIR else "application/octet-stream"

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean =
        parentDocumentId == ROOT_DOCUMENT_ID && safeFile(documentId).isFile

    private fun safeFile(documentId: String): File {
        require(documentId.isNotBlank() && documentId != ROOT_DOCUMENT_ID)
        val file = File(root, documentId)
        require(file.canonicalFile.parentFile == root.canonicalFile) { "Invalid document id" }
        return file
    }

    private fun documentColumns() = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_FLAGS,
        Document.COLUMN_SIZE,
        Document.COLUMN_LAST_MODIFIED
    )
}
