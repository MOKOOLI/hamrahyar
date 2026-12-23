package ir.hamrahyar.app.documents

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ir.hamrahyar.app.MainActivity
import ir.hamrahyar.app.R
import ir.hamrahyar.app.data.HamrahYarDatabase
import kotlinx.coroutines.CancellationException

class DocumentExpirationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val documentId = inputData.getLong(KEY_DOCUMENT_ID, -1L)
        val expectedExpiration = inputData.getLong(KEY_EXPIRATION_AT, -1L)
        if (documentId <= 0L || expectedExpiration <= 0L) return Result.failure()

        val document = runCatching {
            HamrahYarDatabase.getInstance(applicationContext).documentDao().findById(documentId)
        }.getOrElse { return Result.retry() } ?: return Result.success()

        // A stale request must never notify for an edited, archived or removed document.
        if (document.isArchived || document.expirationAtMillis != expectedExpiration ||
            document.expirationReminderNotifiedForMillis == expectedExpiration
        ) return Result.success()

        createChannel()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        return try {
            val openIntent = android.content.Intent(applicationContext, MainActivity::class.java)
            val pendingIntent = android.app.PendingIntent.getActivity(
                applicationContext,
                documentId.hashCode(),
                openIntent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            val message = when {
                expectedExpiration <= System.currentTimeMillis() -> "مهلت این سند به پایان رسیده است."
                document.reminderDaysBefore == 0 -> "موعد انقضای این سند امروز است."
                else -> "موعد انقضای این سند نزدیک است؛ آن را بررسی کن."
            }
            val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_document)
                .setContentTitle(document.title)
                .setContentText(message)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            val dao = HamrahYarDatabase.getInstance(applicationContext).documentDao()
            // Re-read immediately before posting; stale requests must not notify for edited data.
            val current = dao.findById(documentId) ?: return Result.success()
            if (current.isArchived || current.expirationAtMillis != expectedExpiration ||
                current.expirationReminderNotifiedForMillis == expectedExpiration
            ) return Result.success()

            val notificationId = (documentId % Int.MAX_VALUE).toInt()
            val notificationTag = "document-expiration-$documentId"
            try {
                // Use a stable tag/id: a retry after process death updates the same notification,
                // rather than creating a second visible notification.
                NotificationManagerCompat.from(applicationContext)
                    .notify(notificationTag, notificationId, notification)
                val marked = dao.markExpirationReminderNotified(documentId, expectedExpiration)
                if (marked == 0) {
                    val latest = dao.findById(documentId)
                    if (latest == null || latest.isArchived ||
                        latest.expirationAtMillis != expectedExpiration
                    ) {
                        NotificationManagerCompat.from(applicationContext)
                            .cancel(notificationTag, notificationId)
                    }
                }
                Result.success()
            } catch (error: SecurityException) {
                Result.success()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.retry()
            }
        } catch (_: SecurityException) {
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.retry()
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "یادآوری اسناد",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "یادآوری محلی پیش از تاریخ انقضای اسناد" }
            applicationContext.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "hamrahyar_document_expiration"
        const val KEY_DOCUMENT_ID = "document_id"
        const val KEY_EXPIRATION_AT = "expiration_at"
    }
}
