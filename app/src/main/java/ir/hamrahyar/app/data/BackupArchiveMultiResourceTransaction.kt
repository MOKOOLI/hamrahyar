package ir.hamrahyar.app.data

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Installs the database, document attachments and reminder audio as one recoverable
 * filesystem operation. Callers must validate and stage every resource before invoking.
 */
internal object BackupArchiveMultiResourceTransaction {
    data class Replacement(
        val staged: File,
        val target: File,
        val backupName: String,
        val directory: Boolean
    )

    internal class RollbackFailedException(
        val emergencyDirectory: File,
        cause: Exception
    ) : IllegalStateException(
        "بازیابی کامل منابع پشتیبان شکست خورد؛ نسخه اضطراری در مسیر ${emergencyDirectory.absolutePath} حفظ شده است.",
        cause
    )

    fun replace(
        replacements: List<Replacement>,
        rollbackDirectory: File,
        move: (File, File) -> Unit = ::moveOnSameFileSystem,
        delete: (File) -> Boolean = { it.deleteRecursively() }
    ) {
        require(replacements.size == 3) { "بازیابی باید دیتابیس، اسناد و صداهای یادآور را با هم جایگزین کند." }
        require(replacements.map { it.target.canonicalFile }.distinct().size == replacements.size) {
            "مسیر مقصد منابع پشتیبان تکراری است."
        }
        require(replacements.map { it.backupName }.distinct().size == replacements.size &&
            replacements.all { it.backupName.matches(Regex("[a-zA-Z0-9._-]{1,80}")) }) {
            "نام نسخه اضطراری منابع معتبر نیست."
        }
        replacements.forEach { item ->
            require(if (item.directory) item.staged.isDirectory else item.staged.isFile && item.staged.length() > 0L) {
                "منبع مرحله‌ای برای بازیابی معتبر نیست: ${item.staged.name}"
            }
            require(item.staged.canonicalFile.parentFile == item.target.canonicalFile.parentFile) {
                "منبع مرحله‌ای باید در همان فایل‌سیستم مقصد قرار داشته باشد."
            }
        }
        require(!rollbackDirectory.exists() || rollbackDirectory.listFiles().isNullOrEmpty()) {
            "پوشه نسخه اضطراری باید خالی باشد."
        }
        require(rollbackDirectory.mkdirs() || rollbackDirectory.isDirectory) {
            "ساخت پوشه نسخه اضطراری ممکن نشد."
        }

        val hadOriginal = replacements.map { it.target.exists() }
        try {
            replacements.forEachIndexed { index, item ->
                if (hadOriginal[index]) {
                    require(if (item.directory) item.target.isDirectory else item.target.isFile) {
                        "نوع منبع فعلی برای جایگزینی معتبر نیست: ${item.target.name}"
                    }
                    move(item.target, File(rollbackDirectory, item.backupName))
                }
            }
            replacements.forEach { move(it.staged, it.target) }
        } catch (replaceFailure: Exception) {
            try {
                replacements.indices.reversed().forEach { index ->
                    val item = replacements[index]
                    val backup = File(rollbackDirectory, item.backupName)
                    if (backup.exists()) {
                        require(!item.target.exists() || delete(item.target)) {
                            "پاک‌سازی منبع جدید برای بازگردانی ناموفق بود: ${item.target.name}"
                        }
                        move(backup, item.target)
                    } else if (!hadOriginal[index] && !item.staged.exists() && item.target.exists()) {
                        require(delete(item.target) || !item.target.exists()) {
                            "پاک‌سازی منبع جدید برای بازگردانی ناموفق بود: ${item.target.name}"
                        }
                    }
                }
                delete(rollbackDirectory)
            } catch (rollbackFailure: Exception) {
                throw RollbackFailedException(rollbackDirectory, replaceFailure).also {
                    it.addSuppressed(rollbackFailure)
                }
            }
            throw replaceFailure
        }
        // If cleanup fails, retain the rollback directory rather than risking user data.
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
