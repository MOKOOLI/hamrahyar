package ir.hamrahyar.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskDaoTest {
    private lateinit var database: HamrahYarDatabase
    private lateinit var dao: TaskDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            HamrahYarDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.taskDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun insertUpdateAndDeleteTask() = runBlocking {
        dao.insert(TaskEntity(title = "پرداخت قبض"))
        val inserted = dao.observeAll().first().single()
        assertEquals("پرداخت قبض", inserted.title)
        assertTrue(!inserted.isDone)

        dao.update(inserted.copy(isDone = true))
        assertTrue(dao.observeAll().first().single().isDone)

        dao.delete(inserted.id)
        assertTrue(dao.observeAll().first().isEmpty())
    }
}
