package ch.sbebe.boardgames.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import ch.sbebe.boardgames.data.local.GameDao
import ch.sbebe.boardgames.data.local.entity.GameEntity
import ch.sbebe.boardgames.data.settings.SettingsRepository
import ch.sbebe.boardgames.domain.model.Game
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gameDao: GameDao,
    private val json: Json,
    private val settingsRepository: SettingsRepository
) {
    companion object {
        private const val TAG = "BackupRepository"
        private const val BACKUP_FILE_NAME = "gamevault_backup.json"
        private const val BACKUP_DEBOUNCE_MS = 30_000L  // 30 seconds
    }

    private val backupMutex = Mutex()
    private var lastBackupTime = 0L
    suspend fun exportToJson(): Result<String> = withContext(Dispatchers.IO) {
        try {
            val games = gameDao.getAllGames().first()
            val backupGames = games.map { entity ->
                GameBackup(
                    id = entity.id,
                    title = entity.title,
                    normalizedTitle = entity.normalizedTitle,
                    bggId = entity.bggId,
                    bggRating = entity.bggRating,
                    minPlayers = entity.minPlayers,
                    maxPlayers = entity.maxPlayers,
                    myRating = entity.myRating,
                    played = entity.played,
                    notes = entity.notes,
                    createdAt = entity.createdAt,
                    updatedAt = entity.updatedAt
                )
            }

            val backup = BackupData(games = backupGames)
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

            var imported = 0
            var skipped = 0
            var updated = 0

            for (gameBackup in backup.games) {
                val existingByBggId = gameBackup.bggId?.let { gameDao.getGameByBggId(it) }
                val existingByTitle = gameDao.getGameByNormalizedTitle(gameBackup.normalizedTitle)
                val existing = existingByBggId ?: existingByTitle

                when {
                    existing == null -> {
                        // New game - insert
                        gameDao.insertGame(gameBackup.toEntity())
                        imported++
                    }
                    mergeStrategy == MergeStrategy.SKIP_EXISTING -> {
                        skipped++
                    }
                    mergeStrategy == MergeStrategy.OVERWRITE -> {
                        gameDao.updateGame(gameBackup.toEntity().copy(id = existing.id))
                        updated++
                    }
                    mergeStrategy == MergeStrategy.MERGE -> {
                        // Merge: keep existing ratings/played status if backup doesn't have them
                        val merged = existing.copy(
                            bggId = gameBackup.bggId ?: existing.bggId,
                            bggRating = gameBackup.bggRating ?: existing.bggRating,
                            minPlayers = gameBackup.minPlayers ?: existing.minPlayers,
                            maxPlayers = gameBackup.maxPlayers ?: existing.maxPlayers,
                            myRating = gameBackup.myRating ?: existing.myRating,
                            played = gameBackup.played || existing.played,
                            notes = gameBackup.notes ?: existing.notes,
                            updatedAt = System.currentTimeMillis()
                        )
                        gameDao.updateGame(merged)
                        updated++
                    }
                }
            }

            Result.success(ImportResult(imported, skipped, updated))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun GameBackup.toEntity() = GameEntity(
        id = id,
        title = title,
        normalizedTitle = normalizedTitle,
        bggId = bggId,
        bggRating = bggRating,
        minPlayers = minPlayers,
        maxPlayers = maxPlayers,
        myRating = myRating,
        played = played,
        notes = notes,
        createdAt = createdAt,
        updatedAt = updatedAt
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
                Log.d(TAG, "Auto-backup completed: ${backup.games.size} games")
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
    val updated: Int
)
