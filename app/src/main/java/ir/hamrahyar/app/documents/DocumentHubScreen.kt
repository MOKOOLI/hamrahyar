package ir.hamrahyar.app.documents

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.hamrahyar.app.PersianDatePickerDialog
import ir.hamrahyar.app.calendar.PersianDateFormatter
import ir.hamrahyar.app.data.DocumentEntity
import ir.hamrahyar.app.data.HamrahYarDatabase
import ir.hamrahyar.app.widget.ReminderWidget
import ir.hamrahyar.app.documents.DocumentReminderInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock

@Composable
fun DocumentHubScreen(database: HamrahYarDatabase, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dao = remember(database) { database.documentDao() }
    val documents by dao.observeActive().collectAsState(initial = emptyList())
    val attachmentDao = remember(database) { database.documentAttachmentDao() }
    val attachments by attachmentDao.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var attachmentTarget by remember { mutableStateOf<Long?>(null) }
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val documentId = attachmentTarget
        attachmentTarget = null
        if (uri != null && documentId != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        DocumentAttachmentStore.storageMutex.withLock {
                            val copied = DocumentAttachmentStore.copyFromUri(context, documentId, uri)
                            try {
                                attachmentDao.insert(copied)
                            } catch (error: Throwable) {
                                DocumentAttachmentStore.deletePrivateFile(context, copied)
                                throw error
                            }
                        }
                    }
                }.onSuccess {
                    Toast.makeText(context, "پیوست به‌صورت خصوصی ذخیره شد.", Toast.LENGTH_SHORT).show()
                }.onFailure { error ->
                    Toast.makeText(context, error.message ?: "ذخیره پیوست انجام نشد.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) Toast.makeText(context, "مجوز اعلان داده نشد؛ موعد انقضا در فهرست اسناد باقی می‌ماند.", Toast.LENGTH_LONG).show()
    }
    var search by remember { mutableStateOf("") }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<DocumentEntity?>(null) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("شخصی") }
    var issuer by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var issueAt by remember { mutableStateOf<Long?>(null) }
    var expirationAt by remember { mutableStateOf<Long?>(null) }
    var reminderDays by remember { mutableStateOf("۳۰") }
    var dateTarget by remember { mutableStateOf<String?>(null) }
    var validation by remember { mutableStateOf<String?>(null) }

    fun resetForm() {
        editing = null; title = ""; category = "شخصی"; issuer = ""; number = ""
        notes = ""; issueAt = null; expirationAt = null; reminderDays = "۳۰"
        validation = null; showForm = false
    }
    fun edit(item: DocumentEntity) {
        editing = item; title = item.title; category = item.category; issuer = item.issuer
        number = item.documentNumber; notes = item.notes; issueAt = item.issueAtMillis
        expirationAt = item.expirationAtMillis; reminderDays = DocumentReminderInput.formatPersianDigits(item.reminderDaysBefore)
        validation = null; showForm = true
    }

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("مدیریت اسناد", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("ثبت و پیگیری محلی اسناد شخصی و خانوادگی", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary)
                Text("پیوست‌ها فعلاً در فایل پشتیبان دیتابیس وارد نمی‌شوند.", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error)
            }
            Button(onClick = { resetForm(); showForm = true }) { Text("ثبت سند") }
        }
        OutlinedTextField(search, { search = it }, label = { Text("جست‌وجوی عنوان، دسته یا شماره سند") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        val visible = documents.filter { item ->
            val q = search.trim()
            q.isEmpty() || listOf(item.title, item.category, item.issuer, item.documentNumber)
                .any { value -> value.contains(q, ignoreCase = true) }
        }
        if (visible.isEmpty()) {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (search.isBlank()) "هنوز سندی ثبت نشده است." else "سندی با این عبارت پیدا نشد.",
                        fontWeight = FontWeight.SemiBold)
                    Text("اطلاعات اسناد فقط در پایگاه داده محلی برنامه نگهداری می‌شود.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visible, key = { it.id }) { item ->
                    Card(shape = RoundedCornerShape(15.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(item.title, fontWeight = FontWeight.SemiBold)
                            Text(item.category + if (item.issuer.isBlank()) "" else " • " + item.issuer,
                                style = MaterialTheme.typography.bodySmall)
                            if (item.documentNumber.isNotBlank()) Text("شماره: " + item.documentNumber,
                                style = MaterialTheme.typography.bodySmall)
                            item.expirationAtMillis?.let { expiry ->
                                Text("انقضا: " + PersianDateFormatter.format(expiry, "d MMMM yyyy"),
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            attachments.filter { it.documentId == item.id }.forEach { attachment ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    TextButton(onClick = {
                                        runCatching {
                                            val file = DocumentAttachmentStore.verifyPrivateFile(context, attachment)
                                            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                                            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, attachment.mimeType)
                                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            context.startActivity(intent)
                                        }.onFailure {
                                            Toast.makeText(context, "نمایشگر سازگار برای این فایل پیدا نشد.", Toast.LENGTH_SHORT).show()
                                        }
                                    }) { Text(attachment.displayName) }
                                    TextButton(onClick = {
                                        scope.launch {
                                            runCatching {
                                                withContext(Dispatchers.IO) {
                                                    DocumentAttachmentStore.storageMutex.withLock {
                                                        val deleted = attachmentDao.deleteById(attachment.id)
                                                        if (deleted > 0) {
                                                            DocumentAttachmentStore.deletePrivateFile(context, attachment)
                                                        }
                                                    }
                                                }
                                            }.onFailure {
                                                Toast.makeText(context, "حذف پیوست انجام نشد.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }) { Text("حذف پیوست") }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { attachmentTarget = item.id; attachmentPicker.launch(arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")) }) { Text("افزودن پیوست") }
                                TextButton(onClick = { edit(item) }) { Text("ویرایش") }
                                TextButton(onClick = {
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.IO) { dao.archive(item.id) } }
                                            .onSuccess {
                                    DocumentExpirationScheduler.cancel(context, item.id)
                                    ReminderWidget.refresh(context)
                                    Toast.makeText(context, "سند بایگانی شد.", Toast.LENGTH_SHORT).show()
                                }
                                            .onFailure { Toast.makeText(context, "بایگانی انجام نشد.", Toast.LENGTH_SHORT).show() }
                                    }
                                }) { Text("بایگانی") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        AlertDialog(
            onDismissRequest = { resetForm() },
            title = { Text(if (editing == null) "ثبت سند جدید" else "ویرایش سند") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("عنوان سند") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(category, { category = it }, label = { Text("دسته‌بندی") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(issuer, { issuer = it }, label = { Text("صادرکننده") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(number, { number = it }, label = { Text("شماره سند") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { dateTarget = "issue" }, modifier = Modifier.fillMaxWidth()) {
                        Text(issueAt?.let { value -> "تاریخ صدور: " + PersianDateFormatter.format(value) } ?: "انتخاب تاریخ صدور شمسی")
                    }
                    OutlinedButton(onClick = { dateTarget = "expiration" }, modifier = Modifier.fillMaxWidth()) {
                        Text(expirationAt?.let { value -> "تاریخ انقضا: " + PersianDateFormatter.format(value) } ?: "انتخاب تاریخ انقضای شمسی")
                    }
                    OutlinedTextField(reminderDays, { reminderDays = it.filter(Char::isDigit) },
                        label = { Text("یادآوری چند روز پیش از انقضا؟") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(notes, { notes = it }, label = { Text("یادداشت") }, minLines = 2,
                        modifier = Modifier.fillMaxWidth())
                    validation?.let { message -> Text(message, color = MaterialTheme.colorScheme.error) }
                    Text("فایل‌های PDF و تصویر تا سقف ۲۰ مگابایت در فضای خصوصی برنامه ذخیره می‌شوند.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val days = DocumentReminderInput.parseDaysBefore(reminderDays)
                    if (title.isBlank() || category.isBlank() || days == null) {
                        validation = "عنوان، دسته‌بندی و بازه یادآوری معتبر را وارد کن (۰ تا ۳۶۵ روز)."
                        return@Button
                    }
                    val issued = issueAt
                    val expires = expirationAt
                    if (issued != null && expires != null && expires < issued) {
                        validation = "تاریخ انقضا نمی‌تواند پیش از تاریخ صدور باشد."
                        return@Button
                    }
                    val now = System.currentTimeMillis()
                    val old = editing
                    val document = DocumentEntity(
                        id = old?.id ?: 0L, title = title.trim(), category = category.trim(),
                        issuer = issuer.trim(), documentNumber = number.trim(),
                        issueAtMillis = issued, expirationAtMillis = expires, notes = notes.trim(),
                        reminderDaysBefore = days,
                        expirationReminderNotifiedForMillis = old?.expirationReminderNotifiedForMillis?.takeIf { it == expires },
                        createdAtMillis = old?.createdAtMillis ?: now,
                        updatedAtMillis = now
                    )
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                val savedId = if (old == null) dao.insert(document) else {
                                    dao.update(document)
                                    old.id
                                }
                                dao.findById(savedId)
                            }
                        }.onSuccess { savedDocument ->
                            savedDocument?.let { saved ->
                                DocumentExpirationScheduler.schedule(context, saved)
                                ReminderWidget.refresh(context)
                                if (saved.expirationAtMillis != null && Build.VERSION.SDK_INT >= 33 &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                                    != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            Toast.makeText(context, "اطلاعات سند ذخیره شد.", Toast.LENGTH_SHORT).show()
                            resetForm()
                        }.onFailure { error ->
                            validation = error.message ?: "ذخیره سند انجام نشد."
                        }
                    }
                }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { resetForm() }) { Text("انصراف") } }
        )
    }

    dateTarget?.let { target ->
        PersianDatePickerDialog(
            initialMillis = if (target == "issue") issueAt else expirationAt,
            onDismiss = { dateTarget = null },
            onDateSelected = { selected ->
                if (target == "issue") issueAt = selected else expirationAt = selected
                dateTarget = null
            }
        )
    }
}
