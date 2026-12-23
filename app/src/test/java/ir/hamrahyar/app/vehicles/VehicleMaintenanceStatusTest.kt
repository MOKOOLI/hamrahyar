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
    fun handlesZeroAndMaximumLongMileageWithoutOverflow() {
        assertEquals(
            VehicleMaintenanceDueStatus(isDue = false, remainingKm = Long.MAX_VALUE),
            VehicleMaintenanceStatus.evaluate(0L, Long.MAX_VALUE)
        )
        assertEquals(
            VehicleMaintenanceDueStatus(isDue = false, remainingKm = 1L),
            VehicleMaintenanceStatus.evaluate(Long.MAX_VALUE - 1L, Long.MAX_VALUE)
        )
        assertEquals(
            VehicleMaintenanceDueStatus(isDue = true, remainingKm = 0L),
            VehicleMaintenanceStatus.evaluate(Long.MAX_VALUE, Long.MAX_VALUE)
        )
    }

    @Test
    fun rejectsNegativeOdometerValues() {
        assertFalse(runCatching { VehicleMaintenanceStatus.evaluate(-1L, 100L) }.isSuccess)
        assertFalse(runCatching { VehicleMaintenanceStatus.evaluate(100L, -1L) }.isSuccess)
    }
}
