package ch.sbebe.boardgames.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import ch.sbebe.boardgames.data.local.AppDatabase
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.worker.GameOfDayWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.random.Random

/**
 * Helper object to update the Game of the Day widget state.
 */
object GameOfDayWidgetUpdater {

    /**
     * Update all widget instances with a new random game.
     * Uses date-based seeding for daily consistency.
     */
    suspend fun updateWidgets(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        val glanceIds = manager.getGlanceIds(GameOfDayWidget::class.java)

        if (glanceIds.isEmpty()) return

        // Get today's game
        val state = withContext(Dispatchers.IO) {
            selectGameOfDay(context)
        }

        // Update all widget instances
        glanceIds.forEach { glanceId ->
            updateAppWidgetState(context, GameOfDayStateDefinition, glanceId) {
                state
            }
            GameOfDayWidget().update(context, glanceId)
        }
    }

    /**
     * Select the game of the day based on date-seeded random selection.
     */
    private suspend fun selectGameOfDay(context: Context): GameOfDayState {
        return try {
            val database = AppDatabase.getInstance(context)
            val gameDao = database.gameDao()

            // Get inventory games (exclude wishlist and played elsewhere)
            val games = gameDao.getInventoryGamesOnce()

            if (games.isEmpty()) {
                return GameOfDayState.Empty
            }

            // Use date-based seed for daily consistency
            val today = LocalDate.now()
            val seed = today.toEpochDay()
            val random = Random(seed)
            val selectedEntity = games[random.nextInt(games.size)]

            // Convert entity to state
            GameOfDayState(
                gameId = selectedEntity.id,
                title = selectedEntity.title,
                imageUri = selectedEntity.localBggImagePath ?: selectedEntity.bggImageUrl,
                rating = selectedEntity.bggRating,
                playerCount = formatPlayerCount(selectedEntity.minPlayers, selectedEntity.maxPlayers),
                playingTime = selectedEntity.playingTime?.let { "${it} min" },
                complexity = formatComplexity(selectedEntity.weight),
                lastUpdatedDate = today.toString(),
                hasGames = true
            )
        } catch (e: Exception) {
            // Return empty state on error
            GameOfDayState.Empty
        }
    }

    private fun formatPlayerCount(min: Int?, max: Int?): String? {
        return when {
            min == null && max == null -> null
            min == max -> "$min Players"
            min != null && max != null -> "$min-$max Players"
            min != null -> "$min+ Players"
            else -> "Up to $max Players"
        }
    }

    private fun formatComplexity(weight: Double?): String? {
        return when {
            weight == null -> null
            weight < 1.5 -> "Light"
            weight < 2.5 -> "Light-Medium"
            weight < 3.5 -> "Medium"
            weight < 4.5 -> "Medium-Heavy"
            else -> "Heavy"
        }
    }

    /**
     * Request an immediate widget update via WorkManager.
     * Used when a widget is first added.
     */
    fun requestImmediateUpdate(context: Context) {
        val request = OneTimeWorkRequestBuilder<GameOfDayWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                    .build()
            )
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "game_of_day_immediate",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
