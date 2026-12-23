package ir.hamrahyar.app.reminders

import ir.hamrahyar.app.data.ScheduledCommunicationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommunicationInputValidatorTest {
    private fun draft(
        channel: String,
        destination: String,
        subject: String = "",
        body: String = ""
    ) = ScheduledCommunicationEntity(
        recipientName = "مخاطب",
        destination = destination,
        channel = channel,
        subject = subject,
        body = body,
        scheduledAtMillis = 1_900_000_000_000L,
        timeZoneId = "Asia/Tehran"
    )

    @Test
    fun acceptsValidSmsEmailAndCallDrafts() {
        assertNull(CommunicationInputValidator.validate(
            draft(ScheduledCommunicationEntity.CHANNEL_SMS, "+989121234567", body = "سلام")
        ))
        assertNull(CommunicationInputValidator.validate(
            draft(ScheduledCommunicationEntity.CHANNEL_EMAIL, "person@example.com", "یادآوری", "سلام")
        ))
        assertNull(CommunicationInputValidator.validate(
            draft(ScheduledCommunicationEntity.CHANNEL_CALL, "09121234567")
        ))
    }

    @Test
    fun rejectsInvalidDestinationAndMissingMessage() {
        assertEquals("شماره تلفن معتبر نیست.", CommunicationInputValidator.validate(
            draft(ScheduledCommunicationEntity.CHANNEL_SMS, "abc", body = "سلام")
        ))
        assertEquals("متن پیامک باید بین ۱ تا ۱۶۰۰ نویسه باشد.", CommunicationInputValidator.validate(
            draft(ScheduledCommunicationEntity.CHANNEL_SMS, "+989121234567")
        ))
        assertEquals("نشانی ایمیل معتبر نیست.", CommunicationInputValidator.validate(
            draft(ScheduledCommunicationEntity.CHANNEL_EMAIL, "not-an-email", body = "سلام")
        ))
    }

    @Test
    fun rejectsUnsupportedChannelAndInvalidTimeZone() {
        assertEquals("روش ارتباط پشتیبانی نمی‌شود.", CommunicationInputValidator.validate(
            draft("fax", "123456789")
        ))
        val invalidZone = draft(ScheduledCommunicationEntity.CHANNEL_CALL, "09121234567").copy(timeZoneId = "Mars/Olympus")
        assertEquals("منطقه زمانی معتبر نیست.", CommunicationInputValidator.validate(invalidZone))
    }
}
