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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val lines = HamrahYarDatabase.getInstance(context.applicationContext)
                    .taskDao().getPendingReminders()
                    .sortedBy { it.dueAtMillis }
                    .take(4)
                    .joinToString("\n") { "• " + it.title }
                val open = PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
                )
                val views = RemoteViews(context.packageName, R.layout.widget_reminders).apply {
                    setTextViewText(R.id.widget_list, lines.ifBlank { "یادآوری در پیش نیست" })
                    setOnClickPendingIntent(R.id.widget_root, open)
                }
                manager.updateAppWidget(ids, views)
            } finally {
                result.finish()
            }
        }
    }

    companion object {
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
