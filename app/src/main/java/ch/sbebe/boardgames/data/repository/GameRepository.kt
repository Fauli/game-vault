package ch.sbebe.boardgames.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import ch.sbebe.boardgames.data.backup.BackupRepository
import ch.sbebe.boardgames.data.local.CategoryMechanicPair
import ch.sbebe.boardgames.data.local.GameDao
import ch.sbebe.boardgames.data.local.LoanDao
import ch.sbebe.boardgames.data.local.entity.GameEntity
import ch.sbebe.boardgames.data.local.entity.LoanEntity
import ch.sbebe.boardgames.data.settings.SettingsRepository
import ch.sbebe.boardgames.domain.model.Game
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GameRepository @Inject constructor(
    private val gameDao: GameDao,
    private val loanDao: LoanDao,
    private val backupRepository: BackupRepository,
    private val settingsRepository: SettingsRepository,
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "GameRepository"
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val backupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun triggerAutoBackupIfEnabled() {
        if (settingsRepository.isAutoBackupEnabled() && settingsRepository.hasBackupFolder()) {
            backupScope.launch {
                val result = backupRepository.autoBackupToFolder()
                result.onFailure { e ->
                    Log.e(TAG, "Auto-backup failed", e)
                }
            }
        }
    }
    fun getAllGames(): Flow<List<Game>> {
        return gameDao.getAllGames().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getAllGamesByRecent(): Flow<List<Game>> {
        return gameDao.getAllGamesByRecent().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getAllGamesByLastPlayed(): Flow<List<Game>> {
        return gameDao.getAllGamesByLastPlayed().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getGamesByPlayedStatus(played: Boolean): Flow<List<Game>> {
        return gameDao.getGamesByPlayedStatus(played).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun searchGames(query: String): Flow<List<Game>> {
        return gameDao.searchGames(query).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun searchInventoryGames(query: String): Flow<List<Game>> {
        return gameDao.searchInventoryGames(query).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun getGameById(id: String): Game? {
        return gameDao.getGameById(id)?.toDomain()
    }

    suspend fun createGame(
        title: String,
        notes: String? = null,
        isWishlist: Boolean = false,
        isSeenElsewhere: Boolean = false
    ): Game {
        val now = System.currentTimeMillis()
        val entity = GameEntity(
            id = UUID.randomUUID().toString(),
            title = title,
            normalizedTitle = Game.normalizeTitle(title),
            notes = notes,
            isWishlist = isWishlist,
            isSeenElsewhere = isSeenElsewhere,
            createdAt = now,
            updatedAt = now
        )
        gameDao.insertGame(entity)
        triggerAutoBackupIfEnabled()
        return entity.toDomain()
    }

    suspend fun createGameWithBgg(
        title: String,
        bggId: Int,
        bggRating: Double?,
        minPlayers: Int? = null,
        maxPlayers: Int? = null,
        bestPlayerCount: Int? = null,
        yearPublished: Int? = null,
        playingTime: Int? = null,
        minAge: Int? = null,
        weight: Double? = null,
        description: String? = null,
        notes: String? = null,
        bggImageUrl: String? = null,
        categories: List<String> = emptyList(),
        mechanics: List<String> = emptyList(),
        isExpansion: Boolean = false,
        parentBggId: Int? = null,
        isWishlist: Boolean = false,
        isSeenElsewhere: Boolean = false
    ): Game {
        // Check for existing game with this BGG ID
        val existing = gameDao.getGameByBggId(bggId)
        if (existing != null) {
            return existing.toDomain()
        }

        val now = System.currentTimeMillis()
        val categoriesJson = if (categories.isNotEmpty()) json.encodeToString(categories) else null
        val mechanicsJson = if (mechanics.isNotEmpty()) json.encodeToString(mechanics) else null

        val entity = GameEntity(
            id = UUID.randomUUID().toString(),
            title = title,
            normalizedTitle = Game.normalizeTitle(title),
            bggId = bggId,
            bggRating = bggRating,
            bggImageUrl = bggImageUrl,
            minPlayers = minPlayers,
            maxPlayers = maxPlayers,
            bestPlayerCount = bestPlayerCount,
            yearPublished = yearPublished,
            playingTime = playingTime,
            minAge = minAge,
            weight = weight,
            description = description,
            notes = notes,
            categoriesJson = categoriesJson,
            mechanicsJson = mechanicsJson,
            isExpansion = isExpansion,
            parentBggId = parentBggId,
            isWishlist = isWishlist,
            isSeenElsewhere = isSeenElsewhere,
            createdAt = now,
            updatedAt = now
        )
        gameDao.insertGame(entity)
        triggerAutoBackupIfEnabled()
        return entity.toDomain()
    }

    suspend fun findExistingGame(title: String, bggId: Int?): Game? {
        // First check by BGG ID if available
        if (bggId != null) {
            val byBggId = gameDao.getGameByBggId(bggId)
            if (byBggId != null) return byBggId.toDomain()
        }

        // Then check by normalized title
        val normalizedTitle = Game.normalizeTitle(title)
        val byTitle = gameDao.getGameByNormalizedTitle(normalizedTitle)
        return byTitle?.toDomain()
    }

    suspend fun getGameByBggId(bggId: Int): Game? {
        return gameDao.getGameByBggId(bggId)?.toDomain()
    }

    suspend fun updateGame(game: Game) {
        gameDao.updateGame(game.toEntity())
        triggerAutoBackupIfEnabled()
    }

    suspend fun deleteGame(id: String) {
        // Get the game first to access the photo URIs
        val game = gameDao.getGameById(id)
        game?.nicePhotoUri?.let { photoUri ->
            deletePhotoFile(photoUri)
        }
        // Also delete local BGG image if exists
        game?.localBggImagePath?.let { localPath ->
            deletePhotoFile(localPath)
        }
        gameDao.deleteGameById(id)
        triggerAutoBackupIfEnabled()
    }

    private fun deletePhotoFile(photoUriString: String) {
        try {
            val uri = Uri.parse(photoUriString)
            when (uri.scheme) {
                "file" -> {
                    val file = File(uri.path ?: return)
                    if (file.exists() && file.delete()) {
                        Log.d(TAG, "Deleted photo file: ${file.absolutePath}")
                    }
                }
                "content" -> {
                    // For content URIs in app's files directory
                    val path = uri.path
                    if (path != null && path.contains(context.packageName)) {
                        // Try to resolve to actual file
                        val fileName = uri.lastPathSegment ?: return
                        val file = File(context.filesDir, fileName)
                        if (file.exists() && file.delete()) {
                            Log.d(TAG, "Deleted photo file: ${file.absolutePath}")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete photo file: $photoUriString", e)
        }
    }

    private fun GameEntity.toDomain(): Game {
        return Game(
            id = id,
            title = title,
            normalizedTitle = normalizedTitle,
            bggId = bggId,
            bggRating = bggRating,
            minPlayers = minPlayers,
            maxPlayers = maxPlayers,
            bestPlayerCount = bestPlayerCount,
            yearPublished = yearPublished,
            playingTime = playingTime,
            minAge = minAge,
            weight = weight,
            description = description,
            myRating = myRating,
            played = played,
            lastPlayedAt = lastPlayedAt?.let { Instant.ofEpochMilli(it) },
            isWishlist = isWishlist,
            isSeenElsewhere = isSeenElsewhere,
            nicePhotoUri = nicePhotoUri,
            notes = notes,
            categories = categoriesJson?.let {
                try { json.decodeFromString<List<String>>(it) }
                catch (e: Exception) { emptyList() }
            } ?: emptyList(),
            mechanics = mechanicsJson?.let {
                try { json.decodeFromString<List<String>>(it) }
                catch (e: Exception) { emptyList() }
            } ?: emptyList(),
            bggImageUrl = bggImageUrl,
            localBggImagePath = localBggImagePath,
            isExpansion = isExpansion,
            parentGameId = parentGameId,
            parentBggId = parentBggId,
            lentToPersonName = lentToPersonName,
            lentAt = lentAt?.let { Instant.ofEpochMilli(it) },
            borrowedFromPersonName = borrowedFromPersonName,
            borrowedAt = borrowedAt?.let { Instant.ofEpochMilli(it) },
            createdAt = Instant.ofEpochMilli(createdAt),
            updatedAt = Instant.ofEpochMilli(updatedAt)
        )
    }

    private fun Game.toEntity(): GameEntity {
        return GameEntity(
            id = id,
            title = title,
            normalizedTitle = normalizedTitle,
            bggId = bggId,
            bggRating = bggRating,
            minPlayers = minPlayers,
            maxPlayers = maxPlayers,
            bestPlayerCount = bestPlayerCount,
            yearPublished = yearPublished,
            playingTime = playingTime,
            minAge = minAge,
            weight = weight,
            description = description,
            myRating = myRating,
            played = played,
            lastPlayedAt = lastPlayedAt?.toEpochMilli(),
            isWishlist = isWishlist,
            isSeenElsewhere = isSeenElsewhere,
            nicePhotoUri = nicePhotoUri,
            notes = notes,
            categoriesJson = if (categories.isNotEmpty()) json.encodeToString(categories) else null,
            mechanicsJson = if (mechanics.isNotEmpty()) json.encodeToString(mechanics) else null,
            bggImageUrl = bggImageUrl,
            localBggImagePath = localBggImagePath,
            isExpansion = isExpansion,
            parentGameId = parentGameId,
            parentBggId = parentBggId,
            lentToPersonName = lentToPersonName,
            lentAt = lentAt?.toEpochMilli(),
            borrowedFromPersonName = borrowedFromPersonName,
            borrowedAt = borrowedAt?.toEpochMilli(),
            createdAt = createdAt.toEpochMilli(),
            updatedAt = Instant.now().toEpochMilli()
        )
    }

    // Wishlist methods
    fun getWishlistGames(): Flow<List<Game>> {
        return gameDao.getWishlistGames().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getInventoryGames(): Flow<List<Game>> {
        return gameDao.getInventoryGames().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getWishlistCount(): Flow<Int> = gameDao.getWishlistCount()

    suspend fun moveToInventory(gameId: String) {
        val game = gameDao.getGameById(gameId)
        game?.let {
            gameDao.updateGame(it.copy(
                isWishlist = false,
                isSeenElsewhere = false,
                updatedAt = System.currentTimeMillis()
            ))
            triggerAutoBackupIfEnabled()
        }
    }

    suspend fun moveToWishlist(gameId: String) {
        val game = gameDao.getGameById(gameId)
        game?.let {
            gameDao.updateGame(it.copy(
                isWishlist = true,
                isSeenElsewhere = false,
                updatedAt = System.currentTimeMillis()
            ))
            triggerAutoBackupIfEnabled()
        }
    }

    // Seen elsewhere methods
    fun getSeenElsewhereGames(): Flow<List<Game>> {
        return gameDao.getSeenElsewhereGames().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getSeenElsewhereCount(): Flow<Int> = gameDao.getSeenElsewhereCount()

    suspend fun moveToSeenElsewhere(gameId: String) {
        val game = gameDao.getGameById(gameId)
        game?.let {
            gameDao.updateGame(it.copy(
                isWishlist = false,
                isSeenElsewhere = true,
                updatedAt = System.currentTimeMillis()
            ))
            triggerAutoBackupIfEnabled()
        }
    }

    // ============================================
    // LOAN TRACKING METHODS
    // ============================================

    /**
     * Mark a game as lent out to someone.
     * Also records the loan in the history table.
     * @param gameId The ID of the game to lend
     * @param personName The name of the person borrowing the game
     */
    suspend fun lendGame(gameId: String, personName: String) {
        val now = System.currentTimeMillis()
        gameDao.updateLentStatus(gameId, personName, now)
        // Record in loan history
        loanDao.insertLoan(
            LoanEntity(
                gameId = gameId,
                loanType = LoanEntity.LOAN_TYPE_LENT,
                personName = personName,
                startedAt = now
            )
        )
        triggerAutoBackupIfEnabled()
    }

    /**
     * Mark a lent game as returned.
     * Also updates the loan history record.
     * @param gameId The ID of the game being returned
     */
    suspend fun markLentGameReturned(gameId: String) {
        // Mark the active loan as returned in history
        val activeLoan = loanDao.getActiveLoanForGame(gameId)
        activeLoan?.let {
            loanDao.markLoanReturned(it.id, System.currentTimeMillis())
        }
        gameDao.updateLentStatus(gameId, null, null)
        triggerAutoBackupIfEnabled()
    }

    /**
     * Mark a game as borrowed from someone.
     * Also records the loan in the history table.
     * @param gameId The ID of the game
     * @param personName The name of the person the game was borrowed from
     */
    suspend fun borrowGame(gameId: String, personName: String) {
        val now = System.currentTimeMillis()
        gameDao.updateBorrowedStatus(gameId, personName, now)
        // Record in loan history
        loanDao.insertLoan(
            LoanEntity(
                gameId = gameId,
                loanType = LoanEntity.LOAN_TYPE_BORROWED,
                personName = personName,
                startedAt = now
            )
        )
        triggerAutoBackupIfEnabled()
    }

    /**
     * Mark a borrowed game as returned.
     * Also updates the loan history record.
     * @param gameId The ID of the borrowed game
     */
    suspend fun markBorrowedGameReturned(gameId: String) {
        // Mark the active loan as returned in history
        val activeLoan = loanDao.getActiveLoanForGame(gameId)
        activeLoan?.let {
            loanDao.markLoanReturned(it.id, System.currentTimeMillis())
        }
        gameDao.updateBorrowedStatus(gameId, null, null)
        triggerAutoBackupIfEnabled()
    }

    /**
     * Get all games that are currently lent out.
     */
    fun getLentOutGames(): Flow<List<Game>> {
        return gameDao.getLentOutGames().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    /**
     * Get the count of games currently lent out.
     */
    fun getLentOutCount(): Flow<Int> = gameDao.getLentOutCount()

    /**
     * Get all games that are currently borrowed.
     */
    fun getBorrowedGames(): Flow<List<Game>> {
        return gameDao.getBorrowedGames().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    /**
     * Get the count of games currently borrowed.
     */
    fun getBorrowedCount(): Flow<Int> = gameDao.getBorrowedCount()

    /**
     * Get the count of inventory games that are at home (not lent out).
     */
    fun getAtHomeCount(): Flow<Int> = gameDao.getAtHomeCount()

    // Stats methods
    fun getTotalGameCount(): Flow<Int> = gameDao.getTotalGameCount()
    fun getPlayedGameCount(): Flow<Int> = gameDao.getPlayedGameCount()
    fun getUnplayedGameCount(): Flow<Int> = gameDao.getUnplayedGameCount()
    fun getAverageBggRating(): Flow<Double?> = gameDao.getAverageBggRating()
    fun getTotalPlayingTime(): Flow<Int?> = gameDao.getTotalPlayingTime()

    fun getRecentlyAddedGames(limit: Int = 5): Flow<List<Game>> {
        return gameDao.getRecentlyAddedGames(limit).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    // Filter count methods
    fun getCountForPlayerCount(playerCount: Int): Flow<Int> = gameDao.getCountForPlayerCount(playerCount)
    fun getCountForQuickGames(): Flow<Int> = gameDao.getCountForQuickGames()
    fun getCountForMediumGames(): Flow<Int> = gameDao.getCountForMediumGames()
    fun getCountForLongGames(): Flow<Int> = gameDao.getCountForLongGames()
    fun getCountForEpicGames(): Flow<Int> = gameDao.getCountForEpicGames()
    fun getCountForLightGames(): Flow<Int> = gameDao.getCountForLightGames()
    fun getCountForMediumLightGames(): Flow<Int> = gameDao.getCountForMediumLightGames()
    fun getCountForMediumWeightGames(): Flow<Int> = gameDao.getCountForMediumWeightGames()
    fun getCountForHeavyGames(): Flow<Int> = gameDao.getCountForHeavyGames()
    fun getCountForPlayedGames(): Flow<Int> = gameDao.getCountForPlayedGames()
    fun getCountForUnplayedGames(): Flow<Int> = gameDao.getCountForUnplayedGames()

    // Min age filter counts
    fun getCountForAge3Games(): Flow<Int> = gameDao.getCountForAge3Games()
    fun getCountForAge6Games(): Flow<Int> = gameDao.getCountForAge6Games()
    fun getCountForAge8Games(): Flow<Int> = gameDao.getCountForAge8Games()
    fun getCountForAge10Games(): Flow<Int> = gameDao.getCountForAge10Games()
    fun getCountForAge12Games(): Flow<Int> = gameDao.getCountForAge12Games()
    fun getCountForAge14Games(): Flow<Int> = gameDao.getCountForAge14Games()

    // Enhanced stats methods
    fun getSoloPlayableCount(): Flow<Int> = gameDao.getSoloPlayableCount()
    fun getAverageMyRating(): Flow<Double?> = gameDao.getAverageMyRating()
    fun getRatedGameCount(): Flow<Int> = gameDao.getRatedGameCount()
    fun getCountByMyRating(rating: Int): Flow<Int> = gameDao.getCountByMyRating(rating)

    // Rating distribution for full 1-10 scale
    fun getRatingDistribution() = gameDao.getRatingDistribution()

    fun getExpansionCount(): Flow<Int> = gameDao.getExpansionCount()
    fun getBaseGameCount(): Flow<Int> = gameDao.getBaseGameCount()
    fun getPartyGameCount(): Flow<Int> = gameDao.getPartyGameCount()
    fun getCountForBestPlayerCount(count: Int): Flow<Int> = gameDao.getCountForBestPlayerCount(count)
    fun getAveragePlayingTime(): Flow<Double?> = gameDao.getAveragePlayingTime()
    fun getGamesAddedSince(timestamp: Long): Flow<Int> = gameDao.getGamesAddedSince(timestamp)

    fun getOldestUnplayedGames(limit: Int = 5): Flow<List<Game>> {
        return gameDao.getOldestUnplayedGames(limit).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getDustyGames(cutoffTimestamp: Long, limit: Int = 5): Flow<List<Game>> {
        return gameDao.getDustyGames(cutoffTimestamp, limit).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getHiddenGems(limit: Int = 5): Flow<List<Game>> {
        return gameDao.getHiddenGems(limit).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getOverratedGames(limit: Int = 5): Flow<List<Game>> {
        return gameDao.getOverratedGames(limit).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getAllGameCreationDates(): Flow<List<Long>> = gameDao.getAllGameCreationDates()

    fun getAllCategoriesAndMechanicsStats(): Flow<Pair<Map<String, Int>, Map<String, Int>>> {
        return gameDao.getAllCategoriesAndMechanics().map { pairs ->
            val categoryCounts = mutableMapOf<String, Int>()
            val mechanicCounts = mutableMapOf<String, Int>()

            for (pair in pairs) {
                pair.categoriesJson?.let { catJson ->
                    try {
                        val categories = json.decodeFromString<List<String>>(catJson)
                        categories.forEach { cat ->
                            categoryCounts[cat] = (categoryCounts[cat] ?: 0) + 1
                        }
                    } catch (_: Exception) {}
                }
                pair.mechanicsJson?.let { mechJson ->
                    try {
                        val mechanics = json.decodeFromString<List<String>>(mechJson)
                        mechanics.forEach { mech ->
                            mechanicCounts[mech] = (mechanicCounts[mech] ?: 0) + 1
                        }
                    } catch (_: Exception) {}
                }
            }

            Pair(categoryCounts, mechanicCounts)
        }
    }

    suspend fun updateDescription(gameId: String, description: String) {
        gameDao.updateDescription(gameId, description)
        triggerAutoBackupIfEnabled()
    }

    suspend fun updateBggImageUrl(gameId: String, imageUrl: String?) {
        gameDao.updateBggImageUrl(gameId, imageUrl)
        triggerAutoBackupIfEnabled()
    }

    suspend fun updateLocalBggImagePath(gameId: String, localPath: String?) {
        gameDao.updateLocalBggImagePath(gameId, localPath)
        triggerAutoBackupIfEnabled()
    }

    /**
     * Downloads a BGG image and saves it locally.
     * Returns the local file URI string or null if download failed.
     */
    suspend fun downloadBggImage(gameId: String, imageUrl: String): String? {
        return try {
            kotlinx.coroutines.withContext(Dispatchers.IO) {
                val photosDir = File(context.filesDir, "game_photos")
                if (!photosDir.exists()) {
                    photosDir.mkdirs()
                }

                val fileName = "bgg_${gameId}.jpg"
                val destFile = File(photosDir, fileName)

                // Download the image
                val url = java.net.URL(imageUrl)
                url.openStream().use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                val localUri = Uri.fromFile(destFile).toString()
                // Update the database
                gameDao.updateLocalBggImagePath(gameId, localUri)
                triggerAutoBackupIfEnabled()

                Log.d(TAG, "Downloaded BGG image for game $gameId to $localUri")
                localUri
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to download BGG image for game $gameId", e)
            null
        }
    }

    /**
     * Downloads BGG images for all games that have a bggImageUrl but no localBggImagePath.
     * Call this on app startup to migrate existing games.
     */
    suspend fun downloadMissingBggImages(): Int {
        var downloadedCount = 0
        try {
            val gamesNeedingDownload = gameDao.getGamesWithMissingLocalBggImage()
            for (entity in gamesNeedingDownload) {
                entity.bggImageUrl?.let { imageUrl ->
                    val result = downloadBggImage(entity.id, imageUrl)
                    if (result != null) {
                        downloadedCount++
                    }
                }
            }
            if (downloadedCount > 0) {
                Log.i(TAG, "Downloaded $downloadedCount BGG image(s)")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error downloading missing BGG images", e)
        }
        return downloadedCount
    }

    /**
     * Re-downloads all BGG images where the local file is missing.
     * This is useful after restoring from backup when the image files are deleted.
     * @param onProgress callback with (current, total) progress
     * @return number of images successfully downloaded
     */
    suspend fun redownloadAllBggImages(onProgress: (Int, Int) -> Unit = { _, _ -> }): Int {
        var downloadedCount = 0
        var checkedCount = 0
        var missingCount = 0
        try {
            val gamesWithBggUrl = gameDao.getGamesWithBggImageUrl()
            val total = gamesWithBggUrl.size
            Log.i(TAG, "Checking BGG images for $total games")

            for ((index, entity) in gamesWithBggUrl.withIndex()) {
                entity.bggImageUrl?.let { imageUrl ->
                    checkedCount++
                    // Check if local file actually exists and has content
                    val localPath = entity.localBggImagePath
                    val fileExists = checkLocalImageExists(localPath)

                    if (!fileExists) {
                        missingCount++
                        Log.d(TAG, "Missing image for ${entity.title}: localPath=$localPath")
                        val result = downloadBggImage(entity.id, imageUrl)
                        if (result != null) {
                            downloadedCount++
                            Log.d(TAG, "Downloaded image for ${entity.title}")
                        } else {
                            Log.w(TAG, "Failed to download image for ${entity.title}")
                        }
                    }
                }
                onProgress(index + 1, total)
            }

            Log.i(TAG, "Checked $checkedCount games, $missingCount missing, re-downloaded $downloadedCount BGG image(s)")
        } catch (e: Exception) {
            Log.e(TAG, "Error re-downloading BGG images", e)
        }
        return downloadedCount
    }

    /**
     * Gets games that have a BGG ID but no image URL stored.
     * These need to have the image URL fetched from BGG before downloading.
     */
    suspend fun getGamesWithBggIdButNoImageUrl(): List<Game> {
        return gameDao.getGamesWithBggIdButNoImageUrl().map { it.toDomain() }
    }

    /**
     * Gets all games that have a BGG ID (for bulk refresh operations).
     */
    suspend fun getAllGamesWithBggId(): List<Game> {
        return gameDao.getAllGamesWithBggId().map { it.toDomain() }
    }

    /**
     * Checks if a local image file actually exists and has content.
     */
    private fun checkLocalImageExists(localPath: String?): Boolean {
        if (localPath.isNullOrBlank()) {
            return false
        }

        return try {
            val file = when {
                localPath.startsWith("file://") -> {
                    val uri = android.net.Uri.parse(localPath)
                    java.io.File(uri.path ?: return false)
                }
                localPath.startsWith("/") -> {
                    java.io.File(localPath)
                }
                else -> {
                    Log.w(TAG, "Unknown path format: $localPath")
                    return false
                }
            }

            val exists = file.exists() && file.length() > 0
            if (!exists) {
                Log.d(TAG, "File check failed: path=$localPath, exists=${file.exists()}, length=${if (file.exists()) file.length() else -1}")
            }
            exists
        } catch (e: Exception) {
            Log.e(TAG, "Error checking file: $localPath", e)
            false
        }
    }

    // Categories and mechanics methods
    fun getAllCategories(): Flow<List<String>> {
        return gameDao.getAllGames().map { entities ->
            entities
                .flatMap { entity ->
                    entity.categoriesJson?.let {
                        try { json.decodeFromString<List<String>>(it) }
                        catch (e: Exception) { emptyList() }
                    } ?: emptyList()
                }
                .distinct()
                .sorted()
        }
    }

    fun getAllMechanics(): Flow<List<String>> {
        return gameDao.getAllGames().map { entities ->
            entities
                .flatMap { entity ->
                    entity.mechanicsJson?.let {
                        try { json.decodeFromString<List<String>>(it) }
                        catch (e: Exception) { emptyList() }
                    } ?: emptyList()
                }
                .distinct()
                .sorted()
        }
    }

    suspend fun updateCategoriesAndMechanics(gameId: String, categories: List<String>, mechanics: List<String>) {
        val categoriesJson = if (categories.isNotEmpty()) json.encodeToString(categories) else null
        val mechanicsJson = if (mechanics.isNotEmpty()) json.encodeToString(mechanics) else null
        gameDao.updateCategoriesAndMechanics(gameId, categoriesJson, mechanicsJson)
        triggerAutoBackupIfEnabled()
    }

    suspend fun updateBestPlayerCount(gameId: String, bestPlayerCount: Int?) {
        gameDao.updateBestPlayerCount(gameId, bestPlayerCount)
        triggerAutoBackupIfEnabled()
    }

    suspend fun getGamesNeedingEnrichment(): List<Game> {
        return gameDao.getGamesNeedingEnrichment().map { it.toDomain() }
    }

    /**
     * Cleans up orphaned photo files that don't belong to any game.
     * Call this on app startup to reclaim storage space.
     */
    suspend fun cleanupOrphanedPhotos(): Int {
        var deletedCount = 0
        try {
            // Get all photo URIs from the database
            val allGames = gameDao.getAllGames().first()
            val validPhotoFiles = allGames.mapNotNull { game ->
                game.nicePhotoUri?.let { uriString ->
                    try {
                        val uri = Uri.parse(uriString)
                        uri.lastPathSegment
                    } catch (e: Exception) {
                        null
                    }
                }
            }.toSet()

            // Find all game photo files in the app's files directory
            val photosDir = context.filesDir
            val photoFiles = photosDir.listFiles { file ->
                file.name.startsWith("game_photo_") && file.extension in listOf("jpg", "jpeg", "png")
            } ?: emptyArray()

            // Delete files that aren't referenced by any game
            for (file in photoFiles) {
                if (file.name !in validPhotoFiles) {
                    if (file.delete()) {
                        Log.d(TAG, "Deleted orphaned photo: ${file.name}")
                        deletedCount++
                    }
                }
            }

            if (deletedCount > 0) {
                Log.i(TAG, "Cleaned up $deletedCount orphaned photo(s)")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error during orphaned photo cleanup", e)
        }
        return deletedCount
    }

    // Expansion methods
    fun getExpansionsForGame(gameId: String): Flow<List<Game>> {
        return gameDao.getExpansionsForGame(gameId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun getOwnedBggIds(ids: List<Int>): Set<Int> =
        if (ids.isEmpty()) emptySet() else gameDao.getOwnedBggIds(ids).toSet()

    suspend fun findByBggId(bggId: Int): Game? {
        return gameDao.findByBggId(bggId)?.toDomain()
    }

    suspend fun setParentGame(gameId: String, parentId: String?) {
        gameDao.setParentGame(gameId, parentId)
        triggerAutoBackupIfEnabled()
    }

    suspend fun updateExpansionInfo(gameId: String, isExpansion: Boolean, parentBggId: Int?) {
        gameDao.updateExpansionInfo(gameId, isExpansion, parentBggId)
        triggerAutoBackupIfEnabled()
    }

    /**
     * Auto-link an expansion to its parent game if both exist in the inventory.
     * Call this after adding a game or fetching BGG data.
     */
    suspend fun autoLinkExpansion(game: Game) {
        if (game.isExpansion && game.parentBggId != null && game.parentGameId == null) {
            val parent = gameDao.findByBggId(game.parentBggId)
            if (parent != null) {
                Log.d(TAG, "Auto-linking expansion ${game.title} to parent ${parent.title}")
                gameDao.setParentGame(game.id, parent.id)
                triggerAutoBackupIfEnabled()
            }
        }
    }

    /**
     * Link orphan expansions to a newly added base game.
     * Call this when a base game is added that might have orphan expansions waiting.
     */
    suspend fun linkOrphanExpansions(baseGame: Game) {
        if (baseGame.bggId != null && !baseGame.isExpansion) {
            val orphans = gameDao.getOrphanExpansionsForBggId(baseGame.bggId)
            for (orphan in orphans) {
                Log.d(TAG, "Linking orphan expansion ${orphan.title} to base game ${baseGame.title}")
                gameDao.setParentGame(orphan.id, baseGame.id)
            }
            if (orphans.isNotEmpty()) {
                triggerAutoBackupIfEnabled()
            }
        }
    }

    suspend fun getParentGame(game: Game): Game? {
        return game.parentGameId?.let { gameDao.getGameById(it)?.toDomain() }
    }

    // Data quality methods
    fun getMissingDescriptionCount(): Flow<Int> = gameDao.getMissingDescriptionCount()
    fun getGamesMissingDescription(): Flow<List<Game>> {
        return gameDao.getGamesMissingDescription().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getMissingImageCount(): Flow<Int> = gameDao.getMissingImageCount()
    fun getGamesMissingImage(): Flow<List<Game>> {
        return gameDao.getGamesMissingImage().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getMissingBggCount(): Flow<Int> = gameDao.getMissingBggCount()
    fun getGamesMissingBgg(): Flow<List<Game>> {
        return gameDao.getGamesMissingBgg().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getMissingRatingCount(): Flow<Int> = gameDao.getMissingRatingCount()
    fun getGamesMissingRating(): Flow<List<Game>> {
        return gameDao.getGamesMissingRating().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    // ============================================
    // ADVANCED STATS (Data Nerd Mode 🤓)
    // ============================================

    // --- Collection Age Analysis ---
    fun getAverageGameAge(): Flow<Double?> = gameDao.getAverageGameAge()
    fun getOldestPublishedGame(): Flow<Game?> = gameDao.getOldestPublishedGame().map { it?.toDomain() }
    fun getNewestPublishedGame(): Flow<Game?> = gameDao.getNewestPublishedGame().map { it?.toDomain() }
    fun getVintageGameCount(): Flow<Int> = gameDao.getVintageGameCount()
    fun getModernClassicsCount(): Flow<Int> = gameDao.getModernClassicsCount()
    fun getRecentGameCount(): Flow<Int> = gameDao.getRecentGameCount()
    fun getDecadeDistribution() = gameDao.getDecadeDistribution()

    // --- Sweet Spot Analysis ---
    fun getAverageWeightOfFavorites(): Flow<Double?> = gameDao.getAverageWeightOfFavorites()
    fun getAverageDurationOfFavorites(): Flow<Double?> = gameDao.getAverageDurationOfFavorites()
    fun getFavoritePlayerCount() = gameDao.getFavoritePlayerCount()
    fun getRatingWeightPairs() = gameDao.getRatingWeightPairs()

    // --- Best Player Count Intelligence ---
    fun getGamesBestAt(playerCount: Int, limit: Int = 5): Flow<List<Game>> {
        return gameDao.getGamesBestAt(playerCount, limit).map { entities ->
            entities.map { it.toDomain() }
        }
    }
    fun getFlexibleGames(limit: Int = 5): Flow<List<Game>> {
        return gameDao.getFlexibleGames(limit).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    // --- Expansion Utilization ---
    fun getPlayedExpansionCount(): Flow<Int> = gameDao.getPlayedExpansionCount()
    fun getUnplayedExpansions(): Flow<List<Game>> {
        return gameDao.getUnplayedExpansions().map { entities ->
            entities.map { it.toDomain() }
        }
    }
    fun getOrphanExpansions(): Flow<List<Game>> {
        return gameDao.getOrphanExpansions().map { entities ->
            entities.map { it.toDomain() }
        }
    }
    fun getBaseGamesWithMostExpansions(limit: Int = 5) = gameDao.getBaseGamesWithMostExpansions(limit)

    // --- Quirky Stats ---
    fun getLongestNamedGame(): Flow<Game?> = gameDao.getLongestNamedGame().map { it?.toDomain() }
    fun getShortestNamedGame(): Flow<Game?> = gameDao.getShortestNamedGame().map { it?.toDomain() }
    fun getMostContrarianPositive(): Flow<Game?> = gameDao.getMostContrarianPositive().map { it?.toDomain() }
    fun getMostContrarianNegative(): Flow<Game?> = gameDao.getMostContrarianNegative().map { it?.toDomain() }
    fun getLongestInCollection(): Flow<Game?> = gameDao.getLongestInCollection().map { it?.toDomain() }
    fun getFastestToTable(): Flow<Game?> = gameDao.getFastestToTable().map { it?.toDomain() }

    // --- Wishlist Analysis ---
    fun getWishlistAverageBggRating(): Flow<Double?> = gameDao.getWishlistAverageBggRating()
    fun getWishlistAverageWeight(): Flow<Double?> = gameDao.getWishlistAverageWeight()

    // --- Collection Health Metrics ---
    fun getCompleteDataCount(): Flow<Int> = gameDao.getCompleteDataCount()
    fun getAverageRatingOfPlayed(): Flow<Double?> = gameDao.getAverageRatingOfPlayed()
    fun getAverageRatingOfUnplayed(): Flow<Double?> = gameDao.getAverageRatingOfUnplayed()
    fun getAverageWeightOfPlayed(): Flow<Double?> = gameDao.getAverageWeightOfPlayed()
    fun getAverageWeightOfUnplayed(): Flow<Double?> = gameDao.getAverageWeightOfUnplayed()

    /**
     * Calculate Pearson correlation coefficient between two lists.
     * Returns value between -1 and 1, or null if not enough data.
     */
    fun calculateCorrelation(pairs: List<Pair<Double, Double>>): Double? {
        if (pairs.size < 3) return null

        val n = pairs.size
        val sumX = pairs.sumOf { it.first }
        val sumY = pairs.sumOf { it.second }
        val sumXY = pairs.sumOf { it.first * it.second }
        val sumX2 = pairs.sumOf { it.first * it.first }
        val sumY2 = pairs.sumOf { it.second * it.second }

        val numerator = n * sumXY - sumX * sumY
        val denominator = kotlin.math.sqrt((n * sumX2 - sumX * sumX) * (n * sumY2 - sumY * sumY))

        return if (denominator == 0.0) null else numerator / denominator
    }

    /**
     * Calculate collection diversity stats from categories and mechanics.
     */
    data class DiversityStats(
        val uniqueCategories: Int,
        val uniqueMechanics: Int,
        val topCategories: List<Pair<String, Int>>,
        val topMechanics: List<Pair<String, Int>>,
        val missingCommonCategories: List<String>
    )

    fun calculateDiversityStats(
        categoriesAndMechanics: List<Pair<List<String>, List<String>>>
    ): DiversityStats {
        val categoryCounts = mutableMapOf<String, Int>()
        val mechanicCounts = mutableMapOf<String, Int>()

        categoriesAndMechanics.forEach { (categories, mechanics) ->
            categories.forEach { cat ->
                categoryCounts[cat] = (categoryCounts[cat] ?: 0) + 1
            }
            mechanics.forEach { mech ->
                mechanicCounts[mech] = (mechanicCounts[mech] ?: 0) + 1
            }
        }

        // Common BGG categories that are often missing
        val commonCategories = listOf(
            "Party Game", "Abstract Strategy", "Dexterity", "Wargame",
            "Card Game", "Dice", "Economic", "Fantasy", "Fighting",
            "Horror", "Science Fiction", "Puzzle", "Trivia"
        )
        val missingCategories = commonCategories.filter { it !in categoryCounts.keys }

        return DiversityStats(
            uniqueCategories = categoryCounts.size,
            uniqueMechanics = mechanicCounts.size,
            topCategories = categoryCounts.toList().sortedByDescending { it.second }.take(10),
            topMechanics = mechanicCounts.toList().sortedByDescending { it.second }.take(10),
            missingCommonCategories = missingCategories.take(5)
        )
    }
}
