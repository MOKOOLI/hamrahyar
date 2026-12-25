package ir.hamrahyar.app.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ir.hamrahyar.app.data.HamrahYarDatabase
import ir.hamrahyar.app.data.ScheduledCommunicationEntity
import ir.hamrahyar.app.widget.ReminderWidget

class CommunicationReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong(CommunicationScheduler.KEY_COMMUNICATION_ID, -1L)
        if (id <= 0L) return Result.failure()
        val dao = HamrahYarDatabase.getInstance(applicationContext).scheduledCommunicationDao()
        val item = dao.findById(id) ?: return Result.success()
        if (item.status != ScheduledCommunicationEntity.STATUS_SCHEDULED) return Result.success()
        if (item.scheduledAtMillis > System.currentTimeMillis()) return Result.retry()
        if (dao.markDue(id) == 0) return Result.success()
        ReminderWidget.refresh(applicationContext)

        createChannel()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                applicationContext, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        return try {
            val reviewIntent = Intent(applicationContext, CommunicationReviewActivity::class.java)
                .putExtra(CommunicationReviewActivity.EXTRA_COMMUNICATION_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val pending = PendingIntent.getActivity(
                applicationContext, id.toInt(), reviewIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val channelLabel = when (item.channel) {
                ScheduledCommunicationEntity.CHANNEL_SMS -> "پیامک"
                ScheduledCommunicationEntity.CHANNEL_EMAIL -> "ایمیل"
                ScheduledCommunicationEntity.CHANNEL_CALL -> "تماس"
                else -> "ارتباط"
            }
            val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(ir.hamrahyar.app.R.drawable.ic_notification)
                .setContentTitle("یادآوری ارتباط با ${item.recipientName}")
                .setContentText("زمان اقدام از طریق $channelLabel رسیده است.")
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .build()
            NotificationManagerCompat.from(applicationContext).notify(id.toInt(), notification)
            Result.success()
        } catch (_: SecurityException) {
            Result.success()
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "ارتباطات زمان‌بندی‌شده", NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "یادآوری اقدام ارتباطی ثبت‌شده توسط کاربر" }
            applicationContext.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "hamrahyar_scheduled_communications"
    }
}
