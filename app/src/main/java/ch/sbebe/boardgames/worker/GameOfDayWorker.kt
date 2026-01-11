package ch.sbebe.boardgames.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ch.sbebe.boardgames.widget.GameOfDayWidgetUpdater

/**
 * Worker that refreshes the Game of the Day widget with a new random game.
 * Scheduled to run daily to ensure fresh content.
 */
class GameOfDayWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "GameOfDayWorker"
        const val WORK_NAME = "game_of_day_refresh"
    }

    override suspend fun doWork(): Result {
        return try {
            Log.d(TAG, "Refreshing Game of the Day widget")
            GameOfDayWidgetUpdater.updateWidgets(applicationContext)
            Log.d(TAG, "Widget refresh complete")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Error refreshing widget", e)
            Result.retry()
        }
    }
}
