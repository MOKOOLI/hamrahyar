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
        var databaseBackedUp = false
        var attachmentsBackedUp = false
        var databaseInstalled = false
        var attachmentsInstalled = false

        try {
            if (targetDatabase.exists()) {
                require(targetDatabase.isFile) { "مسیر دیتابیس مقصد یک فایل معتبر نیست." }
                move(targetDatabase, databaseBackup)
                databaseBackedUp = true
            }
            if (targetAttachments.exists()) {
                require(targetAttachments.isDirectory) { "مسیر پیوست‌های مقصد یک پوشه معتبر نیست." }
                move(targetAttachments, attachmentsBackup)
                attachmentsBackedUp = true
            }

            move(stagedDatabase, targetDatabase)
            databaseInstalled = true
            move(stagedAttachments, targetAttachments)
            attachmentsInstalled = true
        } catch (replaceFailure: Exception) {
            try {
                // Remove only resources installed by this transaction before restoring originals.
                if (attachmentsInstalled || targetAttachments.exists() && !attachmentsBackedUp) {
                    require(!targetAttachments.exists() || delete(targetAttachments)) {
                        "پاک‌سازی پوشه پیوست‌های جدید برای بازگردانی ناموفق بود."
                    }
                }
                if (databaseInstalled || targetDatabase.exists() && !databaseBackedUp) {
                    require(!targetDatabase.exists() || delete(targetDatabase)) {
                        "پاک‌سازی دیتابیس جدید برای بازگردانی ناموفق بود."
                    }
                }
                if (attachmentsBackedUp) move(attachmentsBackup, targetAttachments)
                if (databaseBackedUp) move(databaseBackup, targetDatabase)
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

    private fun moveOnSameFileSystem(source: File, destination: File) {
        try {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), destination.toPath())
        }
    }
}
