package ch.sbebe.boardgames.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.room.withTransaction
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import ch.sbebe.boardgames.data.local.AppDatabase
import ch.sbebe.boardgames.data.local.entity.GameEntity
import ch.sbebe.boardgames.data.local.entity.LoanEntity
import ch.sbebe.boardgames.data.local.entity.GameTagCrossRef
import ch.sbebe.boardgames.data.local.entity.PlaySessionEntity
import ch.sbebe.boardgames.data.local.entity.PlaySessionImageEntity
import ch.sbebe.boardgames.data.local.entity.TagEntity
import ch.sbebe.boardgames.data.settings.SettingsRepository
import ch.sbebe.boardgames.worker.BackupWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: AppDatabase,
    private val json: Json,
    private val settingsRepository: SettingsRepository
) {
    private val gameDao = database.gameDao()
    private val playSessionDao = database.playSessionDao()
    private val playSessionImageDao = database.playSessionImageDao()
    private val tagDao = database.tagDao()
    private val loanDao = database.loanDao()
    private val archive = PhotoArchive(context, json)
    private val backupMutex = Mutex()

    private suspend fun snapshot(): BackupData = database.withTransaction {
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
                shelfLocation = entity.shelfLocation,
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
                expansionNames = entity.expansionNames.orEmpty(),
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

        BackupData(
            games = backupGames,
            tags = backupTags,
            gameTags = backupGameTags,
            playSessions = backupPlaySessions,
            playSessionImages = backupPlaySessionImages,
            loans = backupLoans
        )
    }

    suspend fun exportToJson(): Result<String> = withContext(Dispatchers.IO) {
        runCatching { json.encodeToString(snapshot()) }
    }

    suspend fun getBackupWithImagesSize(): Pair<Long, Int> = withContext(Dispatchers.IO) {
        archive.estimate(snapshot())
    }

    suspend fun exportToUri(uri: Uri) = export(uri, includePhotos = false)
    suspend fun exportToZip(uri: Uri) = export(uri, includePhotos = true)

    private suspend fun export(uri: Uri, includePhotos: Boolean): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val data = snapshot()
            checkNotNull(context.contentResolver.openOutputStream(uri, "wt")) {
                "Could not open file for writing"
            }.use { archive.write(data, it, includePhotos) }
            data.games.size
        }
    }

    suspend fun verify(uri: Uri): Result<BackupCheck> = withContext(Dispatchers.IO) {
        backupMutex.withLock {
            runCatching {
                val staging = File(context.cacheDir, "verify-${UUID.randomUUID()}")
                check(staging.mkdir()) { "Could not create verification folder" }
                try {
                    checkNotNull(context.contentResolver.openInputStream(uri)) {
                        "Could not open backup"
                    }.use { archive.inspect(it, staging) }
                } finally {
                    staging.deleteRecursively()
                }
            }
        }
    }

    suspend fun importFromUri(
        uri: Uri,
        mergeStrategy: MergeStrategy = MergeStrategy.SKIP_EXISTING
    ): Result<ImportResult> = withContext(Dispatchers.IO) {
        backupMutex.withLock {
            runCatching {
                val staging = File(context.cacheDir, "restore-${UUID.randomUUID()}")
                check(staging.mkdir()) { "Could not stage backup" }
                try {
                    val (data, files) = checkNotNull(context.contentResolver.openInputStream(uri)) {
                        "Could not open backup"
                    }.use { archive.read(it, staging) }
                    val photos = PhotoRestore(context, files)
                    currentCoroutineContext().ensureActive()
                    // Once committed the DB must keep its files, even if the screen closes.
                    withContext(NonCancellable) {
                        try {
                            database.withTransaction { restore(data, mergeStrategy, photos) }
                        } catch (failure: Throwable) {
                            photos.rollback()
                            throw failure
                        }
                    }
                } finally {
                    staging.deleteRecursively()
                }
            }
        }
    }

    private suspend fun restore(data: BackupData, strategy: MergeStrategy, photos: PhotoRestore): ImportResult {
        // Only match titles against the collection as it was before import. Two games
        // in one backup can legitimately share a title and have different play histories.
        val prior = gameDao.getAllGamesForBackup().first()
        val byTitle = prior.groupBy { it.normalizedTitle }
        val byLocalId = prior.associateBy { it.id }
        val byBggId = prior.filter { it.bggId != null }.associateBy { it.bggId }
        val seen = mutableSetOf<String>()
        val gameIds = mutableMapOf<String, String>()
        val parents = mutableMapOf<String, String>()
        val latestPlay = data.playSessions.groupBy { it.gameId }.mapValues { (_, plays) -> plays.maxOf { it.playedAt } }
        var imported = 0
        var skipped = 0
        var updated = 0
        val ordered = data.games.sortedByDescending { it.id in byLocalId || it.bggId in byBggId }
        for (game in ordered) {
            require(game.id.isNotBlank() && game.id.none { it == '/' || it == '\\' }) { "Invalid game ID" }
            val byId = byLocalId[game.id]
            val byBgg = byBggId[game.bggId]
            require(byId == null || byBgg == null || byId.id == byBgg.id) { "Conflicting game IDs" }
            val existing = byId ?: byBgg ?: byTitle[game.normalizedTitle]?.singleOrNull()
                ?.takeIf { it.id !in seen && (it.bggId == null || game.bggId == null || it.bggId == game.bggId) }
            val id = existing?.id ?: game.id
            require(seen.add(id)) { "Ambiguous game match" }
            gameIds[game.id] = id
            val incoming = game.copy(
                id = id,
                parentGameId = null,
                nicePhotoUri = photos.resolve(GAME_PHOTOS, game.nicePhotoUri, existing?.nicePhotoUri),
                localBggImagePath = photos.resolve(GAME_PHOTOS, game.localBggImagePath, existing?.localBggImagePath, false)
            )
            if (game.parentGameId != null && (existing?.parentGameId == null || strategy != MergeStrategy.SKIP_EXISTING)) {
                parents[id] = game.parentGameId
            }

            val latest = latestPlay[game.id]
            if (existing == null) {
                val entity = incoming.toEntity()
                gameDao.insertGame(
                    if (latest == null) entity
                    else entity.copy(played = true, lastPlayedAt = maxOf(latest, entity.lastPlayedAt ?: latest))
                )
                imported++
            } else {
                val merged = when (strategy) {
                    MergeStrategy.OVERWRITE -> incoming.toEntity()
                    MergeStrategy.MERGE -> mergeGameEntity(existing, incoming)
                    MergeStrategy.SKIP_EXISTING -> existing.copy(
                        shelfLocation = existing.shelfLocation ?: incoming.shelfLocation,
                        nicePhotoUri = incoming.nicePhotoUri,
                        localBggImagePath = incoming.localBggImagePath
                    )
                }
                val result = if (latest == null) merged else merged.copy(
                    played = true, lastPlayedAt = maxOf(latest, merged.lastPlayedAt ?: latest)
                )
                if (result != existing) {
                    gameDao.updateGame(result)
                    updated++
                } else {
                    skipped++
                }
            }
        }
        // A parent may sort after its expansion. Resolve all relationships using local IDs.
        parents.forEach { (child, parent) ->
            val local = gameIds.getValue(parent)
            require(local != child) { "A game cannot be its own parent" }
            gameDao.setParentGame(child, local)
        }

        var tags = 0
        val tagIds = data.tags.associate { tag ->
            val local = tagDao.getTagById(tag.id) ?: tagDao.getTagByName(tag.name)
            if (local == null) {
                tagDao.insertTag(tag.toEntity())
                tags++
            }
            tag.id to (local?.id ?: tag.id)
        }
        val mappings = tagDao.getAllGameTagMappings().first().toMutableSet()
        var links = 0
        for (link in data.gameTags) {
            val mapping = GameTagCrossRef(gameIds.getValue(link.gameId), tagIds.getValue(link.tagId))
            if (mappings.add(mapping)) {
                tagDao.addTagToGame(mapping)
                links++
            }
        }

        var plays = 0
        val sessions = data.playSessions.associateBy { it.id }
        for (play in data.playSessions) {
            val local = playSessionDao.getPlaySessionById(play.id)
            val gameId = gameIds.getValue(play.gameId)
            require(local == null || local.gameId == gameId) { "Conflicting play IDs" }
            if (local == null) {
                playSessionDao.insertPlaySession(play.copy(gameId = gameId).toEntity())
                plays++
            }
        }
        var images = 0
        for (image in data.playSessionImages) {
            require(image.playSessionId in sessions) { "Missing play for photo" }
            val local = playSessionImageDao.getImageById(image.id)
            require(local == null || local.playSessionId == image.playSessionId) { "Conflicting photo IDs" }
            val uri = photos.resolve(SESSION_PHOTOS, image.imageUri, local?.imageUri) ?: continue
            if (uri != local?.imageUri) {
                playSessionImageDao.insertImage(image.copy(imageUri = uri).toEntity())
                images++
            }
        }
        var loans = 0
        for (loan in data.loans) {
            val gameId = gameIds.getValue(loan.gameId)
            if (loanDao.getLoanById(loan.id) == null) {
                loanDao.insertLoan(loan.copy(gameId = gameId).toEntity())
                loans++
            }
        }
        return ImportResult(
            imported, skipped, updated, tags, links, plays, images, loans,
            photosRestored = photos.restored, photosMissing = photos.missing
        )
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
            nicePhotoUri = backup.nicePhotoUri,
            shelfLocation = backup.shelfLocation ?: existing.shelfLocation,
            notes = backup.notes ?: existing.notes,
            categoriesJson = backup.categoriesJson ?: existing.categoriesJson,
            mechanicsJson = backup.mechanicsJson ?: existing.mechanicsJson,
            bggImageUrl = backup.bggImageUrl ?: existing.bggImageUrl,
            localBggImagePath = backup.localBggImagePath,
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
        nicePhotoUri = nicePhotoUri,
        shelfLocation = shelfLocation,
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
        expansionNames = expansionNames.takeIf { it.isNotEmpty() },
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

    fun scheduleAutoBackup() {
        if (!settingsRepository.isAutoBackupEnabled() || !settingsRepository.hasBackupFolder()) return
        val request = OneTimeWorkRequestBuilder<BackupWorker>()
            .setInitialDelay(10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "collection-backup", ExistingWorkPolicy.REPLACE, request
        )
    }

    suspend fun autoBackupToFolder(automatic: Boolean = false): Result<Int> = withContext(Dispatchers.IO) {
        backupMutex.withLock {
            if (automatic && !settingsRepository.isAutoBackupEnabled()) return@withLock Result.success(0)
            val folder = settingsRepository.getBackupFolderUri()
                ?: return@withLock Result.failure(IllegalStateException("Choose a backup folder first"))
            val photos = settingsRepository.includeBackupPhotos.value
            try {
                val data = snapshot()
                val extension = if (photos) "zip" else "json"
                val file = File.createTempFile("backup", ".$extension", context.cacheDir)
                try {
                    file.outputStream().use { archive.write(data, it, photos) }
                    currentCoroutineContext().ensureActive()
                    check(folder == settingsRepository.getBackupFolderUri() &&
                        photos == settingsRepository.includeBackupPhotos.value) { "Backup settings changed" }
                    saveToFolder(folder, file)
                } finally {
                    file.delete()
                }
                settingsRepository.setLastBackupTimestamp(System.currentTimeMillis())
                settingsRepository.setBackupFailed(false)
                Result.success(data.games.size)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                settingsRepository.setBackupFailed(true)
                Result.failure(error)
            }
        }
    }

    // Create a new document before retiring the previous one. Never truncate a good
    // backup in place, or discard the last photo archive when switching to JSON.
    private suspend fun saveToFolder(folder: Uri, file: File) {
        val resolver = context.contentResolver
        val directory = DocumentsContract.buildDocumentUriUsingTree(
            folder, DocumentsContract.getTreeDocumentId(folder)
        )
        // Retire only a file created by this installation for this folder.
        val previous = settingsRepository.lastFolderDocument(file.extension)
        val name = "gamevault_backup_${System.currentTimeMillis()}.${file.extension}"
        val uri = checkNotNull(DocumentsContract.createDocument(resolver, directory, "application/${file.extension}", name)) {
            "Could not create backup file"
        }
        try {
            writeVerifiedBackup(
                file,
                openOutput = { checkNotNull(resolver.openOutputStream(uri)) { "Could not write backup" } },
                openInput = { checkNotNull(resolver.openInputStream(uri)) { "Cannot read back backup" } }
            )
        } catch (failure: Throwable) {
            runCatching { DocumentsContract.deleteDocument(resolver, uri) }
            throw failure
        }
        if (settingsRepository.getBackupFolderUri() != folder) return
        settingsRepository.rememberFolderDocument(file.extension, uri)
        if (previous != null && previous != uri) {
            runCatching { DocumentsContract.deleteDocument(resolver, previous) }
                .onFailure { Log.w("BackupRepository", "Could not remove previous backup", it) }
        }
    }

    suspend fun restoreFromFolder(): Result<ImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val folder = checkNotNull(settingsRepository.getBackupFolderUri()) { "Choose a backup folder first" }
            val latest = checkNotNull(folderBackups(folder).firstOrNull()) { "No backup found in this folder" }
            importFromUri(latest.uri, MergeStrategy.MERGE).getOrThrow()
        }
    }

    private data class FolderBackup(val uri: Uri, val time: Long)

    private fun folderBackups(folder: Uri): List<FolderBackup> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(
            folder, DocumentsContract.getTreeDocumentId(folder)
        )
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        val pattern = Regex("""gamevault_backup(?:_([0-9]{13}))?[.](json|zip)""")
        val backups = mutableListOf<FolderBackup>()
        context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1) ?: continue
                val match = pattern.matchEntire(name) ?: continue
                val time = match.groupValues[1].toLongOrNull() ?: cursor.getLong(2)
                val uri = DocumentsContract.buildDocumentUriUsingTree(folder, cursor.getString(0))
                backups += FolderBackup(uri, time)
            }
        }
        return backups.sortedByDescending { it.time }
    }
}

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
    val loansImported: Int = 0,
    val photosRestored: Int = 0,
    val photosMissing: Int = 0
)
