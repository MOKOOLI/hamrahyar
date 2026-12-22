package ir.hamrahyar.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [TaskEntity::class], version = 1, exportSchema = false)
abstract class HamrahYarDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao

    companion object {
        @Volatile private var INSTANCE: HamrahYarDatabase? = null

        fun getInstance(context: Context): HamrahYarDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HamrahYarDatabase::class.java,
                    "hamrahyar.db"
                ).build().also { INSTANCE = it }
            }
    }
}
