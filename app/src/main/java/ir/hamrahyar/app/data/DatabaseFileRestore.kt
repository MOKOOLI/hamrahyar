package ir.hamrahyar.app.data

import java.io.File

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

    internal fun removeSqliteSidecars(
        databaseFile: File,
        deleteFile: (File) -> Boolean = { it.delete() }
    ) {
        listOf("-wal", "-shm", "-journal").forEach { suffix ->
            val sidecar = File(databaseFile.path + suffix)
            require(!sidecar.exists() || deleteFile(sidecar)) {
                "پاک‌سازی فایل موقت پایگاه داده ناموفق بود؛ بازیابی متوقف شد و دیتابیس فعلی حفظ شد."
            }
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
