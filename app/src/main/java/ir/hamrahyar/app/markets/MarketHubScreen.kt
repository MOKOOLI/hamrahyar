package ir.hamrahyar.app.markets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.hamrahyar.app.calendar.PersianDateFormatter
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MarketHubScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val deviceZone = ZoneId.systemDefault()
    val deviceTime = DateTimeFormatter.ofPattern("HH:mm")
    val marketTime = DateTimeFormatter.ofPattern("HH:mm")
    val dateLabel = PersianDateFormatter.format(
        today.atStartOfDay(deviceZone).toInstant().toEpochMilli()
    )
    var preferences by remember(context) {
        mutableStateOf(MarketAlertSettingsStore.loadAll(context))
    }
    var holidays by remember(context) {
        mutableStateOf(MarketAlertSettingsStore.loadHolidays(context))
    }

    fun update(market: MarketId, updated: MarketAlertPreferences) {
        preferences = preferences + (market to updated)
        MarketAlertSettingsStore.save(context, market, updated)
        MarketAlertSettingsStore.reschedule(context)
    }

    LaunchedEffect(context) {
        MarketAlertSettingsStore.ensureRefreshWorker(context)
        MarketAlertSettingsStore.reschedule(context)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("مرکز بازارهای جهانی", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("امروز: $dateLabel  •  ساعت دستگاه: ${java.time.ZonedDateTime.now(deviceZone).format(deviceTime)}")
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Text(
                "زمان‌ها بر اساس برنامه عادی بورس‌ها هستند. تعطیلات رسمی، تعطیلی اضطراری و جلسات فوق‌العاده هنوز به تقویم زنده متصل نیستند؛ در این موارد اطلاعیه رسمی بورس ملاک است.",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
        Card {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("تنظیم هشدارها", fontWeight = FontWeight.Bold)
                Text("برای هر بورس جداگانه هشدار پیش از شروع، شروع جلسه، پیش از پایان و پایان جلسه را فعال یا غیرفعال کن.",
                    style = MaterialTheme.typography.bodySmall)
                Text("هشدارها برای ۱۴ روز آینده برنامه‌ریزی و با ورود دوباره به این بخش تازه‌سازی می‌شوند. تحویل دقیق دقیقه‌ای توسط اندروید تضمین نمی‌شود.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MarketSchedule.supportedMarkets, key = { it.name }) { market ->
                val marketToday = LocalDate.now(market.zoneId)
                val marketHolidays = holidays[market].orEmpty()
                val isManualHoliday = marketToday in marketHolidays
                val sessions = MarketSchedule.sessionsFor(market, marketToday, marketHolidays)
                val alert = preferences[market] ?: MarketAlertPreferences()
                Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(market.title, fontWeight = FontWeight.SemiBold)
                        Text("تاریخ محلی بورس: $marketToday", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary)
                        Text("منطقه زمانی بورس: ${market.zoneId.id}", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary)
                        if (isManualHoliday) {
                            Text("برای امروز تعطیلی استثنایی ثبت شده است.", style = MaterialTheme.typography.bodyMedium)
                        } else if (sessions.isEmpty()) {
                            Text("طبق الگوی هفتگی، امروز جلسه عادی ندارد.", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            sessions.forEach { session ->
                                val localStart = session.startsAt(marketToday).withZoneSameInstant(deviceZone).format(deviceTime)
                                val localEnd = session.endsAt(marketToday).withZoneSameInstant(deviceZone).format(deviceTime)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(session.phase.label, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${session.start.format(marketTime)} تا ${session.end.format(marketTime)}  |  ساعت شما: $localStart تا $localEnd",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                        Text("هشدارهای این بورس", fontWeight = FontWeight.Medium)
                        AdvanceAlertPicker("پیش از شروع", alert.preOpenMinutes) {
                            update(market, alert.copy(preOpenMinutes = it))
                        }
                        AlertToggle("شروع هر جلسه", alert.notifySessionOpen) {
                            update(market, alert.copy(notifySessionOpen = it))
                        }
                        AdvanceAlertPicker("پیش از پایان", alert.preCloseMinutes) {
                            update(market, alert.copy(preCloseMinutes = it))
                        }
                        AlertToggle("پایان هر جلسه", alert.notifySessionClose) {
                            update(market, alert.copy(notifySessionClose = it))
                        }
                        HolidayEditor(
                            market = market,
                            dates = holidays[market].orEmpty(),
                            onAdd = { date ->
                                MarketAlertSettingsStore.addHoliday(context, market, date)
                                holidays = MarketAlertSettingsStore.loadHolidays(context)
                            },
                            onRemove = { date ->
                                MarketAlertSettingsStore.removeHoliday(context, market, date)
                                holidays = MarketAlertSettingsStore.loadHolidays(context)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdvanceAlertPicker(
    label: String,
    selectedMinutes: Int?,
    onSelect: (Int?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf<Int?>(null, 5, 10, 15, 30, 60)
    val selectedLabel = selectedMinutes?.let { "$it دقیقه" } ?: "خاموش"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Box {
            TextButton(onClick = { expanded = true }) {
                Text(selectedLabel)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option?.let { "$it دقیقه" } ?: "خاموش") },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun HolidayEditor(
    market: MarketId,
    dates: Set<LocalDate>,
    onAdd: (LocalDate) -> Unit,
    onRemove: (LocalDate) -> Unit
) {
    var draft by remember(market) { mutableStateOf("") }
    val parsedDate = remember(draft) {
        runCatching { LocalDate.parse(draft.trim()) }.getOrNull()
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("تعطیلی استثنایی این بورس", fontWeight = FontWeight.Medium)
        Text(
            "تاریخ را میلادی و با قالب YYYY-MM-DD وارد کن. این تاریخ فقط برای همین بورس اعمال می‌شود.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary
        )
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("مثلاً 2027-01-01") },
            isError = draft.isNotBlank() && parsedDate == null
        )
        Button(
            onClick = {
                parsedDate?.let(onAdd)
                draft = ""
            },
            enabled = parsedDate != null && parsedDate !in dates
        ) {
            Text("ثبت تعطیلی")
        }
        dates.sorted().forEach { date ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(date.toString(), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { onRemove(date) }) { Text("حذف") }
            }
        }
    }
}
