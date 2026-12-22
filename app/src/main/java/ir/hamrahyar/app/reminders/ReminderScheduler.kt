package ir.hamrahyar.app.reminders

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Schedules an opt-in reminder. WorkManager is intentionally used for
 * deferrable reminders; it does not promise exact-to-the-minute delivery.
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

    fun scheduleRecurring(context: Context, reminderId: Long, title: String, firstDueAtMillis: Long, intervalDays: Int, message: String = "یادآوری دوره‌ای همراه‌یار") {
        val delay = (firstDueAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        val data = Data.Builder()
            .putString(ReminderWorker.KEY_TITLE, title)
            .putString(ReminderWorker.KEY_MESSAGE, message)
            .putInt(ReminderWorker.KEY_NOTIFICATION_ID, (reminderId % Int.MAX_VALUE).toInt())
            .build()
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(intervalDays.toLong(), TimeUnit.DAYS)
            .setInputData(data)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "recurring-reminder-$reminderId", ExistingPeriodicWorkPolicy.UPDATE, request
        )
    }

    fun cancel(context: Context, taskId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("task-reminder-$taskId")
        WorkManager.getInstance(context).cancelUniqueWork("recurring-reminder-$taskId")
    }
}
