package ir.hamrahyar.app.markets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.hamrahyar.app.calendar.PersianDateFormatter
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MarketHubScreen(modifier: Modifier = Modifier) {
    val today = LocalDate.now()
    val deviceZone = ZoneId.systemDefault()
    val deviceTime = DateTimeFormatter.ofPattern("HH:mm")
    val marketTime = DateTimeFormatter.ofPattern("HH:mm")
    val dateLabel = PersianDateFormatter.format(
        today.atStartOfDay(deviceZone).toInstant().toEpochMilli()
    )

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
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MarketSchedule.supportedMarkets, key = { it.name }) { market ->
                val sessions = MarketSchedule.sessionsFor(market, today)
                Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(market.title, fontWeight = FontWeight.SemiBold)
                        Text("منطقه زمانی بورس: ${market.zoneId.id}", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary)
                        if (sessions.isEmpty()) {
                            Text("طبق الگوی هفتگی، امروز جلسه عادی ندارد.", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            sessions.forEach { session ->
                                val localStart = session.startsAt(today).withZoneSameInstant(deviceZone).format(deviceTime)
                                val localEnd = session.endsAt(today).withZoneSameInstant(deviceZone).format(deviceTime)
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
                    }
                }
            }
        }
    }
}
