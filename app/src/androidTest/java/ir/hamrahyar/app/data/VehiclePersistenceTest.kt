package ir.hamrahyar.app.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class VehiclePersistenceTest {
    @Test
    fun odometerHistoryIsMonotonicAndUpdatesVehicleSnapshotAtomically() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "vehicle-odometer-" + UUID.randomUUID() + ".db"
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            val vehicleId = database.vehicleDao().insertVehicle(VehicleEntity(displayName = "خودروی اصلی", currentOdometerKm = 42_000L))
            assertFalse(database.addVehicleOdometerReading(vehicleId, 41_999L))
            assertTrue(database.addVehicleOdometerReading(vehicleId, 42_350L, 1234L, "ثبت سرویس"))
            assertEquals(42_350L, database.vehicleDao().getVehicle(vehicleId)?.currentOdometerKm)
            assertEquals(1, database.vehicleDao().observeOdometerHistory(vehicleId).first().size)
            assertFalse(database.addVehicleOdometerReading(vehicleId, -1L))
            assertFalse(database.addVehicleOdometerReading(vehicleId, 42_300L))
        } finally { database.close(); context.deleteDatabase(name) }
    }

    @Test
    fun createVehiclePersistsInitialOdometerInSameTransaction() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "vehicle-create-" + UUID.randomUUID() + ".db"
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            val vehicleId = database.createVehicle(
                VehicleEntity(displayName = "خودروی جدید", currentOdometerKm = 12_345L, createdAtMillis = 777L)
            )
            val vehicle = database.vehicleDao().getVehicle(vehicleId)
            val history = database.vehicleDao().observeOdometerHistory(vehicleId).first()
            assertEquals(12_345L, vehicle?.currentOdometerKm)
            assertEquals(1, history.size)
            assertEquals(12_345L, history.single().odometerKm)
            assertEquals(777L, history.single().recordedAtMillis)
            assertEquals("کارکرد اولیه", history.single().note)
        } finally { database.close(); context.deleteDatabase(name) }
    }

    @Test
    fun maintenanceExpenseIsLinkedAndCannotBePostedTwice() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "vehicle-finance-" + UUID.randomUUID() + ".db"
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            val vehicleId = database.vehicleDao().insertVehicle(VehicleEntity(displayName = "خودرو"))
            val maintenanceId = database.vehicleDao().insertMaintenance(VehicleMaintenanceEntity(vehicleId = vehicleId, title = "تعویض روغن", amountToman = 1_250_000L, performedAtMillis = 5678L))
            assertTrue(database.recordVehicleMaintenanceExpense(maintenanceId))
            assertFalse(database.recordVehicleMaintenanceExpense(maintenanceId))
            val maintenance = database.vehicleDao().getMaintenance(maintenanceId)
            assertTrue(maintenance?.financialExpenseId != null)
            val expenses = database.expenseDao().observeAll().first()
            assertEquals(1, expenses.size)
            assertEquals(1_250_000L, expenses.single().amountToman)
            assertEquals("خودرو", expenses.single().category)
            assertEquals(5678L, expenses.single().spentAtMillis)
        } finally { database.close(); context.deleteDatabase(name) }
    }

    @Test
    fun invalidMaintenanceAmountCannotCreateExpense() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "vehicle-invalid-expense-" + UUID.randomUUID() + ".db"
        val database = Room.databaseBuilder(context, HamrahYarDatabase::class.java, name).build()
        try {
            val vehicleId = database.vehicleDao().insertVehicle(VehicleEntity(displayName = "خودرو"))
            val maintenanceId = database.vehicleDao().insertMaintenance(VehicleMaintenanceEntity(vehicleId = vehicleId, title = "بازدید", amountToman = 0L))
            assertFalse(database.recordVehicleMaintenanceExpense(maintenanceId))
            assertEquals(0, database.expenseDao().observeAll().first().size)
        } finally { database.close(); context.deleteDatabase(name) }
    }

    @Test
    fun migration14To15PreservesExpensesAndCreatesVehicleRelations() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "vehicle-migration-" + UUID.randomUUID() + ".db"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(14) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("""CREATE TABLE expenses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, amountToman INTEGER NOT NULL, category TEXT NOT NULL, spentAtMillis INTEGER NOT NULL, transactionType TEXT NOT NULL DEFAULT 'هزینه')""")
                        db.execSQL("INSERT INTO expenses (id, title, amountToman, category, spentAtMillis, transactionType) VALUES (7, 'هزینه قبلی', 9000, 'عمومی', 1000, 'هزینه')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build()
        )
        try {
            val db = helper.writableDatabase
            HamrahYarDatabase.MIGRATION_14_15.migrate(db)
            db.query("SELECT id, amountToman FROM expenses WHERE id = 7").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(9000L, cursor.getLong(1))
            }
            db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name IN ('vehicles', 'vehicle_odometer_entries', 'vehicle_maintenance')").use { cursor ->
                var count = 0
                while (cursor.moveToNext()) count++
                assertEquals(3, count)
            }
            db.query("PRAGMA foreign_key_list(vehicle_maintenance)").use { cursor ->
                val relations = mutableMapOf<String, String>()
                while (cursor.moveToNext()) relations[cursor.getString(2)] = cursor.getString(6)
                assertEquals("CASCADE", relations["vehicles"])
                assertEquals("SET NULL", relations["expenses"])
            }
            db.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'index_vehicle_maintenance_dueAtMillis'").use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }

}
