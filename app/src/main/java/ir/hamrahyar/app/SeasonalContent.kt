package ir.hamrahyar.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.hamrahyar.app.calendar.PersianDateFormatter

internal data class InspirationalQuote(
    val text: String,
    val author: String
)

internal val inspirationalQuotes = listOf(
    InspirationalQuote("توانا بود هر که دانا بود؛ ز دانش دل پیر برنا بود.", "فردوسی"),
    InspirationalQuote("بنی‌آدم اعضای یک پیکرند که در آفرینش ز یک گوهرند.", "سعدی"),
    InspirationalQuote("به راه بادیه رفتن به از نشستن باطل؛ که گر مراد نیابم به قدر وسع بکوشم.", "سعدی"),
    InspirationalQuote("نابرده رنج، گنج میسر نمی‌شود؛ مزد آن گرفت جان برادر که کار کرد.", "سعدی"),
    InspirationalQuote("ز نیرو بود مرد را راستی؛ ز سستی کژی زاید و کاستی.", "فردوسی"),
    InspirationalQuote("هر کسی از ظن خود شد یار من؛ از درون من نجست اسرار من.", "مولانا"),
    InspirationalQuote("از محبت تلخ‌ها شیرین شود؛ از محبت مس‌ها زرین شود.", "مولانا"),
    InspirationalQuote("آسایش دو گیتی تفسیر این دو حرف است؛ با دوستان مروت، با دشمنان مدارا.", "حافظ"),
    InspirationalQuote("دوش وقت سحر از غصه نجاتم دادند؛ و اندر آن ظلمت شب آب حیاتم دادند.", "حافظ"),
    InspirationalQuote("چو دخلت نیست، خرج آهسته‌تر کن؛ که می‌گویند ملاحان سرودی.", "سعدی"),
    InspirationalQuote("جهان یادگار است و ما رفتنی؛ به گیتی نماند به جز مردمی.", "فردوسی"),
    InspirationalQuote("این جهان کوه است و فعل ما ندا؛ سوی ما آید نداها را صدا.", "مولانا"),
    InspirationalQuote("هر صبح، فرصتی تازه است برای بهتر ساختن چیزی کوچک.", "سخن همراه‌یار"),
    InspirationalQuote("قدم‌های آرام و پیوسته، راه‌های دور را کوتاه می‌کنند.", "سخن همراه‌یار"),
    InspirationalQuote("قرار نیست همه‌چیز را امروز تمام کنی؛ فقط از قدم بعدی غافل نشو.", "سخن همراه‌یار"),
    InspirationalQuote("به خودت فرصت بده؛ رشد، گاهی بی‌صدا اتفاق می‌افتد.", "سخن همراه‌یار"),
    InspirationalQuote("امروز را با یک تصمیم خوب شروع کن، نه با نگرانی‌های دیروز.", "سخن همراه‌یار"),
    InspirationalQuote("نظم یعنی برای چیزهای مهم زندگی، جا باز کنی.", "سخن همراه‌یار"),
    InspirationalQuote("هر کار بزرگ، روزی با یک شروع کوچک آغاز شده است.", "سخن همراه‌یار"),
    InspirationalQuote("مهربانی با خودت هم بخشی از مسئولیت‌پذیری است.", "سخن همراه‌یار"),
    InspirationalQuote("اگر مسیر سخت شد، دلیل نمی‌شود مقصد ارزشمند نباشد.", "سخن همراه‌یار"),
    InspirationalQuote("پیشرفت را با دیروز خودت بسنج، نه با مسیر دیگران.", "سخن همراه‌یار"),
    InspirationalQuote("برای آرامش بیشتر، گاهی کافی است کار بعدی را روشن کنی.", "سخن همراه‌یار"),
    InspirationalQuote("هر روز، فرصتی برای ساختن عادت‌هایی است که آینده را می‌سازند.", "سخن همراه‌یار"),
    InspirationalQuote("به جای کامل بودن، پیوسته و آگاهانه پیش برو.", "سخن همراه‌یار"),
    InspirationalQuote("یک کار کوچکِ انجام‌شده، از ده برنامهٔ ناتمام ارزشمندتر است.", "سخن همراه‌یار"),
    InspirationalQuote("امید، دیدن امکانِ قدم بعدی در دلِ دشواری‌هاست.", "سخن همراه‌یار"),
    InspirationalQuote("گاهی بهترین برنامه، کمی مکث و دوباره با تمرکز شروع کردن است.", "سخن همراه‌یار"),
    InspirationalQuote("از لحظه‌های ساده مراقبت کن؛ زندگی از همین‌ها ساخته می‌شود.", "سخن همراه‌یار"),
    InspirationalQuote("هر بار که ادامه می‌دهی، به خودت ثابت می‌کنی هنوز امکان هست.", "سخن همراه‌یار")
)

internal fun nextInspirationalQuoteIndex(
    lastIndex: Int,
    quoteCount: Int,
    randomIndex: Int
): Int {
    require(quoteCount > 0) { "quoteCount must be positive" }
    val candidate = randomIndex.coerceIn(0, quoteCount - 1)
    return if (quoteCount > 1 && candidate == lastIndex) (candidate + 1) % quoteCount else candidate
}

internal enum class PersianSeason(
    val title: String,
    val symbol: String
) {
    SPRING("بهار", "🌸"),
    SUMMER("تابستان", "☀️"),
    AUTUMN("پاییز", "🍂"),
    WINTER("زمستان", "❄️")
}

internal fun seasonForPersianMonth(month: Int): PersianSeason = when (month) {
    in 1..3 -> PersianSeason.SPRING
    in 4..6 -> PersianSeason.SUMMER
    in 7..9 -> PersianSeason.AUTUMN
    in 10..12 -> PersianSeason.WINTER
    else -> throw IllegalArgumentException("Persian month must be between 1 and 12")
}

internal fun currentPersianSeason(timestampMillis: Long): PersianSeason {
    val monthText = PersianDateFormatter.format(timestampMillis, "M")
    val normalized = monthText.map { digit ->
        when (digit) {
            in '۰'..'۹' -> ('0'.code + digit.code - '۰'.code).toChar()
            in '٠'..'٩' -> ('0'.code + digit.code - '٠'.code).toChar()
            else -> digit
        }
    }.joinToString("")
    return seasonForPersianMonth(normalized.toIntOrNull() ?: 1)
}

@Composable
internal fun SeasonCornerBadge(season: PersianSeason) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(season.symbol, style = MaterialTheme.typography.titleMedium)
            Text(season.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun SeasonalQuoteCard(quote: InspirationalQuote) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                "جمله‌ای برای شروع امروز",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                "«${quote.text}»",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
            Text(
                quote.author,
                modifier = Modifier.align(Alignment.End),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
