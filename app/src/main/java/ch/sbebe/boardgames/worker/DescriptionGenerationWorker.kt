package ch.sbebe.boardgames.worker

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import ch.sbebe.boardgames.ai.GameDescriptionGenerator
import ch.sbebe.boardgames.data.local.GameDao
import ch.sbebe.boardgames.util.NetworkMonitor
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay

/**
 * Background worker that generates AI descriptions for games that don't have one.
 * This worker runs in the background and survives screen lock and app termination.
 */
@HiltWorker
class DescriptionGenerationWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val gameDao: GameDao,
    private val descriptionGenerator: GameDescriptionGenerator,
    private val networkMonitor: NetworkMonitor
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "DescGenWorker"
        const val WORK_NAME = "description_generation"
        private const val REQUEST_DELAY_MS = 500L // Small delay between AI requests

        // Output keys
        const val KEY_PROGRESS = "progress"
        const val KEY_TOTAL = "total"
        const val KEY_SUCCESS_COUNT = "success_count"
    }

    override suspend fun doWork(): Result {
        if (!networkMonitor.isCurrentlyOnline()) {
            Log.d(TAG, "Offline, skipping description generation - will retry later")
            return Result.retry()
        }

        if (!descriptionGenerator.hasAiProvider()) {
            Log.w(TAG, "No AI provider configured")
            return Result.failure()
        }

        val games = gameDao.getGamesMissingDescriptionSync()
        Log.d(TAG, "Found ${games.size} games needing descriptions")

        if (games.isEmpty()) {
            Log.d(TAG, "No games need descriptions")
            return Result.success(workDataOf(KEY_SUCCESS_COUNT to 0))
        }

        var successCount = 0
        var failCount = 0

        for ((index, game) in games.withIndex()) {
            // Report progress
            setProgress(workDataOf(
                KEY_PROGRESS to index,
                KEY_TOTAL to games.size
            ))

            try {
                val result = descriptionGenerator.generateDescription(
                    title = game.title,
                    year = game.yearPublished,
                    playerCount = formatPlayerCount(game.minPlayers, game.maxPlayers),
                    playingTime = game.playingTime?.let { "${it} min" },
                    complexity = game.weight?.let { formatComplexity(it) },
                    bggRating = game.bggRating
                )

                result.onSuccess { description ->
                    gameDao.updateDescription(game.id, description)
                    successCount++
                    Log.d(TAG, "Generated description for '${game.title}'")
                }.onFailure { error ->
                    Log.w(TAG, "Failed to generate description for '${game.title}': ${error.message}")
                    failCount++
                }

                // Small delay between requests
                delay(REQUEST_DELAY_MS)

            } catch (e: Exception) {
                Log.e(TAG, "Error generating description for '${game.title}'", e)
                failCount++
            }
        }

        Log.d(TAG, "Description generation complete: $successCount success, $failCount failed")

        return Result.success(workDataOf(KEY_SUCCESS_COUNT to successCount))
    }

    private fun formatPlayerCount(min: Int?, max: Int?): String? {
        return when {
            min != null && max != null && min == max -> "$min"
            min != null && max != null -> "$min-$max"
            min != null -> "$min+"
            max != null -> "1-$max"
            else -> null
        }
    }

    private fun formatComplexity(weight: Double): String {
        return when {
            weight < 1.5 -> "Light"
            weight < 2.5 -> "Medium Light"
            weight < 3.5 -> "Medium"
            else -> "Heavy"
        }
    }
}
