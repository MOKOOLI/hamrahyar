package ir.hamrahyar.app.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Properties
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupArchiveCodecTest {
    @Test
    fun roundTripPreservesDatabaseAndAttachmentBytes() = withTempDirectory { root ->
        val database = File(root, "source.db").apply { writeText("sqlite-room-fixture") }
        val attachments = File(root, "attachments").apply { mkdirs() }
        val storedName = UUID.randomUUID().toString() + ".pdf"
        val attachmentBytes = "%PDF-1.7\nfixture attachment".toByteArray()
        File(attachments, storedName).writeBytes(attachmentBytes)
        val record = BackupArchiveCodec.AttachmentRecord(
            storedFileName = storedName,
            mimeType = "application/pdf",
            sizeBytes = attachmentBytes.size.toLong(),
            sha256 = attachmentBytes.sha256()
        )
        val archive = File(root, "backup.hybackup")
        BackupArchiveCodec.write(database, attachments, listOf(record), archive)

        val extracted = BackupArchiveCodec.extract(archive, File(root, "restore"))
        assertEquals(database.readBytes().toList(), extracted.databaseFile.readBytes().toList())
        assertEquals(attachmentBytes.toList(), File(extracted.attachmentDirectory, storedName).readBytes().toList())
        assertEquals(listOf(record), extracted.attachments)
    }

    @Test
    fun roundTripSupportsDatabaseWithoutAttachments() = withTempDirectory { root ->
        val database = File(root, "source.db").apply { writeText("sqlite-room-fixture") }
        val attachments = File(root, "attachments").apply { mkdirs() }
        val archive = File(root, "empty-attachments.hybackup")

        BackupArchiveCodec.write(database, attachments, emptyList(), archive)
        val extracted = BackupArchiveCodec.extract(archive, File(root, "restore"))

        assertEquals(database.readBytes().toList(), extracted.databaseFile.readBytes().toList())
        assertTrue(extracted.attachments.isEmpty())
        assertTrue(extracted.attachmentDirectory.isDirectory)
        assertTrue(extracted.attachmentDirectory.listFiles().isNullOrEmpty())
    }

    @Test
    fun rejectsMalformedUuidNameBeforeWritingArchive() = withTempDirectory { root ->
        val database = File(root, "source.db").apply { writeText("sqlite-room-fixture") }
        val attachments = File(root, "attachments").apply { mkdirs() }
        val invalid = BackupArchiveCodec.AttachmentRecord(
            storedFileName = "------------------------------------.pdf",
            mimeType = "application/pdf",
            sizeBytes = 8L,
            sha256 = "%PDF-1.7".toByteArray().sha256()
        )
        File(attachments, invalid.storedFileName).writeText("%PDF-1.7")
        val archive = File(root, "invalid-name.hybackup")

        val result = runCatching { BackupArchiveCodec.write(database, attachments, listOf(invalid), archive) }

        assertTrue(result.isFailure)
        assertFalse(archive.exists())
    }

    @Test
    fun rejectsAttachmentWithTamperedBytesAndCleansStaging() = withTempDirectory { root ->
        val databaseBytes = "database-fixture".toByteArray()
        val attachmentBytes = "%PDF-1.7\noriginal".toByteArray()
        val storedName = UUID.randomUUID().toString() + ".pdf"
        val manifest = manifest(databaseBytes, storedName, attachmentBytes, "application/pdf")
        val archive = File(root, "tampered.zip")
        writeZip(archive, manifest, databaseBytes, storedName to "%PDF-1.7\nchanged".toByteArray())
        val staging = File(root, "staging")

        val result = runCatching { BackupArchiveCodec.extract(archive, staging) }
        assertTrue(result.isFailure)
        assertFalse(staging.exists())
    }

    @Test
    fun readHeaderAccumulatesShortReadsUntilRequestedLength() {
        val bytes = byteArrayOf(1, 2, 3, 4, 5, 6)
        val input = object : ByteArrayInputStream(bytes) {
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                super.read(buffer, offset, minOf(length, 2))
        }
        assertTrue(bytes.contentEquals(BackupArchiveCodec.readHeader(input, bytes.size)))
    }

    @Test
    fun readHeaderMakesProgressAfterZeroLengthBulkRead() {
        val bytes = byteArrayOf(7, 8, 9)
        val input = object : ByteArrayInputStream(bytes) {
            private var returnZero = true
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (returnZero) {
                    returnZero = false
                    return 0
                }
                return super.read(buffer, offset, length)
            }
        }
        assertTrue(bytes.contentEquals(BackupArchiveCodec.readHeader(input, bytes.size)))
    }

    @Test
    fun readHeaderReturnsAvailableBytesWhenStreamEndsEarly() {
        val bytes = byteArrayOf(10, 11)
        assertTrue(bytes.contentEquals(BackupArchiveCodec.readHeader(ByteArrayInputStream(bytes), 8)))
    }

    @Test
    fun boundedManifestReadMakesProgressAfterZeroLengthBulkRead() {
        val bytes = byteArrayOf(4, 5, 6)
        val input = object : java.io.ByteArrayInputStream(bytes) {
            private var returnZero = true

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (returnZero) {
                    returnZero = false
                    return 0
                }
                return super.read(buffer, offset, length)
            }
        }

        assertTrue(bytes.contentEquals(BackupArchiveCodec.readBounded(input, bytes.size)))
    }

    @Test
    fun boundedManifestReadRejectsOverflowAtExactLimit() {
        val failure = runCatching {
            BackupArchiveCodec.readBounded(ByteArrayInputStream(byteArrayOf(1, 2)), 1)
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
    }

    @Test
    fun boundedManifestReadAcceptsEmptyInputAtZeroLimit() {
        assertTrue(
            BackupArchiveCodec.readBounded(ByteArrayInputStream(byteArrayOf()), 0).isEmpty()
        )
    }

    @Test
    fun rejectsPathTraversalInManifestBeforeWritingFiles() = withTempDirectory { root ->
        val databaseBytes = "database-fixture".toByteArray()
        val properties = Properties().apply {
            setProperty("formatVersion", "1")
            setProperty("database.sha256", databaseBytes.sha256())
            setProperty("attachment.count", "1")
            setProperty("attachment.0.name", "../escape.pdf")
            setProperty("attachment.0.mime", "application/pdf")
            setProperty("attachment.0.size", "5")
            setProperty("attachment.0.sha256", ByteArray(32).sha256())
        }
        val manifest = ByteArrayOutputStream().use { properties.store(it, null); it.toByteArray() }
        val archive = File(root, "traversal.zip")
        writeZip(archive, manifest, databaseBytes, null)
        val outside = File(root, "escape.pdf")
        val result = runCatching { BackupArchiveCodec.extract(archive, File(root, "staging")) }

        assertTrue(result.isFailure)
        assertFalse(outside.exists())
    }

    @Test
    fun rejectsMalformedUuidAttachmentNameInManifest() = withTempDirectory { root ->
        val databaseBytes = "database-fixture".toByteArray()
        val attachmentBytes = "%PDF-1.7".toByteArray()
        val malformedName = "------------------------------------.pdf"
        val manifest = manifest(databaseBytes, malformedName, attachmentBytes, "application/pdf")
        val archive = File(root, "malformed-uuid.zip")
        writeZip(archive, manifest, databaseBytes, malformedName to attachmentBytes)
        val staging = File(root, "staging")

        val result = runCatching { BackupArchiveCodec.extract(archive, staging) }

        assertTrue(result.isFailure)
        assertFalse(staging.exists())
    }

    @Test
    fun rejectsAttachmentWithValidChecksumButInvalidMimeSignature() = withTempDirectory { root ->
        val databaseBytes = "database-fixture".toByteArray()
        val invalidPdfBytes = "not-a-pdf-payload".toByteArray()
        val storedName = UUID.randomUUID().toString() + ".pdf"
        val manifest = manifest(databaseBytes, storedName, invalidPdfBytes, "application/pdf")
        val archive = File(root, "invalid-signature.zip")
        writeZip(archive, manifest, databaseBytes, storedName to invalidPdfBytes)
        val staging = File(root, "staging")

        val result = runCatching { BackupArchiveCodec.extract(archive, staging) }

        assertTrue(result.isFailure)
        assertFalse(staging.exists())
    }

    @Test
    fun removesPartialArchiveWhenAttachmentValidationFailsDuringWrite() = withTempDirectory { root ->
        val database = File(root, "source.db").apply { writeText("sqlite-room-fixture") }
        val attachments = File(root, "attachments").apply { mkdirs() }
        val storedName = UUID.randomUUID().toString() + ".pdf"
        val invalidBytes = "not-a-pdf".toByteArray()
        File(attachments, storedName).writeBytes(invalidBytes)
        val record = BackupArchiveCodec.AttachmentRecord(
            storedFileName = storedName,
            mimeType = "application/pdf",
            sizeBytes = invalidBytes.size.toLong(),
            sha256 = invalidBytes.sha256()
        )
        val archive = File(root, "partial.hybackup")

        val result = runCatching {
            BackupArchiveCodec.write(database, attachments, listOf(record), archive)
        }

        assertTrue("پیوست با امضای نامعتبر باید رد شود", result.isFailure)
        assertFalse("فایل آرشیو ناقص نباید باقی بماند", archive.exists())
    }

    @Test
    fun rejectsMissingAttachmentEntry() = withTempDirectory { root ->
        val databaseBytes = "database-fixture".toByteArray()
        val attachmentBytes = "%PDF-1.7".toByteArray()
        val storedName = UUID.randomUUID().toString() + ".pdf"
        val manifest = manifest(databaseBytes, storedName, attachmentBytes, "application/pdf")
        val archive = File(root, "missing.zip")
        writeZip(archive, manifest, databaseBytes, null)

        val result = runCatching { BackupArchiveCodec.extract(archive, File(root, "staging")) }
        assertTrue(result.isFailure)
    }


    @Test
    fun roundTripPreservesPrivateReminderAudioAndMetadata() = withTempDirectory { root ->
        val database = File(root, "source.db").apply { writeText("sqlite-room-fixture") }
        val attachments = File(root, "attachments").apply { mkdirs() }
        val audioDirectory = File(root, "reminder-audio").apply { mkdirs() }
        val name = UUID.randomUUID().toString() + ".mp3"
        val audioBytes = byteArrayOf(0x49, 0x44, 0x33, 1, 2, 3, 4)
        File(audioDirectory, name).writeBytes(audioBytes)
        val record = BackupArchiveCodec.AudioRecord(
            storedFileName = name,
            mimeType = "audio/mpeg",
            sizeBytes = audioBytes.size.toLong(),
            sha256 = audioBytes.sha256()
        )
        val archive = File(root, "audio-backup.hybackup")
        BackupArchiveCodec.write(
            databaseFile = database,
            attachmentDirectory = attachments,
            attachments = emptyList(),
            destination = archive,
            audioDirectory = audioDirectory,
            audios = listOf(record)
        )

        val extracted = BackupArchiveCodec.extract(archive, File(root, "restore"))

        assertEquals(2, extracted.formatVersion)
        assertEquals(listOf(record), extracted.audios)
        assertTrue(audioBytes.contentEquals(File(extracted.audioDirectory, name).readBytes()))
    }

    @Test
    fun extractsLegacyVersionOneArchiveWithoutAudioManifest() = withTempDirectory { root ->
        val databaseBytes = "legacy-database".toByteArray()
        val manifest = ByteArrayOutputStream().use { output ->
            Properties().apply {
                setProperty("formatVersion", "1")
                setProperty("database.sha256", databaseBytes.sha256())
                setProperty("attachment.count", "0")
            }.store(output, null)
            output.toByteArray()
        }
        val archive = File(root, "legacy-v1.hybackup")
        ZipOutputStream(FileOutputStream(archive)).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.properties")); zip.write(manifest); zip.closeEntry()
            zip.putNextEntry(ZipEntry("database.sqlite")); zip.write(databaseBytes); zip.closeEntry()
        }

        val extracted = BackupArchiveCodec.extract(archive, File(root, "restore"))

        assertEquals(1, extracted.formatVersion)
        assertTrue(extracted.audios.isEmpty())
        assertTrue(databaseBytes.contentEquals(extracted.databaseFile.readBytes()))
    }

    private fun manifest(
        database: ByteArray,
        name: String,
        attachment: ByteArray,
        mime: String
    ): ByteArray = ByteArrayOutputStream().use { output ->
        Properties().apply {
            setProperty("formatVersion", "1")
            setProperty("database.sha256", database.sha256())
            setProperty("attachment.count", "1")
            setProperty("attachment.0.name", name)
            setProperty("attachment.0.mime", mime)
            setProperty("attachment.0.size", attachment.size.toString())
            setProperty("attachment.0.sha256", attachment.sha256())
        }.store(output, null)
        output.toByteArray()
    }

    private fun writeZip(
        destination: File,
        manifest: ByteArray,
        database: ByteArray,
        attachment: Pair<String, ByteArray>?
    ) {
        ZipOutputStream(FileOutputStream(destination)).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.properties")); zip.write(manifest); zip.closeEntry()
            zip.putNextEntry(ZipEntry("database.sqlite")); zip.write(database); zip.closeEntry()
            attachment?.let { (name, bytes) ->
                zip.putNextEntry(ZipEntry("attachments/$name")); zip.write(bytes); zip.closeEntry()
            }
        }
    }

    private fun ByteArray.sha256(): String =
        MessageDigest.getInstance("SHA-256").digest(this).joinToString("") { "%02x".format(it) }

    private fun withTempDirectory(block: (File) -> Unit) {
        val root = kotlin.io.path.createTempDirectory("hamrahyar-archive-test").toFile()
        try { block(root) } finally { root.deleteRecursively() }
    }
}
