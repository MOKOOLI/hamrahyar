package ir.hamrahyar.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "vehicles", indices = [Index(value = ["isArchived", "updatedAtMillis"])])
data class VehicleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val make: String = "",
    val model: String = "",
    val modelYear: Int? = null,
    val plateNumber: String = "",
    val currentOdometerKm: Long = 0L,
    val isArchived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "vehicle_odometer_entries", foreignKeys = [ForeignKey(entity = VehicleEntity::class, parentColumns = ["id"], childColumns = ["vehicleId"], onDelete = ForeignKey.CASCADE)], indices = [Index(value = ["vehicleId", "recordedAtMillis"])])
data class VehicleOdometerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val odometerKm: Long,
    val recordedAtMillis: Long = System.currentTimeMillis(),
    val note: String = ""
)

@Entity(tableName = "vehicle_maintenance", foreignKeys = [
    ForeignKey(entity = VehicleEntity::class, parentColumns = ["id"], childColumns = ["vehicleId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(entity = ExpenseEntity::class, parentColumns = ["id"], childColumns = ["financialExpenseId"], onDelete = ForeignKey.SET_NULL)
], indices = [Index(value = ["vehicleId", "performedAtMillis"]), Index(value = ["dueAtMillis"]), Index(value = ["financialExpenseId"])])
data class VehicleMaintenanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val title: String,
    val category: String = "سرویس",
    val performedAtMillis: Long = System.currentTimeMillis(),
    val odometerKm: Long? = null,
    val amountToman: Long? = null,
    val notes: String = "",
    val dueAtMillis: Long? = null,
    val dueOdometerKm: Long? = null,
    val financialExpenseId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)
