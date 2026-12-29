package ir.hamrahyar.app.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderCompletionTargetTest {
    @Test fun taskIdsRemainTaskIds() {
        assertFalse(ReminderCompletionTarget.isLifeEntry(42L))
        assertEquals(42L, ReminderCompletionTarget.entityId(42L))
    }

    @Test fun lifeEntryIdsAreMappedBackToRoomIds() {
        assertTrue(ReminderCompletionTarget.isLifeEntry(1_000_000_042L))
        assertEquals(42L, ReminderCompletionTarget.entityId(1_000_000_042L))
    }
}
