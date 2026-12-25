package ir.hamrahyar.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DocumentDaoTest {
    private lateinit var database: HamrahYarDatabase

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, HamrahYarDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun insertsSearchesAndFindsExpiringDocuments() = runBlocking {
        val dao = database.documentDao()
        val id = dao.insert(
            DocumentEntity(
                title = "گذرنامه",
                category = "هویتی",
                issuer = "اداره گذرنامه",
                documentNumber = "TEST-001",
                expirationAtMillis = 2_000L,
                reminderDaysBefore = 30
            )
        )
        dao.insert(
            DocumentEntity(
                title = "سند خانه",
                category = "ملکی",
                expirationAtMillis = null
            )
        )

        assertEquals("گذرنامه", dao.findById(id)?.title)
        assertEquals(1, dao.search("TEST-001").first().size)
        assertEquals(1, dao.observeExpiring(2_000L).first().size)
        assertEquals(2, dao.observeActive().first().size)
    }

    @Test
    fun archivedDocumentDisappearsFromActiveSearch() = runBlocking {
        val dao = database.documentDao()
        val id = dao.insert(
            DocumentEntity(title = "کارت شناسایی", category = "هویتی")
        )

        assertEquals(1, dao.archive(id, nowMillis = 500L))
        assertEquals(0, dao.archive(id, nowMillis = 501L))
        assertTrue(dao.observeActive().first().isEmpty())
        assertTrue(dao.search("کارت").first().isEmpty())
        assertTrue(dao.findById(id)?.isArchived == true)
    }
    @Test
    fun expirationReminderCanBeMarkedOnlyOnceForTheSameExpiry() = runBlocking {
        val dao = database.documentDao()
        val id = dao.insert(
            DocumentEntity(
                title = "کارت خودرو",
                category = "خودرو",
                expirationAtMillis = 5_000L
            )
        )

        assertEquals(1, dao.markExpirationReminderNotified(id, 5_000L))
        assertEquals(0, dao.markExpirationReminderNotified(id, 5_000L))
        assertEquals(5_000L, dao.findById(id)?.expirationReminderNotifiedForMillis)
        assertEquals(1, dao.clearExpirationReminderNotified(id, 5_000L))
        assertEquals(null, dao.findById(id)?.expirationReminderNotifiedForMillis)

        val current = dao.findById(id)!!
        dao.update(current.copy(
            expirationAtMillis = 8_000L,
            expirationReminderNotifiedForMillis = null
        ))
        assertEquals(1, dao.markExpirationReminderNotified(id, 8_000L))
        assertEquals(8_000L, dao.findById(id)?.expirationReminderNotifiedForMillis)
    }


    @Test
    fun storesAttachmentMetadataAndListsItForItsDocument() = runBlocking {
        val databaseDao = database.documentDao()
        val documentId = databaseDao.insert(DocumentEntity(title = "مدرک پیوست‌دار", category = "شخصی"))
        val attachmentDao = database.documentAttachmentDao()
        val attachmentId = attachmentDao.insert(
            DocumentAttachmentEntity(
                documentId = documentId,
                displayName = "scan.pdf",
                mimeType = "application/pdf",
                sizeBytes = 128L,
                storedFileName = "123e4567-e89b-12d3-a456-426614174000.pdf",
                sha256 = "a".repeat(64)
            )
        )
        val stored = attachmentDao.findById(attachmentId)
        assertEquals(documentId, stored?.documentId)
        assertEquals("scan.pdf", stored?.displayName)
        assertEquals(1, attachmentDao.observeForDocument(documentId).first().size)
    }

}
