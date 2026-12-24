package ir.hamrahyar.app.markets

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketAlertPlannerTest {
    @Test
    fun advanceAlertsAreCalculatedInExchangeLocalTime() {
        val date = LocalDate.of(2027, 3, 15)
        val events = MarketAlertPlanner.eventsFor(
            MarketId.NYSE, date,
            MarketAlertPreferences(preOpenMinutes = 15, preCloseMinutes = 10)
        )
        assertEquals(2, events.size)
        val newYork = ZoneId.of("America/New_York")
        assertEquals("09:15", events[0].triggerAt.atZone(newYork).toLocalTime().toString())
        assertEquals("15:50", events[1].triggerAt.atZone(newYork).toLocalTime().toString())
    }

    @Test
    fun tokyoSplitSessionProducesIndependentOpeningAndClosingAlerts() {
        val events = MarketAlertPlanner.eventsFor(
            MarketId.TOKYO, LocalDate.of(2026, 12, 25),
            MarketAlertPreferences(preOpenMinutes = 10, preCloseMinutes = null,
                notifySessionOpen = true, notifySessionClose = true)
        )
        assertEquals(6, events.size)
        assertEquals(2, events.count { it.kind == MarketAlertKind.PRE_OPEN })
        assertEquals(2, events.count { it.kind == MarketAlertKind.SESSION_OPEN })
        assertEquals(2, events.count { it.kind == MarketAlertKind.SESSION_CLOSE })
    }

    @Test
    fun disabledAdvanceAndSessionAlertsProduceNoEvents() {
        val events = MarketAlertPlanner.eventsFor(
            MarketId.LONDON, LocalDate.of(2026, 12, 24),
            MarketAlertPreferences(preOpenMinutes = null, preCloseMinutes = null)
        )
        assertTrue(events.isEmpty())
    }

    @Test
    fun holidayOverrideSuppressesAllAlerts() {
        val holiday = LocalDate.of(2026, 12, 28)
        val events = MarketAlertPlanner.eventsFor(
            MarketId.NYSE, holiday, MarketAlertPreferences(),
            holidays = setOf(holiday)
        )
        assertTrue(events.isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun advanceWindowCannotExceedThreeHours() {
        MarketAlertPreferences(preOpenMinutes = 181)
    }
}
