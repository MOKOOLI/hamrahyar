package ir.hamrahyar.app.data

import java.io.File
import java.nio.file.Files
import java.util.UUID

/**
 * Small, filesystem-only restore primitives. Keeping the failure-sensitive operations
 * injectable makes rollback and SQLite sidecar behavior testable on the local JVM.
 */
internal object DatabaseFileRestore {
    internal class RollbackFailedException(
        val rollbackFile: File,
        cause: Exception
    ) : IllegalStateException(
        "جایگزینی پشتیبان و بازگردانی دیتابیس قبلی هر دو شکست خوردند. " +
            "نسخه اضطراری در مسیر ${rollbackFile.absolutePath} حفظ شده است.",
        cause
    )

    internal class SidecarRestoreFailedException(
        val emergencyDirectory: File,
        cause: Exception
    ) : IllegalStateException(
        "پاک‌سازی فایل‌های جانبی SQLite شکست خورد و بازگردانی آن‌ها نیز کامل نشد. " +
            "نسخه اضطراری در مسیر ${emergencyDirectory.absolutePath} حفظ شده است.",
        cause
    )

    internal class SidecarQuarantineCleanupException(
        val quarantineDirectory: File
    ) : IllegalStateException(
        "پاک‌سازی قرنطینه فایل‌های جانبی SQLite انجام نشد. فایل‌های باقی‌مانده در مسیر " +
            "${quarantineDirectory.absolutePath} حفظ شده‌اند."
    )

    /**
     * Quarantines all SQLite sidecars before removing any of them from the active
     * database path. If a move fails (including a move that completes and then throws),
     * already moved sidecars are restored before the failure is propagated.
     */
    internal fun removeSqliteSidecars(
        databaseFile: File,
        moveFile: (File, File) -> Unit = { source, destination ->
            Files.move(source.toPath(), destination.toPath())
        },
        deleteDirectory: (File) -> Boolean = { it.deleteRecursively() }
    ) {
        val existing = listOf("-wal", "-shm", "-journal")
            .map { File(databaseFile.path + it) }
            .filter { it.exists() }
        if (existing.isEmpty()) return

        val quarantine = File(
            databaseFile.parentFile,
            "${databaseFile.name}.sidecars-${UUID.randomUUID()}"
        )
        require(quarantine.mkdirs()) { "ساخت پوشه موقت فایل‌های جانبی SQLite ممکن نشد." }

        try {
            existing.forEach { sidecar ->
                moveFile(sidecar, File(quarantine, sidecar.name))
            }
        } catch (moveFailure: Exception) {
            try {
                quarantine.listFiles().orEmpty().forEach { saved ->
                    val original = File(databaseFile.parentFile, saved.name)
                    require(!original.exists()) { "مسیر فایل جانبی برای بازگردانی اشغال شده است." }
                    moveFile(saved, original)
                }
                deleteQuarantineOrThrow(quarantine, deleteDirectory)
            } catch (restoreFailure: Exception) {
                throw SidecarRestoreFailedException(quarantine, moveFailure).also {
                    it.addSuppressed(restoreFailure)
                }
            }
            throw moveFailure
        }

        // Never silently ignore failed cleanup: surface the recovery directory.
        deleteQuarantineOrThrow(quarantine, deleteDirectory)
    }

    private fun deleteQuarantineOrThrow(
        quarantine: File,
        deleteDirectory: (File) -> Boolean
    ) {
        if (!deleteDirectory(quarantine)) {
            throw SidecarQuarantineCleanupException(quarantine)
        }
    }

    /**
     * Returns normally only when replacement succeeds. If replacement fails, the
     * previous database is restored before the original replacement error is rethrown.
     * A RollbackFailedException deliberately leaves the emergency copy untouched.
     */
    internal fun replace(
        staged: File,
        target: File,
        rollback: File,
        replaceFile: (File, File) -> Unit,
        restoreFile: (File, File) -> Unit
    ) {
        try {
            replaceFile(staged, target)
        } catch (replaceFailure: Exception) {
            try {
                restoreFile(rollback, target)
            } catch (rollbackFailure: Exception) {
                throw RollbackFailedException(rollback, replaceFailure).also {
                    it.addSuppressed(rollbackFailure)
                }
            }
            throw replaceFailure
        }
    }
}
