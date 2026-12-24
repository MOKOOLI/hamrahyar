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

    @Test
    fun supportedAdvanceIntervalsProduceTheRequestedLeadTime() {
        val date = LocalDate.of(2027, 3, 15)
        listOf(5, 10, 15, 30, 60).forEach { minutes ->
            val events = MarketAlertPlanner.eventsFor(
                MarketId.NYSE, date,
                MarketAlertPreferences(preOpenMinutes = minutes, preCloseMinutes = minutes)
            )
            assertEquals(2, events.size)
            events.forEach { event ->
                val leadSeconds = java.time.Duration.between(event.triggerAt, event.sessionAt).seconds
                assertEquals(minutes * 60L, leadSeconds)
            }
        }
    }

    @Test
    fun upcomingUsesEachExchangesLocalDateInsteadOfDeviceDate() {
        val from = java.time.Instant.parse("2027-03-15T17:00:00Z")
        val events = MarketAlertPlanner.upcoming(
            from = from,
            days = 1,
            preferencesByMarket = mapOf(
                MarketId.NYSE to MarketAlertPreferences(
                    preOpenMinutes = null, preCloseMinutes = 10
                )
            ),
            deviceZone = ZoneId.of("Asia/Tokyo")
        )
        assertEquals(1, events.size)
        assertEquals(
            "15:50",
            events.single().triggerAt.atZone(ZoneId.of("America/New_York")).toLocalTime().toString()
        )
    }

    @Test
    fun upcomingSuppressesManuallyEnteredMarketHoliday() {
        val holiday = LocalDate.of(2027, 3, 15)
        val events = MarketAlertPlanner.upcoming(
            from = java.time.Instant.parse("2027-03-15T00:00:00Z"),
            days = 1,
            preferencesByMarket = mapOf(MarketId.NYSE to MarketAlertPreferences()),
            holidaysByMarket = mapOf(MarketId.NYSE to setOf(holiday)),
            deviceZone = ZoneId.of("America/New_York")
        )
        assertTrue(events.isEmpty())
    }
}
