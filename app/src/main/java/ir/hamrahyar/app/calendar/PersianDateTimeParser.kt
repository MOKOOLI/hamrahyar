package ir.hamrahyar.app.calendar

import android.icu.text.SimpleDateFormat
import android.icu.util.TimeZone
import android.icu.util.ULocale
import java.text.ParsePosition
import java.util.Date

/**
 * Parses a local Persian-calendar date and time without relying on a Gregorian picker.
 * Input format: yyyy/MM/dd HH:mm. The returned value is an absolute epoch timestamp
 * in the device's current time zone.
 */
object PersianDateTimeParser {
    private val locale = ULocale("en_US@calendar=persian")

    fun parse(value: String): Long? {
        val normalized = normalizeDigits(value.trim())
        if (!INPUT.matches(normalized)) return null
        val formatter = SimpleDateFormat(PATTERN, locale).apply {
            isLenient = false
            timeZone = TimeZone.getDefault()
        }
        val position = ParsePosition(0)
        val parsed = formatter.parse(normalized, position) ?: return null
        if (position.index != normalized.length) return null
        val timestamp = parsed.time
        return timestamp.takeIf { format(it) == normalized }
    }

    fun format(timestampMillis: Long): String {
        val formatter = SimpleDateFormat(PATTERN, locale).apply {
            isLenient = false
            timeZone = TimeZone.getDefault()
        }
        return formatter.format(Date(timestampMillis))
    }

    private fun normalizeDigits(value: String): String = value.map { ch ->
        when (ch) {
            in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
            in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
            else -> ch
        }
    }.joinToString("")

    private const val PATTERN = "yyyy/MM/dd HH:mm"
    private val INPUT = Regex("^\\d{4}/\\d{2}/\\d{2} \\d{2}:\\d{2}$")
}
