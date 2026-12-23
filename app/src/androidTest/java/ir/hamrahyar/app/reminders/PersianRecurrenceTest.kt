package ir.hamrahyar.app.reminders

import android.icu.util.Calendar
import android.icu.util.TimeZone
import android.icu.util.ULocale
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PersianRecurrenceTest {
    private val utc = TimeZone.getTimeZone("UTC")

    private fun persian(year: Int, month: Int, day: Int, hour: Int = 9, minute: Int = 30): Long {
        return Calendar.getInstance(utc, ULocale("fa_IR@calendar=persian")).apply {
            clear()
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun fields(timestamp: Long): Calendar =
        Calendar.getInstance(utc, ULocale("fa_IR@calendar=persian")).apply {
            timeInMillis = timestamp
        }

    @Test
    fun monthlyFromEsfandThirtyClampsToFarvardinThirty() {
        val next = fields(PersianRecurrence.nextOccurrence(
            persian(1403, 11, 30), PersianRepeatRule.MONTHLY, utc
        ))
        assertEquals(1404, next.get(Calendar.YEAR))
        assertEquals(0, next.get(Calendar.MONTH))
        assertEquals(30, next.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, next.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, next.get(Calendar.MINUTE))
    }

    @Test
    fun monthlyFromDayThirtyOneClampsToThirtyDayMonth() {
        val next = fields(PersianRecurrence.nextOccurrence(
            persian(1404, 5, 31), PersianRepeatRule.MONTHLY, utc
        ))
        assertEquals(1404, next.get(Calendar.YEAR))
        assertEquals(6, next.get(Calendar.MONTH))
        assertEquals(30, next.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun monthlyOriginalDayIsRestoredAfterAThirtyDayMonth() {
        val first = persian(1404, 5, 31)
        val clamped = PersianRecurrence.nextOccurrence(
            first, PersianRepeatRule.MONTHLY, utc, anchorDay = 31, anchorMonth = 5
        )
        assertEquals(30, fields(clamped).get(Calendar.DAY_OF_MONTH))

        var following = clamped
        repeat(6) {
            following = PersianRecurrence.nextOccurrence(
                following, PersianRepeatRule.MONTHLY, utc, anchorDay = 31, anchorMonth = 5
            )
        }
        assertEquals(1405, fields(following).get(Calendar.YEAR))
        assertEquals(0, fields(following).get(Calendar.MONTH))
        assertEquals(31, fields(following).get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun yearlyFromLeapEsfandThirtyClampsToEsfandTwentyNine() {
        val next = fields(PersianRecurrence.nextOccurrence(
            persian(1403, 11, 30), PersianRepeatRule.YEARLY, utc
        ))
        assertEquals(1404, next.get(Calendar.YEAR))
        assertEquals(11, next.get(Calendar.MONTH))
        assertEquals(29, next.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun yearlyOriginalEsfandThirtyIsRestoredInTheNextLeapYear() {
        val anchorDay = 30
        val anchorMonth = 11
        var occurrence = persian(1403, anchorMonth, anchorDay)
        var restoredInLeapYear = false

        for (yearOffset in 1..8) {
            occurrence = PersianRecurrence.nextOccurrence(
                occurrence,
                PersianRepeatRule.YEARLY,
                utc,
                anchorDay = anchorDay,
                anchorMonth = anchorMonth
            )
            val current = fields(occurrence)
            assertEquals(11, current.get(Calendar.MONTH))
            assertTrue(current.get(Calendar.DAY_OF_MONTH) in 29..30)

            if (current.get(Calendar.YEAR) > 1404 &&
                current.getActualMaximum(Calendar.DAY_OF_MONTH) == 30
            ) {
                assertEquals(anchorDay, current.get(Calendar.DAY_OF_MONTH))
                restoredInLeapYear = true
                break
            }
        }

        assertTrue("روز ۳۰ اسفند باید در سال کبیسه بعدی بازیابی شود", restoredInLeapYear)
    }

    @Test
    fun missedOccurrencesAreSkippedWithoutSchedulingDuplicateNow() {
        val first = persian(1404, 0, 30)
        val after = persian(1404, 2, 15)
        val next = PersianRecurrence.nextOccurrenceAfter(
            first, PersianRepeatRule.MONTHLY, after, utc
        )
        assertTrue(next > after)
        val fields = fields(next)
        assertEquals(1404, fields.get(Calendar.YEAR))
        assertEquals(2, fields.get(Calendar.MONTH))
        assertEquals(30, fields.get(Calendar.DAY_OF_MONTH))
    }
}
