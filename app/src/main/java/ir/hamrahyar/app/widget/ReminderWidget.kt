package ir.hamrahyar.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import ir.hamrahyar.app.MainActivity
import ir.hamrahyar.app.R
import ir.hamrahyar.app.data.HamrahYarDatabase
import ir.hamrahyar.app.documents.DocumentReminderTime
import ir.hamrahyar.app.data.ScheduledCommunicationEntity
import ir.hamrahyar.app.reminders.PersianRecurrence
import ir.hamrahyar.app.reminders.PersianRepeatRule
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                val database = HamrahYarDatabase.getInstance(appContext)
                val taskReminders = database.taskDao().getPendingReminders()
                    .mapNotNull { task ->
                        val due = task.dueAtMillis ?: return@mapNotNull null
                        if (due <= now) null else UpcomingReminder(due, task.title)
                    }
                val lifeReminders = database.lifeEntryDao().getPendingReminders()
                    .mapNotNull { entry ->
                        val due = entry.dueAtMillis ?: return@mapNotNull null
                        val intervalDays = entry.repeatIntervalDays
                        val nextDue = if (intervalDays != null && intervalDays > 0) {
                            runCatching {
                                val rule = PersianRepeatRule.fromIntervalDays(intervalDays)
                                if (due > now) {
                                    due
                                } else {
                                    val (anchorDay, anchorMonth) = PersianRecurrence.persianDateParts(due)
                                    PersianRecurrence.nextOccurrenceAfter(
                                        due,
                                        rule,
                                        now,
                                        anchorDay = anchorDay,
                                        anchorMonth = anchorMonth
                                    )
                                }
                            }.getOrNull()
                        } else {
                            due.takeIf { it > now }
                        }
                        nextDue?.let { UpcomingReminder(it, entry.title) }
                    }
                val documentReminders = database.documentDao().getActiveWithExpiration()
                    .mapNotNull { document ->
                        val expiration = document.expirationAtMillis ?: return@mapNotNull null
                        if (document.expirationReminderNotifiedForMillis == expiration) return@mapNotNull null
                        val triggerAt = runCatching {
                            DocumentReminderTime.calculate(expiration, document.reminderDaysBefore)
                        }.getOrNull() ?: return@mapNotNull null
                        if (triggerAt <= now) null
                        else UpcomingReminder(triggerAt, "📄 ${document.title}")
                    }
                val communicationReminders = database.scheduledCommunicationDao().getPendingScheduled()
                    .filter { it.status == ScheduledCommunicationEntity.STATUS_SCHEDULED && it.scheduledAtMillis > now }
                    .map { communication ->
                        val channelLabel = when (communication.channel) {
                            ScheduledCommunicationEntity.CHANNEL_SMS -> "پیامک"
                            ScheduledCommunicationEntity.CHANNEL_EMAIL -> "ایمیل"
                            ScheduledCommunicationEntity.CHANNEL_CALL -> "تماس"
                            else -> "ارتباط"
                        }
                        UpcomingReminder(
                            communication.scheduledAtMillis,
                            "✉️ $channelLabel · ${communication.recipientName}"
                        )
                    }
                val formatter = SimpleDateFormat("EEE HH:mm", Locale("fa", "IR"))
                val lines = (taskReminders + lifeReminders + documentReminders + communicationReminders)
                    .sortedBy { it.dueAtMillis }
                    .take(4)
                    .joinToString("\n") {
                        "• ${it.title}  ·  ${formatter.format(Date(it.dueAtMillis))}"
                    }
                val open = PendingIntent.getActivity(
                    appContext, 0, Intent(appContext, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val views = RemoteViews(appContext.packageName, R.layout.widget_reminders).apply {
                    setTextViewText(R.id.widget_list, lines.ifBlank { "یادآوری آینده‌ای ثبت نشده است" })
                    setOnClickPendingIntent(R.id.widget_root, open)
                }
                manager.updateAppWidget(ids, views)
            } catch (error: Exception) {
                android.util.Log.w(TAG, "Could not refresh reminder widget", error)
                val fallback = RemoteViews(appContext.packageName, R.layout.widget_reminders).apply {
                    setTextViewText(R.id.widget_list, "نمایش یادآورها موقتاً در دسترس نیست")
                    val open = PendingIntent.getActivity(
                        appContext, 0, Intent(appContext, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    setOnClickPendingIntent(R.id.widget_root, open)
                }
                manager.updateAppWidget(ids, fallback)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private data class UpcomingReminder(val dueAtMillis: Long, val title: String)

    companion object {
        private const val TAG = "ReminderWidget"

        fun refresh(context: Context) {
            val ids = AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, ReminderWidget::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, ReminderWidget::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            )
        }
    }
}
