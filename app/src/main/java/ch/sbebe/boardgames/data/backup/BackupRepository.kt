package ch.sbebe.boardgames.data.backup

import android.content.Context
import android.net.Uri
import ch.sbebe.boardgames.data.local.GameDao
import ch.sbebe.boardgames.data.local.entity.GameEntity
import ch.sbebe.boardgames.domain.model.Game
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gameDao: GameDao,
    private val json: Json
) {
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
}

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
