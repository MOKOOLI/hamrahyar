package ir.hamrahyar.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/** Schedules a local snooze without accessing the network or external services. */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SNOOZE) return

        val title = intent.getStringExtra(ReminderWorker.KEY_TITLE)
            ?.takeIf { it.isNotBlank() } ?: "یادآوری همراه‌یار"
        val message = intent.getStringExtra(ReminderWorker.KEY_MESSAGE)
            ?.takeIf { it.isNotBlank() } ?: "زمان انجام یادآوری ثبت‌شده رسیده است."
        val notificationId = intent.getIntExtra(ReminderWorker.KEY_NOTIFICATION_ID, 0)
        val minutes = SnoozeSettings.normalize(intent.getLongExtra(EXTRA_SNOOZE_MINUTES, SnoozeSettings.DEFAULT_MINUTES))
        val soundPreset = ReminderAudioSettings.normalizeSound(intent.getStringExtra(ReminderWorker.KEY_SOUND_PRESET))
        val vibrationPattern = ReminderAudioSettings.normalizeVibration(intent.getStringExtra(ReminderWorker.KEY_VIBRATION_PATTERN))
        val customSoundUri = intent.getStringExtra(ReminderWorker.KEY_CUSTOM_SOUND_URI)

        val input = Data.Builder()
            .putString(ReminderWorker.KEY_TITLE, title)
            .putString(ReminderWorker.KEY_MESSAGE, message)
            .putInt(ReminderWorker.KEY_NOTIFICATION_ID, notificationId)
            .putString(ReminderWorker.KEY_SOUND_PRESET, soundPreset)
            .putString(ReminderWorker.KEY_VIBRATION_PATTERN, vibrationPattern)
            .putString(ReminderWorker.KEY_CUSTOM_SOUND_URI, customSoundUri)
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
    }

    companion object {
        const val ACTION_SNOOZE = "ir.hamrahyar.app.action.SNOOZE_REMINDER"
        const val EXTRA_SNOOZE_MINUTES = "snooze_minutes"
    }
}
