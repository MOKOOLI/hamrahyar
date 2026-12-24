package ir.hamrahyar.app.markets

import android.content.Context
import java.time.Instant
import java.security.MessageDigest
import ir.hamrahyar.app.reminders.ReminderAudioSettings
import ir.hamrahyar.app.reminders.ReminderScheduler
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object MarketAlertSettingsStore {
    private const val FILE = "market_alert_preferences"
    private const val SCHEDULED_IDS = "scheduled_reminder_ids"

    fun loadAll(context: Context): Map<MarketId, MarketAlertPreferences> {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return MarketId.entries.associateWith { market ->
            val prefix = market.name.lowercase()
            MarketAlertPreferences(
                preOpenMinutes = if (prefs.getBoolean("$prefix.pre_open", true)) 15 else null,
                preCloseMinutes = if (prefs.getBoolean("$prefix.pre_close", true)) 15 else null,
                notifySessionOpen = prefs.getBoolean("$prefix.open", false),
                notifySessionClose = prefs.getBoolean("$prefix.close", false)
            )
        }
    }

    fun save(context: Context, market: MarketId, value: MarketAlertPreferences) {
        val prefix = market.name.lowercase()
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean("$prefix.pre_open", value.preOpenMinutes != null)
            .putBoolean("$prefix.pre_close", value.preCloseMinutes != null)
            .putBoolean("$prefix.open", value.notifySessionOpen)
            .putBoolean("$prefix.close", value.notifySessionClose)
            .apply()
    }

    fun ensureRefreshWorker(context: Context) {
        val request = PeriodicWorkRequestBuilder<MarketAlertRefreshWorker>(12, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "market-alert-refresh", ExistingPeriodicWorkPolicy.KEEP, request
        )
    }

    fun reschedule(context: Context, now: Instant = Instant.now(), days: Int = 14): Int {
        val storage = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        storage.getStringSet(SCHEDULED_IDS, emptySet()).orEmpty().forEach { raw ->
            raw.toLongOrNull()?.let { ReminderScheduler.cancel(context, it) }
        }
        val preferences = loadAll(context)
        val events = MarketAlertPlanner.upcoming(now, days, preferences)
        val ids = events.map { stableReminderId(it.stableKey) }.toSet()
        events.forEach { event ->
            val minutes = when (event.kind) {
                MarketAlertKind.PRE_OPEN -> preferences[event.market]?.preOpenMinutes
                MarketAlertKind.PRE_CLOSE -> preferences[event.market]?.preCloseMinutes
                else -> null
            }
            val action = when (event.kind) {
                MarketAlertKind.PRE_OPEN -> "تا شروع"
                MarketAlertKind.SESSION_OPEN -> "شروع شد"
                MarketAlertKind.PRE_CLOSE -> "تا پایان"
                MarketAlertKind.SESSION_CLOSE -> "پایان یافت"
            }
            val timing = minutes?.let { "$it دقیقه " }.orEmpty()
            val title = event.market.title
            val message = "$timing${event.phase.label} $action."
            ReminderScheduler.schedule(
                context = context,
                taskId = stableReminderId(event.stableKey),
                title = title,
                dueAtMillis = event.triggerAt.toEpochMilli(),
                message = message,
                soundPreset = ReminderAudioSettings.SOUND_NOTIFICATION,
                vibrationPattern = ReminderAudioSettings.VIBRATION_DEFAULT
            )
        }
        storage.edit().putStringSet(SCHEDULED_IDS, ids.map { it.toString() }.toSet()).apply()
        return events.size
    }

    private fun stableReminderId(key: String): Long {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        var value = 0L
        repeat(8) { index -> value = (value shl 8) or (digest[index].toLong() and 0xffL) }
        return (value and Long.MAX_VALUE).coerceAtLeast(1L)
    }
}
