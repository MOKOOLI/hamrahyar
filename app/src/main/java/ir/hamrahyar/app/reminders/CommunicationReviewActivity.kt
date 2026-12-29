package ir.hamrahyar.app.reminders

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import ir.hamrahyar.app.data.HamrahYarDatabase
import ir.hamrahyar.app.data.ScheduledCommunicationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Review screen. Opening another app is always an explicit user action. */
class CommunicationReviewActivity : ComponentActivity() {
    private var item by mutableStateOf<ScheduledCommunicationEntity?>(null)
    private var error by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getLongExtra(EXTRA_COMMUNICATION_ID, -1L)
        if (id <= 0L) {
            finish()
            return
        }

        lifecycleScope.launch {
            item = withContext(Dispatchers.IO) {
                HamrahYarDatabase.getInstance(applicationContext)
                    .scheduledCommunicationDao().findById(id)
            }
            if (item == null) error = "این یادآوری پیدا نشد یا حذف شده است."
        }

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        val current = item
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("بازبینی ارتباط", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(16.dp))
                            if (current == null) {
                                Text(error ?: "در حال دریافت اطلاعات…")
                            } else {
                                Text("مخاطب: ${current.recipientName}")
                                Text("مقصد: ${current.destination}")
                                Text("روش: ${channelLabel(current.channel)}")
                                if (current.subject.isNotBlank()) Text("موضوع: ${current.subject}")
                                if (current.body.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text("متن آماده:")
                                    Text(current.body)
                                }
                                error?.let {
                                    Text(it, color = MaterialTheme.colorScheme.error)
                                }
                                Spacer(Modifier.height(20.dp))
                                if (current.status == ScheduledCommunicationEntity.STATUS_DUE ||
                                    current.status == ScheduledCommunicationEntity.STATUS_OPENED
                                ) {
                                    Button(onClick = { openTarget(current) }) {
                                        Text("بازکردن برنامه و ادامه توسط من")
                                    }
                                } else {
                                    Text("این یادآوری دیگر در وضعیت قابل اقدام نیست.")
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = { finish() }) {
                                    Text("بستن")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun openTarget(current: ScheduledCommunicationEntity) {
        val target = when (current.channel) {
            ScheduledCommunicationEntity.CHANNEL_SMS -> Intent(
                Intent.ACTION_SENDTO, Uri.fromParts("smsto", current.destination, null)
            ).putExtra("sms_body", current.body)
            ScheduledCommunicationEntity.CHANNEL_EMAIL -> Intent(
                Intent.ACTION_SENDTO, Uri.fromParts("mailto", current.destination, null)
            ).putExtra(Intent.EXTRA_SUBJECT, current.subject)
                .putExtra(Intent.EXTRA_TEXT, current.body)
            ScheduledCommunicationEntity.CHANNEL_CALL -> Intent(
                Intent.ACTION_DIAL, Uri.fromParts("tel", current.destination, null)
            )
            else -> return
        }

        try {
            startActivity(target)
            lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    HamrahYarDatabase.getInstance(applicationContext)
                        .scheduledCommunicationDao().markOpened(current.id)
                }
                finish()
            }
        } catch (_: ActivityNotFoundException) {
            error = "برنامه‌ای برای این نوع ارتباط روی گوشی پیدا نشد."
        }
    }

    private fun channelLabel(channel: String): String = when (channel) {
        ScheduledCommunicationEntity.CHANNEL_SMS -> "پیامک"
        ScheduledCommunicationEntity.CHANNEL_EMAIL -> "ایمیل"
        ScheduledCommunicationEntity.CHANNEL_CALL -> "تماس"
        else -> "نامشخص"
    }

    companion object {
        const val EXTRA_COMMUNICATION_ID = "scheduled_communication_id"
    }
}
