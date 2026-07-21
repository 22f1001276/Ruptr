package com.ruptr.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sessions", indices = [Index(value = ["timestamp"])])
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long,
    val spaceType: String,
    val challengeId: String,
    val result: String,
    val triggerLayer: String,
)

@Entity(tableName = "user_stats")
data class UserStats(
    @PrimaryKey val id: Int = 1,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val totalWins: Int = 0,
    val totalSessions: Int = 0,
    val lastSessionDate: Long = 0,
)

@Dao
interface RuptrDao {
    @Query("SELECT * FROM user_stats WHERE id = 1 LIMIT 1")
    fun observeStats(): Flow<UserStats?>

    @Query("SELECT * FROM user_stats WHERE id = 1 LIMIT 1")
    suspend fun getStats(): UserStats?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStats(stats: UserStats)

    @Insert
    suspend fun insertSession(session: Session)

    @Query("SELECT * FROM sessions WHERE timestamp >= :startMillis ORDER BY timestamp DESC")
    fun observeSessionsSince(startMillis: Long): Flow<List<Session>>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM sessions " +
            "WHERE timestamp >= :dayStart AND timestamp < :nextDayStart AND result = 'fail')",
    )
    suspend fun hasFailureOnDay(dayStart: Long, nextDayStart: Long): Boolean

    @Query(
        "SELECT EXISTS(SELECT 1 FROM sessions " +
            "WHERE triggerLayer = 'evening_reflection' " +
            "AND timestamp >= :dayStart AND timestamp < :nextDayStart)",
    )
    suspend fun hasEveningReflection(dayStart: Long, nextDayStart: Long): Boolean
}

@Database(entities = [Session::class, UserStats::class], version = 1, exportSchema = true)
abstract class RuptrDatabase : RoomDatabase() {
    abstract fun ruptrDao(): RuptrDao

    companion object {
        fun create(context: Context): RuptrDatabase = Room.databaseBuilder(
            context.applicationContext,
            RuptrDatabase::class.java,
            "ruptr.db",
        ).fallbackToDestructiveMigration().build()
    }
}
