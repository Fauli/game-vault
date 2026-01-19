package ch.sbebe.boardgames.data.repository

import ch.sbebe.boardgames.data.local.PlaySessionDao
import ch.sbebe.boardgames.data.local.PlaySessionWithGame
import ch.sbebe.boardgames.data.local.entity.PlaySessionEntity
import ch.sbebe.boardgames.domain.model.PlaySession
import ch.sbebe.boardgames.domain.model.PlaySessionWithGameInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaySessionRepository @Inject constructor(
    private val playSessionDao: PlaySessionDao
) {
    fun getPlaySessionsForGame(gameId: String): Flow<List<PlaySession>> {
        return playSessionDao.getPlaySessionsForGame(gameId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getAllPlaySessions(): Flow<List<PlaySession>> {
        return playSessionDao.getAllPlaySessions().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getAllPlaySessionsWithGames(): Flow<List<PlaySessionWithGameInfo>> {
        return playSessionDao.getAllPlaySessionsWithGames().map { sessions ->
            sessions.map { it.toDomain() }
        }
    }

    fun getRecentPlaySessions(limit: Int = 10): Flow<List<PlaySession>> {
        return playSessionDao.getRecentPlaySessions(limit).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getPlayCountForGame(gameId: String): Flow<Int> {
        return playSessionDao.getPlayCountForGame(gameId)
    }

    suspend fun getPlaySessionById(id: String): PlaySession? {
        return playSessionDao.getPlaySessionById(id)?.toDomain()
    }

    suspend fun createPlaySession(
        gameId: String,
        playedAt: Instant = Instant.now(),
        playerCount: Int? = null,
        players: List<String> = emptyList(),
        winner: String? = null,
        notes: String? = null,
        durationMinutes: Int? = null
    ): PlaySession {
        val entity = PlaySessionEntity(
            id = UUID.randomUUID().toString(),
            gameId = gameId,
            playedAt = playedAt.toEpochMilli(),
            playerCount = playerCount,
            players = if (players.isEmpty()) null else players.joinToString(","),
            winner = winner,
            notes = notes,
            durationMinutes = durationMinutes,
            createdAt = System.currentTimeMillis()
        )
        playSessionDao.insertPlaySession(entity)
        return entity.toDomain()
    }

    suspend fun updatePlaySession(playSession: PlaySession) {
        playSessionDao.updatePlaySession(playSession.toEntity())
    }

    suspend fun deletePlaySession(id: String) {
        playSessionDao.deletePlaySessionById(id)
    }

    suspend fun deletePlaySessionsForGame(gameId: String) {
        playSessionDao.deletePlaySessionsForGame(gameId)
    }

    // Enhanced stats methods
    fun getTotalPlaySessionCount(): Flow<Int> = playSessionDao.getTotalPlaySessionCount()
    fun getPlaySessionCountSince(timestamp: Long): Flow<Int> = playSessionDao.getPlaySessionCountSince(timestamp)
    fun getAveragePlayerCount(): Flow<Double?> = playSessionDao.getAveragePlayerCount()
    fun getAllPlaySessionDates(): Flow<List<Long>> = playSessionDao.getAllPlaySessionDates()

    // ============================================
    // ADVANCED PLAY STATS (Data Nerd Mode 🤓)
    // ============================================

    fun getDistinctPlayDates(): Flow<List<String>> = playSessionDao.getDistinctPlayDates()
    fun getPlaysByDayOfWeek() = playSessionDao.getPlaysByDayOfWeek()
    fun getMonthlyPlayCounts(startTimestamp: Long) = playSessionDao.getMonthlyPlayCounts(startTimestamp)
    fun getOneAndDoneGameIds() = playSessionDao.getOneAndDoneGames()
    fun getRepeatPlayGameIds() = playSessionDao.getRepeatPlayGames()
    fun getUniqueGamesPlayedCount(): Flow<Int> = playSessionDao.getUniqueGamesPlayedCount()
    fun getMostPlaysInSingleDay() = playSessionDao.getMostPlaysInSingleDay()
    fun getFirstEverPlay() = playSessionDao.getFirstEverPlay().map { it?.toDomain() }
    fun getMostRecentPlay() = playSessionDao.getMostRecentPlay().map { it?.toDomain() }
    fun getTotalPlayTimeLogged(): Flow<Int?> = playSessionDao.getTotalPlayTimeLogged()
    fun getAverageSessionDuration(): Flow<Double?> = playSessionDao.getAverageSessionDuration()

    /**
     * Calculate play streaks from distinct play dates.
     * Returns (currentStreak, longestStreak, longestDrySpell)
     */
    fun calculatePlayStreaks(playDates: List<String>): PlayStreakStats {
        if (playDates.isEmpty()) return PlayStreakStats(0, 0, 0)

        val today = java.time.LocalDate.now()
        val dates = playDates.mapNotNull {
            try { java.time.LocalDate.parse(it) }
            catch (e: Exception) { null }
        }.sortedDescending()

        if (dates.isEmpty()) return PlayStreakStats(0, 0, 0)

        // Current streak (consecutive days from today or yesterday)
        var currentStreak = 0
        var checkDate = today
        for (date in dates) {
            if (date == checkDate || date == checkDate.minusDays(1)) {
                currentStreak++
                checkDate = date.minusDays(1)
            } else if (date < checkDate.minusDays(1)) {
                break
            }
        }

        // Longest streak
        var longestStreak = 1
        var tempStreak = 1
        val sortedAsc = dates.sortedDescending()
        for (i in 1 until sortedAsc.size) {
            val diff = java.time.temporal.ChronoUnit.DAYS.between(sortedAsc[i], sortedAsc[i - 1])
            if (diff == 1L) {
                tempStreak++
                longestStreak = maxOf(longestStreak, tempStreak)
            } else {
                tempStreak = 1
            }
        }

        // Longest dry spell (gap between plays)
        var longestDrySpell = 0
        for (i in 1 until sortedAsc.size) {
            val gap = java.time.temporal.ChronoUnit.DAYS.between(sortedAsc[i], sortedAsc[i - 1]).toInt() - 1
            longestDrySpell = maxOf(longestDrySpell, gap)
        }

        return PlayStreakStats(currentStreak, longestStreak, longestDrySpell)
    }

    data class PlayStreakStats(
        val currentStreak: Int,
        val longestStreak: Int,
        val longestDrySpell: Int
    )

    // --- H-Index, Player Analytics, Seasonal Trends ---

    fun getAllGamePlayCounts() = playSessionDao.getAllGamePlayCounts()
    fun getAllPlayerNames() = playSessionDao.getAllPlayerNames()
    fun getPlaysByMonth() = playSessionDao.getPlaysByMonth()

    /**
     * Calculate H-Index: The largest number h such that h games have been played at least h times.
     * Like academic H-index but for board games!
     */
    fun calculateHIndex(playCounts: List<Int>): Int {
        if (playCounts.isEmpty()) return 0
        val sorted = playCounts.sortedDescending()
        var hIndex = 0
        for ((index, count) in sorted.withIndex()) {
            if (count >= index + 1) {
                hIndex = index + 1
            } else {
                break
            }
        }
        return hIndex
    }

    /**
     * Parse player names from comma-separated strings and count occurrences.
     * Returns map of player name to play count.
     */
    fun calculatePlayerStats(playerStrings: List<String>): Map<String, Int> {
        val playerCounts = mutableMapOf<String, Int>()
        playerStrings.forEach { playersStr ->
            playersStr.split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .forEach { player ->
                    playerCounts[player] = (playerCounts[player] ?: 0) + 1
                }
        }
        return playerCounts.toList().sortedByDescending { it.second }.toMap()
    }

    /**
     * Calculate seasonal trends from monthly play counts.
     * Returns map of season name to total plays.
     */
    fun calculateSeasonalTrends(monthlyPlays: List<Pair<String, Int>>): Map<String, Int> {
        val seasons = mutableMapOf(
            "Winter" to 0,  // Dec, Jan, Feb (12, 01, 02)
            "Spring" to 0,  // Mar, Apr, May (03, 04, 05)
            "Summer" to 0,  // Jun, Jul, Aug (06, 07, 08)
            "Fall" to 0     // Sep, Oct, Nov (09, 10, 11)
        )
        monthlyPlays.forEach { (month, count) ->
            val monthNum = month.toIntOrNull() ?: return@forEach
            when (monthNum) {
                12, 1, 2 -> seasons["Winter"] = seasons["Winter"]!! + count
                3, 4, 5 -> seasons["Spring"] = seasons["Spring"]!! + count
                6, 7, 8 -> seasons["Summer"] = seasons["Summer"]!! + count
                9, 10, 11 -> seasons["Fall"] = seasons["Fall"]!! + count
            }
        }
        return seasons
    }

    private fun PlaySessionEntity.toDomain(): PlaySession {
        return PlaySession(
            id = id,
            gameId = gameId,
            playedAt = Instant.ofEpochMilli(playedAt),
            playerCount = playerCount,
            players = players?.split(",")?.filter { it.isNotBlank() } ?: emptyList(),
            winner = winner,
            notes = notes,
            durationMinutes = durationMinutes,
            createdAt = Instant.ofEpochMilli(createdAt)
        )
    }

    private fun PlaySessionWithGame.toDomain(): PlaySessionWithGameInfo {
        return PlaySessionWithGameInfo(
            id = id,
            gameId = gameId,
            gameTitle = gameTitle,
            gameBggImageUrl = gameBggImageUrl,
            gameLocalBggImagePath = gameLocalBggImagePath,
            gameNicePhotoUri = gameNicePhotoUri,
            playedAt = Instant.ofEpochMilli(playedAt),
            playerCount = playerCount,
            players = players?.split(",")?.filter { it.isNotBlank() } ?: emptyList(),
            winner = winner,
            notes = notes,
            durationMinutes = durationMinutes,
            createdAt = Instant.ofEpochMilli(createdAt)
        )
    }

    private fun PlaySession.toEntity(): PlaySessionEntity {
        return PlaySessionEntity(
            id = id,
            gameId = gameId,
            playedAt = playedAt.toEpochMilli(),
            playerCount = playerCount,
            players = if (players.isEmpty()) null else players.joinToString(","),
            winner = winner,
            notes = notes,
            durationMinutes = durationMinutes,
            createdAt = createdAt.toEpochMilli()
        )
    }
}
