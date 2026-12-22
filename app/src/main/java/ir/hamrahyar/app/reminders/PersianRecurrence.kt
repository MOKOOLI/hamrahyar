package ir.hamrahyar.app.reminders

import android.icu.util.Calendar
import android.icu.util.TimeZone
import android.icu.util.ULocale

/** Calendar-based recurrence rules using the Persian calendar and the device's local time zone. */
enum class PersianRepeatRule(val key: String) {
    DAILY("daily"),
    WEEKLY("weekly"),
    MONTHLY("monthly"),
    YEARLY("yearly");

    companion object {
        fun fromIntervalDays(days: Int): PersianRepeatRule = when (days) {
            1 -> DAILY
            7 -> WEEKLY
            30 -> MONTHLY
            365 -> YEARLY
            else -> throw IllegalArgumentException("بازه تکرار پشتیبانی نمی‌شود: $days")
        }

        fun fromKey(key: String?): PersianRepeatRule? =
            entries.firstOrNull { it.key == key }
    }
}

object PersianRecurrence {
    private fun calendar(timestampMillis: Long, timeZone: TimeZone): Calendar =
        Calendar.getInstance(timeZone, ULocale("fa_IR@calendar=persian")).apply {
            timeInMillis = timestampMillis
        }

    /** Returns the next local-calendar occurrence, preserving wall-clock time and clamping month ends. */
    fun nextOccurrence(
        referenceMillis: Long,
        rule: PersianRepeatRule,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val value = calendar(referenceMillis, timeZone)
        val originalDay = value.get(Calendar.DAY_OF_MONTH)
        val originalMonth = value.get(Calendar.MONTH)

        when (rule) {
            PersianRepeatRule.DAILY -> value.add(Calendar.DAY_OF_MONTH, 1)
            PersianRepeatRule.WEEKLY -> value.add(Calendar.DAY_OF_MONTH, 7)
            PersianRepeatRule.MONTHLY -> {
                value.set(Calendar.DAY_OF_MONTH, 1)
                value.add(Calendar.MONTH, 1)
                value.set(Calendar.DAY_OF_MONTH, minOf(originalDay, value.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            PersianRepeatRule.YEARLY -> {
                value.set(Calendar.DAY_OF_MONTH, 1)
                value.add(Calendar.YEAR, 1)
                value.set(Calendar.MONTH, originalMonth)
                value.set(Calendar.DAY_OF_MONTH, 1)
                value.set(Calendar.DAY_OF_MONTH, minOf(originalDay, value.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
        }
        return value.timeInMillis
    }

    /** Skips missed occurrences and returns the first one strictly after [afterMillis]. */
    fun nextOccurrenceAfter(
        referenceMillis: Long,
        rule: PersianRepeatRule,
        afterMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        var next = nextOccurrence(referenceMillis, rule, timeZone)
        while (next <= afterMillis) {
            next = nextOccurrence(next, rule, timeZone)
        }
        return next
    }
}
