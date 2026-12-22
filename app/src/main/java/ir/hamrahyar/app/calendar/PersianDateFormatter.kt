package ir.hamrahyar.app.calendar

import android.icu.text.SimpleDateFormat
import android.icu.util.ULocale
import android.icu.util.TimeZone
import java.util.Date
import java.util.Locale

/**
 * Formats timestamps using Android ICU's Persian calendar data.
 * Requires minSdk 26, which is the app's configured minimum.
 */
object PersianDateFormatter {
    fun format(timestampMillis: Long, pattern: String = "yyyy/MM/dd"): String {
        val formatter = SimpleDateFormat(pattern, ULocale("fa_IR@calendar=persian"))
        formatter.timeZone = TimeZone.getDefault()
        return formatter.format(Date(timestampMillis))
    }
}
