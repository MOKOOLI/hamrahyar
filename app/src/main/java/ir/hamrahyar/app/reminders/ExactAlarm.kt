package ir.hamrahyar.app.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

/** Exact alarm that runs the reminder on time; delayed WorkManager work stays as a fallback. */
object ExactAlarm {
    private const val EXTRA_NAME = "work_name"
    private const val EXTRA_DATA = "work_data"
    const val FALLBACK_MILLIS = 120_000L

    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun intent(context: Context, name: String) =
        Intent(context, ExactAlarmReceiver::class.java)
            .setData(Uri.parse("hamrahyar://alarm/$name"))
            .putExtra(EXTRA_NAME, name)

    private fun pending(context: Context, intent: Intent) = PendingIntent.getBroadcast(
        context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Returns the extra delay to give the fallback work. */
    fun set(context: Context, name: String, atMillis: Long, data: Data): Long {
        if (!allowed(context) || atMillis <= System.currentTimeMillis()) return 0L
        val intent = intent(context, name).putExtra(EXTRA_DATA, HashMap(data.keyValueMap))
        return try {
            context.getSystemService(AlarmManager::class.java)
                .setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending(context, intent))
            FALLBACK_MILLIS
        } catch (_: SecurityException) {
            0L
        }
    }

    fun cancel(context: Context, name: String) {
        context.getSystemService(AlarmManager::class.java).cancel(pending(context, intent(context, name)))
    }

    @Suppress("UNCHECKED_CAST", "DEPRECATION")
    internal fun runNow(context: Context, intent: Intent) {
        val name = intent.getStringExtra(EXTRA_NAME) ?: return
        val map = intent.getSerializableExtra(EXTRA_DATA) as? HashMap<String, Any?> ?: return
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInputData(Data.Builder().putAll(map).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request)
    }
}

class ExactAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = ExactAlarm.runNow(context, intent)
}
