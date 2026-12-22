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

        fun fromKey(key: String?): PersianRepeatRule? = entries.firstOrNull { it.key == key }
    }
}

object PersianRecurrence {
    private fun calendar(timestampMillis: Long, timeZone: TimeZone): Calendar =
        Calendar.getInstance(timeZone, ULocale("fa_IR@calendar=persian")).apply {
            timeInMillis = timestampMillis
        }

    /** Returns the next occurrence while retaining the original Persian month/day anchor. */
    fun nextOccurrence(
        referenceMillis: Long,
        rule: PersianRepeatRule,
        timeZone: TimeZone = TimeZone.getDefault(),
        anchorDay: Int? = null,
        anchorMonth: Int? = null
    ): Long {
        val value = calendar(referenceMillis, timeZone)
        val day = anchorDay ?: value.get(Calendar.DAY_OF_MONTH)
        val month = anchorMonth ?: value.get(Calendar.MONTH)

        when (rule) {
            PersianRepeatRule.DAILY -> value.add(Calendar.DAY_OF_MONTH, 1)
            PersianRepeatRule.WEEKLY -> value.add(Calendar.DAY_OF_MONTH, 7)
            PersianRepeatRule.MONTHLY -> {
                value.set(Calendar.DAY_OF_MONTH, 1)
                value.add(Calendar.MONTH, 1)
                value.set(Calendar.DAY_OF_MONTH, minOf(day, value.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            PersianRepeatRule.YEARLY -> {
                value.set(Calendar.DAY_OF_MONTH, 1)
                value.add(Calendar.YEAR, 1)
                value.set(Calendar.MONTH, month)
                value.set(Calendar.DAY_OF_MONTH, 1)
                value.set(Calendar.DAY_OF_MONTH, minOf(day, value.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
        }
        return value.timeInMillis
    }

    /** Skips missed occurrences without losing the original anchor date. */
    fun nextOccurrenceAfter(
        referenceMillis: Long,
        rule: PersianRepeatRule,
        afterMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        anchorDay: Int? = null,
        anchorMonth: Int? = null
    ): Long {
        var next = nextOccurrence(referenceMillis, rule, timeZone, anchorDay, anchorMonth)
        while (next <= afterMillis) {
            next = nextOccurrence(next, rule, timeZone, anchorDay, anchorMonth)
        }
        return next
    }

    fun persianDateParts(timestampMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Pair<Int, Int> {
        val value = calendar(timestampMillis, timeZone)
        return value.get(Calendar.DAY_OF_MONTH) to value.get(Calendar.MONTH)
    }
}
