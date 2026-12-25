package ir.hamrahyar.app.data

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LifeEntryMigrationTest {
    @Test
    fun migrationEightToNinePreservesRowsAndAddsGeneralReminderType() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = object : SupportSQLiteOpenHelper.Callback(8) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE life_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        module TEXT NOT NULL,
                        title TEXT NOT NULL,
                        details TEXT NOT NULL,
                        amountToman INTEGER,
                        dueAtMillis INTEGER,
                        isDone INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        repeatIntervalDays INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """INSERT INTO life_entries
                       (id, module, title, details, amountToman, dueAtMillis, isDone, createdAtMillis, repeatIntervalDays)
                       VALUES (41, 'اسناد', 'تمدید کارت', 'یادداشت قدیمی', NULL, 1900000000000, 0, 1800000000000, 365)"""
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("migration-v8-test.db")
                .callback(callback)
                .build()
        )

        try {
            val db = helper.writableDatabase
            HamrahYarDatabase.MIGRATION_8_9.migrate(db)
            db.query(
                "SELECT id, module, title, details, repeatIntervalDays, reminderType FROM life_entries WHERE id = 41"
            ).use { cursor ->
                check(cursor.moveToFirst()) { "رکورد نسخه ۸ پس از مهاجرت حذف شده است" }
                assertEquals(41L, cursor.getLong(0))
                assertEquals("اسناد", cursor.getString(1))
                assertEquals("تمدید کارت", cursor.getString(2))
                assertEquals("یادداشت قدیمی", cursor.getString(3))
                assertEquals(365, cursor.getInt(4))
                assertEquals("general", cursor.getString(5))
            }
        } finally {
            helper.close()
            context.deleteDatabase("migration-v8-test.db")
        }
    }

    @Test
    fun migrationNineToTenCreatesCommunicationsTableWithoutChangingExistingEntries() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = object : SupportSQLiteOpenHelper.Callback(9) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE life_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        module TEXT NOT NULL,
                        title TEXT NOT NULL,
                        details TEXT NOT NULL,
                        amountToman INTEGER,
                        dueAtMillis INTEGER,
                        isDone INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        repeatIntervalDays INTEGER,
                        reminderType TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """INSERT INTO life_entries
                       (id, module, title, details, isDone, createdAtMillis, reminderType)
                       VALUES (77, 'شخصی', 'رکورد موجود', '', 0, 1800000000000, 'general')"""
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("migration-v9-test.db")
                .callback(callback)
                .build()
        )

        try {
            val db = helper.writableDatabase
            HamrahYarDatabase.MIGRATION_9_10.migrate(db)
            db.query("SELECT id, title FROM life_entries WHERE id = 77").use { cursor ->
                check(cursor.moveToFirst()) { "رکورد قبلی در مهاجرت حذف شده است" }
                assertEquals(77L, cursor.getLong(0))
                assertEquals("رکورد موجود", cursor.getString(1))
            }
            db.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'scheduled_communications'"
            ).use { cursor ->
                assertTrue("جدول ارتباطات زمان‌بندی‌شده ساخته نشده است", cursor.moveToFirst())
            }
            db.query("PRAGMA table_info(scheduled_communications)").use { cursor ->
                val columns = mutableSetOf<String>()
                while (cursor.moveToNext()) columns += cursor.getString(1)
                assertTrue(columns.containsAll(setOf(
                    "recipientName", "destination", "channel", "subject", "body",
                    "scheduledAtMillis", "timeZoneId", "status", "relatedLifeEntryId",
                    "createdAtMillis", "updatedAtMillis"
                )))
            }
        } finally {
            helper.close()
            context.deleteDatabase("migration-v9-test.db")
        }
    }

    @Test
    fun migrationTenToElevenCreatesDocumentsAndPreservesExistingCommunicationRows() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = object : SupportSQLiteOpenHelper.Callback(10) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE scheduled_communications (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        recipientName TEXT NOT NULL,
                        destination TEXT NOT NULL,
                        channel TEXT NOT NULL,
                        subject TEXT NOT NULL,
                        body TEXT NOT NULL,
                        scheduledAtMillis INTEGER NOT NULL,
                        timeZoneId TEXT NOT NULL,
                        status TEXT NOT NULL,
                        relatedLifeEntryId INTEGER,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO scheduled_communications
                    (id, recipientName, destination, channel, subject, body, scheduledAtMillis,
                     timeZoneId, status, relatedLifeEntryId, createdAtMillis, updatedAtMillis)
                    VALUES (9, 'آزمون', '09120000000', 'sms', '', 'متن', 1900000000000,
                            'Asia/Tehran', 'scheduled', NULL, 1800000000000, 1800000000000)
                """.trimIndent())
            }
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("migration-v10-test.db")
                .callback(callback)
                .build()
        )
        try {
            val db = helper.writableDatabase
            HamrahYarDatabase.MIGRATION_10_11.migrate(db)
            db.query("SELECT id, recipientName, body FROM scheduled_communications WHERE id = 9").use { cursor ->
                check(cursor.moveToFirst()) { "رکورد ارتباط موجود پس از مهاجرت حذف شده است" }
                assertEquals(9L, cursor.getLong(0))
                assertEquals("آزمون", cursor.getString(1))
                assertEquals("متن", cursor.getString(2))
            }
            db.query("PRAGMA table_info(documents)").use { cursor ->
                val columns = mutableSetOf<String>()
                while (cursor.moveToNext()) columns += cursor.getString(1)
                assertTrue(columns.containsAll(setOf(
                    "title", "category", "issuer", "documentNumber", "ownerLocalId",
                    "issueAtMillis", "expirationAtMillis", "notes", "reminderDaysBefore",
                    "isArchived", "createdAtMillis", "updatedAtMillis"
                )))
            }
            db.query("SELECT name FROM sqlite_master WHERE type='index' AND name='index_documents_expirationAtMillis'").use { cursor ->
                assertTrue("شاخص تاریخ انقضای اسناد ساخته نشده است", cursor.moveToFirst())
            }
        } finally {
            helper.close()
            context.deleteDatabase("migration-v10-test.db")
        }
    }


    @Test
    fun migrationElevenToTwelvePreservesDocumentsAndAddsReminderDeliveryState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = object : SupportSQLiteOpenHelper.Callback(11) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE documents (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        issuer TEXT NOT NULL,
                        documentNumber TEXT NOT NULL,
                        ownerLocalId INTEGER,
                        issueAtMillis INTEGER,
                        expirationAtMillis INTEGER,
                        notes TEXT NOT NULL,
                        reminderDaysBefore INTEGER NOT NULL,
                        isArchived INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO documents
                    (id, title, category, issuer, documentNumber, ownerLocalId, issueAtMillis,
                     expirationAtMillis, notes, reminderDaysBefore, isArchived, createdAtMillis, updatedAtMillis)
                    VALUES (17, 'گواهینامه', 'هویتی', 'راهور', 'DOC-17', NULL, NULL,
                            2000000000000, 'یادداشت قبلی', 30, 0, 1800000000000, 1800000000000)
                """.trimIndent())
            }
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("migration-v11-test.db")
                .callback(callback)
                .build()
        )
        try {
            val db = helper.writableDatabase
            HamrahYarDatabase.MIGRATION_11_12.migrate(db)
            db.query("""
                SELECT id, title, expirationAtMillis, expirationReminderNotifiedForMillis
                FROM documents WHERE id = 17
            """.trimIndent()).use { cursor ->
                check(cursor.moveToFirst()) { "سند نسخه ۱۱ پس از مهاجرت حذف شده است" }
                assertEquals(17L, cursor.getLong(0))
                assertEquals("گواهینامه", cursor.getString(1))
                assertEquals(2_000_000_000_000L, cursor.getLong(2))
                assertTrue(cursor.isNull(3))
            }
        } finally {
            helper.close()
            context.deleteDatabase("migration-v11-test.db")
        }
    }


    @Test
    fun migrationTwelveToThirteenCreatesAttachmentTableAndIndexes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("migration-v12-test.db")
                .callback(object : SupportSQLiteOpenHelper.Callback(12) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("""
                            CREATE TABLE documents (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                title TEXT NOT NULL, category TEXT NOT NULL, issuer TEXT NOT NULL,
                                documentNumber TEXT NOT NULL, ownerLocalId INTEGER, issueAtMillis INTEGER,
                                expirationAtMillis INTEGER, notes TEXT NOT NULL, reminderDaysBefore INTEGER NOT NULL,
                                expirationReminderNotifiedForMillis INTEGER, isArchived INTEGER NOT NULL,
                                createdAtMillis INTEGER NOT NULL, updatedAtMillis INTEGER NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("INSERT INTO documents (id,title,category,issuer,documentNumber,notes,reminderDaysBefore,isArchived,createdAtMillis,updatedAtMillis) VALUES (5,'گذرنامه','هویتی','','','',30,0,1,1)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build()
        )
        try {
            val db = helper.writableDatabase
            HamrahYarDatabase.MIGRATION_12_13.migrate(db)
            db.query("SELECT title FROM documents WHERE id = 5").use { cursor ->
                assertTrue("سند قبلی باید حفظ شود", cursor.moveToFirst())
                assertEquals("گذرنامه", cursor.getString(0))
            }
            db.query("PRAGMA table_info(document_attachments)").use { cursor ->
                val columns = mutableSetOf<String>()
                while (cursor.moveToNext()) columns += cursor.getString(1)
                assertTrue(columns.containsAll(setOf("documentId", "displayName", "mimeType", "sizeBytes", "storedFileName", "sha256", "createdAtMillis")))
            }
            db.query("PRAGMA foreign_key_list(document_attachments)").use { cursor ->
                assertTrue("رابطه پیوست به سند باید با کلید خارجی ثبت شود", cursor.moveToFirst())
                assertEquals("documents", cursor.getString(2))
            }
            db.query("SELECT name FROM sqlite_master WHERE type='index' AND name='index_document_attachments_storedFileName'").use { cursor ->
                assertTrue("شاخص یکتای نام فایل ساخته نشده است", cursor.moveToFirst())
            }
        } finally {
            helper.close()
            context.deleteDatabase("migration-v12-test.db")
        }
    }


    @Test
    fun migrationSixteenToSeventeenPreservesLifeEntriesAndAddsDefaultAudioSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = object : SupportSQLiteOpenHelper.Callback(16) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE life_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        module TEXT NOT NULL,
                        title TEXT NOT NULL,
                        details TEXT NOT NULL,
                        amountToman INTEGER,
                        dueAtMillis INTEGER,
                        isDone INTEGER NOT NULL,
                        repeatIntervalDays INTEGER,
                        reminderType TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """INSERT INTO life_entries
                       (id, module, title, details, isDone, createdAtMillis, reminderType)
                       VALUES (91, 'سلامت و یادآوری', 'مصرف دارو', '', 0, 1800000000000, 'health')"""
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("migration-v16-test.db")
                .callback(callback)
                .build()
        )
        try {
            val db = helper.writableDatabase
            HamrahYarDatabase.MIGRATION_16_17.migrate(db)
            db.query(
                "SELECT id, title, reminderSound, reminderVibration FROM life_entries WHERE id = 91"
            ).use { cursor ->
                check(cursor.moveToFirst()) { "رکورد قدیمی در مهاجرت حذف شده است" }
                assertEquals(91L, cursor.getLong(0))
                assertEquals("مصرف دارو", cursor.getString(1))
                assertEquals("notification", cursor.getString(2))
                assertEquals("default", cursor.getString(3))
            }
        } finally {
            helper.close()
            context.deleteDatabase("migration-v16-test.db")
        }
    }


    @Test
    fun migrationSeventeenToEighteenAddsNullableCustomSoundUriWithoutChangingTasks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = object : SupportSQLiteOpenHelper.Callback(17) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE tasks (id INTEGER PRIMARY KEY NOT NULL, title TEXT NOT NULL)")
                db.execSQL("INSERT INTO tasks (id, title) VALUES (7, 'آزمون یادآور')")
            }
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("migration-v17-task-audio-test.db").callback(callback).build()
        )
        try {
            val db = helper.writableDatabase
            HamrahYarDatabase.MIGRATION_17_18.migrate(db)
            db.query("SELECT id, title, customSoundUri FROM tasks WHERE id = 7").use { cursor ->
                check(cursor.moveToFirst()) { "رکورد قبلی کار حذف شده است" }
                assertEquals(7L, cursor.getLong(0))
                assertEquals("آزمون یادآور", cursor.getString(1))
                assertTrue(cursor.isNull(2))
            }
        } finally {
            helper.close()
            context.deleteDatabase("migration-v17-task-audio-test.db")
        }
    }
    @Test
    fun migrationEighteenToNineteenAddsLifeEntryCustomSoundUriWithoutChangingExistingRows() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = object : SupportSQLiteOpenHelper.Callback(18) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE life_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        module TEXT NOT NULL, title TEXT NOT NULL, details TEXT NOT NULL,
                        amountToman INTEGER, dueAtMillis INTEGER, isDone INTEGER NOT NULL,
                        repeatIntervalDays INTEGER, reminderType TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL, reminderSound TEXT NOT NULL,
                        reminderVibration TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO life_entries
                    (id,module,title,details,isDone,createdAtMillis,reminderType,reminderSound,reminderVibration)
                    VALUES (42,'سلامت و یادآوری','یادآور قبلی','',0,1800000000000,'health','alarm','short')
                """.trimIndent())
            }
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("migration-v18-life-audio-test.db").callback(callback).build()
        )
        try {
            val db = helper.writableDatabase
            HamrahYarDatabase.MIGRATION_18_19.migrate(db)
            db.query("SELECT id,title,reminderSound,reminderVibration,customSoundUri FROM life_entries WHERE id=42").use { cursor ->
                check(cursor.moveToFirst()) { "رکورد قبلی یادآور حذف شده است" }
                assertEquals(42L, cursor.getLong(0))
                assertEquals("یادآور قبلی", cursor.getString(1))
                assertEquals("alarm", cursor.getString(2))
                assertEquals("short", cursor.getString(3))
                assertTrue(cursor.isNull(4))
            }
        } finally {
            helper.close()
            context.deleteDatabase("migration-v18-life-audio-test.db")
        }
    }


    @Test
    fun migrationNineteenToTwentyPreservesExistingTasksAndLifeEntriesAndAddsPrivateAudioMetadata() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = object : SupportSQLiteOpenHelper.Callback(19) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE tasks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        isDone INTEGER NOT NULL,
                        category TEXT NOT NULL,
                        priority INTEGER NOT NULL,
                        dueAtMillis INTEGER,
                        createdAt INTEGER NOT NULL,
                        reminderSound TEXT NOT NULL,
                        reminderVibration TEXT NOT NULL,
                        customSoundUri TEXT
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO tasks
                    (id,title,isDone,category,priority,dueAtMillis,createdAt,reminderSound,reminderVibration,customSoundUri)
                    VALUES (71,'کار قدیمی',0,'شخصی',2,NULL,1800000000000,'alarm','short','content://legacy/task')
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE life_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        module TEXT NOT NULL,
                        title TEXT NOT NULL,
                        details TEXT NOT NULL,
                        amountToman INTEGER,
                        dueAtMillis INTEGER,
                        isDone INTEGER NOT NULL,
                        repeatIntervalDays INTEGER,
                        reminderType TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        reminderSound TEXT NOT NULL,
                        reminderVibration TEXT NOT NULL,
                        customSoundUri TEXT
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO life_entries
                    (id,module,title,details,isDone,repeatIntervalDays,reminderType,createdAtMillis,reminderSound,reminderVibration,customSoundUri)
                    VALUES (72,'سلامت و یادآوری','یادآور قدیمی','جزئیات',0,7,'health',1800000000001,'notification','default','content://legacy/life')
                """.trimIndent())
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("migration-v19-test.db")
                .callback(callback)
                .build()
        )
        try {
            val db = helper.writableDatabase
            HamrahYarDatabase.MIGRATION_19_20.migrate(db)

            db.query("""
                SELECT id,title,reminderSound,reminderVibration,customSoundUri,
                       customSoundFileName,customSoundMimeType,customSoundSizeBytes,customSoundSha256
                FROM tasks WHERE id=71
            """.trimIndent()).use { cursor ->
                check(cursor.moveToFirst()) { "کار قبلی پس از مهاجرت حذف شده است" }
                assertEquals(71L, cursor.getLong(0))
                assertEquals("کار قدیمی", cursor.getString(1))
                assertEquals("alarm", cursor.getString(2))
                assertEquals("short", cursor.getString(3))
                assertEquals("content://legacy/task", cursor.getString(4))
                for (column in 5..8) assertTrue("متادیتای فایل صوتی جدید باید تهی باشد", cursor.isNull(column))
            }

            db.query("""
                SELECT id,title,reminderSound,reminderVibration,customSoundUri,
                       customSoundFileName,customSoundMimeType,customSoundSizeBytes,customSoundSha256
                FROM life_entries WHERE id=72
            """.trimIndent()).use { cursor ->
                check(cursor.moveToFirst()) { "یادآور قبلی پس از مهاجرت حذف شده است" }
                assertEquals(72L, cursor.getLong(0))
                assertEquals("یادآور قدیمی", cursor.getString(1))
                assertEquals("notification", cursor.getString(2))
                assertEquals("default", cursor.getString(3))
                assertEquals("content://legacy/life", cursor.getString(4))
                for (column in 5..8) assertTrue("متادیتای فایل صوتی جدید باید تهی باشد", cursor.isNull(column))
            }
        } finally {
            helper.close()
            context.deleteDatabase("migration-v19-test.db")
        }
    }

}
