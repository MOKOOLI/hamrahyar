package ir.hamrahyar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles WHERE isArchived = 0 ORDER BY updatedAtMillis DESC, id DESC")
    fun observeActiveVehicles(): Flow<List<VehicleEntity>>
    @Query("SELECT * FROM vehicles WHERE id = :vehicleId LIMIT 1")
    suspend fun getVehicle(vehicleId: Long): VehicleEntity?
    @Insert
    suspend fun insertVehicle(vehicle: VehicleEntity): Long
    @Update
    suspend fun updateVehicle(vehicle: VehicleEntity)
    @Query("SELECT * FROM vehicle_odometer_entries WHERE vehicleId = :vehicleId ORDER BY recordedAtMillis DESC, id DESC")
    fun observeOdometerHistory(vehicleId: Long): Flow<List<VehicleOdometerEntryEntity>>
    @Insert
    suspend fun insertOdometerEntry(entry: VehicleOdometerEntryEntity): Long
    @Query("SELECT * FROM vehicle_maintenance WHERE vehicleId = :vehicleId ORDER BY performedAtMillis DESC, id DESC")
    fun observeMaintenance(vehicleId: Long): Flow<List<VehicleMaintenanceEntity>>
    @Query("SELECT * FROM vehicle_maintenance WHERE id = :maintenanceId LIMIT 1")
    suspend fun getMaintenance(maintenanceId: Long): VehicleMaintenanceEntity?
    @Insert
    suspend fun insertMaintenance(maintenance: VehicleMaintenanceEntity): Long
    @Update
    suspend fun updateMaintenance(maintenance: VehicleMaintenanceEntity)
    @Query("SELECT * FROM vehicle_maintenance WHERE dueAtMillis IS NOT NULL AND dueAtMillis <= :untilMillis ORDER BY dueAtMillis ASC")
    fun observeMaintenanceDueByDate(untilMillis: Long): Flow<List<VehicleMaintenanceEntity>>
    @Query("SELECT * FROM vehicle_maintenance WHERE dueOdometerKm IS NOT NULL ORDER BY dueOdometerKm ASC")
    fun observeMileageBasedMaintenance(): Flow<List<VehicleMaintenanceEntity>>
}
