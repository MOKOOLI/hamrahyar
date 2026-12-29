package ir.hamrahyar.app.documents

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import ir.hamrahyar.app.data.BackupArchiveCodec
import ir.hamrahyar.app.data.DocumentAttachmentEntity
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.sync.Mutex

/**
 * Copies a selected document into app-private storage. It never keeps the external URI
 * and accepts only PDF/JPEG/PNG/WebP files with matching signatures.
 */
object DocumentAttachmentStore {
    /** Serializes file/Room metadata operations against startup orphan cleanup. */
    val storageMutex = Mutex()
    const val MAX_FILE_SIZE_BYTES = 20L * 1024L * 1024L
    private val allowedMimeTypes = setOf("application/pdf", "image/jpeg", "image/png", "image/webp")

    fun copyFromUri(context: Context, documentId: Long, uri: Uri): DocumentAttachmentEntity {
        require(documentId > 0L) { "ابتدا سند را ذخیره کن." }
        val resolver = context.contentResolver
        val providerMime = resolver.getType(uri)?.substringBefore(';')?.lowercase()
            ?: throw IllegalArgumentException("نوع فایل مشخص نیست.")
        require(providerMime in allowedMimeTypes) { "فقط PDF و تصویرهای JPEG، PNG یا WebP پذیرفته می‌شوند." }

        val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }?.take(160)?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "پیوست"

        val directory = File(context.filesDir, ATTACHMENT_DIRECTORY).apply { mkdirs() }
        require(directory.isDirectory) { "فضای خصوصی برنامه در دسترس نیست." }
        val extension = when (providerMime) {
            "application/pdf" -> ".pdf"
            "image/jpeg" -> ".jpg"
            "image/png" -> ".png"
            else -> ".webp"
        }
        val storedName = UUID.randomUUID().toString() + extension
        val destination = File(directory, storedName)
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        try {
            val input = resolver.openInputStream(uri) ?: throw IllegalArgumentException("فایل قابل خواندن نیست.")
            input.use { source ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_FILE_SIZE_BYTES) { "حجم هر پیوست حداکثر ۲۰ مگابایت است." }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            require(total > 0L) { "فایل خالی قابل پیوست نیست." }
            require(hasExpectedSignature(destination, providerMime)) { "محتوای فایل با نوع اعلام‌شده سازگار نیست." }
            return DocumentAttachmentEntity(
                documentId = documentId,
                displayName = displayName,
                mimeType = providerMime,
                sizeBytes = total,
                storedFileName = storedName,
                sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            )
        } catch (error: Throwable) {
            destination.delete()
            throw error
        }
    }

    fun resolvePrivateFile(context: Context, attachment: DocumentAttachmentEntity): File {
        require(isSafeStoredFileName(attachment.storedFileName)) {
            "شناسه فایل پیوست معتبر نیست."
        }
        val root = File(context.filesDir, ATTACHMENT_DIRECTORY).canonicalFile
        val file = File(root, attachment.storedFileName).canonicalFile
        require(file.parentFile == root && file.isFile) { "فایل پیوست پیدا نشد." }
        return file
    }

    fun deletePrivateFile(context: Context, attachment: DocumentAttachmentEntity): Boolean =
        resolvePrivateFile(context, attachment).delete()

    /**
     * Removes only generated attachment files that have no Room metadata.
     * Unknown filenames and directories are left untouched.
     */
    fun removeOrphanedPrivateFiles(context: Context, knownStoredNames: Set<String>): Int {
        val directory = File(context.filesDir, ATTACHMENT_DIRECTORY)
        if (!directory.isDirectory) return 0
        val orphans = findOrphanedStoredNames(
            directory.listFiles()?.filter { it.isFile }?.map { it.name }.orEmpty(),
            knownStoredNames
        )
        return orphans.count { name ->
            if (!isSafeStoredFileName(name)) false
            else File(directory, name).canonicalFile.let { file ->
                file.parentFile == directory.canonicalFile && file.isFile && file.delete()
            }
        }
    }

    internal fun findOrphanedStoredNames(
        diskNames: List<String>,
        knownStoredNames: Set<String>
    ): List<String> = diskNames.filter { name ->
        isSafeStoredFileName(name) && name !in knownStoredNames
    }

    fun verifyPrivateFile(context: Context, attachment: DocumentAttachmentEntity): File {
        val file = resolvePrivateFile(context, attachment)
        require(file.length() == attachment.sizeBytes) { "اندازه فایل پیوست تغییر کرده است." }
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        require(actual.equals(attachment.sha256, ignoreCase = true)) { "صحت فایل پیوست تأیید نشد." }
        return file
    }

    internal fun isSafeStoredFileName(name: String): Boolean =
        name.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(pdf|jpg|png|webp)"))

    internal fun hasExpectedSignature(file: File, mime: String): Boolean {
        // Reuse the short-read-safe header reader used by backup validation.
        val header = FileInputStream(file).use { BackupArchiveCodec.readHeader(it, 12) }
        return when (mime) {
            "application/pdf" -> header.size >= 5 &&
                String(header, 0, 5, Charsets.US_ASCII) == "%PDF-"
            "image/jpeg" -> header.size >= 3 && header[0] == 0xFF.toByte() &&
                header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()
            "image/png" -> header.size >= 8 && header.copyOfRange(0, 8).contentEquals(
                byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
            )
            "image/webp" -> header.size >= 12 &&
                String(header, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                String(header, 8, 4, Charsets.US_ASCII) == "WEBP"
            else -> false
        }
    }

    const val ATTACHMENT_DIRECTORY = "document-attachments"
}
