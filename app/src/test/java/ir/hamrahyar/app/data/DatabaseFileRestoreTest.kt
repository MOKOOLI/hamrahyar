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
    fun sidecarMoveFailureRestoresEarlierSidecars() {
        withTempDirectory { directory ->
            val target = File(directory, "hamrahyar.db").apply { writeText("original") }
            val wal = File(target.path + "-wal").apply { writeText("wal-data") }
            val shm = File(target.path + "-shm").apply { writeText("shm-data") }
            var moves = 0

            val failure = runCatching {
                DatabaseFileRestore.removeSqliteSidecars(target, moveFile = { source, destination ->
                    moves++
                    if (moves == 2) throw IOException("simulated sidecar move failure")
                    Files.move(source.toPath(), destination.toPath())
                })
            }.exceptionOrNull()

            assertTrue(failure is IOException)
            assertEquals("original", target.readText())
            assertEquals("wal-data", wal.readText())
            assertEquals("shm-data", shm.readText())
            assertTrue(directory.listFiles().orEmpty().none { it.name.contains(".sidecars-") })
        }
    }

    @Test
    fun sidecarMoveThatCompletesThenThrowsRestoresMovedFile() {
        withTempDirectory { directory ->
            val target = File(directory, "hamrahyar.db").apply { writeText("original") }
            val wal = File(target.path + "-wal").apply { writeText("wal-data") }

            var moves = 0
            val failure = runCatching {
                DatabaseFileRestore.removeSqliteSidecars(target, moveFile = { source, destination ->
                    Files.move(source.toPath(), destination.toPath())
                    moves++
                    if (moves == 1) throw IOException("simulated post-rename failure")
                })
            }.exceptionOrNull()

            assertTrue(failure is IOException)
            assertEquals("wal-data", wal.readText())
            assertEquals("original", target.readText())
            assertTrue(directory.listFiles().orEmpty().none { it.name.contains(".sidecars-") })
        }
    }

    @Test
    fun failedQuarantineCleanupReportsAndPreservesRecoveryDirectory() {
        withTempDirectory { directory ->
            val target = File(directory, "hamrahyar.db").apply { writeText("original") }
            val wal = File(target.path + "-wal").apply { writeText("wal-data") }

            val failure = runCatching {
                DatabaseFileRestore.removeSqliteSidecars(
                    databaseFile = target,
                    deleteDirectory = { false }
                )
            }.exceptionOrNull()

            assertTrue(failure is DatabaseFileRestore.SidecarQuarantineCleanupException)
            val quarantine = (failure as DatabaseFileRestore.SidecarQuarantineCleanupException)
                .quarantineDirectory
            assertTrue(quarantine.isDirectory)
            assertEquals("wal-data", File(quarantine, wal.name).readText())
            assertFalse(wal.exists())
            assertEquals("original", target.readText())
            assertTrue(failure.message!!.contains(quarantine.absolutePath))
        }
    }

    @Test
    fun sidecarQuarantineRemovesWalShmAndJournalTogether() {
        withTempDirectory { directory ->
            val target = File(directory, "hamrahyar.db").apply { writeText("original") }
            val sidecars = listOf("-wal", "-shm", "-journal").map { suffix ->
                File(target.path + suffix).apply { writeText("sidecar") }
            }

            DatabaseFileRestore.removeSqliteSidecars(target)

            assertTrue(sidecars.none { it.exists() })
            assertTrue(directory.listFiles().orEmpty().none { it.name.contains(".sidecars-") })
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
