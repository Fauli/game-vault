package ch.sbebe.boardgames

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import ch.sbebe.boardgames.worker.BggEnrichmentWorker
import ch.sbebe.boardgames.worker.GameOfDayWorker
import dagger.hilt.android.HiltAndroidApp
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class BoardGameApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        scheduleBggEnrichment()
        scheduleGameOfDayWorker()
    }

    private fun scheduleBggEnrichment() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        // Run once on app startup to catch up with any games added while offline
        val oneTimeRequest = OneTimeWorkRequestBuilder<BggEnrichmentWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniqueWork(
            "${BggEnrichmentWorker.WORK_NAME}_startup",
            ExistingWorkPolicy.KEEP,
            oneTimeRequest
        )

        // Schedule periodic enrichment (daily)
        val periodicRequest = PeriodicWorkRequestBuilder<BggEnrichmentWorker>(
            1, TimeUnit.DAYS
        )
            // The one-time request above already covers the first run.
            .setInitialDelay(1, TimeUnit.DAYS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            BggEnrichmentWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicRequest
        )

        Log.d("BoardGameApp", "BGG enrichment worker scheduled")
    }

    private fun scheduleGameOfDayWorker() {
        // Calculate delay until next midnight
        val now = LocalDateTime.now()
        val midnight = now.toLocalDate().plusDays(1).atTime(LocalTime.MIDNIGHT)
        val delayMillis = Duration.between(now, midnight).toMillis()

        // Schedule daily refresh at midnight
        val dailyRequest = PeriodicWorkRequestBuilder<GameOfDayWorker>(
            1, TimeUnit.DAYS
        )
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            GameOfDayWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            dailyRequest
        )

        Log.d("BoardGameApp", "Game of Day widget worker scheduled")
    }
}
