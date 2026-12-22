package ir.hamrahyar.app

import android.icu.util.Calendar
import android.icu.util.TimeZone
import android.icu.util.ULocale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val persianMonthNames = listOf(
    "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
    "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
)
private val persianWeekdayNames = listOf(
    "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه"
)

private fun persianCalendarAt(timestamp: Long): Calendar =
    Calendar.getInstance(TimeZone.getDefault(), ULocale("fa_IR@calendar=persian")).apply {
        timeInMillis = timestamp
    }

private fun Int.asPersianDigits(): String {
    val digits = charArrayOf('۰','۱','۲','۳','۴','۵','۶','۷','۸','۹')
    return toString().map { if (it in '0'..'9') digits[it - '0'] else it }.joinToString("")
}

/** A fully Persian-calendar date picker backed by Android ICU's Persian calendar. */
@Composable
fun PersianDatePickerDialog(
    initialMillis: Long?,
    minimumMillis: Long? = null,
    onDismiss: () -> Unit,
    onDateSelected: (Long) -> Unit
) {
    val seed = remember(initialMillis) {
        persianCalendarAt(initialMillis ?: System.currentTimeMillis())
    }
    var displayedYear by remember(seed) { mutableStateOf(seed.get(Calendar.YEAR)) }
    var displayedMonth by remember(seed) { mutableStateOf(seed.get(Calendar.MONTH)) }
    val monthCalendar = remember(displayedYear, displayedMonth) {
        persianCalendarAt(seed.timeInMillis).apply {
            // Normalize the day before changing month/year to avoid lenient-calendar rollover
            // (for example, navigating from a 31-day month into Esfand).
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.YEAR, displayedYear)
            set(Calendar.MONTH, displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val minimumCalendar = remember(minimumMillis) { minimumMillis?.let(::persianCalendarAt) }
    val minimumMonthIsLater = minimumCalendar?.let { minimum ->
        displayedYear < minimum.get(Calendar.YEAR) ||
            (displayedYear == minimum.get(Calendar.YEAR) && displayedMonth < minimum.get(Calendar.MONTH))
    } ?: false
    val sameAsMinimumMonth = minimumCalendar?.let { minimum ->
        displayedYear == minimum.get(Calendar.YEAR) && displayedMonth == minimum.get(Calendar.MONTH)
    } ?: false
    val minimumDay = minimumCalendar?.get(Calendar.DAY_OF_MONTH) ?: 1
    val dayCount = monthCalendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val offset = (monthCalendar.get(Calendar.DAY_OF_WEEK) -
        monthCalendar.firstDayOfWeek + 7) % 7
    val firstWeekdayIndex = monthCalendar.firstDayOfWeek - Calendar.SUNDAY
    val weekdayLabels = (0..6).map { index ->
        persianWeekdayNames[(firstWeekdayIndex + index).mod(7)]
    }
    val cells: List<Int?> = List(42) { index ->
        if (index < offset || index >= offset + dayCount) null else index - offset + 1
    }
    val selectedDay = if (
        seed.get(Calendar.YEAR) == displayedYear &&
        seed.get(Calendar.MONTH) == displayedMonth
    ) seed.get(Calendar.DAY_OF_MONTH) else -1

    fun moveMonth(delta: Int) {
        val next = monthCalendar.clone() as Calendar
        next.set(Calendar.DAY_OF_MONTH, 1)
        next.add(Calendar.MONTH, delta)
        displayedYear = next.get(Calendar.YEAR)
        displayedMonth = next.get(Calendar.MONTH)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("انتخاب تاریخ شمسی", style = MaterialTheme.typography.titleLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = { moveMonth(-1) }) { Text("ماه قبل") }
                    Text(
                        "${persianMonthNames[displayedMonth]} ${displayedYear.asPersianDigits()}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(onClick = { moveMonth(1) }) { Text("ماه بعد") }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdayLabels.forEach { label ->
                        Box(
                            modifier = Modifier.weight(1f).aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label.take(1), style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                cells.chunked(7).forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            Box(
                                modifier = Modifier.weight(1f).aspectRatio(1f).padding(1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (day != null) {
                                    val enabled = !minimumMonthIsLater && !(sameAsMinimumMonth && day < minimumDay)
                                    if (day == selectedDay) {
                                        Button(
                                            enabled = enabled,
                                            onClick = {
                                                val chosen = monthCalendar.clone() as Calendar
                                                chosen.set(Calendar.DAY_OF_MONTH, day)
                                                chosen.set(Calendar.HOUR_OF_DAY, 9)
                                                chosen.set(Calendar.MINUTE, 0)
                                                chosen.set(Calendar.SECOND, 0)
                                                chosen.set(Calendar.MILLISECOND, 0)
                                                onDateSelected(chosen.timeInMillis)
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        ) { Text(day.asPersianDigits()) }
                                    } else {
                                        TextButton(
                                            enabled = enabled,
                                            onClick = {
                                                val chosen = monthCalendar.clone() as Calendar
                                                chosen.set(Calendar.DAY_OF_MONTH, day)
                                                chosen.set(Calendar.HOUR_OF_DAY, 9)
                                                chosen.set(Calendar.MINUTE, 0)
                                                chosen.set(Calendar.SECOND, 0)
                                                chosen.set(Calendar.MILLISECOND, 0)
                                                onDateSelected(chosen.timeInMillis)
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        ) { Text(day.asPersianDigits()) }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("انصراف") }
                }
            }
        }
    }
}
