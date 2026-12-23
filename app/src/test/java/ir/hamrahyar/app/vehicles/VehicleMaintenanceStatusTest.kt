package ir.hamrahyar.app.vehicles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleMaintenanceStatusTest {
    @Test
    fun missingMileageThresholdHasNoRemainingDistance() {
        assertEquals(
            VehicleMaintenanceDueStatus(isDue = false, remainingKm = null),
            VehicleMaintenanceStatus.evaluate(currentOdometerKm = 12_000L, dueOdometerKm = null)
        )
    }

    @Test
    fun reportsRemainingDistanceBeforeThreshold() {
        assertEquals(
            VehicleMaintenanceDueStatus(isDue = false, remainingKm = 500L),
            VehicleMaintenanceStatus.evaluate(currentOdometerKm = 12_500L, dueOdometerKm = 13_000L)
        )
    }

    @Test
    fun thresholdIsDueAtExactMileage() {
        val status = VehicleMaintenanceStatus.evaluate(13_000L, 13_000L)
        assertTrue(status.isDue)
        assertEquals(0L, status.remainingKm)
    }

    @Test
    fun thresholdRemainsDueAfterMileageHasPassed() {
        val status = VehicleMaintenanceStatus.evaluate(13_250L, 13_000L)
        assertTrue(status.isDue)
        assertEquals(0L, status.remainingKm)
    }

    @Test
    fun rejectsNegativeOdometerValues() {
        assertFalse(runCatching { VehicleMaintenanceStatus.evaluate(-1L, 100L) }.isSuccess)
        assertFalse(runCatching { VehicleMaintenanceStatus.evaluate(100L, -1L) }.isSuccess)
    }
}
