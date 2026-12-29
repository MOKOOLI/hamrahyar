package ir.hamrahyar.app.vehicles

/**
 * Pure mileage-threshold evaluation for a vehicle maintenance record.
 * This is an in-app status only; it does not schedule an OS notification.
 */
data class VehicleMaintenanceDueStatus(
    val isDue: Boolean,
    val remainingKm: Long?
)

object VehicleMaintenanceStatus {
    fun evaluate(currentOdometerKm: Long, dueOdometerKm: Long?): VehicleMaintenanceDueStatus {
        require(currentOdometerKm >= 0L) { "کارکرد فعلی نمی‌تواند منفی باشد." }
        if (dueOdometerKm == null) return VehicleMaintenanceDueStatus(isDue = false, remainingKm = null)
        require(dueOdometerKm >= 0L) { "کیلومتر موعد نمی‌تواند منفی باشد." }
        return if (currentOdometerKm >= dueOdometerKm) {
            VehicleMaintenanceDueStatus(isDue = true, remainingKm = 0L)
        } else {
            VehicleMaintenanceDueStatus(isDue = false, remainingKm = dueOdometerKm - currentOdometerKm)
        }
    }
}
