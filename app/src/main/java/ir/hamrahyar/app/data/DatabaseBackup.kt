package ir.hamrahyar.app.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object DatabaseBackup {
    fun export(context: Context, database: HamrahYarDatabase, destination: Uri) {
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
        val source = context.getDatabasePath("hamrahyar.db")
        context.contentResolver.openOutputStream(destination, "wt").use { output ->
            requireNotNull(output) { "امکان نوشتن فایل پشتیبان وجود ندارد." }
            FileInputStream(source).use { input -> input.copyTo(output) }
            output.flush()
        }
    }

    fun restore(context: Context, database: HamrahYarDatabase, sourceUri: Uri) {
        val temp = File(context.cacheDir, "hamrahyar-restore.tmp")
        context.contentResolver.openInputStream(sourceUri).use { input ->
            requireNotNull(input) { "فایل پشتیبان قابل خواندن نیست." }
            FileOutputStream(temp).use { output -> input.copyTo(output) }
        }
        val header = ByteArray(16)
        FileInputStream(temp).use { input ->
            require(input.read(header) == 16 && String(header, Charsets.US_ASCII).startsWith("SQLite format 3")) {
                "فایل انتخاب‌شده نسخه پشتیبان معتبر همراه‌یار نیست."
            }
        }
        database.close()
        val target = context.getDatabasePath("hamrahyar.db")
        File(target.path + "-wal").delete()
        File(target.path + "-shm").delete()
        temp.copyTo(target, overwrite = true)
        temp.delete()
        HamrahYarDatabase.clearInstance()
    }
}
