package ir.hamrahyar.app.data

import android.content.Context
import androidx.room.Room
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
}
