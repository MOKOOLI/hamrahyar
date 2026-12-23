package ir.hamrahyar.app.data

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Replaces the SQLite database and its private attachment directory as one recoverable
 * operation. Staging and rollback locations must live on the app's local filesystem.
 *
 * This primitive deliberately does not close Room, validate an archive, or delete
 * SQLite sidecars; the caller must do those steps before invoking it.
 */
internal object BackupArchiveRestoreTransaction {
    internal class RollbackFailedException(
        val emergencyDirectory: File,
        cause: Exception
    ) : IllegalStateException(
        "جایگزینی پشتیبان و بازگردانی کامل اطلاعات قبلی شکست خورد. " +
            "نسخه اضطراری در مسیر ${emergencyDirectory.absolutePath} حفظ شده است.",
        cause
    )

    fun replace(
        stagedDatabase: File,
        targetDatabase: File,
        stagedAttachments: File,
        targetAttachments: File,
        rollbackDirectory: File,
        move: (File, File) -> Unit = ::moveOnSameFileSystem,
        delete: (File) -> Boolean = { it.deleteRecursively() }
    ) {
        require(stagedDatabase.isFile && stagedDatabase.length() > 0L) {
            "پایگاه داده مرحله‌ای برای بازیابی معتبر نیست."
        }
        require(stagedAttachments.isDirectory) {
            "پوشه پیوست‌های مرحله‌ای پیدا نشد."
        }
        require(stagedDatabase.canonicalFile.parentFile == targetDatabase.canonicalFile.parentFile) {
            "فایل دیتابیس مرحله‌ای باید کنار دیتابیس مقصد باشد."
        }
        require(stagedAttachments.canonicalFile.parentFile == targetAttachments.canonicalFile.parentFile) {
            "پوشه پیوست‌های مرحله‌ای باید کنار پوشه مقصد باشد."
        }
        require(!rollbackDirectory.exists() || rollbackDirectory.listFiles().isNullOrEmpty()) {
            "پوشه نسخه اضطراری باید خالی باشد."
        }
        require(rollbackDirectory.mkdirs() || rollbackDirectory.isDirectory) {
            "ساخت پوشه نسخه اضطراری ممکن نشد."
        }

        val databaseBackup = File(rollbackDirectory, "database.sqlite")
        val attachmentsBackup = File(rollbackDirectory, "attachments")
        // Capture the original state before the first move. Recovery below also inspects
        // the filesystem because a process can fail after rename succeeds but before the
        // corresponding in-memory flag/assignment is reached.
        val hadOriginalDatabase = targetDatabase.exists()
        val hadOriginalAttachments = targetAttachments.exists()

        try {
            if (hadOriginalDatabase) {
                require(targetDatabase.isFile) { "مسیر دیتابیس مقصد یک فایل معتبر نیست." }
                move(targetDatabase, databaseBackup)
            }
            if (hadOriginalAttachments) {
                require(targetAttachments.isDirectory) { "مسیر پیوست‌های مقصد یک پوشه معتبر نیست." }
                move(targetAttachments, attachmentsBackup)
            }

            move(stagedDatabase, targetDatabase)
            move(stagedAttachments, targetAttachments)
        } catch (replaceFailure: Exception) {
            try {
                // A move may complete at the filesystem level and still fail before
                // returning. Treat the rollback copy as the source of truth, not a flag
                // assigned only after the call returns.
                restoreOriginalResource(
                    backup = attachmentsBackup,
                    target = targetAttachments,
                    staged = stagedAttachments,
                    hadOriginal = hadOriginalAttachments,
                    move = move,
                    delete = delete
                )
                restoreOriginalResource(
                    backup = databaseBackup,
                    target = targetDatabase,
                    staged = stagedDatabase,
                    hadOriginal = hadOriginalDatabase,
                    move = move,
                    delete = delete
                )
                // The original files are already restored. A failed cleanup may leave
                // an empty rollback directory, but must not misreport data rollback as failed.
                delete(rollbackDirectory)
            } catch (rollbackFailure: Exception) {
                throw RollbackFailedException(rollbackDirectory, replaceFailure).also {
                    it.addSuppressed(rollbackFailure)
                }
            }
            throw replaceFailure
        }

        // Successful installation makes the rollback copies obsolete. If cleanup fails,
        // leave them in place rather than risking deletion of any installed user data.
        delete(rollbackDirectory)
    }

    private fun restoreOriginalResource(
        backup: File,
        target: File,
        staged: File,
        hadOriginal: Boolean,
        move: (File, File) -> Unit,
        delete: (File) -> Boolean
    ) {
        if (backup.exists()) {
            require(!target.exists() || delete(target)) {
                "پاک‌سازی داده جدید برای بازگردانی ناموفق بود."
            }
            move(backup, target)
        } else if (!hadOriginal && !staged.exists() && target.exists()) {
            // No original resource existed. The staged rename may nevertheless have
            // completed before an exception was observed, so remove only that new target.
            require(delete(target) || !target.exists()) {
                "پاک‌سازی داده جدید برای بازگردانی ناموفق بود."
            }
        }
    }

    private fun moveOnSameFileSystem(source: File, destination: File) {
        try {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), destination.toPath())
        }
    }
}
