package ir.hamrahyar.app.documents

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

class DocumentReminderTimeTest {
    @Test
    fun subtractsCalendarDaysAndPreservesLocalClockAcrossDaylightSaving() {
        val zone = TimeZone.getTimeZone("America/Los_Angeles")
        val expiration = GregorianCalendar(zone).apply {
            set(2026, Calendar.MARCH, 10, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val reminder = DocumentReminderTime.calculate(expiration, 2, zone)
        val local = GregorianCalendar(zone).apply { timeInMillis = reminder }

        assertEquals(2026, local.get(Calendar.YEAR))
        assertEquals(Calendar.MARCH, local.get(Calendar.MONTH))
        assertEquals(8, local.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, local.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, local.get(Calendar.MINUTE))
    }

    @Test
    fun zeroDaysBeforeUsesExpirationTimestamp() {
        val expiration = 1_900_000_000_000L
        assertEquals(expiration, DocumentReminderTime.calculate(expiration, 0, TimeZone.getTimeZone("UTC")))
    }
}
