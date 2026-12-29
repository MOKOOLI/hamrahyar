package ir.hamrahyar.app.vehicles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.hamrahyar.app.calendar.PersianDateFormatter
import ir.hamrahyar.app.data.HamrahYarDatabase
import ir.hamrahyar.app.data.VehicleEntity
import ir.hamrahyar.app.data.VehicleMaintenanceEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun VehicleHubScreen(database: HamrahYarDatabase, onBack: () -> Unit) {
    val dao = database.vehicleDao()
    val vehicles by dao.observeActiveVehicles().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val dialogFormMaxHeight = (LocalConfiguration.current.screenHeightDp * 0.58f).dp
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var showVehicleForm by remember { mutableStateOf(false) }
    var showOdometerForm by remember { mutableStateOf(false) }
    var showMaintenanceForm by remember { mutableStateOf(false) }
    var vehicleName by remember { mutableStateOf("") }
    var make by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var plate by remember { mutableStateOf("") }
    var initialKm by remember { mutableStateOf("0") }
    var readingKm by remember { mutableStateOf("") }
    var readingNote by remember { mutableStateOf("") }
    var serviceTitle by remember { mutableStateOf("") }
    var serviceCategory by remember { mutableStateOf("سرویس دوره‌ای") }
    var serviceAmount by remember { mutableStateOf("") }
    var serviceDueKm by remember { mutableStateOf("") }
    var serviceNotes by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var operationBusy by remember { mutableStateOf(false) }
    var operationMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(vehicles) {
        if (selectedId == null || vehicles.none { it.id == selectedId }) {
            selectedId = vehicles.firstOrNull()?.id
        }
    }
    val selected = vehicles.firstOrNull { it.id == selectedId }
    val history by dao.observeOdometerHistory(selected?.id ?: -1L).collectAsState(initial = emptyList())
    val maintenance by dao.observeMaintenance(selected?.id ?: -1L).collectAsState(initial = emptyList())

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("مدیریت خودرو", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("بازگشت") }
        }
        operationMessage?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = {
                formError = null
                showVehicleForm = true
            }, modifier = Modifier.weight(1f)) { Text("خودرو") }
            OutlinedButton(enabled = selected != null, onClick = {
                formError = null
                readingKm = selected?.currentOdometerKm?.toString() ?: ""
                readingNote = ""
                showOdometerForm = true
            }, modifier = Modifier.weight(1f)) { Text("کیلومتر") }
            OutlinedButton(enabled = selected != null, onClick = {
                formError = null
                showMaintenanceForm = true
            }, modifier = Modifier.weight(1f)) { Text("سرویس") }
        }
        if (vehicles.isEmpty()) {
            Card(shape = RoundedCornerShape(16.dp)) {
                Text("هنوز خودرویی ثبت نشده است. اطلاعات خودرو را اضافه کن تا تاریخچه کارکرد و سرویس‌ها را نگهداری کنی.",
                    modifier = Modifier.padding(16.dp))
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("خودروهای من", style = MaterialTheme.typography.titleMedium) }
                items(vehicles, key = { it.id }) { vehicle ->
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(vehicle.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(listOf(vehicle.make, vehicle.model, vehicle.modelYear?.toString().orEmpty())
                                    .filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall)
                                Text("کارکرد: ${vehicle.currentOdometerKm.toPersianDigits()} کیلومتر",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                if (vehicle.plateNumber.isNotBlank()) Text("پلاک: ${vehicle.plateNumber}", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { selectedId = vehicle.id }) {
                                Text(if (selectedId == vehicle.id) "انتخاب‌شده" else "انتخاب")
                            }
                        }
                    }
                }
                if (selected != null) {
                    item { Text("تاریخچه کارکرد — ${selected.displayName}", style = MaterialTheme.typography.titleMedium) }
                    if (history.isEmpty()) item { Text("هنوز کیلومتری ثبت نشده است.") }
                    items(history, key = { "odo-${it.id}" }) { entry ->
                        Card(shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text("${entry.odometerKm.toPersianDigits()} کیلومتر")
                                if (entry.note.isNotBlank()) Text(entry.note, style = MaterialTheme.typography.bodySmall)
                                Text(PersianDateFormatter.format(entry.recordedAtMillis), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    item { Text("سرویس‌ها و تعمیرات", style = MaterialTheme.typography.titleMedium) }
                    if (maintenance.isEmpty()) item { Text("هنوز سرویس یا تعمیری ثبت نشده است.") }
                    items(maintenance, key = { "service-${it.id}" }) { item ->
                        MaintenanceCard(item = item, currentOdometerKm = selected.currentOdometerKm, onRecordExpense = {
                            scope.launch {
                                operationBusy = true
                                operationMessage = null
                                try {
                                    val recorded = withContext(Dispatchers.IO) {
                                        database.recordVehicleMaintenanceExpense(item.id)
                                    }
                                    operationMessage = if (recorded) "هزینه با موفقیت در دفتر مالی ثبت شد."
                                        else "هزینه ثبت نشد؛ ممکن است قبلاً ثبت شده یا مبلغ/خودرو معتبر نباشد."
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    operationMessage = "ثبت هزینه ناموفق بود. اطلاعات قبلی حفظ شده‌اند؛ دوباره تلاش کن."
                                } finally {
                                    operationBusy = false
                                }
                            }
                        }, busy = operationBusy)
                    }
                }
            }
        }
    }

    if (showVehicleForm) {
        AlertDialog(onDismissRequest = { if (!operationBusy) showVehicleForm = false },
            title = { Text("افزودن خودرو") },
            text = {
                Column(modifier = Modifier.heightIn(max = dialogFormMaxHeight).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(vehicleName, { vehicleName = it }, label = { Text("نام نمایشی خودرو") }, singleLine = true)
                    OutlinedTextField(make, { make = it }, label = { Text("سازنده") }, singleLine = true)
                    OutlinedTextField(model, { model = it }, label = { Text("مدل") }, singleLine = true)
                    OutlinedTextField(year, { year = it.normalizeDigits().filter(Char::isDigit) }, label = { Text("سال ساخت") }, singleLine = true)
                    OutlinedTextField(plate, { plate = it }, label = { Text("شماره پلاک") }, singleLine = true)
                    OutlinedTextField(initialKm, { initialKm = it.normalizeDigits().filter(Char::isDigit) }, label = { Text("کارکرد فعلی (کیلومتر)") }, singleLine = true)
                    formError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(enabled = !operationBusy && vehicleName.isNotBlank() && (initialKm.toLongOrNull() ?: -1L) >= 0L,
                    onClick = {
                        scope.launch {
                            operationBusy = true
                            formError = null
                            try {
                                val id = withContext(Dispatchers.IO) {
                                    database.createVehicle(VehicleEntity(displayName = vehicleName.trim(),
                                        make = make.trim(), model = model.trim(), modelYear = year.toIntOrNull(),
                                        plateNumber = plate.trim(), currentOdometerKm = initialKm.toLongOrNull() ?: 0L))
                                }
                                selectedId = id
                                vehicleName = ""; make = ""; model = ""; year = ""; plate = ""; initialKm = "0"
                                showVehicleForm = false
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                formError = "ذخیره خودرو انجام نشد. اطلاعات واردشده پاک نشده‌اند؛ دوباره تلاش کن."
                            } finally {
                                operationBusy = false
                            }
                        }
                    }) { Text(if (operationBusy) "در حال ذخیره…" else "ذخیره خودرو") }
            },
            dismissButton = { TextButton(enabled = !operationBusy, onClick = { showVehicleForm = false }) { Text("انصراف") } })
    }

    if (showOdometerForm && selected != null) {
        AlertDialog(onDismissRequest = { if (!operationBusy) showOdometerForm = false },
            title = { Text("ثبت کیلومتر جدید") },
            text = {
                Column(modifier = Modifier.heightIn(max = dialogFormMaxHeight).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(readingKm, { readingKm = it.normalizeDigits().filter(Char::isDigit) },
                        label = { Text("کیلومتر فعلی") }, singleLine = true)
                    OutlinedTextField(readingNote, { readingNote = it }, label = { Text("یادداشت (اختیاری)") })
                    Text("عدد جدید نباید از کارکرد قبلی کمتر باشد.", style = MaterialTheme.typography.bodySmall)
                    formError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(enabled = !operationBusy && (readingKm.toLongOrNull() ?: -1L) >= selected.currentOdometerKm,
                    onClick = {
                        scope.launch {
                            operationBusy = true
                            formError = null
                            try {
                                val saved = withContext(Dispatchers.IO) {
                                    database.addVehicleOdometerReading(selected.id, readingKm.toLongOrNull() ?: selected.currentOdometerKm, note = readingNote)
                                }
                                if (saved) showOdometerForm = false
                                else formError = "کارکرد ثبت نشد؛ مقدار جدید باید معتبر و کمتر از کارکرد ثبت‌شده نباشد."
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                formError = "ثبت کیلومتر ناموفق بود. اطلاعات واردشده حفظ شده‌اند."
                            } finally {
                                operationBusy = false
                            }
                        }
                    }) { Text(if (operationBusy) "در حال ثبت…" else "ثبت کارکرد") }
            },
            dismissButton = { TextButton(enabled = !operationBusy, onClick = { showOdometerForm = false }) { Text("انصراف") } })
    }

    if (showMaintenanceForm && selected != null) {
        AlertDialog(onDismissRequest = { if (!operationBusy) showMaintenanceForm = false },
            title = { Text("ثبت سرویس یا تعمیر") },
            text = {
                Column(modifier = Modifier.heightIn(max = dialogFormMaxHeight).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(serviceTitle, { serviceTitle = it }, label = { Text("عنوان سرویس یا تعمیر") }, singleLine = true)
                    OutlinedTextField(serviceCategory, { serviceCategory = it }, label = { Text("دسته‌بندی") }, singleLine = true)
                    OutlinedTextField(serviceAmount, { serviceAmount = it.normalizeDigits().filter(Char::isDigit) },
                        label = { Text("هزینه به تومان (اختیاری)") }, singleLine = true)
                    OutlinedTextField(serviceDueKm, { serviceDueKm = it.normalizeDigits().filter(Char::isDigit) },
                        label = { Text("یادآوری در کیلومتر (اختیاری)") }, singleLine = true)
                    OutlinedTextField(serviceNotes, { serviceNotes = it }, label = { Text("توضیحات") }, minLines = 2)
                    formError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(enabled = !operationBusy && serviceTitle.isNotBlank() &&
                    (serviceAmount.isBlank() || (serviceAmount.toLongOrNull() ?: 0L) > 0L) &&
                    (serviceDueKm.isBlank() || serviceDueKm.toLongOrNull() != null),
                    onClick = {
                        scope.launch {
                            operationBusy = true
                            formError = null
                            try {
                                val record = VehicleMaintenanceEntity(vehicleId = selected.id, title = serviceTitle.trim(),
                                    category = serviceCategory.trim().ifBlank { "سرویس" },
                                    performedAtMillis = System.currentTimeMillis(), odometerKm = selected.currentOdometerKm,
                                    amountToman = serviceAmount.toLongOrNull(), dueOdometerKm = serviceDueKm.toLongOrNull(),
                                    notes = serviceNotes.trim())
                                withContext(Dispatchers.IO) { dao.insertMaintenance(record) }
                                serviceTitle = ""; serviceCategory = "سرویس دوره‌ای"; serviceAmount = ""; serviceDueKm = ""; serviceNotes = ""
                                showMaintenanceForm = false
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                formError = "ذخیره سابقه ناموفق بود. اطلاعات واردشده حفظ شده‌اند؛ دوباره تلاش کن."
                            } finally {
                                operationBusy = false
                            }
                        }
                    }) { Text(if (operationBusy) "در حال ذخیره…" else "ذخیره سابقه") }
            },
            dismissButton = { TextButton(enabled = !operationBusy, onClick = { showMaintenanceForm = false }) { Text("انصراف") } })
    }
}

@Composable
private fun MaintenanceCard(item: VehicleMaintenanceEntity, currentOdometerKm: Long, onRecordExpense: () -> Unit, busy: Boolean) {
    Card(shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall)
            Text(item.category, style = MaterialTheme.typography.bodySmall)
            item.odometerKm?.let { Text("کارکرد هنگام انجام: ${it.toPersianDigits()} کیلومتر", style = MaterialTheme.typography.bodySmall) }
            item.amountToman?.let { Text("هزینه: ${it.toPersianDigits()} تومان", style = MaterialTheme.typography.bodySmall) }
            item.dueOdometerKm?.let { dueKm ->
                val dueStatus = VehicleMaintenanceStatus.evaluate(currentOdometerKm, dueKm)
                if (dueStatus.isDue) {
                    Text("موعد سرویس فرا رسیده یا گذشته است.", color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("موعد بعدی: ${dueKm.toPersianDigits()} کیلومتر — ${dueStatus.remainingKm?.toPersianDigits()} کیلومتر باقی‌مانده",
                        color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (item.notes.isNotBlank()) Text(item.notes, style = MaterialTheme.typography.bodySmall)
            if (item.amountToman != null && item.amountToman > 0L) {
                TextButton(enabled = item.financialExpenseId == null && !busy, onClick = onRecordExpense) {
                    Text(if (item.financialExpenseId == null) "ثبت هزینه در دفتر مالی" else "هزینه در دفتر مالی ثبت شده")
                }
            }
        }
    }
}

private fun String.normalizeDigits(): String = map { c ->
    when (c) {
        in '۰'..'۹' -> ('0'.code + c.code - '۰'.code).toChar()
        in '٠'..'٩' -> ('0'.code + c.code - '٠'.code).toChar()
        else -> c
    }
}.joinToString("")

private fun Long.toPersianDigits(): String = toString().map { c ->
    if (c in '0'..'9') ('۰'.code + c.code - '0'.code).toChar() else c
}.joinToString("")
