package ir.hamrahyar.app.data

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DatabaseBackupExportTest {
    @Test
    fun successfulExportCopiesArchiveAndKeepsDestination() = withTempArchive { archive ->
        val destination = ByteArrayOutputStream()
        var deleted = false

        DatabaseBackup.writeArchiveToDestination(
            archive = archive,
            openOutput = { destination },
            deleteCreatedDestination = { deleted = true; true }
        )

        assertTrue(destination.toByteArray().contentEquals(archive.readBytes()))
        assertFalse(deleted)
    }

    @Test
    fun failedPartialWriteDeletesOnlyCreatedDestination() = withTempArchive { archive ->
        var deleted = false
        val expected = IOException("simulated provider write failure")
        val output = object : OutputStream() {
            override fun write(value: Int) { throw expected }
            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                if (length > 0) throw expected
            }
        }

        val actual = runCatching {
            DatabaseBackup.writeArchiveToDestination(
                archive = archive,
                openOutput = { output },
                deleteCreatedDestination = { deleted = true; true }
            )
        }.exceptionOrNull()

        assertSame(expected, actual)
        assertTrue(deleted)
    }

    @Test
    fun cleanupFailureIsPreservedAsSuppressedFailure() = withTempArchive { archive ->
        val expected = IOException("simulated provider write failure")
        val actual = runCatching {
            DatabaseBackup.writeArchiveToDestination(
                archive = archive,
                openOutput = { object : OutputStream() {
                    override fun write(value: Int) { throw expected }
                } },
                deleteCreatedDestination = { false }
            )
        }.exceptionOrNull()

        assertSame(expected, actual)
        assertEquals(1, actual?.suppressed?.size)
        assertTrue(actual?.suppressed?.single()?.message?.contains("حذف فایل") == true)
    }

    @Test
    fun missingOutputStreamStillAttemptsToRemoveCreatedDestination() = withTempArchive { archive ->
        var deleted = false
        val actual = runCatching {
            DatabaseBackup.writeArchiveToDestination(
                archive = archive,
                openOutput = { null },
                deleteCreatedDestination = { deleted = true; true }
            )
        }.exceptionOrNull()

        assertTrue(actual is IllegalStateException)
        assertTrue(deleted)
    }

    @Test
    fun closeFailureDeletesCreatedDestination() = withTempArchive { archive ->
        var deleted = false
        val closeFailure = IOException("simulated provider close failure")
        val output = object : OutputStream() {
            override fun write(value: Int) = Unit
            override fun write(bytes: ByteArray, offset: Int, length: Int) = Unit
            override fun close() { throw closeFailure }
        }

        val actual = runCatching {
            DatabaseBackup.writeArchiveToDestination(
                archive = archive,
                openOutput = { output },
                deleteCreatedDestination = { deleted = true; true }
            )
        }.exceptionOrNull()

        assertSame(closeFailure, actual)
        assertTrue(deleted)
    }

    @Test
    fun cleanupExceptionIsPreservedAsSuppressedFailure() = withTempArchive { archive ->
        val writeFailure = IOException("simulated provider write failure")
        val cleanupFailure = SecurityException("provider denied document deletion")
        val output = object : OutputStream() {
            override fun write(value: Int) { throw writeFailure }
        }

        val actual = runCatching {
            DatabaseBackup.writeArchiveToDestination(
                archive = archive,
                openOutput = { output },
                deleteCreatedDestination = { throw cleanupFailure }
            )
        }.exceptionOrNull()

        assertSame(writeFailure, actual)
        assertEquals(1, actual?.suppressed?.size)
        assertSame(cleanupFailure, actual?.suppressed?.single())
    }

    @Test
    fun preWriteFailureDeletesCreatedDestinationAndPreservesOriginalFailure() {
        var deleted = false
        val expected = IOException("simulated archive construction failure")

        DatabaseBackup.cleanupCreatedDestinationAfterPreWriteFailure(expected) {
            deleted = true
            true
        }

        assertTrue(deleted)
        assertTrue(expected.suppressed.isEmpty())
    }

    @Test
    fun preWriteCleanupFailureIsSuppressedOnOriginalFailure() {
        val expected = IOException("simulated encryption failure")
        val cleanupFailure = SecurityException("provider denied document deletion")

        DatabaseBackup.cleanupCreatedDestinationAfterPreWriteFailure(expected) {
            throw cleanupFailure
        }

        assertEquals(1, expected.suppressed.size)
        assertSame(cleanupFailure, expected.suppressed.single())
    }

    @Test
    fun preWriteCleanupReturningFalseIsReportedAsSuppressedFailure() {
        val expected = IOException("simulated archive construction failure")

        DatabaseBackup.cleanupCreatedDestinationAfterPreWriteFailure(expected) { false }

        assertEquals(1, expected.suppressed.size)
        assertTrue(expected.suppressed.single().message?.contains("حذف فایل") == true)
    }

    private fun withTempArchive(block: (File) -> Unit) {
        val root = createTempDirectory("hamrahyar-export-test").toFile()
        try {
            block(File(root, "backup.hybackup").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) })
        } finally {
            root.deleteRecursively()
        }
    }
}
