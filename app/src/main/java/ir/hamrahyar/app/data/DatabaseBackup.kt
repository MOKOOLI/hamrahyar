package ir.hamrahyar.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import ir.hamrahyar.app.documents.DocumentAttachmentStore
import ir.hamrahyar.app.reminders.ReminderAudioStore
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlinx.coroutines.sync.withLock

object DatabaseBackup {
    private const val LATEST_DATABASE_VERSION = 20

    suspend fun export(
        context: Context,
        database: HamrahYarDatabase,
        destination: Uri,
        password: CharArray? = null
    ) = DocumentAttachmentStore.storageMutex.withLock {
        ReminderAudioStore.withStorageLock {
        var destinationWriteStarted = false
        var archive: File? = null
        var encryptedArchive: File? = null
        try {
            val sqlite = database.openHelper.writableDatabase
            checkpoint(database, "پایگاه داده در حال استفاده است؛ کمی بعد دوباره پشتیبان‌گیری کن.")
            val archiveFile = File(context.cacheDir, "hamrahyar-export-${UUID.randomUUID()}.hybackup")
            val encryptedFile = File(context.cacheDir, "hamrahyar-export-${UUID.randomUUID()}.hyenc")
            archive = archiveFile
            encryptedArchive = encryptedFile

            // Hold a write transaction while the database and attachment manifest are copied.
            // This prevents a concurrent Room writer from changing the snapshot mid-export.
            sqlite.beginTransaction()
            try {
                val source = context.getDatabasePath("hamrahyar.db")
                require(source.isFile && source.length() > 0L) {
                    "پایگاه داده برای پشتیبان‌گیری پیدا نشد."
                }
                val records = mutableListOf<BackupArchiveCodec.AttachmentRecord>()
                sqlite.query(
                    "SELECT storedFileName, mimeType, sizeBytes, sha256 FROM document_attachments"
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        records += BackupArchiveCodec.AttachmentRecord(
                            storedFileName = cursor.getString(0),
                            mimeType = cursor.getString(1),
                            sizeBytes = cursor.getLong(2),
                            sha256 = cursor.getString(3)
                        )
                    }
                }
                val audioRecordsByName = linkedMapOf<String, BackupArchiveCodec.AudioRecord>()
                listOf("tasks", "life_entries").forEach { table ->
                    sqlite.query(
                        "SELECT customSoundUri, customSoundFileName, customSoundMimeType, " +
                            "customSoundSizeBytes, customSoundSha256 FROM $table " +
                            "WHERE customSoundUri IS NOT NULL OR customSoundFileName IS NOT NULL"
                    ).use { cursor ->
                        while (cursor.moveToNext()) {
                            val fileName = cursor.getString(1)
                            require(!fileName.isNullOrBlank()) {
                                "یک یادآور هنوز به صدای قدیمی خارج از فضای خصوصی اشاره می‌کند؛ ابتدا آن را به فضای امن منتقل کن."
                            }
                            val record = BackupArchiveCodec.AudioRecord(
                                storedFileName = fileName,
                                mimeType = cursor.getString(2) ?: "",
                                sizeBytes = if (cursor.isNull(3)) -1L else cursor.getLong(3),
                                sha256 = cursor.getString(4) ?: ""
                            )
                            val previous = audioRecordsByName.putIfAbsent(fileName, record)
                            require(previous == null || previous == record) {
                                "اطلاعات یک فایل صوتی در یادآورها یکسان نیست."
                            }
                        }
                    }
                }
                val audioDirectory = File(context.filesDir, ReminderAudioStore.AUDIO_DIRECTORY)
                BackupArchiveCodec.write(
                    databaseFile = source,
                    attachmentDirectory = File(context.filesDir, DocumentAttachmentStore.ATTACHMENT_DIRECTORY),
                    attachments = records,
                    destination = archiveFile,
                    audioDirectory = audioDirectory,
                    audios = audioRecordsByName.values.toList()
                )
                val destinationArchive = if (password != null) {
                    BackupEncryption.encryptFile(archiveFile, encryptedFile, password)
                    encryptedFile
                } else archiveFile

                // CreateDocument has already created a new destination. From this point,
                // writeArchiveToDestination owns cleanup for any partial output failure.
                destinationWriteStarted = true
                writeArchiveToDestination(
                    archive = destinationArchive,
                    openOutput = { context.contentResolver.openOutputStream(destination, "wt") },
                    deleteCreatedDestination = {
                        android.provider.DocumentsContract.deleteDocument(
                            context.contentResolver,
                            destination
                        )
                    }
                )
            } finally {
                sqlite.endTransaction()
            }
        } catch (failure: Throwable) {
            // The output writer owns cleanup after transfer starts; before that, remove
            // the newly-created SAF document while preserving the original exception.
            if (!destinationWriteStarted) {
                cleanupCreatedDestinationAfterPreWriteFailure(failure) {
                    android.provider.DocumentsContract.deleteDocument(
                        context.contentResolver,
                        destination
                    )
                }
            }
            throw failure
        } finally {
            archive?.delete()
            encryptedArchive?.delete()
        }
        }
    }

    internal fun cleanupCreatedDestinationAfterPreWriteFailure(
        failure: Throwable,
        deleteCreatedDestination: () -> Boolean
    ) {
        try {
            if (!deleteCreatedDestination()) {
                failure.addSuppressed(
                    IllegalStateException("حذف فایل خالی پشتیبان از محل انتخاب‌شده ممکن نشد.")
                )
            }
        } catch (cleanupFailure: Throwable) {
            failure.addSuppressed(cleanupFailure)
        }
    }

    /**
     * The destination comes from ActivityResultContracts.CreateDocument, so it is a
     * newly-created document owned by this export attempt. If writing or closing fails,
     * remove only that document; never delete an arbitrary pre-existing user file.
     */
    internal fun writeArchiveToDestination(
        archive: File,
        openOutput: () -> java.io.OutputStream?,
        deleteCreatedDestination: () -> Boolean
    ) {
        try {
            openOutput()?.use { output ->
                FileInputStream(archive).use { input -> input.copyTo(output) }
                output.flush()
            } ?: throw IllegalStateException("امکان نوشتن فایل پشتیبان وجود ندارد.")
        } catch (failure: Throwable) {
            try {
                if (!deleteCreatedDestination()) {
                    failure.addSuppressed(
                        IllegalStateException("حذف فایل پشتیبان ناقص از محل انتخاب‌شده ممکن نشد.")
                    )
                }
            } catch (cleanupFailure: Throwable) {
                failure.addSuppressed(cleanupFailure)
            }
            throw failure
        }
    }

    suspend fun restore(
        context: Context,
        database: HamrahYarDatabase,
        sourceUri: Uri,
        password: CharArray? = null
    ) {
        val temp = File(context.cacheDir, "hamrahyar-restore-${UUID.randomUUID()}.tmp")
        val decrypted = File(context.cacheDir, "hamrahyar-restore-${UUID.randomUUID()}.decrypted")
        try {
            context.contentResolver.openInputStream(sourceUri).use { input ->
                requireNotNull(input) { "فایل پشتیبان قابل خواندن نیست." }
                FileOutputStream(temp).use { output ->
                    BoundedBackupInput.copy(input, output)
                    output.fd.sync()
                }
            }
            val restoreSource = if (BackupEncryption.isEncrypted(temp)) {
                requireNotNull(password) { "این نسخه پشتیبان رمزگذاری شده است؛ رمز عبور را وارد کن." }
                BackupEncryption.decryptFile(temp, decrypted, password)
                decrypted
            } else temp
            DocumentAttachmentStore.storageMutex.withLock {
                ReminderAudioStore.withStorageLock {
                    if (isArchive(restoreSource)) {
                        restoreArchive(context, database, restoreSource)
                    } else {
                        restoreSqlite(context, database, restoreSource)
                    }
                }
            }
        } finally {
            temp.delete()
            decrypted.delete()
        }
    }

    private fun restoreSqlite(context: Context, database: HamrahYarDatabase, temp: File) {
        validateBackup(context, temp)
        rejectRawBackupWithMissingAttachments(temp)
        val target = context.getDatabasePath("hamrahyar.db")
        val restoreToken = UUID.randomUUID().toString()
        val staged = File(target.parentFile, "hamrahyar.db.restore-$restoreToken")
        val rollback = File(target.parentFile, "hamrahyar.db.rollback-$restoreToken")

        var databaseClosed = false
        var preserveRollback = false
        try {
            FileOutputStream(staged).use { output ->
                FileInputStream(temp).use { input -> input.copyTo(output) }
                output.fd.sync()
            }
            checkpoint(database, "پایگاه داده در حال استفاده است؛ بازیابی انجام نشد و اطلاعات فعلی حفظ شد.")
            database.close()
            databaseClosed = true

            require(target.isFile && target.length() > 0L) {
                "پایگاه داده فعلی پیدا نشد؛ بازیابی بدون تغییر اطلاعات متوقف شد."
            }
            FileOutputStream(rollback).use { output ->
                FileInputStream(target).use { input -> input.copyTo(output) }
                output.fd.sync()
            }
            DatabaseFileRestore.removeSqliteSidecars(target)
            try {
                DatabaseFileRestore.replace(
                    staged = staged,
                    target = target,
                    rollback = rollback,
                    replaceFile = ::moveReplacing,
                    restoreFile = { source, destination ->
                        Files.copy(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
                        FileOutputStream(destination, true).use { it.fd.sync() }
                    }
                )
                HamrahYarDatabase.clearInstance()
            } catch (rollbackFailure: DatabaseFileRestore.RollbackFailedException) {
                preserveRollback = true
                throw IllegalStateException(
                    rollbackFailure.message,
                    rollbackFailure.cause
                ).also { error -> rollbackFailure.suppressed.forEach(error::addSuppressed) }
            }
        } finally {
            if (databaseClosed) HamrahYarDatabase.clearInstance()
            staged.delete()
            if (!preserveRollback) rollback.delete()
        }
    }

    private fun restoreArchive(context: Context, database: HamrahYarDatabase, archive: File) {
        val token = UUID.randomUUID().toString()
        val extractionDirectory = File(context.cacheDir, "hamrahyar-archive-$token")
        val targetDatabase = context.getDatabasePath("hamrahyar.db")
        val stagedDatabase = File(targetDatabase.parentFile, "hamrahyar.db.archive-$token")
        val targetAttachments = File(context.filesDir, DocumentAttachmentStore.ATTACHMENT_DIRECTORY)
        val stagedAttachments = File(context.filesDir, "document-attachments.archive-$token")
        val targetAudio = File(context.filesDir, ReminderAudioStore.AUDIO_DIRECTORY)
        val stagedAudio = File(context.filesDir, "reminder-audio.archive-$token")
        val rollbackDirectory = File(targetDatabase.parentFile, "hamrahyar-archive-rollback-$token")

        var databaseClosed = false
        var preserveRollback = false
        try {
            val extracted = BackupArchiveCodec.extract(archive, extractionDirectory)
            validateBackup(context, extracted.databaseFile)
            require(sqliteVersion(extracted.databaseFile) == LATEST_DATABASE_VERSION) {
                "بازیابی آرشیو فقط برای نسخه فعلی ساختار پیوست‌ها پشتیبانی می‌شود؛ از نسخه خام SQLite برای مهاجرت نسخه‌های قدیمی استفاده کن."
            }
            validateArchiveAttachmentMetadata(extracted.databaseFile, extracted.attachments)
            validateArchiveAudioMetadata(extracted.databaseFile, extracted.audios)

            FileOutputStream(stagedDatabase).use { output ->
                FileInputStream(extracted.databaseFile).use { input -> input.copyTo(output) }
                output.fd.sync()
            }
            require(stagedAttachments.mkdirs() || stagedAttachments.isDirectory) {
                "ساخت پوشه مرحله‌ای پیوست‌ها ممکن نشد."
            }
            extracted.attachmentDirectory.listFiles().orEmpty().forEach { source ->
                require(source.isFile) { "محتوای غیرمنتظره در پوشه پیوست‌های استخراج‌شده وجود دارد." }
                val destination = File(stagedAttachments, source.name)
                FileOutputStream(destination).use { output ->
                    FileInputStream(source).use { input -> input.copyTo(output) }
                    output.fd.sync()
                }
            }
            preserveUnmanagedAttachmentFiles(
                targetAttachments,
                stagedAttachments,
                extracted.attachments.map { it.storedFileName }.toSet()
            )

            require(stagedAudio.mkdirs() || stagedAudio.isDirectory) {
                "ساخت پوشه مرحله‌ای صداهای یادآور ممکن نشد."
            }
            extracted.audioDirectory.listFiles().orEmpty().forEach { source ->
                require(source.isFile) { "محتوای غیرمنتظره در پوشه صداهای استخراج‌شده وجود دارد." }
                val destination = File(stagedAudio, source.name)
                FileOutputStream(destination).use { output ->
                    FileInputStream(source).use { input -> input.copyTo(output) }
                    output.fd.sync()
                }
            }
            preserveUnmanagedAudioFiles(targetAudio, stagedAudio, extracted.audios.map { it.storedFileName }.toSet())

            checkpoint(database, "پایگاه داده در حال استفاده است؛ بازیابی آرشیو انجام نشد و اطلاعات فعلی حفظ شد.")
            database.close()
            databaseClosed = true
            DatabaseFileRestore.removeSqliteSidecars(targetDatabase)

            try {
                BackupArchiveMultiResourceTransaction.replace(
                    replacements = listOf(
                        BackupArchiveMultiResourceTransaction.Replacement(
                            staged = stagedDatabase,
                            target = targetDatabase,
                            backupName = "database.rollback",
                            directory = false
                        ),
                        BackupArchiveMultiResourceTransaction.Replacement(
                            staged = stagedAttachments,
                            target = targetAttachments,
                            backupName = "attachments.rollback",
                            directory = true
                        ),
                        BackupArchiveMultiResourceTransaction.Replacement(
                            staged = stagedAudio,
                            target = targetAudio,
                            backupName = "reminder-audio.rollback",
                            directory = true
                        )
                    ),
                    rollbackDirectory = rollbackDirectory
                )
                HamrahYarDatabase.clearInstance()
            } catch (rollbackFailure: BackupArchiveMultiResourceTransaction.RollbackFailedException) {
                preserveRollback = true
                throw IllegalStateException(
                    rollbackFailure.message,
                    rollbackFailure.cause
                ).also { error -> rollbackFailure.suppressed.forEach(error::addSuppressed) }
            }
        } finally {
            if (databaseClosed) HamrahYarDatabase.clearInstance()
            extractionDirectory.deleteRecursively()
            stagedDatabase.delete()
            stagedAttachments.deleteRecursively()
            stagedAudio.deleteRecursively()
            if (!preserveRollback) rollbackDirectory.deleteRecursively()
        }
    }

    /**
     * Preserve all current regular files not present in the incoming archive,
     * including UUID-named orphaned attachments. Incoming archive files take
     * precedence on collisions. Directories and symlinks abort safely.
     */
    internal fun preserveUnmanagedAttachmentFiles(
        currentDirectory: File,
        stagedDirectory: File,
        archivedFileNames: Set<String>
    ) {
        if (!currentDirectory.exists()) return
        require(currentDirectory.isDirectory &&
            currentDirectory.canonicalFile.parentFile == currentDirectory.parentFile?.canonicalFile
        ) {
            "مسیر پوشه پیوست‌های فعلی معتبر نیست؛ بازیابی برای حفظ داده متوقف شد."
        }
        val existingFiles = requireNotNull(currentDirectory.listFiles()) {
            "خواندن فهرست فایل‌های پیوست فعلی ممکن نشد؛ بازیابی برای حفظ داده متوقف شد."
        }
        existingFiles
            .filterNot { it.name in archivedFileNames }
            .forEach { existing ->
                require(!Files.isSymbolicLink(existing.toPath()) && existing.isFile &&
                    existing.canonicalFile.parentFile == currentDirectory.canonicalFile) {
                    "پوشه پیوست‌ها شامل پوشه یا پیوند ناشناخته است؛ برای جلوگیری از حذف داده، بازیابی متوقف شد."
                }
                val preserved = File(stagedDirectory, existing.name)
                require(!preserved.exists()) { "نام فایل ناشناخته با محتوای آرشیو تداخل دارد." }
                FileInputStream(existing).use { input ->
                    FileOutputStream(preserved).use { output ->
                        input.copyTo(output)
                        output.fd.sync()
                    }
                }
            }
    }


    /**
     * Confirms the archive audio manifest is an exact representation of every
     * private audio reference in the database being restored.
     */
    internal fun validateArchiveAudioMetadata(
        databaseFile: File,
        archiveAudios: List<BackupArchiveCodec.AudioRecord>
    ) {
        require(databaseFile.isFile) { "پایگاه داده استخراج‌شده پیدا نشد." }
        val expected = archiveAudios.associateBy { it.storedFileName }
        require(expected.size == archiveAudios.size) {
            "فهرست آرشیو شامل نام فایل صوتی تکراری است."
        }
        val database = SQLiteDatabase.openDatabase(
            databaseFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY
        )
        try {
            val actual = linkedMapOf<String, BackupArchiveCodec.AudioRecord>()
            listOf("tasks", "life_entries").forEach { table ->
                database.rawQuery(
                    "SELECT customSoundUri, customSoundFileName, customSoundMimeType, " +
                        "customSoundSizeBytes, customSoundSha256 FROM $table " +
                        "WHERE customSoundUri IS NOT NULL OR customSoundFileName IS NOT NULL",
                    null
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(1)
                        require(!name.isNullOrBlank()) {
                            "پایگاه داده شامل ارجاع صدای قدیمی یا ناقص است؛ بازیابی ایمن ممکن نیست."
                        }
                        val record = BackupArchiveCodec.AudioRecord(
                            storedFileName = name,
                            mimeType = cursor.getString(2) ?: "",
                            sizeBytes = if (cursor.isNull(3)) -1L else cursor.getLong(3),
                            sha256 = cursor.getString(4) ?: ""
                        )
                        require(actual.put(name, record)?.let { it == record } != false) {
                            "اطلاعات یک فایل صوتی در پایگاه داده یکسان نیست."
                        }
                    }
                }
            }
            require(actual == expected) {
                "فهرست صداهای آرشیو با ارجاع‌های صوتی پایگاه داده یکسان نیست."
            }
        } finally {
            database.close()
        }
    }

    internal fun preserveUnmanagedAudioFiles(
        currentDirectory: File,
        stagedDirectory: File,
        archivedNames: Set<String>
    ) {
        if (!currentDirectory.exists()) return
        require(currentDirectory.isDirectory &&
            currentDirectory.canonicalFile.parentFile == currentDirectory.parentFile?.canonicalFile
        ) {
            "مسیر پوشه صداهای فعلی معتبر نیست؛ بازیابی برای حفظ داده متوقف شد."
        }
        requireNotNull(currentDirectory.listFiles()) {
            "خواندن فهرست فایل‌های صوتی فعلی ممکن نشد؛ بازیابی برای حفظ داده متوقف شد."
        }.filterNot { it.name in archivedNames }
            .forEach { existing ->
                require(!Files.isSymbolicLink(existing.toPath()) && existing.isFile &&
                    existing.canonicalFile.parentFile == currentDirectory.canonicalFile) {
                    "پوشه صداها شامل پوشه یا پیوند ناشناخته است؛ برای جلوگیری از حذف داده، بازیابی متوقف شد."
                }
                val preserved = File(stagedDirectory, existing.name)
                require(!preserved.exists()) { "نام فایل صوتی با محتوای آرشیو تداخل دارد." }
                FileInputStream(existing).use { input ->
                    FileOutputStream(preserved).use { output ->
                        input.copyTo(output)
                        output.fd.sync()
                    }
                }
            }
    }

    internal fun rejectRawBackupWithMissingAttachments(file: File) {
        // Version 19 introduced document attachments; keep protecting them after the v20 schema bump.
        if (sqliteVersion(file) < 19) return
        val backup = SQLiteDatabase.openDatabase(
            file.absolutePath, null, SQLiteDatabase.OPEN_READONLY
        )
        try {
            backup.rawQuery("SELECT COUNT(*) FROM document_attachments", null).use { cursor ->
                require(cursor.moveToFirst() && cursor.getLong(0) == 0L) {
                    "این نسخه پشتیبان قدیمی فقط اطلاعات دیتابیس را دارد و فایل‌های ضمیمه را شامل نمی‌شود؛ برای بازیابی این سندها از آرشیو کامل جدید استفاده کن."
                }
            }
            if (backup.version >= 19) {
                // Legacy customSoundUri values point outside the database and are not embedded
                // in a raw SQLite copy. Version 20 also stores private audio filenames/metadata.
                val legacyAudioCount = backup.rawQuery(
                    "SELECT " +
                        "(SELECT COUNT(*) FROM tasks WHERE customSoundUri IS NOT NULL) + " +
                        "(SELECT COUNT(*) FROM life_entries WHERE customSoundUri IS NOT NULL)",
                    null
                ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
                require(legacyAudioCount == 0L) {
                    "این نسخه پشتیبان SQLite خام شامل فایل‌های صدای سفارشی یادآورها نیست؛ برای جلوگیری از ازدست‌رفتن صداها از آرشیو کامل رمزگذاری‌شده استفاده کن."
                }
            }
            if (backup.version >= 20) {
                val privateAudioCount = backup.rawQuery(
                    "SELECT " +
                        "(SELECT COUNT(*) FROM tasks WHERE customSoundFileName IS NOT NULL) + " +
                        "(SELECT COUNT(*) FROM life_entries WHERE customSoundFileName IS NOT NULL)",
                    null
                ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
                require(privateAudioCount == 0L) {
                    "این نسخه پشتیبان SQLite خام فایل‌های صوتی خصوصی یادآورها را در بر نمی‌گیرد؛ از آرشیو کامل رمزگذاری‌شده استفاده کن."
                }
            }
        } finally {
            backup.close()
        }
    }

    private fun checkpoint(database: HamrahYarDatabase, failureMessage: String) {
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
            require(cursor.moveToFirst() && cursor.getInt(0) == 0) { failureMessage }
        }
    }

    private fun isArchive(file: File): Boolean {
        val header = ByteArray(4)
        return FileInputStream(file).use { input ->
            BackupArchiveCodec.readHeader(input, header.size).let { actual ->
                actual.size == header.size &&
                    actual.contentEquals(byteArrayOf(0x50, 0x4B, 0x03, 0x04))
            }
        }
    }

    private fun sqliteVersion(file: File): Int =
        SQLiteDatabase.openDatabase(
            file.absolutePath, null, SQLiteDatabase.OPEN_READONLY
        ).use { it.version }

    private fun moveReplacing(source: File, destination: File) {
        try {
            Files.move(
                source.toPath(), destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /**
     * Confirms that an extracted archive describes exactly the attachment metadata
     * stored in its own Room database. Call only after validateBackup has accepted
     * the database schema.
     */
    internal fun validateArchiveAttachmentMetadata(
        databaseFile: File,
        archiveAttachments: List<BackupArchiveCodec.AttachmentRecord>
    ) {
        require(databaseFile.isFile) { "پایگاه داده استخراج‌شده پیدا نشد." }
        val expected = archiveAttachments.associateBy { it.storedFileName }
        require(expected.size == archiveAttachments.size) {
            "فهرست آرشیو شامل نام فایل پیوست تکراری است."
        }
        val database = SQLiteDatabase.openDatabase(
            databaseFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY
        )
        try {
            val actual = linkedMapOf<String, BackupArchiveCodec.AttachmentRecord>()
            database.rawQuery(
                "SELECT storedFileName, mimeType, sizeBytes, sha256 FROM document_attachments",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val record = BackupArchiveCodec.AttachmentRecord(
                        storedFileName = cursor.getString(0),
                        mimeType = cursor.getString(1),
                        sizeBytes = cursor.getLong(2),
                        sha256 = cursor.getString(3)
                    )
                    require(actual.put(record.storedFileName, record) == null) {
                        "پایگاه داده شامل نام پیوست تکراری است."
                    }
                }
            }
            require(actual == expected) {
                "فهرست پیوست‌های آرشیو با اطلاعات پیوست‌های پایگاه داده یکسان نیست."
            }
        } finally {
            database.close()
        }
    }

    internal fun validateBackup(context: Context, file: File) {
        require(file.isFile && file.length() >= 100L) {
            "فایل پشتیبان ناقص یا خالی است."
        }
        val header = ByteArray(16)
        FileInputStream(file).use { input ->
            val actualHeader = BackupArchiveCodec.readHeader(input, header.size)
            require(
                actualHeader.size == header.size &&
                    String(actualHeader, Charsets.US_ASCII).startsWith("SQLite format 3")
            ) {
                "فایل انتخاب‌شده نسخه پشتیبان معتبر همراه‌یار نیست."
            }
        }

        val backupDb = SQLiteDatabase.openDatabase(
            file.absolutePath, null, SQLiteDatabase.OPEN_READONLY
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
        HamrahYarDatabase.validateBackupSchema(context, file)
    }
}
