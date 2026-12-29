package ir.hamrahyar.app.calendar

import android.icu.util.Calendar
import android.icu.util.TimeZone
import android.icu.util.ULocale
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class PersianCalendarTest {
    @Test
    fun knownNowruzDateConvertsToPersianNewYear() {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), ULocale("fa_IR@calendar=persian"))
        calendar.timeInMillis = Instant.parse("2025-03-21T00:00:00Z").toEpochMilli()

        assertEquals(1404, calendar.get(Calendar.YEAR))
        assertEquals(0, calendar.get(Calendar.MONTH))
        assertEquals(1, calendar.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun leapYearEsfandHasThirtyDays() {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), ULocale("fa_IR@calendar=persian"))
        calendar.set(Calendar.YEAR, 1403)
        calendar.set(Calendar.MONTH, 11)
        calendar.set(Calendar.DAY_OF_MONTH, 1)

        assertEquals(30, calendar.getActualMaximum(Calendar.DAY_OF_MONTH))
    }
}
