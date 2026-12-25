package ir.hamrahyar.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScheduledCommunicationDaoTest {
    private lateinit var database: HamrahYarDatabase

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, HamrahYarDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun storesLocalDraftAndFiltersPendingItems() = runBlocking {
        val id = database.scheduledCommunicationDao().insert(
            ScheduledCommunicationEntity(
                recipientName = "مخاطب آزمایشی",
                destination = "+989121234567",
                channel = ScheduledCommunicationEntity.CHANNEL_SMS,
                body = "یادآوری آزمایشی",
                scheduledAtMillis = 1_900_000_000_000L,
                timeZoneId = "Asia/Tehran"
            )
        )

        val stored = database.scheduledCommunicationDao().findById(id)
        assertTrue(stored != null)
        assertEquals("مخاطب آزمایشی", stored?.recipientName)
        assertEquals("Asia/Tehran", stored?.timeZoneId)
        assertEquals(1, database.scheduledCommunicationDao().observePending().first().size)
    }

    @Test
    fun statusTransitionsAreIdempotentAndCancellationStopsPending() = runBlocking {
        val dao = database.scheduledCommunicationDao()
        val id = dao.insert(
            ScheduledCommunicationEntity(
                recipientName = "مخاطب",
                destination = "test@example.invalid",
                channel = ScheduledCommunicationEntity.CHANNEL_EMAIL,
                subject = "موضوع",
                body = "متن",
                scheduledAtMillis = 1_900_000_000_000L,
                timeZoneId = "UTC"
            )
        )

        assertEquals(1, dao.markDue(id, 100L))
        assertEquals(0, dao.markDue(id, 101L))
        assertEquals(1, dao.markOpened(id, 102L))
        assertEquals(1, dao.markCompleted(id, 103L))
        assertEquals(0, dao.cancel(id, 104L))
        assertEquals(ScheduledCommunicationEntity.STATUS_COMPLETED, dao.findById(id)?.status)

        val secondId = dao.insert(
            ScheduledCommunicationEntity(
                recipientName = "مخاطب دوم",
                destination = "+989120000000",
                channel = ScheduledCommunicationEntity.CHANNEL_CALL,
                scheduledAtMillis = 1_900_000_000_000L,
                timeZoneId = "UTC"
            )
        )
        assertEquals(1, dao.cancel(secondId, 105L))
        assertNotEquals(
            ScheduledCommunicationEntity.STATUS_SCHEDULED,
            dao.findById(secondId)?.status
        )
        assertTrue(dao.observePending().first().isEmpty())
    }
}
