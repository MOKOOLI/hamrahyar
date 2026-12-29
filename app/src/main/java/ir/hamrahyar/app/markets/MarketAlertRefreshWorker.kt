package ir.hamrahyar.app.markets

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class MarketAlertRefreshWorker(
    context: Context,
    parameters: WorkerParameters
) : Worker(context, parameters) {
    override fun doWork(): Result = try {
        MarketAlertSettingsStore.reschedule(applicationContext)
        Result.success()
    } catch (_: Exception) {
        Result.retry()
    }
}
