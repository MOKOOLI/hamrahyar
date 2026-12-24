package ir.hamrahyar.app.markets

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class MarketAlertKind(val label: String) {
    PRE_OPEN("پیش از شروع"),
    SESSION_OPEN("شروع جلسه"),
    PRE_CLOSE("پیش از پایان"),
    SESSION_CLOSE("پایان جلسه")
}

/**
 * Per-market alert preferences. Null disables the corresponding advance alert.
 * Advance windows are intentionally bounded to avoid accidental all-day scheduling.
 */
data class MarketAlertPreferences(
    val preOpenMinutes: Int? = 15,
    val preCloseMinutes: Int? = 15,
    val notifySessionOpen: Boolean = false,
    val notifySessionClose: Boolean = false
) {
    init {
        require(preOpenMinutes == null || preOpenMinutes in 1..180)
        require(preCloseMinutes == null || preCloseMinutes in 1..180)
    }
}

data class MarketAlertEvent(
    val market: MarketId,
    val phase: MarketPhase,
    val kind: MarketAlertKind,
    val triggerAt: Instant,
    val sessionAt: Instant
) {
    val stableKey: String
        get() = listOf(market.name, phase.name, kind.name, sessionAt.toEpochMilli()).joinToString("-")
}

/** Pure, timezone-aware alert planning; caller decides which future events to schedule. */
object MarketAlertPlanner {
    fun eventsFor(
        market: MarketId,
        date: LocalDate,
        preferences: MarketAlertPreferences,
        holidays: Set<LocalDate> = emptySet()
    ): List<MarketAlertEvent> {
        return MarketSchedule.sessionsFor(market, date, holidays).flatMap { session ->
            val start = session.startInstant(date)
            val end = session.endInstant(date)
            buildList {
                preferences.preOpenMinutes?.let { minutes ->
                    add(MarketAlertEvent(market, session.phase, MarketAlertKind.PRE_OPEN,
                        start.minusSeconds(minutes * 60L), start))
                }
                if (preferences.notifySessionOpen) {
                    add(MarketAlertEvent(market, session.phase, MarketAlertKind.SESSION_OPEN, start, start))
                }
                preferences.preCloseMinutes?.let { minutes ->
                    add(MarketAlertEvent(market, session.phase, MarketAlertKind.PRE_CLOSE,
                        end.minusSeconds(minutes * 60L), end))
                }
                if (preferences.notifySessionClose) {
                    add(MarketAlertEvent(market, session.phase, MarketAlertKind.SESSION_CLOSE, end, end))
                }
            }
        }.sortedBy { it.triggerAt }
    }

    fun upcoming(
        from: Instant,
        days: Int,
        preferencesByMarket: Map<MarketId, MarketAlertPreferences>,
        holidaysByMarket: Map<MarketId, Set<LocalDate>> = emptyMap(),
        deviceZone: ZoneId = ZoneId.systemDefault()
    ): List<MarketAlertEvent> {
        require(days in 1..31)
        val until = from.plusSeconds(days * 24L * 60L * 60L)
        return preferencesByMarket.flatMap { (market, preferences) ->
            // Each exchange has its own local calendar date; the device date can differ
            // by a full day and must not cause a market's current session to be skipped.
            val firstMarketDate = from.atZone(market.zoneId).toLocalDate()
            (0 until days).flatMap { offset ->
                val date = firstMarketDate.plusDays(offset.toLong())
                eventsFor(market, date, preferences, holidaysByMarket[market].orEmpty())
            }
        }.filter { it.triggerAt.isAfter(from) && !it.triggerAt.isAfter(until) }
            .distinctBy { it.stableKey }
            .sortedBy { it.triggerAt }
    }
}
