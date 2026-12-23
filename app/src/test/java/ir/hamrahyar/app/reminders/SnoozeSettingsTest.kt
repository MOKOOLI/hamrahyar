package ir.hamrahyar.app.reminders

import org.junit.Assert.assertEquals
import org.junit.Test

class SnoozeSettingsTest {
    @Test fun exposesShortDefaultAndLongSnoozeChoices() {
        assertEquals(listOf(5L, 15L, 30L), SnoozeSettings.optionsMinutes)
    }

    @Test fun keepsFifteenMinutesAsBackwardCompatibleDefault() {
        assertEquals(15L, SnoozeSettings.normalize(0L))
        assertEquals(15L, SnoozeSettings.normalize(15L))
    }

    @Test fun rejectsUnlistedSnoozeDurations() {
        assertEquals(15L, SnoozeSettings.normalize(-1L))
        assertEquals(15L, SnoozeSettings.normalize(60L))
    }
}
