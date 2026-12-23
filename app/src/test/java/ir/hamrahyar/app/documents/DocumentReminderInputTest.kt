package ir.hamrahyar.app.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentReminderInputTest {
    @Test
    fun parsesPersianAndLatinDigits() {
        assertEquals(30, DocumentReminderInput.parseDaysBefore("۳۰"))
        assertEquals(14, DocumentReminderInput.parseDaysBefore("14"))
        assertEquals(0, DocumentReminderInput.parseDaysBefore("۰"))
    }

    @Test
    fun formatsDisplayedCountsWithPersianDigits() {
        assertEquals("۳۰", DocumentReminderInput.formatPersianDigits(30))
        assertEquals("۰", DocumentReminderInput.formatPersianDigits(0))
    }

    @Test
    fun rejectsEmptyInvalidAndOutOfRangeValues() {
        assertNull(DocumentReminderInput.parseDaysBefore(""))
        assertNull(DocumentReminderInput.parseDaysBefore("۳۶۶"))
        assertNull(DocumentReminderInput.parseDaysBefore("-1"))
        assertNull(DocumentReminderInput.parseDaysBefore("12 روز"))
    }
}
