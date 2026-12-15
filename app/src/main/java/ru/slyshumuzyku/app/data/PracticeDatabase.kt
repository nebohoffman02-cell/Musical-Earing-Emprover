package ru.slyshumuzyku.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "practice_results")
data class PracticeResult(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val correct: Boolean,
    val answeredAt: Long = System.currentTimeMillis(),
    val skill: String = "pitch_direction"
)

@Dao
interface PracticeResultDao {
    @Insert suspend fun insert(result: PracticeResult)
    @Query("SELECT * FROM practice_results ORDER BY answeredAt DESC LIMIT 100") fun observeRecent(): Flow<List<PracticeResult>>
    @Query("SELECT COUNT(*) FROM practice_results WHERE correct = 1") fun observeCorrectCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM practice_results") fun observeAttemptCount(): Flow<Int>
}

@Database(entities = [PracticeResult::class], version = 1, exportSchema = false)
abstract class PracticeDatabase : RoomDatabase() {
    abstract fun results(): PracticeResultDao
    companion object {
        @Volatile private var instance: PracticeDatabase? = null
        fun get(context: Context): PracticeDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context, PracticeDatabase::class.java, "slyshu-practice.db").build().also { instance = it }
        }
    }
}
