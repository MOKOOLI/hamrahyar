package ir.hamrahyar.app.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderTypeTest {
    @Test
    fun everyReminderTypeHasUniqueStableKeyAndVisibleLabel() {
        val types = ReminderType.all
        assertTrue(types.isNotEmpty())
        assertEquals(types.size, types.map { it.key }.toSet().size)
        assertEquals(types.size, types.map { it.label }.toSet().size)
        types.forEach { type ->
            assertTrue(type.key.isNotBlank())
            assertTrue(type.label.isNotBlank())
            assertTrue(type.notificationMessage.isNotBlank())
            assertEquals(type, ReminderType.fromKey(type.key))
        }
    }

    @Test
    fun expandedAppointmentAndDeadlineTypesAreAvailable() {
        val expected = setOf(
            ReminderType.PERSONAL_MEETING,
            ReminderType.SPECIALIST,
            ReminderType.DENTIST,
            ReminderType.IMAGING,
            ReminderType.VACCINATION,
            ReminderType.PRESCRIPTION_REFILL,
            ReminderType.CLASS,
            ReminderType.EXAM,
            ReminderType.DEADLINE,
            ReminderType.RENT,
            ReminderType.INSURANCE,
            ReminderType.TAX
        )
        assertTrue(ReminderType.all.containsAll(expected))
        expected.forEach { type ->
            assertNotEquals(ReminderType.GENERAL, ReminderType.fromKey(type.key))
        }
    }

    @Test
    fun unknownOrMissingPersistedKeyFallsBackSafely() {
        assertEquals(ReminderType.GENERAL, ReminderType.fromKey(null))
        assertEquals(ReminderType.GENERAL, ReminderType.fromKey("unknown-legacy-key"))
    }

    @Test
    fun contextualFormPromptsCoverMedicalMeetingAndPaymentTypes() {
        val contextualTypes = listOf(
            ReminderType.DOCTOR, ReminderType.SPECIALIST, ReminderType.DENTIST,
            ReminderType.LAB, ReminderType.IMAGING, ReminderType.VACCINATION,
            ReminderType.ONLINE_MEETING, ReminderType.WORK_MEETING,
            ReminderType.INSTALLMENT, ReminderType.RENT, ReminderType.TAX
        )
        contextualTypes.forEach { type ->
            assertTrue(type.detailsFieldLabel.isNotBlank())
        }
        assertTrue(ReminderType.DOCTOR.detailsFieldLabel.contains("پزشک"))
        assertTrue(ReminderType.ONLINE_MEETING.detailsFieldLabel.contains("پیوند"))
        assertTrue(ReminderType.INSTALLMENT.amountFieldLabel.contains("قسط"))
        assertTrue(ReminderType.RENT.amountFieldLabel.contains("اجاره"))
        assertTrue(ReminderType.PERIOD.detailsGuidance.contains("پیش‌بینی"))
    }

}
