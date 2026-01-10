package ch.sbebe.boardgames.data.repository

import ch.sbebe.boardgames.data.local.PlaySessionDao
import ch.sbebe.boardgames.data.local.entity.PlaySessionEntity
import ch.sbebe.boardgames.domain.model.PlaySession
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
