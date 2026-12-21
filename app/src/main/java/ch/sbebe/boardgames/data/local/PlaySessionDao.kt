package ch.sbebe.boardgames.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Transaction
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

    @Query("""
        UPDATE games SET
            lastPlayedAt = (SELECT MAX(playedAt) FROM play_sessions WHERE gameId = :gameId),
            played = EXISTS(SELECT 1 FROM play_sessions WHERE gameId = :gameId)
        WHERE id = :gameId
    """)
    suspend fun refreshPlayedDate(gameId: String)

    @Transaction
    suspend fun recordPlay(session: PlaySessionEntity, editing: Boolean) {
        if (editing) updatePlaySession(session) else insertPlaySession(session)
        refreshPlayedDate(session.gameId)
    }

    @Transaction
    suspend fun removePlay(id: String) {
        val session = getPlaySessionById(id) ?: return
        deletePlaySessionById(id)
        refreshPlayedDate(session.gameId)
    }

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

    // ============================================
    // ADVANCED PLAY STATS (Data Nerd Mode 🤓)
    // ============================================

    // All sessions for streak calculation
    @Query("SELECT DISTINCT date(playedAt / 1000, 'unixepoch', 'localtime') as playDate FROM play_sessions ORDER BY playDate DESC")
    fun getDistinctPlayDates(): Flow<List<String>>

    // Day of week distribution (0 = Sunday, 6 = Saturday)
    @Query("""
        SELECT
            strftime('%w', playedAt / 1000, 'unixepoch', 'localtime') as dayOfWeek,
            COUNT(*) as count
        FROM play_sessions
        GROUP BY dayOfWeek
        ORDER BY dayOfWeek
    """)
    fun getPlaysByDayOfWeek(): Flow<List<DayOfWeekCount>>

    // Monthly play counts for the past year
    @Query("""
        SELECT
            strftime('%Y-%m', playedAt / 1000, 'unixepoch', 'localtime') as month,
            COUNT(*) as count
        FROM play_sessions
        WHERE playedAt >= :startTimestamp
        GROUP BY month
        ORDER BY month ASC
    """)
    fun getMonthlyPlayCounts(startTimestamp: Long): Flow<List<MonthlyPlayCount>>

    // Games played only once
    @Query("""
        SELECT gameId, COUNT(*) as playCount
        FROM play_sessions
        GROUP BY gameId
        HAVING playCount = 1
    """)
    fun getOneAndDoneGames(): Flow<List<GamePlayCount>>

    // Games with repeat plays (2+)
    @Query("""
        SELECT gameId, COUNT(*) as playCount
        FROM play_sessions
        GROUP BY gameId
        HAVING playCount >= 2
    """)
    fun getRepeatPlayGames(): Flow<List<GamePlayCount>>

    // Total unique games played
    @Query("SELECT COUNT(DISTINCT gameId) FROM play_sessions")
    fun getUniqueGamesPlayedCount(): Flow<Int>

    // Most played in a single day
    @Query("""
        SELECT date(playedAt / 1000, 'unixepoch', 'localtime') as playDate, COUNT(*) as count
        FROM play_sessions
        GROUP BY playDate
        ORDER BY count DESC
        LIMIT 1
    """)
    fun getMostPlaysInSingleDay(): Flow<DatePlayCount?>

    // Longest gap between plays (needs to be computed in repository from dates)

    // First ever play
    @Query("SELECT * FROM play_sessions ORDER BY playedAt ASC LIMIT 1")
    fun getFirstEverPlay(): Flow<PlaySessionEntity?>

    // Most recent play
    @Query("SELECT * FROM play_sessions ORDER BY playedAt DESC LIMIT 1")
    fun getMostRecentPlay(): Flow<PlaySessionEntity?>

    // Play sessions with full details for analysis
    @Query("SELECT * FROM play_sessions WHERE playedAt >= :startTimestamp ORDER BY playedAt DESC")
    fun getPlaySessionsSince(startTimestamp: Long): Flow<List<PlaySessionEntity>>

    // Total play time logged (sum of durationMinutes)
    @Query("SELECT SUM(durationMinutes) FROM play_sessions WHERE durationMinutes IS NOT NULL")
    fun getTotalPlayTimeLogged(): Flow<Int?>

    // Average session duration
    @Query("SELECT AVG(durationMinutes) FROM play_sessions WHERE durationMinutes IS NOT NULL")
    fun getAverageSessionDuration(): Flow<Double?>

    // --- H-Index & Player Analytics ---

    // Get all games with their play counts for H-index calculation
    @Query("""
        SELECT gameId, COUNT(*) as playCount
        FROM play_sessions
        GROUP BY gameId
        ORDER BY playCount DESC
    """)
    fun getAllGamePlayCounts(): Flow<List<GamePlayCount>>

    // Player name analytics - extract and count players
    @Query("SELECT players FROM play_sessions WHERE players IS NOT NULL AND players != ''")
    fun getAllPlayerNames(): Flow<List<String>>

    // Seasonal trends - plays by month
    @Query("""
        SELECT
            strftime('%m', playedAt / 1000, 'unixepoch', 'localtime') as month,
            COUNT(*) as count
        FROM play_sessions
        GROUP BY month
        ORDER BY month
    """)
    fun getPlaysByMonth(): Flow<List<MonthlyPlayCount>>

    // Play history with game info (for unified history view)
    @Query("""
        SELECT
            ps.id,
            ps.gameId,
            g.title as gameTitle,
            g.bggImageUrl as gameBggImageUrl,
            g.localBggImagePath as gameLocalBggImagePath,
            g.nicePhotoUri as gameNicePhotoUri,
            ps.playedAt,
            ps.playerCount,
            ps.players,
            ps.winner,
            ps.notes,
            ps.expansionNames,
            ps.durationMinutes,
            ps.createdAt,
            (SELECT COUNT(*) FROM play_session_images WHERE playSessionId = ps.id) as imageCount
        FROM play_sessions ps
        INNER JOIN games g ON ps.gameId = g.id
        ORDER BY ps.playedAt DESC
    """)
    fun getAllPlaySessionsWithGames(): Flow<List<PlaySessionWithGame>>
}

data class GamePlayCount(
    val gameId: String,
    val playCount: Int
)

data class DayOfWeekCount(
    val dayOfWeek: String,
    val count: Int
)

data class MonthlyPlayCount(
    val month: String,
    val count: Int
)

data class DatePlayCount(
    val playDate: String,
    val count: Int
)

data class PlaySessionWithGame(
    val id: String,
    val gameId: String,
    val gameTitle: String,
    val gameBggImageUrl: String?,
    val gameLocalBggImagePath: String?,
    val gameNicePhotoUri: String?,
    val playedAt: Long,
    val playerCount: Int?,
    val players: String?,
    val winner: String?,
    val notes: String?,
    val expansionNames: List<String>? = null,
    val durationMinutes: Int?,
    val createdAt: Long,
    val imageCount: Int = 0
)
