package ir.hamrahyar.app.reminders

/** LifeHub IDs are namespaced above ordinary task IDs in the existing scheduler. */
internal object ReminderCompletionTarget {
    const val LIFE_ENTRY_ID_BASE = 1_000_000_000L

    fun isLifeEntry(reminderId: Long): Boolean = reminderId >= LIFE_ENTRY_ID_BASE

    fun entityId(reminderId: Long): Long =
        if (isLifeEntry(reminderId)) reminderId - LIFE_ENTRY_ID_BASE else reminderId
}
