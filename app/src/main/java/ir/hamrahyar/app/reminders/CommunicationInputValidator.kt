package ir.hamrahyar.app.reminders

import ir.hamrahyar.app.data.ScheduledCommunicationEntity
import java.time.DateTimeException
import java.time.ZoneId

/** Pure validation for local communication drafts; performs no network or device actions. */
object CommunicationInputValidator {
    fun validate(item: ScheduledCommunicationEntity): String? {
        if (item.recipientName.isBlank() || item.recipientName.length > 80) {
            return "نام مخاطب باید بین ۱ تا ۸۰ نویسه باشد."
        }
        if (item.destination.isBlank() || item.destination.length > 254) {
            return "مقصد ارتباط معتبر نیست."
        }
        if (item.scheduledAtMillis <= 0L) return "زمان یادآوری معتبر نیست."
        try {
            ZoneId.of(item.timeZoneId)
        } catch (_: DateTimeException) {
            return "منطقه زمانی معتبر نیست."
        }

        return when (item.channel) {
            ScheduledCommunicationEntity.CHANNEL_SMS -> {
                if (!isPhone(item.destination)) "شماره تلفن معتبر نیست."
                else if (item.body.isBlank() || item.body.length > 1600) "متن پیامک باید بین ۱ تا ۱۶۰۰ نویسه باشد."
                else if (item.subject.isNotBlank()) "پیامک موضوع جداگانه ندارد."
                else null
            }
            ScheduledCommunicationEntity.CHANNEL_EMAIL -> {
                if (!EMAIL.matches(item.destination)) "نشانی ایمیل معتبر نیست."
                else if (item.subject.length > 150 || item.body.length > 10000) "موضوع یا متن ایمیل بیش از حد طولانی است."
                else if (item.subject.isBlank() && item.body.isBlank()) "موضوع یا متن ایمیل را وارد کنید."
                else null
            }
            ScheduledCommunicationEntity.CHANNEL_CALL -> {
                if (!isPhone(item.destination)) "شماره تلفن معتبر نیست."
                else if (item.subject.isNotBlank() || item.body.isNotBlank()) "برای یادآوری تماس، متن یا موضوع لازم نیست."
                else null
            }
            else -> "روش ارتباط پشتیبانی نمی‌شود."
        }
    }

    private fun isPhone(value: String): Boolean {
        if (!PHONE.matches(value)) return false
        val digits = value.count { it.isDigit() }
        return digits in 7..15
    }

    private val PHONE = Regex("^[+0-9][0-9 ()-]{5,22}$")
    private val EMAIL = Regex("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$", RegexOption.IGNORE_CASE)
}
