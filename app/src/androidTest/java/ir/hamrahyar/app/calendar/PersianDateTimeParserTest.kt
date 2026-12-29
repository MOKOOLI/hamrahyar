package ir.hamrahyar.app.calendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PersianDateTimeParserTest {
    @Test
    fun parsesAndFormatsPersianDateTimeWithoutCalendarDrift() {
        val input = "1405/01/15 09:30"
        val timestamp = PersianDateTimeParser.parse(input)

        assertNotNull(timestamp)
        assertEquals(input, PersianDateTimeParser.format(timestamp!!))
    }

    @Test
    fun rejectsOutOfRangePersianMonthAndDay() {
        assertNull(PersianDateTimeParser.parse("1405/13/01 09:30"))
        assertNull(PersianDateTimeParser.parse("1405/01/32 09:30"))
    }

    @Test
    fun rejectsMalformedOrTrailingInput() {
        assertNull(PersianDateTimeParser.parse("1405/1/15 09:30"))
        assertNull(PersianDateTimeParser.parse("1405/01/15 09:30 extra"))
    }
}
