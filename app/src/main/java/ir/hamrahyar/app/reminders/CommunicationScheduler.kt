package ir.hamrahyar.app.reminders

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import ir.hamrahyar.app.data.ScheduledCommunicationEntity
import java.util.concurrent.TimeUnit

/** Schedules a local reminder only; it never sends a message or places a call. */
object CommunicationScheduler {
    fun schedule(context: Context, item: ScheduledCommunicationEntity) {
        require(item.id > 0L) { "ابتدا باید ارتباط در پایگاه داده ذخیره شود." }
        require(item.channel in ScheduledCommunicationEntity.SUPPORTED_CHANNELS) {
            "روش ارتباط پشتیبانی نمی‌شود."
        }
        require(CommunicationInputValidator.validate(item) == null) {\n            CommunicationInputValidator.validate(item) ?: "اطلاعات ارتباط معتبر نیست."\n        }\n        require(item.status == ScheduledCommunicationEntity.STATUS_SCHEDULED) {
            "فقط ارتباط زمان‌بندی‌شده قابل ثبت در صف است."
        }
        val delay = (item.scheduledAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<CommunicationReminderWorker>()
            .setInputData(Data.Builder().putLong(KEY_COMMUNICATION_ID, item.id).build())
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(tag(item.id))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueName(item.id), ExistingWorkPolicy.REPLACE, request
        )
    }

    fun cancel(context: Context, id: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(uniqueName(id))
    }

    fun uniqueName(id: Long) = "scheduled-communication-$id"
    fun tag(id: Long) = "scheduled-communication-tag-$id"
    const val KEY_COMMUNICATION_ID = "communication_id"
}
