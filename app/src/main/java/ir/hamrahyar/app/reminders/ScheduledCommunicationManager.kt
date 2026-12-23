package ir.hamrahyar.app.reminders

import android.content.Context
import ir.hamrahyar.app.data.HamrahYarDatabase
import ir.hamrahyar.app.data.ScheduledCommunicationEntity

/** Coordinates local persistence and unique WorkManager scheduling. */
class ScheduledCommunicationManager(
    private val context: Context,
    private val database: HamrahYarDatabase = HamrahYarDatabase.getInstance(context)
) {
    suspend fun create(draft: ScheduledCommunicationEntity): Long {
        val error = CommunicationInputValidator.validate(draft)
        require(error == null) { error ?: "اطلاعات ارتباط معتبر نیست." }
        require(draft.status == ScheduledCommunicationEntity.STATUS_SCHEDULED) {
            "وضعیت اولیه باید زمان‌بندی‌شده باشد."
        }
        val id = database.scheduledCommunicationDao().insert(draft.copy(id = 0L))
        try {
            CommunicationScheduler.schedule(context, draft.copy(id = id))
        } catch (failure: Exception) {
            database.scheduledCommunicationDao().deleteUnscheduled(id)
            throw failure
        }
        return id
    }

    suspend fun cancel(id: Long): Boolean {
        val changed = database.scheduledCommunicationDao().cancel(id)
        if (changed > 0) CommunicationScheduler.cancel(context, id)
        return changed > 0
    }

    suspend fun complete(id: Long): Boolean =
        database.scheduledCommunicationDao().markCompleted(id) > 0
}
