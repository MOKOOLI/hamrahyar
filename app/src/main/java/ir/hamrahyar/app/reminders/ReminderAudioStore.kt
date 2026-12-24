package ir.hamrahyar.app.reminders

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** Copies selected audio into private storage; the provider URI is not retained as the source of truth. */
object ReminderAudioStore {
    const val MAX_FILE_SIZE_BYTES = 20L * 1024L * 1024L
    const val AUDIO_DIRECTORY = "reminder-audio"

    /** Serializes audio file mutations with backup snapshots and archive restoration. */
    private val storageLock = ReentrantLock()

    internal fun <T> withStorageLock(block: () -> T): T = storageLock.withLock(block)

    data class StoredAudio(
        val storedFileName: String,
        val mimeType: String,
        val sizeBytes: Long,
        val sha256: String,
        val displayName: String
    )

    private val extensions = mapOf(
        "audio/mpeg" to ".mp3", "audio/mp4" to ".m4a", "audio/aac" to ".aac",
        "audio/wav" to ".wav", "audio/x-wav" to ".wav", "audio/ogg" to ".ogg",
        "audio/opus" to ".opus", "audio/flac" to ".flac"
    )

    fun copyFromUri(context: Context, uri: Uri): StoredAudio = withStorageLock {
        copyFromUriLocked(context, uri)
    }

    private fun copyFromUriLocked(context: Context, uri: Uri): StoredAudio {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)?.substringBefore(';')?.lowercase()
            ?: throw IllegalArgumentException("نوع فایل صوتی مشخص نیست.")
        require(mime in extensions) { "این قالب صوتی پشتیبانی نمی‌شود." }
        val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?.take(160)?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "صدای یادآور"
        val directory = audioDirectory(context)
        require(directory.isDirectory) { "فضای خصوصی صدای یادآورها در دسترس نیست." }
        val name = UUID.randomUUID().toString() + extensions.getValue(mime)
        val target = File(directory, name)
        val temporary = File(directory, ".$name.tmp")
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        var committed = false
        try {
            val input = resolver.openInputStream(uri)
                ?: throw IllegalArgumentException("فایل صوتی قابل خواندن نیست.")
            input.use { source ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        size += count
                        require(size <= MAX_FILE_SIZE_BYTES) { "حجم فایل صوتی حداکثر ۲۰ مگابایت است." }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            require(size > 0L) { "فایل صوتی خالی قابل استفاده نیست." }
            require(hasExpectedSignature(temporary, mime)) {
                "محتوای فایل با قالب صوتی اعلام‌شده سازگار نیست."
            }
            require(temporary.renameTo(target)) { "ذخیره امن فایل صوتی انجام نشد." }
            committed = true
            return StoredAudio(name, mime, size, digest.digest().toHex(), displayName)
        } finally {
            if (!committed) {
                temporary.delete()
                target.delete()
            }
        }
    }

    fun resolve(context: Context, name: String): File {
        require(isSafeStoredFileName(name)) { "شناسه فایل صوتی معتبر نیست." }
        val root = audioDirectory(context).canonicalFile
        val file = File(root, name).canonicalFile
        require(file.parentFile == root && file.isFile) { "فایل صوتی یادآور پیدا نشد." }
        return file
    }

    fun verify(context: Context, audio: StoredAudio): File = withStorageLock {
        val file = resolve(context, audio.storedFileName)
        require(file.length() == audio.sizeBytes) { "اندازه فایل صوتی تغییر کرده است." }
        require(sha256(file).equals(audio.sha256, true)) { "صحت فایل صوتی یادآور تأیید نشد." }
        require(hasExpectedSignature(file, audio.mimeType)) { "قالب فایل صوتی معتبر نیست." }
        file
    }

    fun delete(context: Context, name: String): Boolean = withStorageLock {
        resolve(context, name).delete()
    }

    /** Removes only app-generated audio files that are no longer referenced by saved records. */
    fun removeOrphanedPrivateFiles(context: Context, referencedNames: Set<String>): Int = withStorageLock {
        val root = audioDirectory(context).canonicalFile
        root.listFiles().orEmpty().count { file ->
            val name = file.name
            val managed = isSafeStoredFileName(name) || isSafeTemporaryStoredFileName(name)
            if (!managed || !file.isFile || file.canonicalFile.parentFile != root) {
                false
            } else if (isSafeTemporaryStoredFileName(name) || name !in referencedNames) {
                file.delete()
            } else {
                false
            }
        }
    }

    internal fun isSafeTemporaryStoredFileName(name: String): Boolean =
        name.matches(Regex("\\\\.[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\\\.(mp3|m4a|aac|wav|ogg|opus|flac)\\\\.tmp"))

    internal fun isSafeStoredFileName(name: String): Boolean =
        name.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(mp3|m4a|aac|wav|ogg|opus|flac)"))

    internal fun hasExpectedSignature(file: File, mime: String): Boolean {
        val header = FileInputStream(file).use { input ->
            val bytes = ByteArray(12)
            var offset = 0
            while (offset < bytes.size) {
                val count = input.read(bytes, offset, bytes.size - offset)
                if (count < 0) break
                offset += count
            }
            bytes.copyOf(offset)
        }
        return when (mime) {
            "audio/mpeg" -> header.size >= 3 && (
                header[0] == 0x49.toByte() && header[1] == 0x44.toByte() && header[2] == 0x33.toByte() ||
                    header[0] == 0xFF.toByte() && (header[1].toInt() and 0xE0) == 0xE0
                )
            "audio/mp4" -> header.size >= 8 && String(header, 4, 4, Charsets.US_ASCII) == "ftyp"
            "audio/aac" -> header.size >= 2 && header[0] == 0xFF.toByte() &&
                ((header[1].toInt() and 0xFF) and 0xF6) == 0xF0
            "audio/wav", "audio/x-wav" -> header.size >= 12 &&
                String(header, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                String(header, 8, 4, Charsets.US_ASCII) == "WAVE"
            "audio/ogg", "audio/opus" -> header.size >= 4 && String(header, 0, 4, Charsets.US_ASCII) == "OggS"
            "audio/flac" -> header.size >= 4 && String(header, 0, 4, Charsets.US_ASCII) == "fLaC"
            else -> false
        }
    }

    private fun audioDirectory(context: Context): File =
        File(context.filesDir, AUDIO_DIRECTORY).apply { mkdirs() }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
