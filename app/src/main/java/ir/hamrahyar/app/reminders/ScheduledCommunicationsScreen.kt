package ir.hamrahyar.app.reminders

import android.widget.Toast
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.hamrahyar.app.PersianDatePickerDialog
import ir.hamrahyar.app.calendar.PersianDateFormatter
import ir.hamrahyar.app.data.HamrahYarDatabase
import ir.hamrahyar.app.data.ScheduledCommunicationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.util.Calendar

@Composable
fun ScheduledCommunicationsScreen(
    database: HamrahYarDatabase,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val manager = remember(context, database) {
        ScheduledCommunicationManager(context.applicationContext, database)
    }
    val communications by database.scheduledCommunicationDao()
        .observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ScheduledCommunicationEntity?>(null) }
    var recipientName by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf(ScheduledCommunicationEntity.CHANNEL_SMS) }
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var scheduledAtMillis by remember { mutableStateOf(System.currentTimeMillis() + 3_600_000L) }
    var showDatePicker by remember { mutableStateOf(false) }
    var channelMenu by remember { mutableStateOf(false) }
    var validationMessage by remember { mutableStateOf<String?>(null) }

    fun resetForm() {
        editing = null
        recipientName = ""
        destination = ""
        channel = ScheduledCommunicationEntity.CHANNEL_SMS
        subject = ""
        body = ""
        scheduledAtMillis = System.currentTimeMillis() + 3_600_000L
        validationMessage = null
        showForm = false
    }

    fun beginEdit(item: ScheduledCommunicationEntity) {
        editing = item
        recipientName = item.recipientName
        destination = item.destination
        channel = item.channel
        subject = item.subject
        body = item.body
        scheduledAtMillis = item.scheduledAtMillis
        validationMessage = null
        showForm = true
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("ارتباطات زمان‌بندی‌شده", style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold)
                Text("یادآوری تماس، پیامک و ایمیل؛ اقدام نهایی همیشه با تأیید خودت انجام می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary)
            }
            Button(onClick = {
                resetForm()
                showForm = true
            }) { Text("افزودن") }
        }

        if (communications.isEmpty()) {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("هنوز ارتباطی زمان‌بندی نشده است.", fontWeight = FontWeight.SemiBold)
                    Text("می‌توانی یک تماس، پیامک یا ایمیل را برای زمان مشخصی یادآوری کنی.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(communications, key = { it.id }) { item ->
                    Card(shape = RoundedCornerShape(15.dp)) {
                        Column(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.recipientName, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f))
                                Text(statusLabel(item.status), color = statusColor(item.status),
                                    style = MaterialTheme.typography.labelMedium)
                            }
                            Text("${channelLabel(item.channel)} • ${item.destination}",
                                style = MaterialTheme.typography.bodySmall)
                            Text(PersianDateFormatter.format(item.scheduledAtMillis, "EEEE، d MMMM yyyy") +
                                " • " + formatPersianTime(item.scheduledAtMillis),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodySmall)
                            if (item.subject.isNotBlank()) Text("موضوع: " + item.subject)
                            if (item.body.isNotBlank()) Text(item.body, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                if (item.status == ScheduledCommunicationEntity.STATUS_SCHEDULED) {
                                    TextButton(onClick = { beginEdit(item) }) { Text("ویرایش") }
                                    TextButton(onClick = {
                                        scope.launch {
                                            runCatching { withContext(Dispatchers.IO) { manager.cancel(item.id) } }
                                                .onSuccess { Toast.makeText(context, "یادآوری لغو شد.", Toast.LENGTH_SHORT).show() }
                                                .onFailure { Toast.makeText(context, "لغو انجام نشد: ${it.message}", Toast.LENGTH_LONG).show() }
                                        }
                                    }) { Text("لغو") }
                                } else if (item.status == ScheduledCommunicationEntity.STATUS_DUE ||
                                    item.status == ScheduledCommunicationEntity.STATUS_OPENED
                                ) {
                                    TextButton(onClick = {
                                        scope.launch {
                                            runCatching { withContext(Dispatchers.IO) { manager.complete(item.id) } }
                                                .onSuccess { Toast.makeText(context, "به‌عنوان انجام‌شده ثبت شد.", Toast.LENGTH_SHORT).show() }
                                                .onFailure { Toast.makeText(context, "ثبت وضعیت انجام نشد.", Toast.LENGTH_SHORT).show() }
                                        }
                                    }) { Text("انجام شد") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        PersianDatePickerDialog(
            initialMillis = scheduledAtMillis,
            minimumMillis = System.currentTimeMillis(),
            onDismiss = { showDatePicker = false },
            onDateSelected = { selected ->
                val previous = Calendar.getInstance().apply { timeInMillis = scheduledAtMillis }
                scheduledAtMillis = Calendar.getInstance().apply {
                    timeInMillis = selected
                    set(Calendar.HOUR_OF_DAY, previous.get(Calendar.HOUR_OF_DAY))
                    set(Calendar.MINUTE, previous.get(Calendar.MINUTE))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                showDatePicker = false
            }
        )
    }

    if (showForm) {
        AlertDialog(
            onDismissRequest = { resetForm() },
            title = { Text(if (editing == null) "زمان‌بندی ارتباط" else "ویرایش ارتباط") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = recipientName,
                        onValueChange = { recipientName = it },
                        label = { Text("نام مخاطب") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = destination,
                        onValueChange = { destination = it.trimStart() },
                        label = { Text(if (channel == ScheduledCommunicationEntity.CHANNEL_EMAIL) "نشانی ایمیل" else "شماره تلفن") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column {
                        OutlinedButton(onClick = { channelMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("روش ارتباط: ${channelLabel(channel)}")
                        }
                        DropdownMenu(expanded = channelMenu, onDismissRequest = { channelMenu = false }) {
                            listOf(
                                ScheduledCommunicationEntity.CHANNEL_SMS,
                                ScheduledCommunicationEntity.CHANNEL_EMAIL,
                                ScheduledCommunicationEntity.CHANNEL_CALL
                            ).forEach { option ->
                                DropdownMenuItem(text = { Text(channelLabel(option)) }, onClick = {
                                    channel = option
                                    if (option == ScheduledCommunicationEntity.CHANNEL_CALL) {
                                        subject = ""
                                        body = ""
                                    }
                                    if (option == ScheduledCommunicationEntity.CHANNEL_SMS) subject = ""
                                    channelMenu = false
                                })
                            }
                        }
                    }
                    if (channel != ScheduledCommunicationEntity.CHANNEL_CALL) {
                        if (channel == ScheduledCommunicationEntity.CHANNEL_EMAIL) {
                            OutlinedTextField(
                                value = subject,
                                onValueChange = { subject = it },
                                label = { Text("موضوع ایمیل") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        OutlinedTextField(
                            value = body,
                            onValueChange = { body = it },
                            label = { Text(if (channel == ScheduledCommunicationEntity.CHANNEL_SMS) "متن پیامک" else "متن ایمیل") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("تاریخ شمسی: " + PersianDateFormatter.format(scheduledAtMillis))
                    }
                    OutlinedButton(onClick = {
                        val base = Calendar.getInstance().apply { timeInMillis = scheduledAtMillis }
                        TimePickerDialog(context, { _, hour, minute ->
                            scheduledAtMillis = Calendar.getInstance().apply {
                                timeInMillis = scheduledAtMillis
                                set(Calendar.HOUR_OF_DAY, hour)
                                set(Calendar.MINUTE, minute)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }.timeInMillis
                        }, base.get(Calendar.HOUR_OF_DAY), base.get(Calendar.MINUTE), true).show()
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("ساعت: " + formatPersianTime(scheduledAtMillis))
                    }
                    Text("تاریخ با انتخاب‌گر شمسی و ساعت با قالب ۲۴ساعته ثبت می‌شود.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary)
                    validationMessage?.let {
                        Text(it, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val parsedTime = scheduledAtMillis
                    if (parsedTime <= System.currentTimeMillis()) {
                        validationMessage = "زمان یادآوری باید در آینده باشد."
                        return@Button
                    }
                    val draft = ScheduledCommunicationEntity(
                        recipientName = recipientName.trim(),
                        destination = destination.trim(),
                        channel = channel,
                        subject = subject.trim(),
                        body = body.trim(),
                        scheduledAtMillis = parsedTime,
                        timeZoneId = ZoneId.systemDefault().id
                    )
                    val current = editing
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                if (current == null) manager.create(draft)
                                else manager.update(current.id, draft)
                            }
                        }.onSuccess {
                            Toast.makeText(context,
                                if (current == null) "ارتباط زمان‌بندی شد." else "تغییرات ذخیره شد.",
                                Toast.LENGTH_SHORT).show()
                            resetForm()
                        }.onFailure {
                            validationMessage = it.message ?: "ذخیره‌سازی انجام نشد."
                        }
                    }
                }) { Text(if (editing == null) "ذخیره و زمان‌بندی" else "ذخیره تغییرات") }
            },
            dismissButton = {
                TextButton(onClick = { resetForm() }) { Text("انصراف") }
            }
        )
    }
}

private fun channelLabel(channel: String): String = when (channel) {
    ScheduledCommunicationEntity.CHANNEL_SMS -> "پیامک"
    ScheduledCommunicationEntity.CHANNEL_EMAIL -> "ایمیل"
    ScheduledCommunicationEntity.CHANNEL_CALL -> "تماس تلفنی"
    else -> "نامشخص"
}

private fun statusLabel(status: String): String = when (status) {
    ScheduledCommunicationEntity.STATUS_SCHEDULED -> "زمان‌بندی‌شده"
    ScheduledCommunicationEntity.STATUS_DUE -> "موعد رسیده"
    ScheduledCommunicationEntity.STATUS_OPENED -> "بازشده"
    ScheduledCommunicationEntity.STATUS_COMPLETED -> "انجام‌شده"
    ScheduledCommunicationEntity.STATUS_CANCELLED -> "لغوشده"
    else -> status
}

@Composable
private fun statusColor(status: String) = when (status) {
    ScheduledCommunicationEntity.STATUS_COMPLETED -> MaterialTheme.colorScheme.primary
    ScheduledCommunicationEntity.STATUS_CANCELLED -> MaterialTheme.colorScheme.outline
    ScheduledCommunicationEntity.STATUS_DUE -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.secondary
}

private fun formatPersianTime(timestampMillis: Long): String =
    java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(timestampMillis))
        .map { ch -> if (ch in '0'..'9') ('۰'.code + ch.code - '0'.code).toChar() else ch }
        .joinToString("")
