package ir.hamrahyar.app.documents

import java.util.Calendar
import java.util.TimeZone

/** Calculates a local-calendar reminder time without assuming every day is 24 hours. */
internal object DocumentReminderTime {
    fun calculate(expirationAtMillis: Long, daysBefore: Int, timeZone: TimeZone = TimeZone.getDefault()): Long {
        require(daysBefore in 0..365) { "daysBefore must be between 0 and 365" }
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = expirationAtMillis
            add(Calendar.DAY_OF_MONTH, -daysBefore)
        }.timeInMillis
    }
}
