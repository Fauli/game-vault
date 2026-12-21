package ch.sbebe.boardgames.ui.settings

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ch.sbebe.boardgames.bgg.BggApi
import ch.sbebe.boardgames.bgg.BggError
import ch.sbebe.boardgames.bgg.BggRepository
import ch.sbebe.boardgames.bgg.retryAfterMillis
import ch.sbebe.boardgames.data.local.AppDatabase
import ch.sbebe.boardgames.data.local.entity.GameEntity
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.settings.BggDataSource
import ch.sbebe.boardgames.data.settings.SettingsRepository
import ch.sbebe.boardgames.util.NetworkMonitor
import com.google.common.truth.Truth.assertThat
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
@OptIn(ExperimentalCoroutinesApi::class)
class BggRefreshTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val settings = SettingsRepository(context)

    @Test
    fun `106 games use six API batches and only retry the throttled IDs`() = runTest {
        val ids = (1..106).toList()
        val calls = mutableListOf<List<Int>>()
        val config = mockk<SettingsRepository>()
        every { config.getBggDataSource() } returns BggDataSource.API
        every { config.getBggApiToken() } returns "test-token"
        val network = mockk<NetworkMonitor>()
        every { network.isCurrentlyOnline() } returns true
        val engine = MockEngine { request ->
            val batch = request.url.parameters["id"]!!.split(",").map { it.toInt() }
            calls.add(batch)
            if (calls.size == 3) {
                respond("slow down", HttpStatusCode.TooManyRequests, headersOf(HttpHeaders.RetryAfter, "37"))
            } else {
                val items = batch.reversed().joinToString("") {
                    """<item id="$it"><name type="primary" value="BGG $it"/><yearpublished value="${1900 + it}"/></item>"""
                }
                respond("<items>$items</items>")
            }
        }
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val dao = db.gameDao()
            for (id in ids) {
                dao.insertGame(GameEntity(title = "My $id", normalizedTitle = "my$id", bggId = id,
                    myRating = 8, minPlayers = 2, notes = "keep", shelfLocation = "A"))
            }
            val games = GameRepository(dao, mockk(), mockk(relaxUnitFun = true), mockk(), context)
            HttpClient(engine).use { client ->
                val repo = BggRepository(BggApi(client, config), mockk(), db.bggCacheDao(), network, config)
                val waits = mutableListOf<Long>()
                val result = BggRefresh(settings, games, repo).run { done, _, seconds ->
                    if (seconds > 0) {
                        assertThat(done).isEqualTo(40)
                        waits.add(seconds)
                    }
                }
                assertThat(result).isEqualTo(BggRefreshResult(106, 0))
                assertThat(currentTime).isEqualTo(62_000L)
                assertThat(waits).containsExactlyElementsIn(37L downTo 1L).inOrder()
                val expected = ids.chunked(20).toMutableList()
                expected.add(2, expected[2])
                assertThat(calls).containsExactlyElementsIn(expected).inOrder()
                assertThat(settings.pendingBggIds()).isEmpty()
                assertThat(db.bggCacheDao().getCachedGames(ids)).hasSize(106)
                for (id in ids) {
                    val stored = dao.getGameByBggId(id)!!
                    assertThat(stored.yearPublished).isEqualTo(1900 + id)
                    assertThat(stored.title).isEqualTo("My $id")
                    assertThat(stored.notes).isEqualTo("keep")
                    assertThat(stored.myRating).isEqualTo(8)
                    assertThat(stored.minPlayers).isEqualTo(2)
                    assertThat(stored.shelfLocation).isEqualTo("A")
                }
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun `an interrupted batch resumes after reopening with no duplicate completed IDs`() = runTest {
        val games = mockk<GameRepository>()
        val repo = mockk<BggRepository>()
        coEvery { games.getAllBggIds() } returns (1..23).toList()
        every { repo.refreshBatchSize() } returns 20
        coEvery { repo.refreshBatch((1..20).toList()) } returns Result.success(emptyList())
        val job = launch { BggRefresh(settings, games, repo).run { _, _, _ -> } }
        runCurrent()
        job.cancelAndJoin()
        val reopened = SettingsRepository(context)
        assertThat(reopened.pendingBggIds()).containsExactly(21, 22, 23)
        coEvery { games.getAllBggIds() } returns (1..22).toList()
        coEvery { repo.refreshBatch(listOf(21, 22)) } returns Result.success(emptyList())
        val result = BggRefresh(reopened, games, repo).run { _, _, _ -> }
        assertThat(result).isEqualTo(BggRefreshResult(0, 2))
        assertThat(reopened.pendingBggIds()).isEmpty()
        coVerify(exactly = 1) { repo.refreshBatch((1..20).toList()) }
        coVerify(exactly = 1) { repo.refreshBatch(listOf(21, 22)) }
    }

    @Test
    fun `persistent rate limiting backs off and leaves the whole batch pending`() = runTest {
        val games = mockk<GameRepository>()
        val repo = mockk<BggRepository>()
        coEvery { games.getAllBggIds() } returns listOf(1, 2)
        every { repo.refreshBatchSize() } returns 1
        val error = BggError.NetworkError(status = 429)
        coEvery { repo.refreshBatch(listOf(1)) } returns Result.failure(error)
        val result = BggRefresh(settings, games, repo).run { _, _, _ -> }
        assertThat(currentTime).isEqualTo(210_000L)
        assertThat(result).isEqualTo(BggRefreshResult(0, 0, error.message, 2))
        assertThat(settings.pendingBggIds()).containsExactly(1, 2)
        assertThat(settings.bggRetryAt()).isGreaterThan(System.currentTimeMillis())
        coVerify(exactly = 4) { repo.refreshBatch(listOf(1)) }
    }

    @Test
    fun `retry after accepts seconds and dates and ignores invalid values`() {
        assertThat(retryAfterMillis(" 75 ")).isEqualTo(75_000L)
        assertThat(retryAfterMillis("Thu, 01 Jan 1970 00:02:00 GMT", 1000L)).isEqualTo(119_000L)
        assertThat(retryAfterMillis("-1")).isNull()
        assertThat(retryAfterMillis("unknown")).isNull()
        assertThat(retryAfterMillis(null)).isNull()
    }
}
