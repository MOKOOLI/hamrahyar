package ir.hamrahyar.app.reminders

/** Allowlisted snooze choices shown directly on each reminder notification. */
internal object SnoozeSettings {
    const val DEFAULT_MINUTES = 15L
    val optionsMinutes = listOf(5L, 15L, 30L)

    fun normalize(minutes: Long): Long =
        optionsMinutes.firstOrNull { it == minutes } ?: DEFAULT_MINUTES
}
