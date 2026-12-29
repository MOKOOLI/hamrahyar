package ir.hamrahyar.app.markets

import android.content.Context
import java.time.Instant
import java.time.LocalDate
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
    private fun holidayKey(market: MarketId) = "${market.name.lowercase()}.holiday_dates"

    fun loadAll(context: Context): Map<MarketId, MarketAlertPreferences> {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return MarketId.entries.associateWith { market ->
            val prefix = market.name.lowercase()
            MarketAlertPreferences(
                preOpenMinutes = prefs.getInt("$prefix.pre_open_minutes", 15).takeIf { it in 1..180 },
                preCloseMinutes = prefs.getInt("$prefix.pre_close_minutes", 15).takeIf { it in 1..180 },
                notifySessionOpen = prefs.getBoolean("$prefix.open", false),
                notifySessionClose = prefs.getBoolean("$prefix.close", false)
            )
        }
    }

    fun loadHolidays(context: Context): Map<MarketId, Set<LocalDate>> {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return MarketId.entries.associateWith { market ->
            prefs.getStringSet(holidayKey(market), emptySet()).orEmpty()
                .mapNotNull { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
                .toSet()
        }
    }

    fun addHoliday(context: Context, market: MarketId, date: LocalDate) {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val dates = prefs.getStringSet(holidayKey(market), emptySet()).orEmpty().toMutableSet()
        dates.add(date.toString())
        prefs.edit().putStringSet(holidayKey(market), dates).apply()
        reschedule(context)
    }

    fun removeHoliday(context: Context, market: MarketId, date: LocalDate) {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val dates = prefs.getStringSet(holidayKey(market), emptySet()).orEmpty().toMutableSet()
        dates.remove(date.toString())
        prefs.edit().putStringSet(holidayKey(market), dates).apply()
        reschedule(context)
    }

    fun save(context: Context, market: MarketId, value: MarketAlertPreferences) {
        val prefix = market.name.lowercase()
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putInt("$prefix.pre_open_minutes", value.preOpenMinutes ?: -1)
            .putInt("$prefix.pre_close_minutes", value.preCloseMinutes ?: -1)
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
        val previousIds = storage.getStringSet(SCHEDULED_IDS, emptySet()).orEmpty()
            .mapNotNull { it.toLongOrNull() }.toSet()
        val preferences = loadAll(context)
        val events = MarketAlertPlanner.upcoming(now, days, preferences, loadHolidays(context))
        val ids = events.map { stableReminderId(it.stableKey) }.toSet()
        // Cancel only obsolete work. Current IDs are replaced atomically by schedule()
        // using ExistingWorkPolicy.REPLACE; cancelling them first can race with enqueue. 
        (previousIds - ids).forEach { ReminderScheduler.cancel(context, it) }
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
