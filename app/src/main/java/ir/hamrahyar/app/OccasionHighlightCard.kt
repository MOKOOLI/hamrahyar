package ir.hamrahyar.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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

private data class LocalOccasion(
    val title: String,
    val symbol: String,
    val greeting: String
)

/**
 * A small, fully offline set of culturally relevant fixed-date occasions.
 * Persian dates come from Android ICU's Persian calendar; international dates
 * use the device's local Gregorian date.
 */
private fun occasionForToday(): LocalOccasion? {
    val now = System.currentTimeMillis()
    val persianDate = PersianDateFormatter.format(now, "M-d").map { digit ->
        when (digit) {
            in '۰'..'۹' -> ('0'.code + digit.code - '۰'.code).toChar()
            in '٠'..'٩' -> ('0'.code + digit.code - '٠'.code).toChar()
            else -> digit
        }
    }.joinToString("")
    val persianOccasion = when (persianDate) {
        "1-1" -> LocalOccasion("نوروز", "🌱🌸", "سال نو مبارک! سالی سرشار از سلامتی و اتفاق‌های خوب داشته باشی.")
        "1-2", "1-3" -> LocalOccasion("روزهای آغاز نوروز", "🌷🪻", "بهار و روزهای تازه بر تو مبارک.")
        "1-13" -> LocalOccasion("سیزده‌بدر", "🌿🧺", "روز طبیعت مبارک؛ زمانی برای نفس تازه کردن.")
        "7-16" -> LocalOccasion("مهرگان", "🍎🍂", "جشن مهر و دوستی مبارک.")
        "9-30" -> LocalOccasion("شب یلدا", "🍉❤️", "یلدایت گرم و دلنشین؛ بلندترین شب سال در کنار عزیزانت خوش بگذرد.")
        else -> null
    }
    if (persianOccasion != null) return persianOccasion

    val today = LocalDate.now()
    return when (today.monthValue to today.dayOfMonth) {
        12 to 24 -> LocalOccasion("شب کریسمس", "🎄✨", "شب کریسمس مبارک؛ آرزوی آرامش و شادی برایت داریم.")
        12 to 25 -> LocalOccasion("کریسمس", "🎅🎁", "کریسمس مبارک؛ روزهایی سرشار از مهربانی و شادی داشته باشی.")
        12 to 31 -> LocalOccasion("شب سال نو میلادی", "🎆🥂", "برای سال تازه، شروع‌های زیبا و روزهای روشن آرزو می‌کنیم.")
        1 to 1 -> LocalOccasion("سال نو میلادی", "🎉🌟", "سال نو مبارک! سالی پر از سلامتی و موفقیت داشته باشی.")
        2 to 14 -> LocalOccasion("روز عشق", "💝🌹", "روز عشق و مهربانی مبارک؛ محبت را با عزیزانت قسمت کن.")
        3 to 8 -> LocalOccasion("روز جهانی زن", "🌷💜", "روز جهانی زن گرامی باد.")
        4 to 1 -> LocalOccasion("روز شوخی آوریل", "🤹😄", "امروز را با لبخند و شوخی‌های بی‌آزار شروع کن.")
        4 to 22 -> LocalOccasion("روز زمین", "🌍🌱", "زمین خانهٔ مشترک ماست؛ امروز یک قدم برای مراقبت از آن بردار.")
        5 to 1 -> LocalOccasion("روز جهانی کارگر", "🛠️🌼", "قدردان تلاش و زحمت همهٔ انسان‌های پرتلاش هستیم.")
        6 to 5 -> LocalOccasion("روز جهانی محیط زیست", "🌳💚", "با یک انتخاب کوچک، به زمین مهربانی کنیم.")
        10 to 31 -> LocalOccasion("هالووین", "🎃🦇", "هالووین مبارک؛ روزی پر از سرگرمی و خیال‌پردازی داشته باشی.")
        else -> null
    }
}

@Composable
fun OccasionHighlightCard() {
    val occasion = occasionForToday() ?: return
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text("حال‌وهوای امروز", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text("${occasion.symbol}  ${occasion.title}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(occasion.greeting,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}
