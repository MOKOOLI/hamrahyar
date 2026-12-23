package ir.hamrahyar.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object DatabaseBackup {
    private const val LATEST_DATABASE_VERSION = 13

    fun export(context: Context, database: HamrahYarDatabase, destination: Uri) {
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
            require(cursor.moveToFirst() && cursor.getInt(0) == 0) {
                "پایگاه داده در حال استفاده است؛ کمی بعد دوباره پشتیبان‌گیری کن."
            }
        }

        val source = context.getDatabasePath("hamrahyar.db")
        require(source.isFile && source.length() > 0L) {
            "پایگاه داده برای پشتیبان‌گیری پیدا نشد."
        }
        context.contentResolver.openOutputStream(destination, "wt").use { output ->
            requireNotNull(output) { "امکان نوشتن فایل پشتیبان وجود ندارد." }
            FileInputStream(source).use { input -> input.copyTo(output) }
            output.flush()
        }
    }

    fun restore(context: Context, database: HamrahYarDatabase, sourceUri: Uri) {
        val temp = File(context.cacheDir, "hamrahyar-restore.tmp")
        val target = context.getDatabasePath("hamrahyar.db")
        val staged = File(target.parentFile, "hamrahyar.db.restore")
        val rollback = File(target.parentFile, "hamrahyar.db.rollback")

        var databaseClosed = false
        var preserveRollback = false
        try {
            context.contentResolver.openInputStream(sourceUri).use { input ->
                requireNotNull(input) { "فایل پشتیبان قابل خواندن نیست." }
                FileOutputStream(temp).use { output ->
                    input.copyTo(output)
                    output.fd.sync()
                }
            }
            validateBackup(context, temp)

            FileOutputStream(staged).use { output ->
                FileInputStream(temp).use { input -> input.copyTo(output) }
                output.fd.sync()
            }

            // Flush committed WAL pages before closing. If checkpointing is busy,
            // abort while the live database and its sidecars are still untouched.
            database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                require(cursor.moveToFirst() && cursor.getInt(0) == 0) {
                    "پایگاه داده در حال استفاده است؛ بازیابی انجام نشد و اطلاعات فعلی حفظ شد."
                }
            }

            // Do not touch the live database until the staged backup passes validation.
            database.close()
            databaseClosed = true

            // Keep a durable copy of the current database before touching the live file.
            // The WAL has already been checkpointed and verified above.
            require(target.isFile && target.length() > 0L) {
                "پایگاه داده فعلی پیدا نشد؛ بازیابی بدون تغییر اطلاعات متوقف شد."
            }
            FileOutputStream(rollback).use { output ->
                FileInputStream(target).use { input -> input.copyTo(output) }
                output.fd.sync()
            }

            // Never replace the main database while an old SQLite sidecar remains.
            // A failed delete must abort before the staged file can become live.
            DatabaseFileRestore.removeSqliteSidecars(target)
            try {
                DatabaseFileRestore.replace(
                    staged = staged,
                    target = target,
                    rollback = rollback,
                    replaceFile = { source, destination ->
                        try {
                            Files.move(
                                source.toPath(),
                                destination.toPath(),
                                StandardCopyOption.REPLACE_EXISTING,
                                StandardCopyOption.ATOMIC_MOVE
                            )
                        } catch (_: AtomicMoveNotSupportedException) {
                            Files.move(
                                source.toPath(),
                                destination.toPath(),
                                StandardCopyOption.REPLACE_EXISTING
                            )
                        }
                    },
                    restoreFile = { source, destination ->
                        Files.copy(
                            source.toPath(),
                            destination.toPath(),
                            StandardCopyOption.REPLACE_EXISTING
                        )
                        FileOutputStream(destination, true).use { it.fd.sync() }
                    }
                )
                HamrahYarDatabase.clearInstance()
            } catch (rollbackFailure: DatabaseFileRestore.RollbackFailedException) {
                preserveRollback = true
                throw IllegalStateException(
                    rollbackFailure.message,
                    rollbackFailure.cause
                ).also { error ->
                    rollbackFailure.suppressed.forEach(error::addSuppressed)
                }
            }
        } finally {
            if (databaseClosed) HamrahYarDatabase.clearInstance()
            temp.delete()
            staged.delete()
            if (!preserveRollback) rollback.delete()
        }
    }

    internal fun validateBackup(context: Context, file: File) {
        require(file.isFile && file.length() >= 100L) {
            "فایل پشتیبان ناقص یا خالی است."
        }
        val header = ByteArray(16)
        FileInputStream(file).use { input ->
            require(
                input.read(header) == header.size &&
                    String(header, Charsets.US_ASCII).startsWith("SQLite format 3")
            ) {
                "فایل انتخاب‌شده نسخه پشتیبان معتبر همراه‌یار نیست."
            }
        }

        val backupDb = SQLiteDatabase.openDatabase(
            file.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
        try {
            backupDb.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                require(cursor.moveToFirst() && cursor.getString(0) == "ok") {
                    "سلامت فایل پشتیبان تأیید نشد؛ اطلاعات فعلی دست‌نخورده باقی ماند."
                }
            }
            require(backupDb.version in 1..LATEST_DATABASE_VERSION) {
                "نسخه پایگاه داده این فایل با همراه‌یار سازگار نیست."
            }
        } finally {
            backupDb.close()
        }

        // SQLite integrity/version alone do not prove this is a valid HamrahYar database.
        HamrahYarDatabase.validateBackupSchema(context, file)
    }
}
