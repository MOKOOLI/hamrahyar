package ir.hamrahyar.app.markets

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketScheduleTest {
    @Test
    fun tehranScheduleChangesOnEffectiveDateWithoutChangingEarlierDates() {
        val before = MarketSchedule.sessionsFor(MarketId.TEHRAN, LocalDate.of(2026, 12, 28))
        val after = MarketSchedule.sessionsFor(MarketId.TEHRAN, LocalDate.of(2026, 12, 29))

        assertEquals(LocalTime.of(12, 30), before.first().end)
        assertEquals(LocalTime.of(12, 45), before.last().start)
        assertEquals(LocalTime.of(13, 0), after.first().end)
        assertEquals(LocalTime.of(13, 15), after.last().start)
        assertEquals(LocalTime.of(13, 30), after.last().end)
    }

    @Test
    fun iranianAndInternationalWeekendRulesAreDifferent() {
        assertTrue(MarketSchedule.sessionsFor(MarketId.TEHRAN, LocalDate.of(2026, 12, 26)).isNotEmpty())
        assertTrue(MarketSchedule.sessionsFor(MarketId.TEHRAN, LocalDate.of(2026, 12, 24)).isEmpty())
        assertTrue(MarketSchedule.sessionsFor(MarketId.NYSE, LocalDate.of(2026, 12, 26)).isEmpty())
        assertTrue(MarketSchedule.sessionsFor(MarketId.NYSE, LocalDate.of(2026, 12, 28)).isNotEmpty())
    }

    @Test
    fun tokyoLunchBreakIsRepresentedAsTwoSessions() {
        val sessions = MarketSchedule.sessionsFor(MarketId.TOKYO, LocalDate.of(2026, 12, 25))
        assertEquals(2, sessions.size)
        assertEquals(LocalTime.of(11, 30), sessions[0].end)
        assertEquals(LocalTime.of(12, 30), sessions[1].start)
    }

    @Test
    fun holidayOverrideClosesMarketWithoutInventingHolidayCalendar() {
        val holiday = LocalDate.of(2026, 12, 28)
        assertTrue(MarketSchedule.sessionsFor(MarketId.NYSE, holiday).isNotEmpty())
        assertTrue(MarketSchedule.sessionsFor(MarketId.NYSE, holiday, setOf(holiday)).isEmpty())
    }

    @Test
    fun daylightSavingIsAppliedByExchangeTimeZone() {
        val beforeDst = MarketSchedule.sessionsFor(MarketId.NYSE, LocalDate.of(2027, 3, 12)).first()
        val afterDst = MarketSchedule.sessionsFor(MarketId.NYSE, LocalDate.of(2027, 3, 15)).first()
        val tehran = ZoneId.of("Asia/Tehran")

        assertEquals(LocalTime.of(18, 0), beforeDst.startsAt(LocalDate.of(2027, 3, 12)).withZoneSameInstant(tehran).toLocalTime())
        assertEquals(LocalTime.of(17, 0), afterDst.startsAt(LocalDate.of(2027, 3, 15)).withZoneSameInstant(tehran).toLocalTime())
    }
}
