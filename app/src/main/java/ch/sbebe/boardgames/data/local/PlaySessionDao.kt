package ch.sbebe.boardgames.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import ch.sbebe.boardgames.data.local.entity.PlaySessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaySessionDao {
    @Query("SELECT * FROM play_sessions WHERE gameId = :gameId ORDER BY playedAt DESC")
    fun getPlaySessionsForGame(gameId: String): Flow<List<PlaySessionEntity>>

    @Query("SELECT * FROM play_sessions ORDER BY playedAt DESC")
    fun getAllPlaySessions(): Flow<List<PlaySessionEntity>>

    @Query("SELECT * FROM play_sessions ORDER BY playedAt DESC LIMIT :limit")
    fun getRecentPlaySessions(limit: Int): Flow<List<PlaySessionEntity>>

    @Query("SELECT COUNT(*) FROM play_sessions WHERE gameId = :gameId")
    fun getPlayCountForGame(gameId: String): Flow<Int>

    @Query("SELECT * FROM play_sessions WHERE id = :id")
    suspend fun getPlaySessionById(id: String): PlaySessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaySession(playSession: PlaySessionEntity)

    @Update
    suspend fun updatePlaySession(playSession: PlaySessionEntity)

    @Delete
    suspend fun deletePlaySession(playSession: PlaySessionEntity)

    @Query("DELETE FROM play_sessions WHERE id = :id")
    suspend fun deletePlaySessionById(id: String)

    @Query("DELETE FROM play_sessions WHERE gameId = :gameId")
    suspend fun deletePlaySessionsForGame(gameId: String)

    // Stats query - returns gameId and play count, sorted by most plays
    @Query("""
        SELECT gameId, COUNT(*) as playCount
        FROM play_sessions
        GROUP BY gameId
        ORDER BY playCount DESC
        LIMIT :limit
    """)
    fun getMostPlayedGameIds(limit: Int): Flow<List<GamePlayCount>>

    // Enhanced stats queries

    // Total play session count
    @Query("SELECT COUNT(*) FROM play_sessions")
    fun getTotalPlaySessionCount(): Flow<Int>

    // Play sessions since a timestamp (for "this month" stats)
    @Query("SELECT COUNT(*) FROM play_sessions WHERE playedAt >= :timestamp")
    fun getPlaySessionCountSince(timestamp: Long): Flow<Int>

    // Average player count across all sessions
    @Query("SELECT AVG(playerCount) FROM play_sessions WHERE playerCount IS NOT NULL AND playerCount > 0")
    fun getAveragePlayerCount(): Flow<Double?>

    // Play sessions with dates for trend analysis
    @Query("SELECT playedAt FROM play_sessions ORDER BY playedAt ASC")
    fun getAllPlaySessionDates(): Flow<List<Long>>
}

data class GamePlayCount(
    val gameId: String,
    val playCount: Int
)
