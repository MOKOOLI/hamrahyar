package ir.hamrahyar.app

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.hamrahyar.app.reminders.ExactAlarm
import ir.hamrahyar.app.reminders.ReminderScheduler

private val forgotten = listOf(
    "🚗 تمدید بیمه شخص ثالث", "🔧 معاینه فنی خودرو", "🛢 تعویض روغن خودرو",
    "🛂 تمدید گذرنامه", "🪪 تمدید گواهینامه و کارت ملی", "🧾 سررسید چک",
    "🏠 اجاره و شارژ ساختمان", "💳 تمدید اشتراک‌ها", "🩺 چکاپ سالانه",
    "🦷 نوبت دندان‌پزشکی", "💧 تعویض فیلتر تصفیه آب", "🪥 تعویض مسواک",
    "🎂 تبریک تولد عزیزان", "📱 پشتیبان‌گیری از گوشی", "🌱 آب دادن گل‌ها"
)

@Composable
fun ForgottenRemindersCard(onPick: (String) -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF087F72), Color(0xFF4A5AA8))))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("یادت نره!", color = Color.White, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(forgotten) { item ->
                Text(
                    item, color = Color(0xFF0B3D38),
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(Color.White).clickable { onPick(item) }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }
        if (!ExactAlarm.allowed(context)) {
            TextButton(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                )
            }) { Text("برای زنگ سر وقت، آلارم دقیق را فعال کن", color = Color.White) }
        }
        TextButton(onClick = {
            // Keep the one-off test reminder isolated from persisted task IDs and other alarms.
            val testReminderId = System.currentTimeMillis()
            ReminderScheduler.schedule(context, testReminderId, "آزمایش یادآور", testReminderId + 60_000L)
            Toast.makeText(context, "یک دقیقه دیگر باید اعلان ببینی. اعلان‌ها را روشن نگه دار.", Toast.LENGTH_LONG).show()
        }) { Text("آزمایش یادآور", color = Color.White) }
    }
}
