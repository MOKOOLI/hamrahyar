package ir.hamrahyar.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import ir.hamrahyar.app.data.HamrahYarDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** Handles local reminder actions without network access. */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SNOOZE -> scheduleSnooze(context, intent)
            ACTION_ACKNOWLEDGE -> acknowledge(context, intent)
        }
    }

    private fun scheduleSnooze(context: Context, intent: Intent) {
        val title = intent.getStringExtra(ReminderWorker.KEY_TITLE)
            ?.takeIf { it.isNotBlank() } ?: "یادآوری همراه‌یار"
        val message = intent.getStringExtra(ReminderWorker.KEY_MESSAGE)
            ?.takeIf { it.isNotBlank() } ?: "زمان انجام یادآوری ثبت‌شده رسیده است."
        val notificationId = intent.getIntExtra(ReminderWorker.KEY_NOTIFICATION_ID, 0)
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, notificationId.toLong())
        val minutes = SnoozeSettings.normalize(intent.getLongExtra(EXTRA_SNOOZE_MINUTES, SnoozeSettings.DEFAULT_MINUTES))
        val soundPreset = ReminderAudioSettings.normalizeSound(intent.getStringExtra(ReminderWorker.KEY_SOUND_PRESET))
        val vibrationPattern = ReminderAudioSettings.normalizeVibration(intent.getStringExtra(ReminderWorker.KEY_VIBRATION_PATTERN))
        val customSoundUri = intent.getStringExtra(ReminderWorker.KEY_CUSTOM_SOUND_URI)
        val customSoundFileName = intent.getStringExtra(ReminderWorker.KEY_CUSTOM_SOUND_FILE_NAME)

        val input = Data.Builder()
            .putString(ReminderWorker.KEY_TITLE, title)
            .putString(ReminderWorker.KEY_MESSAGE, message)
            .putInt(ReminderWorker.KEY_NOTIFICATION_ID, notificationId)
            .putLong(ReminderScheduler.KEY_REMINDER_ID, reminderId)
            .putString(ReminderWorker.KEY_SOUND_PRESET, soundPreset)
            .putString(ReminderWorker.KEY_VIBRATION_PATTERN, vibrationPattern)
            .putString(ReminderWorker.KEY_CUSTOM_SOUND_URI, customSoundUri)
            .putString(ReminderWorker.KEY_CUSTOM_SOUND_FILE_NAME, customSoundFileName)
            .build()
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInputData(input)
            .setInitialDelay(minutes, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "snoozed-reminder-$notificationId",
            ExistingWorkPolicy.REPLACE,
            request
        )
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    private fun acknowledge(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        val notificationId = intent.getIntExtra(ReminderWorker.KEY_NOTIFICATION_ID, 0)
        if (reminderId < 0L) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val database = HamrahYarDatabase.getInstance(context.applicationContext)
                if (ReminderCompletionTarget.isLifeEntry(reminderId)) {
                    val entryId = ReminderCompletionTarget.entityId(reminderId)
                    val entry = database.lifeEntryDao().findById(entryId)
                    if (entry != null && !entry.isDone) {
                        database.lifeEntryDao().update(entry.copy(isDone = true))
                    }
                } else {
                    val task = database.taskDao().findById(reminderId)
                    if (task != null && !task.isDone) {
                        database.taskDao().update(task.copy(isDone = true))
                    }
                }
                ReminderScheduler.cancel(context.applicationContext, reminderId)
                WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork("snoozed-reminder-$notificationId")
                NotificationManagerCompat.from(context.applicationContext).cancel(notificationId)
            } catch (error: Exception) {
                // Keep the scheduled reminder intact if persistence fails; the user can retry.
                Log.e("ReminderAction", "ثبت انجام یادآوری با خطا روبه‌رو شد.", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SNOOZE = "ir.hamrahyar.app.action.SNOOZE_REMINDER"
        const val ACTION_ACKNOWLEDGE = "ir.hamrahyar.app.action.ACKNOWLEDGE_REMINDER"
        const val EXTRA_SNOOZE_MINUTES = "snooze_minutes"
        const val EXTRA_REMINDER_ID = "reminder_id"
    }
}
