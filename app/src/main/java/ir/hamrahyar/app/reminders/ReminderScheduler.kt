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
        message: String = "زمان انجام این کار رسیده است.",
        soundPreset: String = ReminderAudioSettings.SOUND_NOTIFICATION,
        vibrationPattern: String = ReminderAudioSettings.VIBRATION_DEFAULT,
        customSoundUri: String? = null,
        customSoundFileName: String? = null
    ) {
        val delay = (dueAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        val data = Data.Builder()
            .putString(ReminderWorker.KEY_TITLE, title)
            .putString(ReminderWorker.KEY_MESSAGE, message)
            .putInt(ReminderWorker.KEY_NOTIFICATION_ID, (taskId % Int.MAX_VALUE).toInt())
            .putLong(KEY_REMINDER_ID, taskId)
            .putString(ReminderWorker.KEY_SOUND_PRESET, ReminderAudioSettings.normalizeSound(soundPreset))
            .putString(ReminderWorker.KEY_VIBRATION_PATTERN, ReminderAudioSettings.normalizeVibration(vibrationPattern))
            .putString(ReminderWorker.KEY_CUSTOM_SOUND_URI, customSoundUri)
            .putString(ReminderWorker.KEY_CUSTOM_SOUND_FILE_NAME, customSoundFileName)
            .build()

        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInputData(data)
            .setInitialDelay(delay + ExactAlarm.set(context, "task-reminder-$taskId", dueAtMillis, data), TimeUnit.MILLISECONDS)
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
        message: String = "یادآوری دوره‌ای همراه‌یار",
        soundPreset: String = ReminderAudioSettings.SOUND_NOTIFICATION,
        vibrationPattern: String = ReminderAudioSettings.VIBRATION_DEFAULT,
        customSoundUri: String? = null,
        customSoundFileName: String? = null
    ) {
        val rule = PersianRepeatRule.fromIntervalDays(intervalDays)
        val (anchorDay, anchorMonth) = PersianRecurrence.persianDateParts(firstDueAtMillis)
        val now = System.currentTimeMillis()
        // On boot/time changes the original due time may already have passed.
        // Skip missed occurrences so rescheduling cannot immediately replay an old alert.
        val nextDue = if (firstDueAtMillis > now) firstDueAtMillis else {
            PersianRecurrence.nextOccurrenceAfter(
                firstDueAtMillis, rule, now, anchorDay = anchorDay, anchorMonth = anchorMonth
            )
        }
        // A stable unique-work name atomically replaces the previous chain.
        // A separate asynchronous tag cancellation can race with the new enqueue.
        enqueueRecurringOccurrence(
            context, reminderId, title, nextDue, rule, message, anchorDay, anchorMonth,
            soundPreset, vibrationPattern, customSoundUri, customSoundFileName, ExistingWorkPolicy.REPLACE
        )
    }

    internal fun scheduleNextRecurring(
        context: Context,
        reminderId: Long,
        title: String,
        currentDueAtMillis: Long,
        rule: PersianRepeatRule,
        message: String,
        anchorDay: Int,
        anchorMonth: Int,
        soundPreset: String = ReminderAudioSettings.SOUND_NOTIFICATION,
        vibrationPattern: String = ReminderAudioSettings.VIBRATION_DEFAULT,
        customSoundUri: String? = null,
        customSoundFileName: String? = null
    ) {
        val nextDue = PersianRecurrence.nextOccurrenceAfter(
            currentDueAtMillis, rule, System.currentTimeMillis(),
            anchorDay = anchorDay, anchorMonth = anchorMonth
        )
        enqueueRecurringOccurrence(
            context, reminderId, title, nextDue, rule, message, anchorDay, anchorMonth,
            soundPreset, vibrationPattern, customSoundUri, customSoundFileName, ExistingWorkPolicy.APPEND_OR_REPLACE
        )
    }

    private fun enqueueRecurringOccurrence(
        context: Context,
        reminderId: Long,
        title: String,
        dueAtMillis: Long,
        rule: PersianRepeatRule,
        message: String,
        anchorDay: Int,
        anchorMonth: Int,
        soundPreset: String,
        vibrationPattern: String,
        customSoundUri: String?,
        customSoundFileName: String?,
        existingWorkPolicy: ExistingWorkPolicy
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
            .putInt(KEY_ANCHOR_DAY, anchorDay)
            .putInt(KEY_ANCHOR_MONTH, anchorMonth)
            .putString(ReminderWorker.KEY_SOUND_PRESET, ReminderAudioSettings.normalizeSound(soundPreset))
            .putString(ReminderWorker.KEY_VIBRATION_PATTERN, ReminderAudioSettings.normalizeVibration(vibrationPattern))
            .putString(ReminderWorker.KEY_CUSTOM_SOUND_URI, customSoundUri)
            .putString(ReminderWorker.KEY_CUSTOM_SOUND_FILE_NAME, customSoundFileName)
            .build()
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInputData(data)
            .setInitialDelay(delay + ExactAlarm.set(context, tag, dueAtMillis, data), TimeUnit.MILLISECONDS)
            .addTag(tag)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            tag,
            existingWorkPolicy,
            request
        )
    }

    fun cancel(context: Context, taskId: Long) {
        ExactAlarm.cancel(context, "task-reminder-$taskId")
        ExactAlarm.cancel(context, "recurring-reminder-$taskId")
        WorkManager.getInstance(context).cancelUniqueWork("task-reminder-$taskId")
        WorkManager.getInstance(context).cancelUniqueWork("recurring-reminder-$taskId")
    }

    const val KEY_REPEAT_RULE = "repeat_rule"
    const val KEY_NEXT_DUE_AT = "next_due_at"
    const val KEY_REMINDER_ID = "reminder_id"
    const val KEY_ANCHOR_DAY = "anchor_day"
    const val KEY_ANCHOR_MONTH = "anchor_month"
}
