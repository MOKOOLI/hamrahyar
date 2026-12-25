package ir.hamrahyar.app.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** A versioned, checksummed, path-safe container for a Room database and private attachments. */
internal object BackupArchiveCodec {
    private const val FORMAT_VERSION = 1
    private const val MANIFEST_ENTRY = "manifest.properties"
    private const val DATABASE_ENTRY = "database.sqlite"
    private const val ATTACHMENT_PREFIX = "attachments/"
    private const val MAX_MANIFEST_BYTES = 256 * 1024
    private const val MAX_ATTACHMENTS = 200
    private const val MAX_DATABASE_BYTES = 256L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 1024L * 1024L * 1024L
    private const val MAX_ATTACHMENT_BYTES = 20L * 1024L * 1024L

    data class AttachmentRecord(
        val storedFileName: String,
        val mimeType: String,
        val sizeBytes: Long,
        val sha256: String
    )

    data class ExtractedArchive(
        val databaseFile: File,
        val attachmentDirectory: File,
        val attachments: List<AttachmentRecord>
    )

    fun write(
        databaseFile: File,
        attachmentDirectory: File,
        attachments: List<AttachmentRecord>,
        destination: File
    ) {
        require(databaseFile.isFile && databaseFile.length() in 1..MAX_DATABASE_BYTES) {
            "اندازه پایگاه داده برای پشتیبان‌گیری معتبر نیست."
        }
        require(attachments.size <= MAX_ATTACHMENTS) { "تعداد پیوست‌ها از حد مجاز بیشتر است." }
        val totalPayloadBytes = databaseFile.length() + attachments.sumOf { it.sizeBytes }
        require(totalPayloadBytes <= MAX_TOTAL_BYTES) { "حجم کل پشتیبان از حد مجاز بیشتر است." }
        require(attachments.map { it.storedFileName }.distinct().size == attachments.size) {
            "نام فایل پیوست تکراری است."
        }
        val manifest = Properties().apply {
            setProperty("formatVersion", FORMAT_VERSION.toString())
            setProperty("database.sha256", sha256(databaseFile))
            setProperty("attachment.count", attachments.size.toString())
            attachments.forEachIndexed { index, item ->
                validateRecord(item)
                setProperty("attachment.$index.name", item.storedFileName)
                setProperty("attachment.$index.mime", item.mimeType)
                setProperty("attachment.$index.size", item.sizeBytes.toString())
                setProperty("attachment.$index.sha256", item.sha256.lowercase())
            }
        }
        val manifestBytes = ByteArrayOutputStream().use { output ->
            manifest.store(output, "HamrahYar backup")
            output.toByteArray()
        }
        require(manifestBytes.size <= MAX_MANIFEST_BYTES) { "فهرست پشتیبان بیش از حد بزرگ است." }

        require(!destination.exists()) { "فایل مقصد پشتیبان از قبل وجود دارد." }
        destination.parentFile?.mkdirs()
        try {
            ZipOutputStream(FileOutputStream(destination).buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                zip.write(manifestBytes)
                zip.closeEntry()
                addFile(zip, databaseFile, DATABASE_ENTRY)
                attachments.forEach { record ->
                    val file = safeChild(attachmentDirectory, record.storedFileName)
                    require(file.isFile && file.length() == record.sizeBytes) {
                        "پیوست " + record.storedFileName + " پیدا نشد یا اندازه آن تغییر کرده است."
                    }
                    require(sha256(file).equals(record.sha256, ignoreCase = true)) {
                        "صحت پیوست " + record.storedFileName + " تأیید نشد."
                    }
                    require(hasExpectedSignature(file, record.mimeType)) {
                        "ساختار محتوای پیوست " + record.storedFileName + " با نوع فایل سازگار نیست."
                    }
                    addFile(zip, file, ATTACHMENT_PREFIX + record.storedFileName)
                }
            }
        } catch (failure: Throwable) {
            if (destination.exists() && !destination.delete()) {
                failure.addSuppressed(IllegalStateException("پاک‌سازی فایل پشتیبان ناقص ناموفق بود."))
            }
            throw failure
        }
    }

    fun extract(archiveFile: File, destinationDirectory: File): ExtractedArchive {
        require(archiveFile.isFile && archiveFile.length() > 0L) { "فایل پشتیبان خالی است." }
        require(!destinationDirectory.exists() || destinationDirectory.listFiles().isNullOrEmpty()) {
            "محل موقت بازیابی باید خالی باشد."
        }
        require(destinationDirectory.mkdirs() || destinationDirectory.isDirectory) {
            "ساخت پوشه موقت بازیابی ممکن نشد."
        }
        val root = destinationDirectory.canonicalFile
        val database = File(root, DATABASE_ENTRY)
        val attachmentsDir = File(root, "attachments").apply { mkdirs() }
        var records: List<AttachmentRecord>? = null
        var expectedDatabaseHash: String? = null
        val seen = mutableSetOf(MANIFEST_ENTRY)
        var totalBytes = 0L

        try {
            ZipInputStream(FileInputStream(archiveFile).buffered()).use { zip ->
                val first = zip.nextEntry ?: throw IllegalArgumentException("ساختار فایل پشتیبان معتبر نیست.")
                require(first.name == MANIFEST_ENTRY && !first.isDirectory) {
                    "فهرست نسخه پشتیبان پیدا نشد."
                }
                val manifestBytes = readBounded(zip, MAX_MANIFEST_BYTES)
                zip.closeEntry()
                val manifest = Properties().apply { load(ByteArrayInputStream(manifestBytes)) }
                require(manifest.getProperty("formatVersion")?.toIntOrNull() == FORMAT_VERSION) {
                    "نسخه قالب پشتیبان پشتیبانی نمی‌شود."
                }
                expectedDatabaseHash = manifest.getProperty("database.sha256")
                    ?.takeIf { it.matches(Regex("[a-fA-F0-9]{64}")) }
                    ?: throw IllegalArgumentException("شناسه صحت پایگاه داده در فهرست معتبر نیست.")
                val count = manifest.getProperty("attachment.count")?.toIntOrNull()
                    ?: throw IllegalArgumentException("تعداد پیوست‌ها در فهرست معتبر نیست.")
                require(count in 0..MAX_ATTACHMENTS) { "تعداد پیوست‌ها از حد مجاز بیشتر است." }
                val parsedRecords = (0 until count).map { index ->
                    AttachmentRecord(
                        storedFileName = manifest.getProperty("attachment.$index.name") ?: "",
                        mimeType = manifest.getProperty("attachment.$index.mime") ?: "",
                        sizeBytes = manifest.getProperty("attachment.$index.size")?.toLongOrNull() ?: -1L,
                        sha256 = manifest.getProperty("attachment.$index.sha256") ?: ""
                    ).also(::validateRecord)
                }
                records = parsedRecords
                require(parsedRecords.map { it.storedFileName }.distinct().size == parsedRecords.size) {
                    "فهرست شامل نام پیوست تکراری است."
                }
                val expectedEntries = parsedRecords.map { ATTACHMENT_PREFIX + it.storedFileName }.toSet() +
                    DATABASE_ENTRY + MANIFEST_ENTRY

                while (true) {
                    val entry = zip.nextEntry ?: break
                    require(!entry.isDirectory && entry.name in expectedEntries) {
                        "فایل پشتیبان شامل مسیر یا محتوای غیرمجاز است."
                    }
                    require(seen.add(entry.name)) { "فایل تکراری در پشتیبان وجود دارد." }
                    val output = when {
                        entry.name == DATABASE_ENTRY -> database
                        entry.name.startsWith(ATTACHMENT_PREFIX) -> {
                            val name = entry.name.removePrefix(ATTACHMENT_PREFIX)
                            require(name.isNotBlank() && '/' !in name && '\\' !in name) {
                                "مسیر پیوست معتبر نیست."
                            }
                            safeChild(attachmentsDir, name)
                        }
                        else -> throw IllegalArgumentException("ورودی غیرمنتظره در پشتیبان وجود دارد.")
                    }
                    val limit = if (entry.name == DATABASE_ENTRY) MAX_DATABASE_BYTES else MAX_ATTACHMENT_BYTES
                    val digest = MessageDigest.getInstance("SHA-256")
                    val written = FileOutputStream(output).use { out ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var size = 0L
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            size += read
                            totalBytes += read
                            require(size <= limit && totalBytes <= MAX_TOTAL_BYTES) {
                                "حجم بازشده پشتیبان از حد مجاز بیشتر است."
                            }
                            digest.update(buffer, 0, read)
                            out.write(buffer, 0, read)
                        }
                        out.fd.sync()
                        size
                    }
                    if (entry.name == DATABASE_ENTRY) {
                        require(written > 0L && digest.digest().hex().equals(expectedDatabaseHash, true)) {
                            "صحت پایگاه داده داخل پشتیبان تأیید نشد."
                        }
                    } else {
                        val record = parsedRecords.first { ATTACHMENT_PREFIX + it.storedFileName == entry.name }
                        require(written == record.sizeBytes && digest.digest().hex().equals(record.sha256, true)) {
                            "اندازه یا checksum یکی از پیوست‌ها معتبر نیست."
                        }
                        require(hasExpectedSignature(output, record.mimeType)) {
                            "محتوای پیوست با نوع فایل اعلام‌شده سازگار نیست."
                        }
                    }
                    zip.closeEntry()
                }
                require(seen == expectedEntries) { "یک یا چند فایل لازم در پشتیبان وجود ندارد." }
            }
            return ExtractedArchive(database, attachmentsDir, requireNotNull(records))
        } catch (error: Throwable) {
            destinationDirectory.deleteRecursively()
            throw error
        }
    }

    private fun validateRecord(record: AttachmentRecord) {
        require(record.storedFileName.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(pdf|jpg|png|webp)"))) {
            "نام فایل پیوست در پشتیبان معتبر نیست."
        }
        val expectedMime = when (record.storedFileName.substringAfterLast('.')) {
            "pdf" -> "application/pdf"
            "jpg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> ""
        }
        require(record.mimeType == expectedMime) { "نوع فایل پیوست با پسوند آن سازگار نیست." }
        require(record.sizeBytes in 1..MAX_ATTACHMENT_BYTES) { "اندازه پیوست در پشتیبان معتبر نیست." }
        require(record.sha256.matches(Regex("[a-fA-F0-9]{64}"))) { "checksum پیوست معتبر نیست." }
    }

    private fun hasExpectedSignature(file: File, mime: String): Boolean {
        val header = FileInputStream(file).use { readHeader(it, 12) }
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

    /** Reads up to [maxBytes], tolerating legal short reads and defensive zero reads. */
    internal fun readHeader(input: java.io.InputStream, maxBytes: Int): ByteArray {
        require(maxBytes >= 0) { "سقف خواندن سربرگ معتبر نیست." }
        val header = ByteArray(maxBytes)
        var offset = 0
        while (offset < maxBytes) {
            val count = input.read(header, offset, maxBytes - offset)
            when {
                count < 0 -> break
                count == 0 -> {
                    val single = input.read()
                    if (single < 0) break
                    header[offset++] = single.toByte()
                }
                else -> offset += count
            }
        }
        return header.copyOf(offset)
    }

    private fun addFile(zip: ZipOutputStream, file: File, entryName: String) {
        zip.putNextEntry(ZipEntry(entryName))
        FileInputStream(file).use { it.copyTo(zip) }
        zip.closeEntry()
    }

    private fun safeChild(directory: File, name: String): File {
        require(name.isNotBlank() && '/' !in name && '\\' !in name && name != "." && name != "..") {
            "نام فایل در پشتیبان معتبر نیست."
        }
        val root = directory.canonicalFile
        val child = File(root, name).canonicalFile
        require(child.parentFile == root) { "مسیر فایل از پوشه مجاز خارج شده است." }
        return child
    }

    internal fun readBounded(input: java.io.InputStream, maxBytes: Int): ByteArray {
        require(maxBytes >= 0) { "سقف اندازه فهرست پشتیبان معتبر نیست." }
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) {
                // A zero-length bulk read must not leave archive parsing in a busy loop.
                val single = input.read()
                if (single < 0) break
                require(output.size() < maxBytes) {
                    "فهرست پشتیبان بیش از حد بزرگ است."
                }
                output.write(single)
                continue
            }
            require(count <= maxBytes - output.size()) {
                "فهرست پشتیبان بیش از حد بزرگ است."
            }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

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
        return digest.digest().hex()
    }

    private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }
}
