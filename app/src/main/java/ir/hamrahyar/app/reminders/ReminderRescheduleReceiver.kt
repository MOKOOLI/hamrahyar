package ir.hamrahyar.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import ir.hamrahyar.app.data.HamrahYarDatabase
import ir.hamrahyar.app.documents.DocumentExpirationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Rebuilds pending WorkManager reminders after wall-clock or timezone changes.
 * WorkManager itself persists work across reboot; this receiver recalculates
 * initial delays against the current wall clock so reminders do not drift.
 */
class ReminderRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" -> Unit
            else -> return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val database = HamrahYarDatabase.getInstance(appContext)
                database.taskDao().getPendingReminders().forEach { task ->
                    val dueAt = task.dueAtMillis ?: return@forEach
                    // Cancel both exact alarms and persisted WorkManager jobs for expired one-shot tasks.
                    if (dueAt <= System.currentTimeMillis()) {
                        ReminderScheduler.cancel(appContext, task.id)
                        return@forEach
                    }
                    ReminderScheduler.schedule(
                        appContext, task.id, task.title, dueAt,
                        soundPreset = task.reminderSound,
                        vibrationPattern = task.reminderVibration,
                        customSoundUri = task.customSoundUri,
                        customSoundFileName = task.customSoundFileName
                    )
                }
                database.documentDao().getActiveWithExpiration().forEach { document ->
                    runCatching { DocumentExpirationScheduler.schedule(appContext, document) }
                        .onFailure { error ->
                            Log.w(TAG, "Could not reschedule document expiration ${document.id}", error)
                        }
                }
                database.scheduledCommunicationDao().getPendingScheduled().forEach { communication ->
                    runCatching { CommunicationScheduler.schedule(appContext, communication) }
                        .onFailure { error ->
                            Log.w(TAG, "Could not reschedule communication ${communication.id}", error)
                        }
                }
                database.lifeEntryDao().getPendingReminders().forEach { entry ->
                    val dueAt = entry.dueAtMillis ?: return@forEach
                    val reminderId = LIFE_REMINDER_BASE + entry.id
                    val intervalDays = entry.repeatIntervalDays
                    if (intervalDays != null && intervalDays > 0) {
                        ReminderScheduler.scheduleRecurring(
                            appContext, reminderId, entry.title, dueAt, intervalDays,
                            ReminderType.fromKey(entry.reminderType).notificationMessage,
                            entry.reminderSound, entry.reminderVibration, entry.customSoundUri, entry.customSoundFileName
                        )
                    } else if (dueAt > System.currentTimeMillis()) {
                        ReminderScheduler.schedule(
                            appContext, reminderId, entry.title, dueAt,
                            ReminderType.fromKey(entry.reminderType).notificationMessage,
                            entry.reminderSound, entry.reminderVibration, entry.customSoundUri, entry.customSoundFileName
                        )
                    } else {
                        // One-shot life-entry reminders must not survive as stale exact/WorkManager jobs.
                        ReminderScheduler.cancel(appContext, reminderId)
                    }
                }
                ir.hamrahyar.app.widget.ReminderWidget.refresh(appContext)
            } catch (error: Exception) {
                Log.e(TAG, "Could not restore pending reminders", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "ReminderRecovery"
        private const val LIFE_REMINDER_BASE = 1_000_000_000L
    }
}
