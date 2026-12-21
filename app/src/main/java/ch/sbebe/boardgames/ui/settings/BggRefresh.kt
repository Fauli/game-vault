package ch.sbebe.boardgames.ui.settings

import ch.sbebe.boardgames.bgg.BggError
import ch.sbebe.boardgames.bgg.BggRepository
import ch.sbebe.boardgames.bgg.bggMessage
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.settings.SettingsRepository
import kotlinx.coroutines.delay

private const val REQUEST_GAP = 5_000L
private const val MAX_AUTOMATIC_WAIT = 300_000L
private const val MAX_RETRIES = 3

internal class BggRefresh(
    private val settings: SettingsRepository,
    private val games: GameRepository,
    private val bgg: BggRepository
) {
    suspend fun run(progress: (completed: Int, total: Int, retrySeconds: Long) -> Unit): BggRefreshResult {
        val pending = settings.pendingBggIds()
        val ids = games.getAllBggIds().filter { pending.isEmpty() || it in pending }
        var updated = 0
        var completed = 0
        var retry = 0
        var wait = (settings.bggRetryAt() - System.currentTimeMillis()).coerceAtLeast(0L)
        progress(0, ids.size, 0L)
        if (ids.isEmpty() || pending.isEmpty()) settings.saveBggProgress(ids)

        while (completed < ids.size) {
            val remaining = ids.subList(completed, ids.size)
            if (wait > MAX_AUTOMATIC_WAIT) {
                return BggRefreshResult(updated, completed - updated,
                    "BGG asked us to wait. Resume in ${(wait - 1) / 60_000 + 1} min.", remaining.size)
            }
            while (wait > 0) {
                progress(completed, ids.size, (wait + 999) / 1000)
                val tick = minOf(wait, 1000L)
                delay(tick)
                wait -= tick
            }
            progress(completed, ids.size, 0L)
            val batch = remaining.take(bgg.refreshBatchSize())
            val result = bgg.refreshBatch(batch)
            val error = result.exceptionOrNull()
            if (error is BggError.NetworkError && error.status in listOf(429, 503, 202)) {
                val backoff = 30_000L shl retry
                wait = maxOf(REQUEST_GAP, error.retryAfterMillis ?: backoff)
                settings.saveBggProgress(remaining, System.currentTimeMillis() + wait)
                if (++retry > MAX_RETRIES) {
                    return BggRefreshResult(updated, completed - updated, error.message, remaining.size)
                }
                // Retry the same IDs. A throttled request tells us nothing about individual games.
                continue
            }
            if (error != null && (error !is BggError || error.stopsRefresh)) {
                settings.saveBggProgress(remaining)
                return BggRefreshResult(updated, completed - updated + 1, error.bggMessage(), remaining.size - 1)
            }

            val details = result.getOrNull().orEmpty()
            if (details.isNotEmpty()) updated += games.applyBggDetails(details)
            completed += batch.size
            retry = 0
            val next = ids.subList(completed, ids.size)
            settings.saveBggProgress(next, if (next.isEmpty()) 0L else System.currentTimeMillis() + REQUEST_GAP)
            progress(completed, ids.size, 0L)
            if (next.isNotEmpty()) delay(REQUEST_GAP)
        }
        return BggRefreshResult(updated, completed - updated)
    }
}
