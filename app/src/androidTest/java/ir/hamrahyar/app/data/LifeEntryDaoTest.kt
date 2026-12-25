package ir.hamrahyar.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LifeEntryDaoTest {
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
    fun entriesStaySeparatedByModuleAndCanBeCompleted() = runBlocking {
        database.lifeEntryDao().insert(
            LifeEntryEntity(module = "خودرو", title = "بیمه", repeatIntervalDays = 365, reminderType = "vehicle")
        )
        database.lifeEntryDao().insert(
            LifeEntryEntity(module = "فهرست خرید", title = "شیر")
        )
        assertEquals(1, database.lifeEntryDao().observeModule("خودرو").first().size)
        assertEquals(1, database.lifeEntryDao().observeModule("فهرست خرید").first().size)
        val vehicleItem = database.lifeEntryDao().observeModule("خودرو").first().single()
        database.lifeEntryDao().update(vehicleItem.copy(isDone = true))
        assertEquals(true, database.lifeEntryDao().observeModule("خودرو").first().single().isDone)
        assertEquals("vehicle", database.lifeEntryDao().observeModule("خودرو").first().single().reminderType)
    }
}
