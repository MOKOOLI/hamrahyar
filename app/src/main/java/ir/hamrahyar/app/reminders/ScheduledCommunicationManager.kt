package ir.hamrahyar.app.reminders

import android.content.Context
import ir.hamrahyar.app.data.HamrahYarDatabase
import ir.hamrahyar.app.data.ScheduledCommunicationEntity
import ir.hamrahyar.app.widget.ReminderWidget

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
        ReminderWidget.refresh(context)
        return id
    }

    /** Updates a pending draft and replaces its unique WorkManager request. */
    suspend fun update(id: Long, draft: ScheduledCommunicationEntity): Boolean {
        val dao = database.scheduledCommunicationDao()
        val existing = dao.findById(id) ?: return false
        require(existing.status == ScheduledCommunicationEntity.STATUS_SCHEDULED) {
            "فقط ارتباط‌های زمان‌بندی‌شده قابل ویرایش هستند."
        }
        val candidate = draft.copy(
            id = id,
            status = ScheduledCommunicationEntity.STATUS_SCHEDULED,
            createdAtMillis = existing.createdAtMillis,
            updatedAtMillis = System.currentTimeMillis()
        )
        val error = CommunicationInputValidator.validate(candidate)
        require(error == null) { error ?: "اطلاعات ارتباط معتبر نیست." }
        dao.update(candidate)
        try {
            CommunicationScheduler.schedule(context, candidate)
        } catch (failure: Exception) {
            dao.update(existing)
            runCatching { CommunicationScheduler.schedule(context, existing) }
            throw failure
        }
        ReminderWidget.refresh(context)
        return true
    }

    suspend fun cancel(id: Long): Boolean {
        val changed = database.scheduledCommunicationDao().cancel(id)
        if (changed > 0) {
            CommunicationScheduler.cancel(context, id)
            ReminderWidget.refresh(context)
        }
        return changed > 0
    }

    suspend fun complete(id: Long): Boolean =
        database.scheduledCommunicationDao().markCompleted(id) > 0
}
