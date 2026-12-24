package ir.hamrahyar.app.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderTypeTest {
    @Test
    fun everyReminderTypeHasUniqueKeyAndUsefulPersianNotification() {
        val types = ReminderType.all
        assertTrue(types.isNotEmpty())
        assertEquals(types.size, types.map { it.key }.toSet().size)
        assertEquals(types.size, types.map { it.label }.toSet().size)
        assertTrue(types.all { it.label.isNotBlank() && it.notificationMessage.isNotBlank() })
    }

    @Test
    fun personalReminderTypesAreAvailableAndPeriodNotificationIsDiscreet() {
        assertEquals("period", ReminderType.PERIOD.key)
        assertEquals("installment", ReminderType.INSTALLMENT.key)
        assertEquals("custom_note", ReminderType.CUSTOM_NOTE.key)
        assertEquals("یادآوری شخصی شما رسیده است.", ReminderType.PERIOD.notificationMessage)
    }

    @Test
    fun unknownStoredKeyFallsBackToGeneralReminder() {
        assertEquals(ReminderType.GENERAL, ReminderType.fromKey("unknown"))
        assertEquals(ReminderType.GENERAL, ReminderType.fromKey(null))
    }

    @Test
    fun inboxChecksArePromptsAndDoNotClaimToReadPrivateMessages() {
        val sms = ReminderType.SMS.notificationMessage
        val email = ReminderType.EMAIL.notificationMessage
        assertTrue(sms.contains("بررسی کن"))
        assertTrue(email.contains("بررسی کن"))
        assertFalse(sms.contains("خوانده شد"))
        assertFalse(email.contains("خوانده شد"))
    }
}
