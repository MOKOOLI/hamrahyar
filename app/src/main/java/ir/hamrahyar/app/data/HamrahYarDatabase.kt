package ir.hamrahyar.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File
import java.util.UUID

@Database(entities = [TaskEntity::class, ExpenseEntity::class, BudgetEntity::class, ObligationEntity::class, ObligationPaymentEntity::class, LifeEntryEntity::class, ScheduledCommunicationEntity::class, DocumentEntity::class, DocumentAttachmentEntity::class, ShoppingListEntity::class, ShoppingItemEntity::class, VehicleEntity::class, VehicleOdometerEntryEntity::class, VehicleMaintenanceEntity::class], version = 20, exportSchema = false)
abstract class HamrahYarDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun budgetDao(): BudgetDao
    abstract fun obligationDao(): ObligationDao
    abstract fun obligationPaymentDao(): ObligationPaymentDao
    abstract fun lifeEntryDao(): LifeEntryDao
    abstract fun scheduledCommunicationDao(): ScheduledCommunicationDao
    abstract fun documentDao(): DocumentDao
    abstract fun documentAttachmentDao(): DocumentAttachmentDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun vehicleDao(): VehicleDao

    /** Creates at most one finance expense for the purchased items in a shopping list. */
    suspend fun recordShoppingExpense(listId: Long): Boolean = withTransaction {
        val list = shoppingDao().findList(listId) ?: return@withTransaction false
        if (list.isTemplate || list.isArchived || list.financialExpenseId != null) return@withTransaction false
        val purchased = shoppingDao().getItems(listId).filter { it.isPurchased }
        if (purchased.isEmpty() || purchased.any { it.quantity <= 0L || it.unitPriceToman == null || it.unitPriceToman <= 0L }) {
            return@withTransaction false
        }
        val total = ShoppingMath.totalOrNull(purchased) ?: return@withTransaction false
        if (total <= 0L) return@withTransaction false
        val expenseId = expenseDao().insert(
            ExpenseEntity(
                title = "خرید: " + list.name,
                amountToman = total,
                category = "خرید",
                transactionType = "هزینه"
            )
        )
        shoppingDao().updateList(
            list.copy(financialExpenseId = expenseId, updatedAtMillis = System.currentTimeMillis())
        )
        true
    }
    /** Creates a vehicle and its initial odometer history in one database transaction. */
    suspend fun createVehicle(vehicle: VehicleEntity): Long = withTransaction {
        require(vehicle.currentOdometerKm >= 0L) { "کارکرد اولیه نمی‌تواند منفی باشد." }
        val vehicleId = vehicleDao().insertVehicle(vehicle)
        vehicleDao().insertOdometerEntry(
            VehicleOdometerEntryEntity(
                vehicleId = vehicleId,
                odometerKm = vehicle.currentOdometerKm,
                recordedAtMillis = vehicle.createdAtMillis,
                note = "کارکرد اولیه"
            )
        )
        vehicleId
    }

    /** Adds a monotonic odometer reading and updates the vehicle snapshot atomically. */
    suspend fun addVehicleOdometerReading(vehicleId: Long, readingKm: Long, recordedAtMillis: Long = System.currentTimeMillis(), note: String = ""): Boolean = withTransaction {
        if (readingKm < 0L) return@withTransaction false
        val vehicle = vehicleDao().getVehicle(vehicleId) ?: return@withTransaction false
        if (vehicle.isArchived || readingKm < vehicle.currentOdometerKm) return@withTransaction false
        vehicleDao().insertOdometerEntry(VehicleOdometerEntryEntity(vehicleId = vehicleId, odometerKm = readingKm, recordedAtMillis = recordedAtMillis, note = note.trim()))
        vehicleDao().updateVehicle(vehicle.copy(currentOdometerKm = readingKm, updatedAtMillis = System.currentTimeMillis()))
        true
    }

    /** Posts a maintenance amount once, keeping the finance row and vehicle history linked. */
    suspend fun recordVehicleMaintenanceExpense(maintenanceId: Long): Boolean = withTransaction {
        val maintenance = vehicleDao().getMaintenance(maintenanceId) ?: return@withTransaction false
        if (maintenance.financialExpenseId != null) return@withTransaction false
        val vehicle = vehicleDao().getVehicle(maintenance.vehicleId) ?: return@withTransaction false
        val amount = maintenance.amountToman ?: return@withTransaction false
        if (amount <= 0L || vehicle.isArchived) return@withTransaction false
        val expenseId = expenseDao().insert(ExpenseEntity(title = "خودرو: ${vehicle.displayName} - ${maintenance.title}", amountToman = amount, category = "خودرو", spentAtMillis = maintenance.performedAtMillis, transactionType = "هزینه"))
        vehicleDao().updateMaintenance(maintenance.copy(financialExpenseId = expenseId))
        true
    }

    /** Records a payment atomically and settles the obligation at zero balance. */
    suspend fun recordPayment(
        obligationId: Long,
        amountToman: Long,
        note: String = ""
    ): Boolean = withTransaction {
        if (amountToman <= 0L) return@withTransaction false
        val obligation = obligationDao().getById(obligationId)
            ?: return@withTransaction false
        if (obligation.isSettled) return@withTransaction false
        val paid = obligationPaymentDao().totalPaid(obligationId)
        val remaining = MoneyMath.remainingBalance(obligation.amountToman, paid)
        if (remaining == 0L || amountToman > remaining) return@withTransaction false

        obligationPaymentDao().insert(
            ObligationPaymentEntity(obligationId = obligationId, amountToman = amountToman, note = note)
        )
        if (amountToman == remaining) {
            obligationDao().update(obligation.copy(isSettled = true))
        }
        true
    }

    /** Records the exact remaining balance as one final payment. */
    suspend fun settleObligation(obligationId: Long): Boolean = withTransaction {
        val obligation = obligationDao().getById(obligationId)
            ?: return@withTransaction false
        if (obligation.isSettled) return@withTransaction false
        val paid = obligationPaymentDao().totalPaid(obligationId)
        val remaining = MoneyMath.remainingBalance(obligation.amountToman, paid)
        if (remaining <= 0L) return@withTransaction false
        obligationPaymentDao().insert(
            ObligationPaymentEntity(obligationId = obligationId, amountToman = remaining, note = "تسویه کامل")
        )
        obligationDao().update(obligation.copy(isSettled = true))
        true
    }

    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN category TEXT NOT NULL DEFAULT 'شخصی'")
                db.execSQL("ALTER TABLE tasks ADD COLUMN priority INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE tasks ADD COLUMN dueAtMillis INTEGER")
            }
        }
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS expenses (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        amountToman INTEGER NOT NULL,
                        category TEXT NOT NULL,
                        spentAtMillis INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN transactionType TEXT NOT NULL DEFAULT 'هزینه'")
            }
        }
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS budgets (
                        category TEXT NOT NULL PRIMARY KEY,
                        monthlyLimitToman INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS obligations (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        counterparty TEXT NOT NULL,
                        amountToman INTEGER NOT NULL,
                        kind TEXT NOT NULL,
                        dueAtMillis INTEGER,
                        isSettled INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }

        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS obligation_payments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        obligationId INTEGER NOT NULL,
                        amountToman INTEGER NOT NULL,
                        paidAtMillis INTEGER NOT NULL,
                        note TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_obligation_payments_obligationId ON obligation_payments(obligationId)")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS life_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        module TEXT NOT NULL,
                        title TEXT NOT NULL,
                        details TEXT NOT NULL,
                        amountToman INTEGER,
                        dueAtMillis INTEGER,
                        isDone INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }

        internal val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE life_entries ADD COLUMN repeatIntervalDays INTEGER")
            }
        }

        internal val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE life_entries ADD COLUMN reminderType TEXT NOT NULL DEFAULT 'general'")
            }
        }

        internal val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS scheduled_communications (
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
                db.execSQL("CREATE INDEX IF NOT EXISTS index_scheduled_communications_scheduledAtMillis ON scheduled_communications(scheduledAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_scheduled_communications_status_scheduledAtMillis ON scheduled_communications(status, scheduledAtMillis)")
            }
        }

        internal val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS documents (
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
                db.execSQL("CREATE INDEX IF NOT EXISTS index_documents_category_updatedAtMillis ON documents(category, updatedAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_documents_expirationAtMillis ON documents(expirationAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_documents_ownerLocalId ON documents(ownerLocalId)")
            }
        }

        internal val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN expirationReminderNotifiedForMillis INTEGER")
            }
        }


        internal val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS document_attachments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        documentId INTEGER NOT NULL,
                        displayName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        storedFileName TEXT NOT NULL,
                        sha256 TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(documentId) REFERENCES documents(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_document_attachments_documentId ON document_attachments(documentId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_document_attachments_storedFileName ON document_attachments(storedFileName)")
            }
        }

        internal val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS shopping_lists (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        isTemplate INTEGER NOT NULL,
                        isArchived INTEGER NOT NULL,
                        financialExpenseId INTEGER,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(financialExpenseId) REFERENCES expenses(id)
                            ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_shopping_lists_financialExpenseId ON shopping_lists(financialExpenseId)")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS shopping_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        listId INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        quantity INTEGER NOT NULL,
                        unit TEXT NOT NULL,
                        unitPriceToman INTEGER,
                        category TEXT NOT NULL,
                        isPurchased INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(listId) REFERENCES shopping_lists(id)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_shopping_items_listId ON shopping_items(listId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_shopping_items_listId_isPurchased ON shopping_items(listId, isPurchased)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_shopping_items_category ON shopping_items(category)")
            }
        }

        internal val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE IF NOT EXISTS vehicles (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, displayName TEXT NOT NULL, make TEXT NOT NULL, model TEXT NOT NULL, modelYear INTEGER, plateNumber TEXT NOT NULL, currentOdometerKm INTEGER NOT NULL, isArchived INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL, updatedAtMillis INTEGER NOT NULL)""")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicles_isArchived_updatedAtMillis ON vehicles(isArchived, updatedAtMillis)")
                db.execSQL("""CREATE TABLE IF NOT EXISTS vehicle_odometer_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, odometerKm INTEGER NOT NULL, recordedAtMillis INTEGER NOT NULL, note TEXT NOT NULL, FOREIGN KEY(vehicleId) REFERENCES vehicles(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_odometer_entries_vehicleId_recordedAtMillis ON vehicle_odometer_entries(vehicleId, recordedAtMillis)")
                db.execSQL("""CREATE TABLE IF NOT EXISTS vehicle_maintenance (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, title TEXT NOT NULL, category TEXT NOT NULL, performedAtMillis INTEGER NOT NULL, odometerKm INTEGER, amountToman INTEGER, notes TEXT NOT NULL, dueAtMillis INTEGER, dueOdometerKm INTEGER, financialExpenseId INTEGER, createdAtMillis INTEGER NOT NULL, FOREIGN KEY(vehicleId) REFERENCES vehicles(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(financialExpenseId) REFERENCES expenses(id) ON UPDATE NO ACTION ON DELETE SET NULL)""")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_maintenance_vehicleId_performedAtMillis ON vehicle_maintenance(vehicleId, performedAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_maintenance_dueAtMillis ON vehicle_maintenance(dueAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_maintenance_financialExpenseId ON vehicle_maintenance(financialExpenseId)")
            }
        }

        internal val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN reminderSound TEXT NOT NULL DEFAULT 'notification'")
                db.execSQL("ALTER TABLE tasks ADD COLUMN reminderVibration TEXT NOT NULL DEFAULT 'default'")
            }
        }

        internal val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE life_entries ADD COLUMN reminderSound TEXT NOT NULL DEFAULT 'notification'")
                db.execSQL("ALTER TABLE life_entries ADD COLUMN reminderVibration TEXT NOT NULL DEFAULT 'default'")
            }
        }

        internal val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN customSoundUri TEXT")
            }
        }

        internal val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE life_entries ADD COLUMN customSoundUri TEXT")
            }
        }

        internal val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN customSoundFileName TEXT")
                db.execSQL("ALTER TABLE tasks ADD COLUMN customSoundMimeType TEXT")
                db.execSQL("ALTER TABLE tasks ADD COLUMN customSoundSizeBytes INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN customSoundSha256 TEXT")
                db.execSQL("ALTER TABLE life_entries ADD COLUMN customSoundFileName TEXT")
                db.execSQL("ALTER TABLE life_entries ADD COLUMN customSoundMimeType TEXT")
                db.execSQL("ALTER TABLE life_entries ADD COLUMN customSoundSizeBytes INTEGER")
                db.execSQL("ALTER TABLE life_entries ADD COLUMN customSoundSha256 TEXT")
            }
        }

        /** Validates Room's generated schema on an isolated copy, never on the live database. */
        internal fun validateBackupSchema(context: Context, backupFile: File) {
            val name = "hamrahyar-validation-${UUID.randomUUID()}.db"
            val validationFile = context.getDatabasePath(name)
            validationFile.parentFile?.mkdirs()
            backupFile.copyTo(validationFile, overwrite = true)

            val validationDatabase = Room.databaseBuilder(
                context.applicationContext,
                HamrahYarDatabase::class.java,
                name
            ).addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4,
                MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20
            ).build()

            try {
                // Opening invokes Room's generated entity/column/index validation.
                validationDatabase.openHelper.writableDatabase
            } finally {
                validationDatabase.close()
                context.deleteDatabase(name)
                File(validationFile.path + "-wal").delete()
                File(validationFile.path + "-shm").delete()
                File(validationFile.path + "-journal").delete()
            }
        }

        @Volatile private var INSTANCE: HamrahYarDatabase? = null

        fun clearInstance() { INSTANCE = null }

        fun getInstance(context: Context): HamrahYarDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HamrahYarDatabase::class.java,
                    "hamrahyar.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20)
                    .build().also { INSTANCE = it }
            }
    }
}
