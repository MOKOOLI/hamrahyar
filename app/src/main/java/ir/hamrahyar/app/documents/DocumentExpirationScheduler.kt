package ir.hamrahyar.app.documents

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import ir.hamrahyar.app.data.DocumentEntity
import java.util.concurrent.TimeUnit

/** One unique local notification per document's current expiration metadata. */
object DocumentExpirationScheduler {
    private fun workName(documentId: Long) = "document-expiration-$documentId"

    fun schedule(context: Context, document: DocumentEntity) {
        val expiration = document.expirationAtMillis
        if (document.isArchived || expiration == null || document.expirationReminderNotifiedForMillis == expiration) {
            cancel(context, document.id)
            return
        }
        val triggerAt = DocumentReminderTime.calculate(expiration, document.reminderDaysBefore)
        val delay = (triggerAt - System.currentTimeMillis()).coerceAtLeast(0L)
        val data = Data.Builder()
            .putLong(DocumentExpirationWorker.KEY_DOCUMENT_ID, document.id)
            .putLong(DocumentExpirationWorker.KEY_EXPIRATION_AT, expiration)
            .build()
        val request = OneTimeWorkRequestBuilder<DocumentExpirationWorker>()
            .setInputData(data)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName(document.id),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context, documentId: Long) {
        if (documentId > 0L) WorkManager.getInstance(context).cancelUniqueWork(workName(documentId))
    }
}
