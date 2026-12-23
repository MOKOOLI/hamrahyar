package ir.hamrahyar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files

class DatabaseFileRestoreTest {
    @Test
    fun replacementFailureRestoresOriginalDatabase() {
        withTempDirectory { directory ->
            val target = File(directory, "hamrahyar.db").apply { writeText("original") }
            val staged = File(directory, "hamrahyar.db.restore").apply { writeText("new") }
            val rollback = File(directory, "hamrahyar.db.rollback").apply { writeText("original") }

            val failure = runCatching {
                DatabaseFileRestore.replace(
                    staged, target, rollback,
                    replaceFile = { _, _ -> throw IOException("simulated replace failure") },
                    restoreFile = { source, destination ->
                        Files.copy(source.toPath(), destination.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                    }
                )
            }.exceptionOrNull()

            assertTrue(failure is IOException)
            assertEquals("original", target.readText())
            assertTrue(rollback.exists())
        }
    }

    @Test
    fun failedRollbackKeepsEmergencyCopyAndReportsItsPath() {
        withTempDirectory { directory ->
            val target = File(directory, "hamrahyar.db").apply { writeText("original") }
            val staged = File(directory, "hamrahyar.db.restore").apply { writeText("new") }
            val rollback = File(directory, "hamrahyar.db.rollback").apply { writeText("original") }

            val failure = runCatching {
                DatabaseFileRestore.replace(
                    staged, target, rollback,
                    replaceFile = { _, _ -> throw IOException("replace failed") },
                    restoreFile = { _, _ -> throw IOException("rollback failed") }
                )
            }.exceptionOrNull()

            assertTrue(failure is DatabaseFileRestore.RollbackFailedException)
            assertTrue(rollback.isFile)
            assertTrue(failure!!.message!!.contains(rollback.absolutePath))
            assertEquals("original", rollback.readText())
        }
    }

    @Test
    fun sidecarDeleteFailureAbortsAndLeavesDatabaseUntouched() {
        withTempDirectory { directory ->
            val target = File(directory, "hamrahyar.db").apply { writeText("original") }
            val wal = File(directory, "hamrahyar.db-wal").apply { writeText("wal") }

            val failure = runCatching {
                DatabaseFileRestore.removeSqliteSidecars(target) { false }
            }.exceptionOrNull()

            assertTrue(failure is IllegalArgumentException)
            assertTrue(target.isFile)
            assertTrue(wal.isFile)
            assertEquals("original", target.readText())
        }
    }

    @Test
    fun sidecarCleanupRemovesExistingWalShmAndJournalFiles() {
        withTempDirectory { directory ->
            val target = File(directory, "hamrahyar.db").apply { writeText("original") }
            val sidecars = listOf("-wal", "-shm", "-journal").map { suffix ->
                File(target.path + suffix).apply { writeText("sidecar") }
            }

            DatabaseFileRestore.removeSqliteSidecars(target)

            assertTrue(sidecars.none { it.exists() })
            assertTrue(target.isFile)
        }
    }

    private fun withTempDirectory(block: (File) -> Unit) {
        val directory = Files.createTempDirectory("hamrahyar-restore-test").toFile()
        try {
            block(directory)
        } finally {
            directory.deleteRecursively()
        }
    }
}
