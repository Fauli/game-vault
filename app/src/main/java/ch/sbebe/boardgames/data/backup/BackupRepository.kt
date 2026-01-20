package ch.sbebe.boardgames.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import ch.sbebe.boardgames.data.local.GameDao
import ch.sbebe.boardgames.data.local.LoanDao
import ch.sbebe.boardgames.data.local.PlaySessionDao
import ch.sbebe.boardgames.data.local.PlaySessionImageDao
import ch.sbebe.boardgames.data.local.TagDao
import ch.sbebe.boardgames.data.local.entity.GameEntity
import ch.sbebe.boardgames.data.local.entity.LoanEntity
import ch.sbebe.boardgames.data.local.entity.GameTagCrossRef
import ch.sbebe.boardgames.data.local.entity.PlaySessionEntity
import ch.sbebe.boardgames.data.local.entity.PlaySessionImageEntity
import ch.sbebe.boardgames.data.local.entity.TagEntity
import ch.sbebe.boardgames.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gameDao: GameDao,
    private val tagDao: TagDao,
    private val playSessionDao: PlaySessionDao,
    private val playSessionImageDao: PlaySessionImageDao,
    private val loanDao: LoanDao,
    private val json: Json,
    private val settingsRepository: SettingsRepository
) {
    companion object {
        private const val TAG = "BackupRepository"
        private const val BACKUP_FILE_NAME = "gamevault_backup.json"
        private const val BACKUP_DEBOUNCE_MS = 30_000L  // 30 seconds
        private const val CURRENT_BACKUP_VERSION = 4
        private const val SESSION_PHOTOS_DIR = "session_photos"
    }

    private val backupMutex = Mutex()
    private var lastBackupTime = 0L

    suspend fun exportToJson(): Result<String> = withContext(Dispatchers.IO) {
        try {
            // Export ALL games (inventory, wishlist, seen elsewhere)
            val games = gameDao.getAllGamesForBackup().first()
            val backupGames = games.map { entity ->
                GameBackup(
                    id = entity.id,
                    title = entity.title,
                    normalizedTitle = entity.normalizedTitle,
                    bggId = entity.bggId,
                    bggRating = entity.bggRating,
                    minPlayers = entity.minPlayers,
                    maxPlayers = entity.maxPlayers,
                    bestPlayerCount = entity.bestPlayerCount,
                    yearPublished = entity.yearPublished,
                    playingTime = entity.playingTime,
                    minAge = entity.minAge,
                    weight = entity.weight,
                    description = entity.description,
                    myRating = entity.myRating,
                    played = entity.played,
                    lastPlayedAt = entity.lastPlayedAt,
                    isWishlist = entity.isWishlist,
                    isSeenElsewhere = entity.isSeenElsewhere,
                    nicePhotoUri = entity.nicePhotoUri,
                    notes = entity.notes,
                    categoriesJson = entity.categoriesJson,
                    mechanicsJson = entity.mechanicsJson,
                    bggImageUrl = entity.bggImageUrl,
                    localBggImagePath = entity.localBggImagePath,
                    isExpansion = entity.isExpansion,
                    parentGameId = entity.parentGameId,
                    parentBggId = entity.parentBggId,
                    lentToPersonName = entity.lentToPersonName,
                    lentAt = entity.lentAt,
                    borrowedFromPersonName = entity.borrowedFromPersonName,
                    borrowedAt = entity.borrowedAt,
                    createdAt = entity.createdAt,
                    updatedAt = entity.updatedAt
                )
            }

            // Export tags
            val tags = tagDao.getAllTags().first()
            val backupTags = tags.map { entity ->
                TagBackup(
                    id = entity.id,
                    name = entity.name,
                    color = entity.color,
                    createdAt = entity.createdAt
                )
            }

            // Export game-tag relationships
            val gameTags = tagDao.getAllGameTagMappings().first()
            val backupGameTags = gameTags.map { crossRef ->
                GameTagBackup(
                    gameId = crossRef.gameId,
                    tagId = crossRef.tagId
                )
            }

            // Export play sessions
            val playSessions = playSessionDao.getAllPlaySessions().first()
            val backupPlaySessions = playSessions.map { entity ->
                PlaySessionBackup(
                    id = entity.id,
                    gameId = entity.gameId,
                    playedAt = entity.playedAt,
                    playerCount = entity.playerCount,
                    players = entity.players,
                    winner = entity.winner,
                    notes = entity.notes,
                    durationMinutes = entity.durationMinutes,
                    createdAt = entity.createdAt
                )
            }

            // Export play session images
            val playSessionImages = playSessionImageDao.getAllImages()
            val backupPlaySessionImages = playSessionImages.map { entity ->
                PlaySessionImageBackup(
                    id = entity.id,
                    playSessionId = entity.playSessionId,
                    imageUri = entity.imageUri,
                    createdAt = entity.createdAt
                )
            }

            // Export loans history
            val loans = loanDao.getAllLoans().first()
            val backupLoans = loans.map { entity ->
                LoanBackup(
                    id = entity.id,
                    gameId = entity.gameId,
                    loanType = entity.loanType,
                    personName = entity.personName,
                    startedAt = entity.startedAt,
                    returnedAt = entity.returnedAt,
                    isActive = entity.isActive,
                    notes = entity.notes
                )
            }

            val backup = BackupData(
                version = CURRENT_BACKUP_VERSION,
                games = backupGames,
                tags = backupTags,
                gameTags = backupGameTags,
                playSessions = backupPlaySessions,
                playSessionImages = backupPlaySessionImages,
                loans = backupLoans
            )
            val jsonString = json.encodeToString(backup)
            Result.success(jsonString)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val jsonResult = exportToJson()
            if (jsonResult.isFailure) {
                return@withContext Result.failure(jsonResult.exceptionOrNull()!!)
            }

            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(jsonResult.getOrThrow().toByteArray())
            } ?: return@withContext Result.failure(Exception("Could not open file for writing"))

            val backup = json.decodeFromString<BackupData>(jsonResult.getOrThrow())
            Result.success(backup.games.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importFromUri(uri: Uri, mergeStrategy: MergeStrategy = MergeStrategy.SKIP_EXISTING): Result<ImportResult> = withContext(Dispatchers.IO) {
        try {
            val jsonString = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader().readText()
            } ?: return@withContext Result.failure(Exception("Could not open file for reading"))

            val backup = json.decodeFromString<BackupData>(jsonString)

            var gamesImported = 0
            var gamesSkipped = 0
            var gamesUpdated = 0

            // Import games
            for (gameBackup in backup.games) {
                val existingByBggId = gameBackup.bggId?.let { gameDao.getGameByBggId(it) }
                val existingByTitle = gameDao.getGameByNormalizedTitle(gameBackup.normalizedTitle)
                val existing = existingByBggId ?: existingByTitle

                when {
                    existing == null -> {
                        // New game - insert with all fields
                        gameDao.insertGame(gameBackup.toEntity())
                        gamesImported++
                    }
                    mergeStrategy == MergeStrategy.SKIP_EXISTING -> {
                        gamesSkipped++
                    }
                    mergeStrategy == MergeStrategy.OVERWRITE -> {
                        gameDao.updateGame(gameBackup.toEntity().copy(id = existing.id))
                        gamesUpdated++
                    }
                    mergeStrategy == MergeStrategy.MERGE -> {
                        // Merge: keep existing values if backup doesn't have them
                        val merged = mergeGameEntity(existing, gameBackup)
                        gameDao.updateGame(merged)
                        gamesUpdated++
                    }
                }
            }

            // Import tags (always merge - skip existing by name)
            var tagsImported = 0
            for (tagBackup in backup.tags) {
                val existingTag = tagDao.getTagByName(tagBackup.name)
                if (existingTag == null) {
                    tagDao.insertTag(tagBackup.toEntity())
                    tagsImported++
                }
            }

            // Import game-tag relationships
            // First, build a map of old tag IDs to new tag IDs (in case tags were merged)
            val tagIdMap = mutableMapOf<String, String>()
            for (tagBackup in backup.tags) {
                val existingTag = tagDao.getTagByName(tagBackup.name)
                if (existingTag != null) {
                    tagIdMap[tagBackup.id] = existingTag.id
                }
            }

            var gameTagsImported = 0
            for (gameTagBackup in backup.gameTags) {
                // Map the tag ID (in case tag was merged with existing)
                val actualTagId = tagIdMap[gameTagBackup.tagId] ?: gameTagBackup.tagId

                // Check if the game exists
                val gameExists = gameDao.getGameById(gameTagBackup.gameId) != null
                val tagExists = tagDao.getTagById(actualTagId) != null

                if (gameExists && tagExists) {
                    try {
                        tagDao.addTagToGame(GameTagCrossRef(gameTagBackup.gameId, actualTagId))
                        gameTagsImported++
                    } catch (e: Exception) {
                        // Ignore duplicates
                    }
                }
            }

            // Import play sessions
            var playSessionsImported = 0
            for (playSessionBackup in backup.playSessions) {
                // Check if the game exists
                val gameExists = gameDao.getGameById(playSessionBackup.gameId) != null
                if (gameExists) {
                    val existingSession = playSessionDao.getPlaySessionById(playSessionBackup.id)
                    if (existingSession == null) {
                        playSessionDao.insertPlaySession(playSessionBackup.toEntity())
                        playSessionsImported++
                    }
                }
            }

            // Import play session images
            var playSessionImagesImported = 0
            for (imageBackup in backup.playSessionImages) {
                // Check if the play session exists and file exists
                val sessionExists = playSessionDao.getPlaySessionById(imageBackup.playSessionId) != null
                if (sessionExists && fileExistsAtUri(imageBackup.imageUri)) {
                    try {
                        playSessionImageDao.insertImage(imageBackup.toEntity())
                        playSessionImagesImported++
                    } catch (e: Exception) {
                        // Ignore duplicates
                    }
                }
            }

            // Import loans history
            var loansImported = 0
            for (loanBackup in backup.loans) {
                // Check if the game exists
                val gameExists = gameDao.getGameById(loanBackup.gameId) != null
                if (gameExists) {
                    val existingLoan = loanDao.getLoanById(loanBackup.id)
                    if (existingLoan == null) {
                        loanDao.insertLoan(loanBackup.toEntity())
                        loansImported++
                    }
                }
            }

            Log.d(TAG, "Import complete: games=$gamesImported/$gamesSkipped/$gamesUpdated, tags=$tagsImported, gameTags=$gameTagsImported, playSessions=$playSessionsImported, playSessionImages=$playSessionImagesImported, loans=$loansImported")

            Result.success(ImportResult(
                imported = gamesImported,
                skipped = gamesSkipped,
                updated = gamesUpdated,
                tagsImported = tagsImported,
                gameTagsImported = gameTagsImported,
                playSessionsImported = playSessionsImported,
                playSessionImagesImported = playSessionImagesImported,
                loansImported = loansImported
            ))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun mergeGameEntity(existing: GameEntity, backup: GameBackup): GameEntity {
        return existing.copy(
            bggId = backup.bggId ?: existing.bggId,
            bggRating = backup.bggRating ?: existing.bggRating,
            minPlayers = backup.minPlayers ?: existing.minPlayers,
            maxPlayers = backup.maxPlayers ?: existing.maxPlayers,
            bestPlayerCount = backup.bestPlayerCount ?: existing.bestPlayerCount,
            yearPublished = backup.yearPublished ?: existing.yearPublished,
            playingTime = backup.playingTime ?: existing.playingTime,
            minAge = backup.minAge ?: existing.minAge,
            weight = backup.weight ?: existing.weight,
            description = backup.description ?: existing.description,
            myRating = backup.myRating ?: existing.myRating,
            played = backup.played || existing.played,
            lastPlayedAt = maxOf(backup.lastPlayedAt ?: 0L, existing.lastPlayedAt ?: 0L).takeIf { it > 0 },
            isWishlist = backup.isWishlist || existing.isWishlist,
            isSeenElsewhere = backup.isSeenElsewhere || existing.isSeenElsewhere,
            nicePhotoUri = backup.nicePhotoUri?.takeIf { fileExistsAtUri(it) } ?: existing.nicePhotoUri,
            notes = backup.notes ?: existing.notes,
            categoriesJson = backup.categoriesJson ?: existing.categoriesJson,
            mechanicsJson = backup.mechanicsJson ?: existing.mechanicsJson,
            bggImageUrl = backup.bggImageUrl ?: existing.bggImageUrl,
            localBggImagePath = backup.localBggImagePath ?: existing.localBggImagePath,
            isExpansion = backup.isExpansion || existing.isExpansion,
            parentGameId = backup.parentGameId ?: existing.parentGameId,
            parentBggId = backup.parentBggId ?: existing.parentBggId,
            lentToPersonName = backup.lentToPersonName ?: existing.lentToPersonName,
            lentAt = backup.lentAt ?: existing.lentAt,
            borrowedFromPersonName = backup.borrowedFromPersonName ?: existing.borrowedFromPersonName,
            borrowedAt = backup.borrowedAt ?: existing.borrowedAt,
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun GameBackup.toEntity() = GameEntity(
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
        lastPlayedAt = lastPlayedAt,
        isWishlist = isWishlist,
        isSeenElsewhere = isSeenElsewhere,
        nicePhotoUri = nicePhotoUri?.takeIf { fileExistsAtUri(it) },
        notes = notes,
        categoriesJson = categoriesJson,
        mechanicsJson = mechanicsJson,
        bggImageUrl = bggImageUrl,
        localBggImagePath = localBggImagePath,
        isExpansion = isExpansion,
        parentGameId = parentGameId,
        parentBggId = parentBggId,
        lentToPersonName = lentToPersonName,
        lentAt = lentAt,
        borrowedFromPersonName = borrowedFromPersonName,
        borrowedAt = borrowedAt,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun TagBackup.toEntity() = TagEntity(
        id = id,
        name = name,
        color = color,
        createdAt = createdAt
    )

    private fun PlaySessionBackup.toEntity() = PlaySessionEntity(
        id = id,
        gameId = gameId,
        playedAt = playedAt,
        playerCount = playerCount,
        players = players,
        winner = winner,
        notes = notes,
        durationMinutes = durationMinutes,
        createdAt = createdAt
    )

    private fun LoanBackup.toEntity() = LoanEntity(
        id = id,
        gameId = gameId,
        loanType = loanType,
        personName = personName,
        startedAt = startedAt,
        returnedAt = returnedAt,
        isActive = isActive,
        notes = notes
    )

    private fun PlaySessionImageBackup.toEntity() = PlaySessionImageEntity(
        id = id,
        playSessionId = playSessionId,
        imageUri = imageUri,
        createdAt = createdAt
    )

    // Auto-backup methods
    suspend fun autoBackupToFolder(): Result<Int> = withContext(Dispatchers.IO) {
        backupMutex.withLock {
            try {
                val folderUri = settingsRepository.getBackupFolderUri()
                    ?: return@withContext Result.failure(Exception("No backup folder configured"))

                // Check debounce
                val now = System.currentTimeMillis()
                if (now - lastBackupTime < BACKUP_DEBOUNCE_MS) {
                    Log.d(TAG, "Skipping auto-backup due to debounce")
                    return@withContext Result.success(0)
                }

                Log.d(TAG, "Starting auto-backup to folder: $folderUri")

                // Export to JSON
                val jsonResult = exportToJson()
                if (jsonResult.isFailure) {
                    return@withContext Result.failure(jsonResult.exceptionOrNull()!!)
                }
                val jsonString = jsonResult.getOrThrow()

                // Find or create backup file in folder
                val backupFileUri = findOrCreateBackupFile(folderUri)
                    ?: return@withContext Result.failure(Exception("Could not create backup file"))

                // Write to file
                context.contentResolver.openOutputStream(backupFileUri, "wt")?.use { output ->
                    output.write(jsonString.toByteArray())
                } ?: return@withContext Result.failure(Exception("Could not write to backup file"))

                lastBackupTime = now
                settingsRepository.setLastBackupTimestamp(now)

                val backup = json.decodeFromString<BackupData>(jsonString)
                Log.d(TAG, "Auto-backup completed: ${backup.games.size} games, ${backup.tags.size} tags, ${backup.playSessions.size} play sessions, ${backup.playSessionImages.size} session images, ${backup.loans.size} loans")
                Result.success(backup.games.size)
            } catch (e: Exception) {
                Log.e(TAG, "Auto-backup failed", e)
                Result.failure(e)
            }
        }
    }

    suspend fun restoreFromFolder(): Result<ImportResult> = withContext(Dispatchers.IO) {
        try {
            val folderUri = settingsRepository.getBackupFolderUri()
                ?: return@withContext Result.failure(Exception("No backup folder configured"))

            Log.d(TAG, "Restoring from folder: $folderUri")

            // Find backup file
            val backupFileUri = findBackupFile(folderUri)
                ?: return@withContext Result.failure(Exception("No backup file found in folder"))

            // Import from file
            importFromUri(backupFileUri, MergeStrategy.MERGE)
        } catch (e: Exception) {
            Log.e(TAG, "Restore failed", e)
            Result.failure(e)
        }
    }

    fun isBackupFolderAccessible(): Boolean {
        val folderUri = settingsRepository.getBackupFolderUri() ?: return false
        return try {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(
                folderUri,
                DocumentsContract.getTreeDocumentId(folderUri)
            )
            context.contentResolver.query(docUri, null, null, null, null)?.use { true } ?: false
        } catch (e: Exception) {
            Log.e(TAG, "Backup folder not accessible", e)
            false
        }
    }

    suspend fun getBackupFileInfo(): BackupFileInfo? = withContext(Dispatchers.IO) {
        val folderUri = settingsRepository.getBackupFolderUri() ?: return@withContext null
        val backupFileUri = findBackupFile(folderUri) ?: return@withContext null

        try {
            context.contentResolver.query(
                backupFileUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    DocumentsContract.Document.COLUMN_SIZE
                ),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val lastModified = cursor.getLong(0)
                    val size = cursor.getLong(1)
                    BackupFileInfo(
                        exists = true,
                        lastModified = lastModified,
                        sizeBytes = size
                    )
                } else null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get backup file info", e)
            null
        }
    }

    private fun findBackupFile(folderUri: Uri): Uri? {
        return try {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                folderUri,
                DocumentsContract.getTreeDocumentId(folderUri)
            )

            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME
                ),
                null, null, null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(0)
                    val name = cursor.getString(1)
                    if (name == BACKUP_FILE_NAME) {
                        return@use DocumentsContract.buildDocumentUriUsingTree(folderUri, docId)
                    }
                }
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to find backup file", e)
            null
        }
    }

    private fun findOrCreateBackupFile(folderUri: Uri): Uri? {
        // First, try to find existing file
        val existingFile = findBackupFile(folderUri)
        if (existingFile != null) {
            return existingFile
        }

        // Create new file
        return try {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(
                folderUri,
                DocumentsContract.getTreeDocumentId(folderUri)
            )
            DocumentsContract.createDocument(
                context.contentResolver,
                docUri,
                "application/json",
                BACKUP_FILE_NAME
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create backup file", e)
            null
        }
    }

    /**
     * Checks if a file exists at the given URI string.
     * Used to validate nicePhotoUri during import - if the referenced file
     * doesn't exist on this device, we clear the URI so the BGG image fallback is used.
     */
    private fun fileExistsAtUri(uri: String): Boolean {
        return try {
            val path = when {
                uri.startsWith("file://") -> Uri.parse(uri).path
                uri.startsWith("/") -> uri
                else -> return false
            }
            path != null && File(path).let { it.exists() && it.length() > 0 }
        } catch (e: Exception) {
            false
        }
    }

    // ============================================
    // ZIP EXPORT/IMPORT WITH IMAGES
    // ============================================

    /**
     * Get the estimated size of a backup with images.
     * Returns total size in bytes and image count.
     */
    suspend fun getBackupWithImagesSize(): Pair<Long, Int> = withContext(Dispatchers.IO) {
        var totalSize = 0L
        var imageCount = 0

        // Add JSON backup size estimate (rough)
        val jsonResult = exportToJson()
        if (jsonResult.isSuccess) {
            totalSize += jsonResult.getOrThrow().toByteArray().size
        }

        // Add session photos
        val photosDir = File(context.filesDir, SESSION_PHOTOS_DIR)
        if (photosDir.exists()) {
            photosDir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    totalSize += file.length()
                    imageCount++
                }
            }
        }

        // Add game photos
        val gamePhotosDir = File(context.filesDir, "game_photos")
        if (gamePhotosDir.exists()) {
            gamePhotosDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.startsWith("game_")) {
                    totalSize += file.length()
                    imageCount++
                }
            }
        }

        Pair(totalSize, imageCount)
    }

    /**
     * Export a full backup as a ZIP file containing JSON data and all images.
     */
    suspend fun exportToZip(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        try {
            // Get JSON backup data
            val jsonResult = exportToJson()
            if (jsonResult.isFailure) {
                return@withContext Result.failure(jsonResult.exceptionOrNull()!!)
            }
            val jsonString = jsonResult.getOrThrow()

            context.contentResolver.openOutputStream(uri)?.use { output ->
                ZipOutputStream(output).use { zipOut ->
                    // Add JSON backup file
                    zipOut.putNextEntry(ZipEntry("backup.json"))
                    zipOut.write(jsonString.toByteArray())
                    zipOut.closeEntry()

                    // Add session photos
                    val photosDir = File(context.filesDir, SESSION_PHOTOS_DIR)
                    if (photosDir.exists()) {
                        photosDir.listFiles()?.forEach { file ->
                            if (file.isFile) {
                                zipOut.putNextEntry(ZipEntry("$SESSION_PHOTOS_DIR/${file.name}"))
                                FileInputStream(file).use { input ->
                                    input.copyTo(zipOut)
                                }
                                zipOut.closeEntry()
                            }
                        }
                    }

                    // Add game photos (nice photos and downloaded BGG images)
                    val gamePhotosDir = File(context.filesDir, "game_photos")
                    if (gamePhotosDir.exists()) {
                        gamePhotosDir.listFiles()?.forEach { file ->
                            if (file.isFile) {
                                zipOut.putNextEntry(ZipEntry("game_photos/${file.name}"))
                                FileInputStream(file).use { input ->
                                    input.copyTo(zipOut)
                                }
                                zipOut.closeEntry()
                            }
                        }
                    }
                }
            } ?: return@withContext Result.failure(Exception("Could not open file for writing"))

            val backup = json.decodeFromString<BackupData>(jsonString)
            val imageCount = backup.playSessionImages.size
            Log.d(TAG, "ZIP export completed: ${backup.games.size} games, $imageCount session images")
            Result.success(backup.games.size)
        } catch (e: Exception) {
            Log.e(TAG, "ZIP export failed", e)
            Result.failure(e)
        }
    }

    /**
     * Import a full backup from a ZIP file containing JSON data and images.
     */
    suspend fun importFromZip(uri: Uri, mergeStrategy: MergeStrategy = MergeStrategy.SKIP_EXISTING): Result<ImportResult> = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zipIn ->
                    var jsonString: String? = null
                    val extractedFiles = mutableListOf<String>()

                    var entry = zipIn.nextEntry
                    while (entry != null) {
                        when {
                            entry.name == "backup.json" -> {
                                // Read JSON backup
                                jsonString = zipIn.bufferedReader().readText()
                            }
                            entry.name.startsWith("$SESSION_PHOTOS_DIR/") -> {
                                // Extract session photo
                                val fileName = entry.name.substringAfterLast("/")
                                val photosDir = File(context.filesDir, SESSION_PHOTOS_DIR)
                                if (!photosDir.exists()) photosDir.mkdirs()
                                val destFile = File(photosDir, fileName)
                                FileOutputStream(destFile).use { output ->
                                    zipIn.copyTo(output)
                                }
                                extractedFiles.add(entry.name)
                            }
                            entry.name.startsWith("game_photos/") -> {
                                // Extract game photo
                                val fileName = entry.name.substringAfterLast("/")
                                val photosDir = File(context.filesDir, "game_photos")
                                if (!photosDir.exists()) photosDir.mkdirs()
                                val destFile = File(photosDir, fileName)
                                FileOutputStream(destFile).use { output ->
                                    zipIn.copyTo(output)
                                }
                                extractedFiles.add(entry.name)
                            }
                        }
                        zipIn.closeEntry()
                        entry = zipIn.nextEntry
                    }

                    if (jsonString == null) {
                        return@withContext Result.failure(Exception("No backup.json found in ZIP file"))
                    }

                    Log.d(TAG, "ZIP import: extracted ${extractedFiles.size} image files")

                    // Now import the JSON data - images are already in place
                    val backup = json.decodeFromString<BackupData>(jsonString)
                    importBackupData(backup, mergeStrategy)
                }
            } ?: return@withContext Result.failure(Exception("Could not open file for reading"))
        } catch (e: Exception) {
            Log.e(TAG, "ZIP import failed", e)
            Result.failure(e)
        }
    }

    /**
     * Internal method to import backup data (used by both JSON and ZIP import).
     */
    private suspend fun importBackupData(backup: BackupData, mergeStrategy: MergeStrategy): Result<ImportResult> {
        var gamesImported = 0
        var gamesSkipped = 0
        var gamesUpdated = 0

        // Import games
        for (gameBackup in backup.games) {
            val existingByBggId = gameBackup.bggId?.let { gameDao.getGameByBggId(it) }
            val existingByTitle = gameDao.getGameByNormalizedTitle(gameBackup.normalizedTitle)
            val existing = existingByBggId ?: existingByTitle

            when {
                existing == null -> {
                    gameDao.insertGame(gameBackup.toEntity())
                    gamesImported++
                }
                mergeStrategy == MergeStrategy.SKIP_EXISTING -> {
                    gamesSkipped++
                }
                mergeStrategy == MergeStrategy.OVERWRITE -> {
                    gameDao.updateGame(gameBackup.toEntity().copy(id = existing.id))
                    gamesUpdated++
                }
                mergeStrategy == MergeStrategy.MERGE -> {
                    val merged = mergeGameEntity(existing, gameBackup)
                    gameDao.updateGame(merged)
                    gamesUpdated++
                }
            }
        }

        // Import tags
        var tagsImported = 0
        for (tagBackup in backup.tags) {
            val existingTag = tagDao.getTagByName(tagBackup.name)
            if (existingTag == null) {
                tagDao.insertTag(tagBackup.toEntity())
                tagsImported++
            }
        }

        // Import game-tag relationships
        val tagIdMap = mutableMapOf<String, String>()
        for (tagBackup in backup.tags) {
            val existingTag = tagDao.getTagByName(tagBackup.name)
            if (existingTag != null) {
                tagIdMap[tagBackup.id] = existingTag.id
            }
        }

        var gameTagsImported = 0
        for (gameTagBackup in backup.gameTags) {
            val actualTagId = tagIdMap[gameTagBackup.tagId] ?: gameTagBackup.tagId
            val gameExists = gameDao.getGameById(gameTagBackup.gameId) != null
            val tagExists = tagDao.getTagById(actualTagId) != null

            if (gameExists && tagExists) {
                try {
                    tagDao.addTagToGame(GameTagCrossRef(gameTagBackup.gameId, actualTagId))
                    gameTagsImported++
                } catch (e: Exception) {
                    // Ignore duplicates
                }
            }
        }

        // Import play sessions
        var playSessionsImported = 0
        for (playSessionBackup in backup.playSessions) {
            val gameExists = gameDao.getGameById(playSessionBackup.gameId) != null
            if (gameExists) {
                val existingSession = playSessionDao.getPlaySessionById(playSessionBackup.id)
                if (existingSession == null) {
                    playSessionDao.insertPlaySession(playSessionBackup.toEntity())
                    playSessionsImported++
                }
            }
        }

        // Import play session images
        var playSessionImagesImported = 0
        for (imageBackup in backup.playSessionImages) {
            val sessionExists = playSessionDao.getPlaySessionById(imageBackup.playSessionId) != null
            if (sessionExists && fileExistsAtUri(imageBackup.imageUri)) {
                try {
                    playSessionImageDao.insertImage(imageBackup.toEntity())
                    playSessionImagesImported++
                } catch (e: Exception) {
                    // Ignore duplicates
                }
            }
        }

        // Import loans
        var loansImported = 0
        for (loanBackup in backup.loans) {
            val gameExists = gameDao.getGameById(loanBackup.gameId) != null
            if (gameExists) {
                val existingLoan = loanDao.getLoanById(loanBackup.id)
                if (existingLoan == null) {
                    loanDao.insertLoan(loanBackup.toEntity())
                    loansImported++
                }
            }
        }

        Log.d(TAG, "Import complete: games=$gamesImported/$gamesSkipped/$gamesUpdated, tags=$tagsImported, gameTags=$gameTagsImported, playSessions=$playSessionsImported, playSessionImages=$playSessionImagesImported, loans=$loansImported")

        return Result.success(ImportResult(
            imported = gamesImported,
            skipped = gamesSkipped,
            updated = gamesUpdated,
            tagsImported = tagsImported,
            gameTagsImported = gameTagsImported,
            playSessionsImported = playSessionsImported,
            playSessionImagesImported = playSessionImagesImported,
            loansImported = loansImported
        ))
    }
}

data class BackupFileInfo(
    val exists: Boolean,
    val lastModified: Long?,
    val sizeBytes: Long?
)

enum class MergeStrategy {
    SKIP_EXISTING,  // Don't import games that already exist
    OVERWRITE,      // Replace existing games with backup data
    MERGE           // Merge data, preferring non-null values
}

data class ImportResult(
    val imported: Int,
    val skipped: Int,
    val updated: Int,
    val tagsImported: Int = 0,
    val gameTagsImported: Int = 0,
    val playSessionsImported: Int = 0,
    val playSessionImagesImported: Int = 0,
    val loansImported: Int = 0
)
