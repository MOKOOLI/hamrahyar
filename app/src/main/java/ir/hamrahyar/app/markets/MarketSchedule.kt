package ir.hamrahyar.app.markets

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class MarketId(val title: String, val zoneId: ZoneId) {
    TEHRAN("بورس تهران", ZoneId.of("Asia/Tehran")),
    NYSE("بورس نیویورک (NYSE)", ZoneId.of("America/New_York")),
    NASDAQ("نزدک (Nasdaq)", ZoneId.of("America/New_York")),
    TOKYO("بورس توکیو", ZoneId.of("Asia/Tokyo")),
    XETRA("بورس آلمان (Xetra)", ZoneId.of("Europe/Berlin")),
    LONDON("بورس لندن", ZoneId.of("Europe/London"))
}

enum class MarketPhase(val label: String) {
    CONTINUOUS("معاملات پیوسته"),
    CLOSING_AUCTION("حراج پایانی")
}

data class MarketSession(
    val market: MarketId,
    val phase: MarketPhase,
    val start: LocalTime,
    val end: LocalTime
) {
    fun startsAt(date: LocalDate): ZonedDateTime =
        date.atTime(start).atZone(market.zoneId)

    fun endsAt(date: LocalDate): ZonedDateTime =
        date.atTime(end).atZone(market.zoneId)

    fun startInstant(date: LocalDate): Instant = startsAt(date).toInstant()
    fun endInstant(date: LocalDate): Instant = endsAt(date).toInstant()
}

/**
 * Offline reference schedules only. Public holidays and exceptional sessions must be
 * supplied from a verified exchange calendar; they are deliberately not guessed here.
 */
object MarketSchedule {
    private val iranTradingDays = setOf(
        DayOfWeek.SATURDAY, DayOfWeek.SUNDAY, DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY
    )
    private val weekdayTradingDays = setOf(
        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
    )

    private val tehranScheduleChange = LocalDate.of(2026, 12, 29)

    val supportedMarkets: List<MarketId> = MarketId.entries.toList()

    fun sessionsFor(
        market: MarketId,
        date: LocalDate,
        holidays: Set<LocalDate> = emptySet()
    ): List<MarketSession> {
        if (date in holidays) return emptyList()
        val tradingDays = if (market == MarketId.TEHRAN) iranTradingDays else weekdayTradingDays
        if (date.dayOfWeek !in tradingDays) return emptyList()

        return when (market) {
            MarketId.TEHRAN -> tehranSessions(date)
            MarketId.NYSE, MarketId.NASDAQ -> listOf(
                session(market, MarketPhase.CONTINUOUS, "09:30", "16:00")
            )
            MarketId.TOKYO -> listOf(
                session(market, MarketPhase.CONTINUOUS, "09:00", "11:30"),
                session(market, MarketPhase.CONTINUOUS, "12:30", "15:30")
            )
            MarketId.XETRA -> listOf(
                session(market, MarketPhase.CONTINUOUS, "09:00", "17:30")
            )
            MarketId.LONDON -> listOf(
                session(market, MarketPhase.CONTINUOUS, "08:00", "16:30")
            )
        }
    }

    fun sessionsForAll(
        date: LocalDate,
        holidaysByMarket: Map<MarketId, Set<LocalDate>> = emptyMap()
    ): List<MarketSession> = supportedMarkets.flatMap { market ->
        sessionsFor(market, date, holidaysByMarket[market].orEmpty())
    }

    private fun tehranSessions(date: LocalDate): List<MarketSession> {
        val (continuousEnd, auctionStart, auctionEnd) =
            if (date >= tehranScheduleChange) Triple("13:00", "13:15", "13:30")
            else Triple("12:30", "12:45", "13:00")

        return listOf(
            session(MarketId.TEHRAN, MarketPhase.CONTINUOUS, "09:00", continuousEnd),
            session(MarketId.TEHRAN, MarketPhase.CLOSING_AUCTION, auctionStart, auctionEnd)
        )
    }

    private fun session(
        market: MarketId,
        phase: MarketPhase,
        start: String,
        end: String
    ) = MarketSession(market, phase, LocalTime.parse(start), LocalTime.parse(end))
}
