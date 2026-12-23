package ir.hamrahyar.app.data

import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupArchiveRestoreTransactionTest {
    @Test
    fun successfulReplacementInstallsDatabaseAndAttachmentsTogether() {
        withFixture { f ->
            BackupArchiveRestoreTransaction.replace(
                f.stagedDatabase, f.targetDatabase,
                f.stagedAttachments, f.targetAttachments, f.rollback
            )

            assertEquals("new database", f.targetDatabase.readText())
            assertEquals("new attachment", File(f.targetAttachments, "new.pdf").readText())
            assertFalse(f.rollback.exists())
            assertFalse(f.stagedDatabase.exists())
            assertFalse(f.stagedAttachments.exists())
        }
    }

    @Test
    fun attachmentInstallFailureRestoresBothOriginalResources() {
        withFixture { f ->
            var moves = 0
            val failure = runCatching {
                BackupArchiveRestoreTransaction.replace(
                    f.stagedDatabase, f.targetDatabase,
                    f.stagedAttachments, f.targetAttachments, f.rollback,
                    move = { source, destination ->
                        moves++
                        if (moves == 4) throw IOException("simulated attachment install failure")
                        Files.move(source.toPath(), destination.toPath())
                    }
                )
            }.exceptionOrNull()

            assertTrue(failure is IOException)
            assertEquals("old database", f.targetDatabase.readText())
            assertEquals("old attachment", File(f.targetAttachments, "old.pdf").readText())
            assertFalse(f.rollback.exists())
        }
    }

    @Test
    fun failureWhileBackingUpAttachmentsDoesNotDeleteOriginalAttachmentDirectory() {
        withFixture { f ->
            var moves = 0
            val failure = runCatching {
                BackupArchiveRestoreTransaction.replace(
                    f.stagedDatabase, f.targetDatabase,
                    f.stagedAttachments, f.targetAttachments, f.rollback,
                    move = { source, destination ->
                        moves++
                        if (moves == 2) throw IOException("simulated attachment backup failure")
                        Files.move(source.toPath(), destination.toPath())
                    }
                )
            }.exceptionOrNull()

            assertTrue(failure is IOException)
            assertEquals("old database", f.targetDatabase.readText())
            assertEquals("old attachment", File(f.targetAttachments, "old.pdf").readText())
            assertTrue(f.targetAttachments.isDirectory)
            assertFalse(f.rollback.exists())
        }
    }

    @Test
    fun moveThatCompletesThenThrowsStillRestoresBothOriginalResources() {
        withFixture { f ->
            var moves = 0
            val failure = runCatching {
                BackupArchiveRestoreTransaction.replace(
                    f.stagedDatabase, f.targetDatabase,
                    f.stagedAttachments, f.targetAttachments, f.rollback,
                    move = { source, destination ->
                        moves++
                        Files.move(source.toPath(), destination.toPath())
                        if (moves == 4) throw IOException("simulated post-rename failure")
                    }
                )
            }.exceptionOrNull()

            assertTrue(failure is IOException)
            assertEquals("old database", f.targetDatabase.readText())
            assertEquals("old attachment", File(f.targetAttachments, "old.pdf").readText())
            assertFalse(f.rollback.exists())
        }
    }

    @Test
    fun postRenameFailureWithoutPreviousAttachmentDirectoryRemovesNewDirectory() {
        withFixture { f ->
            f.targetAttachments.deleteRecursively()
            var moves = 0
            val failure = runCatching {
                BackupArchiveRestoreTransaction.replace(
                    f.stagedDatabase, f.targetDatabase,
                    f.stagedAttachments, f.targetAttachments, f.rollback,
                    move = { source, destination ->
                        moves++
                        Files.move(source.toPath(), destination.toPath())
                        if (moves == 3) throw IOException("simulated post-rename failure")
                    }
                )
            }.exceptionOrNull()

            assertTrue(failure is IOException)
            assertEquals("old database", f.targetDatabase.readText())
            assertFalse(f.targetAttachments.exists())
            assertFalse(f.rollback.exists())
        }
    }

    @Test
    fun rollbackFailurePreservesRemainingEmergencyCopy() {
        withFixture { f ->
            var moves = 0
            val failure = runCatching {
                BackupArchiveRestoreTransaction.replace(
                    f.stagedDatabase, f.targetDatabase,
                    f.stagedAttachments, f.targetAttachments, f.rollback,
                    move = { source, destination ->
                        moves++
                        if (moves == 4 || moves == 6) throw IOException("simulated move failure")
                        Files.move(source.toPath(), destination.toPath())
                    }
                )
            }.exceptionOrNull()

            assertTrue(failure is BackupArchiveRestoreTransaction.RollbackFailedException)
            assertTrue(f.rollback.isDirectory)
            assertTrue(File(f.rollback, "database.sqlite").isFile)
            assertEquals("old attachment", File(f.targetAttachments, "old.pdf").readText())
        }
    }

    @Test
    fun failedInstallRemovesNewDatabaseWhenNoPreviousAttachmentDirectoryExisted() {
        withFixture { f ->
            f.targetAttachments.deleteRecursively()
            var moves = 0
            val failure = runCatching {
                BackupArchiveRestoreTransaction.replace(
                    f.stagedDatabase, f.targetDatabase,
                    f.stagedAttachments, f.targetAttachments, f.rollback,
                    move = { source, destination ->
                        moves++
                        if (moves == 3) throw IOException("simulated database install failure")
                        Files.move(source.toPath(), destination.toPath())
                    }
                )
            }.exceptionOrNull()

            assertTrue(failure is IOException)
            assertEquals("old database", f.targetDatabase.readText())
            assertFalse(f.targetAttachments.exists())
            assertFalse(f.rollback.exists())
        }
    }

    private data class Fixture(
        val root: File,
        val targetDatabase: File,
        val stagedDatabase: File,
        val targetAttachments: File,
        val stagedAttachments: File,
        val rollback: File
    )

    private fun withFixture(block: (Fixture) -> Unit) {
        val root = Files.createTempDirectory("hamrahyar-archive-restore").toFile()
        val databaseDirectory = File(root, "databases").apply { mkdirs() }
        val filesDirectory = File(root, "files").apply { mkdirs() }
        val fixture = Fixture(
            root = root,
            targetDatabase = File(databaseDirectory, "hamrahyar.db").apply { writeText("old database") },
            stagedDatabase = File(databaseDirectory, "hamrahyar.db.staged").apply { writeText("new database") },
            targetAttachments = File(filesDirectory, "document-attachments").apply {
                mkdirs()
                File(this, "old.pdf").writeText("old attachment")
            },
            stagedAttachments = File(filesDirectory, "document-attachments.staged").apply {
                mkdirs()
                File(this, "new.pdf").writeText("new attachment")
            },
            rollback = File(databaseDirectory, "archive-rollback")
        )
        try {
            block(fixture)
        } finally {
            root.deleteRecursively()
        }
    }
}
