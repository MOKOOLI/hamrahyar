package ir.hamrahyar.app.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE)?.takeIf { it.isNotBlank() }
            ?: "یادآوری همراه‌یار"
        val message = inputData.getString(KEY_MESSAGE)?.takeIf { it.isNotBlank() }
            ?: "زمان انجام کاری که ثبت کرده‌ای رسیده است."

        val soundPreset = ReminderAudioSettings.normalizeSound(inputData.getString(KEY_SOUND_PRESET))
        val vibrationPattern = ReminderAudioSettings.normalizeVibration(inputData.getString(KEY_VIBRATION_PATTERN))
        val customSoundUri = inputData.getString(KEY_CUSTOM_SOUND_URI)
        val customSoundFileName = inputData.getString(KEY_CUSTOM_SOUND_FILE_NAME)
        val effectiveSoundPreset = if (soundPreset == ReminderAudioSettings.SOUND_CUSTOM && customSoundUri == null && customSoundFileName == null) ReminderAudioSettings.SOUND_NOTIFICATION else soundPreset
        val repeatRule = PersianRepeatRule.fromKey(inputData.getString(ReminderScheduler.KEY_REPEAT_RULE))
        val reminderId = inputData.getLong(ReminderScheduler.KEY_REMINDER_ID, -1L)
        val currentDue = inputData.getLong(ReminderScheduler.KEY_NEXT_DUE_AT, -1L)
        val anchorDay = inputData.getInt(ReminderScheduler.KEY_ANCHOR_DAY, -1)
        val anchorMonth = inputData.getInt(ReminderScheduler.KEY_ANCHOR_MONTH, -1)
        if (repeatRule != null && reminderId >= 0L && currentDue > 0L &&
            anchorDay in 1..31 && anchorMonth in 0..11
        ) {
            ReminderScheduler.scheduleNextRecurring(
                applicationContext, reminderId, title, currentDue, repeatRule, message,
                anchorDay, anchorMonth, soundPreset, vibrationPattern, customSoundUri, customSoundFileName
            )
        }
        // Remove the fired occurrence from the home-screen widget and show the next one.
        ir.hamrahyar.app.widget.ReminderWidget.refresh(applicationContext)

        val channelId = ReminderAudioSettings.channelId(effectiveSoundPreset, vibrationPattern, customSoundUri, customSoundFileName)
        createChannel(channelId, effectiveSoundPreset, vibrationPattern, customSoundUri, customSoundFileName)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        return try {
            val notificationId = inputData.getInt(KEY_NOTIFICATION_ID, id.hashCode())
            val reminderId = inputData.getLong(ReminderScheduler.KEY_REMINDER_ID, notificationId.toLong())
            val acknowledgeIntent = android.content.Intent(applicationContext, ReminderActionReceiver::class.java).apply {
                action = ReminderActionReceiver.ACTION_ACKNOWLEDGE
                putExtra(ReminderActionReceiver.EXTRA_REMINDER_ID, reminderId)
                putExtra(KEY_NOTIFICATION_ID, notificationId)
            }
            val acknowledgePendingIntent = android.app.PendingIntent.getBroadcast(
                applicationContext,
                notificationId * 100 + 99,
                acknowledgeIntent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(applicationContext, channelId)
                .setSmallIcon(ir.hamrahyar.app.R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(message)
                // Keep reminder details off the lock screen; the user can still see them after unlocking.
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(
                    NotificationCompat.Builder(applicationContext, channelId)
                        .setSmallIcon(ir.hamrahyar.app.R.drawable.ic_notification)
                        .setContentTitle("یادآوری همراه‌یار")
                        .setContentText("یک یادآوری شخصی دارید.")
                        .build()
                )
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .addAction(android.R.drawable.checkbox_on_background, "انجام شد", acknowledgePendingIntent)
                .setAutoCancel(true)

            SnoozeSettings.optionsMinutes.forEach { minutes ->
                val snoozeIntent = android.content.Intent(applicationContext, ReminderActionReceiver::class.java).apply {
                    action = ReminderActionReceiver.ACTION_SNOOZE
                    putExtra(KEY_TITLE, title)
                    putExtra(KEY_MESSAGE, message)
                    putExtra(KEY_NOTIFICATION_ID, notificationId)
                    putExtra(ReminderActionReceiver.EXTRA_REMINDER_ID, reminderId)
                    putExtra(KEY_SOUND_PRESET, soundPreset)
                    putExtra(KEY_VIBRATION_PATTERN, vibrationPattern)
                    putExtra(KEY_CUSTOM_SOUND_URI, customSoundUri)
                    putExtra(KEY_CUSTOM_SOUND_FILE_NAME, customSoundFileName)
                    putExtra(ReminderActionReceiver.EXTRA_SNOOZE_MINUTES, minutes)
                }
                val pendingIntent = android.app.PendingIntent.getBroadcast(
                    applicationContext,
                    notificationId * 100 + minutes.toInt(),
                    snoozeIntent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    android.R.drawable.ic_popup_sync,
                    "تعویق $minutes دقیقه",
                    pendingIntent
                )
            }

            NotificationManagerCompat.from(applicationContext).notify(notificationId, builder.build())
            Result.success()
        } catch (_: SecurityException) {
            Result.success()
        }
    }

    private fun createChannel(channelId: String, soundPreset: String, vibrationPattern: String, customSoundUri: String?, customSoundFileName: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "یادآوری‌ها · ${ReminderAudioSettings.soundLabel(soundPreset)}",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "تنظیم صدای اختصاصی یادآورهای همراه‌یار"
                setSound(
                    ReminderAudioSettings.resolvedSoundUri(applicationContext, soundPreset, customSoundUri, customSoundFileName),
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                val pattern = ReminderAudioSettings.vibrationWaveform(vibrationPattern)
                enableVibration(pattern != null)
                if (pattern != null) setVibrationPattern(pattern)
            }
            applicationContext.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "hamrahyar_reminders"
        const val KEY_SOUND_PRESET = "sound_preset"
        const val KEY_VIBRATION_PATTERN = "vibration_pattern"
        const val KEY_CUSTOM_SOUND_URI = "custom_sound_uri"
        const val KEY_CUSTOM_SOUND_FILE_NAME = "custom_sound_file_name"
        const val KEY_TITLE = "title"
        const val KEY_MESSAGE = "message"
        const val KEY_NOTIFICATION_ID = "notification_id"
    }
}
