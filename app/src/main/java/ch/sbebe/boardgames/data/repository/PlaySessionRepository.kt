package ch.sbebe.boardgames.data.repository

import androidx.core.graphics.scale
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import ch.sbebe.boardgames.data.backup.BackupRepository
import ch.sbebe.boardgames.data.backup.SESSION_PHOTOS
import ch.sbebe.boardgames.data.backup.managedPhoto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import ch.sbebe.boardgames.data.local.PlaySessionDao
import ch.sbebe.boardgames.data.local.PlaySessionImageDao
import ch.sbebe.boardgames.data.local.PlaySessionWithGame
import ch.sbebe.boardgames.data.local.entity.PlaySessionEntity
import ch.sbebe.boardgames.data.local.entity.PlaySessionImageEntity
import ch.sbebe.boardgames.domain.model.PlaySession
import ch.sbebe.boardgames.domain.model.PlaySessionImage
import ch.sbebe.boardgames.domain.model.PlaySessionWithGameInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

@Singleton
class PlaySessionRepository @Inject constructor(
    private val playSessionDao: PlaySessionDao,
    private val playSessionImageDao: PlaySessionImageDao,
    private val backups: BackupRepository,
    @ApplicationContext private val context: Context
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
        expansionNames: List<String> = emptyList(),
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
            expansionNames = expansionNames.ifEmpty { null },
            durationMinutes = durationMinutes,
            createdAt = System.currentTimeMillis()
        )
        playSessionDao.recordPlay(entity, editing = false)
        backups.scheduleAutoBackup()
        return entity.toDomain()
    }

    suspend fun updatePlaySession(playSession: PlaySession) {
        playSessionDao.recordPlay(playSession.toEntity(), editing = true)
        backups.scheduleAutoBackup()
    }

    suspend fun deletePlaySession(id: String) {
        val images = playSessionImageDao.getImagesForSessionOnce(id)
        playSessionDao.removePlay(id)
        cleanupRemovedImages(images)
        backups.scheduleAutoBackup()
    }

    suspend fun deletePlaySessionsForGame(gameId: String) {
        val images = imagesForRemoval(gameId)
        playSessionDao.deletePlaySessionsForGame(gameId)
        playSessionDao.refreshPlayedDate(gameId)
        cleanupRemovedImages(images)
        backups.scheduleAutoBackup()
    }

    // ============================================
    // PLAY SESSION IMAGE METHODS
    // ============================================

    companion object {
        private const val MAX_IMAGE_DIMENSION = 2048
        private const val JPEG_QUALITY = 85
    }

    /**
     * Save images for a play session.
     * Copies and compresses images to internal storage.
     * @param sessionId The play session ID
     * @param sourceUris URIs of the images to save (from camera/gallery)
     * @return List of saved PlaySessionImage objects
     */
    suspend fun addImagesToSession(sessionId: String, sourceUris: List<Uri>): List<PlaySessionImage> {
        val saved = sourceUris.mapNotNull { uri ->
            val file = File(File(context.filesDir, SESSION_PHOTOS), "session_${UUID.randomUUID()}.jpg")
            try {
                saveSessionImage(file, uri)
                val entity = PlaySessionImageEntity(
                    playSessionId = sessionId,
                    imageUri = Uri.fromFile(file).toString()
                )
                playSessionImageDao.insertImage(entity)
                entity.toDomain()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                withContext(Dispatchers.IO) { file.delete() }
                null
            }
        }
        if (saved.isNotEmpty()) backups.scheduleAutoBackup()
        return saved
    }

    fun getImagesForGame(gameId: String): Flow<List<PlaySessionImage>> =
        playSessionImageDao.getImagesForGame(gameId).map { images -> images.map { it.toDomain() } }

    internal suspend fun imagesForRemoval(gameId: String) =
        playSessionImageDao.getImagesForGame(gameId).first()

    internal suspend fun cleanupRemovedImages(images: List<PlaySessionImageEntity>) = withContext(Dispatchers.IO) {
        for (uri in images.map { it.imageUri }.distinct()) {
            if (!playSessionImageDao.referencesImage(uri)) {
                runCatching { context.managedPhoto(SESSION_PHOTOS, uri)?.delete() }
            }
        }
    }

    /**
     * Get all images for a play session as a Flow.
     */
    fun getImagesForSession(sessionId: String): Flow<List<PlaySessionImage>> {
        return playSessionImageDao.getImagesForSession(sessionId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    /**
     * Get all images for a play session once (not a Flow).
     */
    suspend fun getImagesForSessionOnce(sessionId: String): List<PlaySessionImage> {
        return playSessionImageDao.getImagesForSessionOnce(sessionId).map { it.toDomain() }
    }

    /**
     * Get image count for a play session.
     */
    suspend fun getImageCountForSession(sessionId: String): Int {
        return playSessionImageDao.getImageCountForSession(sessionId)
    }

    /**
     * Delete a specific image by ID.
     * Also deletes the file from storage.
     */
    suspend fun deleteSessionImage(imageId: String) {
        val image = playSessionImageDao.getImageById(imageId) ?: return
        playSessionImageDao.deleteImage(imageId)
        cleanupRemovedImages(listOf(image))
        backups.scheduleAutoBackup()
    }

    suspend fun deleteImagesForSession(sessionId: String) {
        val images = playSessionImageDao.getImagesForSessionOnce(sessionId)
        playSessionImageDao.deleteImagesForSession(sessionId)
        cleanupRemovedImages(images)
        backups.scheduleAutoBackup()
    }

    /**
     * Get all session images (for backup purposes).
     */
    fun galleryPhotos() = playSessionImageDao.observeAllImages().map { images ->
        images.groupBy({ it.playSessionId }, { it.imageUri })
    }

    suspend fun getAllSessionImages(): List<PlaySessionImage> {
        return playSessionImageDao.getAllImages().map { it.toDomain() }
    }

    /**
     * Copy and compress an image to internal session photos storage.
     */
    private suspend fun saveSessionImage(destFile: File, sourceUri: Uri) = withContext(Dispatchers.IO) {
        destFile.parentFile?.mkdirs()

        // Load, resize, and compress the image
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeStream(input, null, options)

            // Calculate sample size for resizing
            val (width, height) = options.outWidth to options.outHeight
            var sampleSize = 1
            while (max(width, height) / sampleSize > MAX_IMAGE_DIMENSION) {
                sampleSize *= 2
            }

            // Reopen stream and decode with sample size
            context.contentResolver.openInputStream(sourceUri)?.use { input2 ->
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                val bitmap = BitmapFactory.decodeStream(input2, null, decodeOptions)
                    ?: throw Exception("Could not decode image")

                // Scale to exact max dimension if still too large
                val scaledBitmap = if (max(bitmap.width, bitmap.height) > MAX_IMAGE_DIMENSION) {
                    val scale = MAX_IMAGE_DIMENSION.toFloat() / max(bitmap.width, bitmap.height)
                    val newWidth = (bitmap.width * scale).toInt()
                    val newHeight = (bitmap.height * scale).toInt()
                    bitmap.scale(newWidth, newHeight).also {
                        if (it != bitmap) bitmap.recycle()
                    }
                } else {
                    bitmap
                }

                // Save compressed JPEG
                try {
                    destFile.outputStream().use { output ->
                        check(scaledBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output))
                    }
                } finally {
                    scaledBitmap.recycle()
                }
            } ?: throw Exception("Could not reopen source file")
        } ?: throw Exception("Could not open source file")
    }

    private fun PlaySessionImageEntity.toDomain(): PlaySessionImage {
        return PlaySessionImage(
            id = id,
            playSessionId = playSessionId,
            imageUri = imageUri,
            createdAt = Instant.ofEpochMilli(createdAt)
        )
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
            expansionNames = expansionNames.orEmpty(),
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
            expansionNames = expansionNames.orEmpty(),
            durationMinutes = durationMinutes,
            createdAt = Instant.ofEpochMilli(createdAt),
            imageCount = imageCount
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
            expansionNames = expansionNames.ifEmpty { null },
            durationMinutes = durationMinutes,
            createdAt = createdAt.toEpochMilli()
        )
    }
}
