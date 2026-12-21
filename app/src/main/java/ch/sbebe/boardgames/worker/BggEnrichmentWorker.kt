package ch.sbebe.boardgames.worker

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ch.sbebe.boardgames.bgg.BggRepository
import ch.sbebe.boardgames.bgg.BggError
import kotlinx.coroutines.CancellationException
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.util.NetworkMonitor
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay

/**
 * Background worker that enriches games with categories and mechanics from BGG.
 * This worker fetches BGG details for games that are linked to BGG but don't have
 * categories/mechanics data yet.
 */
@HiltWorker
class BggEnrichmentWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val gameRepository: GameRepository,
    private val bggRepository: BggRepository,
    private val networkMonitor: NetworkMonitor
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "BggEnrichmentWorker"
        const val WORK_NAME = "bgg_enrichment_sync"
        private const val BGG_REQUEST_DELAY_MS = 5000L // BGG rate limiting
    }

    override suspend fun doWork(): Result {
        if (!networkMonitor.isCurrentlyOnline()) {
            Log.d(TAG, "Offline, skipping enrichment - will retry later")
            return Result.retry()
        }

        val gamesNeedingEnrichment = try {
            gameRepository.getGamesNeedingEnrichment()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A blocked library upgrade needs user attention in the foreground.
            return Result.failure()
        }
        Log.d(TAG, "Found ${gamesNeedingEnrichment.size} games needing enrichment")

        if (gamesNeedingEnrichment.isEmpty()) {
            Log.d(TAG, "No games need enrichment")
            return Result.success()
        }

        var successCount = 0
        var failCount = 0

        for (game in gamesNeedingEnrichment) {
            val bggId = game.bggId ?: continue

            try {
                val result = bggRepository.getGameDetails(bggId)
                val problem = result.exceptionOrNull() as? BggError
                if (problem?.stopsRefresh == true) return Result.failure()
                result.onSuccess { details ->
                    var enriched = false

                    // Update categories and mechanics if available
                    val categories = details.categories.ifEmpty { game.categories }
                    val mechanics = details.mechanics.ifEmpty { game.mechanics }
                    if (categories != game.categories || mechanics != game.mechanics) {
                        gameRepository.updateCategoriesAndMechanics(game.id, categories, mechanics)
                        enriched = true
                        Log.d(TAG, "Enriched '${game.title}' with ${details.categories.size} categories, ${details.mechanics.size} mechanics")
                    }

                    // Update bestPlayerCount if available and game doesn't have it
                    if (details.bestPlayerCount != null && game.bestPlayerCount == null) {
                        gameRepository.updateBestPlayerCount(
                            gameId = game.id,
                            bestPlayerCount = details.bestPlayerCount
                        )
                        enriched = true
                        Log.d(TAG, "Enriched '${game.title}' with bestPlayerCount: ${details.bestPlayerCount}")
                    }

                    if (enriched) {
                        successCount++
                    } else {
                        Log.d(TAG, "No new data to enrich for '${game.title}'")
                    }
                }.onFailure { error ->
                    Log.w(TAG, "Failed to fetch details for '${game.title}': ${error.message}")
                    failCount++
                }

                // Rate limiting - BGG recommends delays between requests
                delay(BGG_REQUEST_DELAY_MS)

            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                Log.e(TAG, "Error enriching '${game.title}'", e)
                failCount++
            }
        }

        Log.d(TAG, "Enrichment complete: $successCount success, $failCount failed")

        // If more than half failed, retry later
        return if (failCount > successCount && gamesNeedingEnrichment.size > 1) {
            Result.retry()
        } else {
            Result.success()
        }
    }
}
