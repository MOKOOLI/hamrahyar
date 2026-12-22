package ir.hamrahyar.app.reminders

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Schedules local reminders. WorkManager is intentionally used for deferrable
 * reminders; exact-to-the-minute delivery is not guaranteed by Android.
 */
object ReminderScheduler {
    fun schedule(
        context: Context,
        taskId: Long,
        title: String,
        dueAtMillis: Long,
        message: String = "زمان انجام این کار رسیده است."
    ) {
        val delay = (dueAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        val data = Data.Builder()
            .putString(ReminderWorker.KEY_TITLE, title)
            .putString(ReminderWorker.KEY_MESSAGE, message)
            .putInt(ReminderWorker.KEY_NOTIFICATION_ID, (taskId % Int.MAX_VALUE).toInt())
            .build()

        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInputData(data)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "task-reminder-$taskId",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    /** Uses Persian calendar rules rather than fixed 30/365-day approximations. */
    fun scheduleRecurring(
        context: Context,
        reminderId: Long,
        title: String,
        firstDueAtMillis: Long,
        intervalDays: Int,
        message: String = "یادآوری دوره‌ای همراه‌یار"
    ) {
        val rule = PersianRepeatRule.fromIntervalDays(intervalDays)
        enqueueRecurringOccurrence(context, reminderId, title, firstDueAtMillis, rule, message)
    }

    internal fun scheduleNextRecurring(
        context: Context,
        reminderId: Long,
        title: String,
        currentDueAtMillis: Long,
        rule: PersianRepeatRule,
        message: String
    ) {
        val nextDue = PersianRecurrence.nextOccurrenceAfter(
            currentDueAtMillis, rule, System.currentTimeMillis()
        )
        enqueueRecurringOccurrence(context, reminderId, title, nextDue, rule, message)
    }

    private fun enqueueRecurringOccurrence(
        context: Context,
        reminderId: Long,
        title: String,
        dueAtMillis: Long,
        rule: PersianRepeatRule,
        message: String
    ) {
        val delay = (dueAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        val tag = "recurring-reminder-$reminderId"
        val data = Data.Builder()
            .putString(ReminderWorker.KEY_TITLE, title)
            .putString(ReminderWorker.KEY_MESSAGE, message)
            .putInt(ReminderWorker.KEY_NOTIFICATION_ID, (reminderId % Int.MAX_VALUE).toInt())
            .putString(KEY_REPEAT_RULE, rule.key)
            .putLong(KEY_NEXT_DUE_AT, dueAtMillis)
            .putLong(KEY_REMINDER_ID, reminderId)
            .build()
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInputData(data)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(tag)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "$tag-$dueAtMillis",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context, taskId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("task-reminder-$taskId")
        WorkManager.getInstance(context).cancelAllWorkByTag("recurring-reminder-$taskId")
        WorkManager.getInstance(context).cancelUniqueWork("recurring-reminder-$taskId")
    }

    const val KEY_REPEAT_RULE = "repeat_rule"
    const val KEY_NEXT_DUE_AT = "next_due_at"
    const val KEY_REMINDER_ID = "reminder_id"
}
