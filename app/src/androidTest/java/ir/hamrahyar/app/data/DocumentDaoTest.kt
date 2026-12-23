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
}
