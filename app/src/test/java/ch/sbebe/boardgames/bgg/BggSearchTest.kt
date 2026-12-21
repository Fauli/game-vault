package ch.sbebe.boardgames.bgg

import ch.sbebe.boardgames.data.local.BggCacheDao
import ch.sbebe.boardgames.data.local.entity.BggCacheEntity
import ch.sbebe.boardgames.data.settings.BggDataSource
import ch.sbebe.boardgames.data.settings.SettingsRepository
import ch.sbebe.boardgames.util.NetworkMonitor
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class BggSearchTest {
    private val api = mockk<BggApi>()
    private val scraper = mockk<BggScraper>()
    private val cache = mockk<BggCacheDao>(relaxUnitFun = true)
    private val network = mockk<NetworkMonitor>()
    private val settings = mockk<SettingsRepository>()
    private val repo = BggRepository(api, scraper, cache, network, settings)

    private val dune = BggCacheEntity(
        bggId = 121, name = "Dune", yearPublished = 1979, rating = 7.6, weight = 3.4,
        minPlayers = 2, maxPlayers = 6, bestPlayerCount = null, playingTime = 180,
        minAge = null, thumbnailUrl = null, imageUrl = null, description = "The original"
    )

    @Test
    fun `token test bypasses the cache and website and fails clearly offline`() = runTest {
        every { network.isCurrentlyOnline() } returnsMany listOf(false, true)
        val rejected = BggError.NetworkError(status = 401, api = true)
        coEvery { api.getGameDetails(13) } returns Result.failure(rejected)
        assertThat(repo.testSavedToken().exceptionOrNull()).isEqualTo(BggError.Offline)
        assertThat(repo.testSavedToken().exceptionOrNull()).isEqualTo(rejected)
        coVerify(exactly = 1) { api.getGameDetails(13) }
        coVerify(exactly = 0) { scraper.getGameDetails(any(), any()) }
        coVerify(exactly = 0) { cache.getCachedGameDetails(any()) }
    }

    @Test
    fun `one search and one batch cache read distinguish same-name games without any page downloads`() = runTest {
        val original = BggSearchResult(121, "Dune", 1979)
        val remake = BggSearchResult(283355, "Dune", 2019)
        every { settings.getBggDataSource() } returns BggDataSource.SCRAPER
        every { network.isCurrentlyOnline() } returns true
        coEvery { cache.getCachedSearchResults("dune") } returns null
        coEvery { scraper.searchGames("Dune") } returns Result.success(listOf(original, original, remake))
        coEvery { cache.getCachedGames(listOf(121, 283355)) } returns listOf(dune)

        val rows = repo.searchAndEnrich(" Dune ").getOrThrow().map { it.enrichedResult }
        assertThat(rows.map { it.yearPublished }).containsExactly(1979, 2019).inOrder()
        assertThat(rows.first().rating).isEqualTo(7.6)
        coVerify(exactly = 1) { cache.getCachedGames(any()) }
        coVerify(exactly = 0) { cache.getCachedGameDetails(any()) }
        coVerify(exactly = 0) { scraper.getGameDetails(any()) }
        coVerify(exactly = 0) { api.getGameDetailsBatch(any()) }
    }

    @Test
    fun `preview and selection share a fresh cache entry even without optional metadata`() = runTest {
        coEvery { cache.getCachedGameDetails(121) } returns dune
        repeat(2) {
            assertThat(repo.getGameDetails(121).getOrThrow().description).isEqualTo("The original")
        }
        coVerify(exactly = 0) { scraper.getGameDetails(any()) }
    }

    @Test
    fun `a blocked detail page can still preview a previously cached edition`() = runTest {
        every { settings.getBggDataSource() } returns BggDataSource.SCRAPER
        every { network.isCurrentlyOnline() } returns true
        coEvery { cache.getCachedGameDetails(121) } returns dune.copy(cachedAt = 0)
        val path = "/boardgame/121/dune"
        coEvery { scraper.getGameDetails(121, path) } returns Result.failure(Exception("HTTP 403"))

        assertThat(repo.getGameDetails(121, gamePath = path).getOrThrow().yearPublished).isEqualTo(1979)
        assertThat(repo.getGameDetails(121, forceRefresh = true, gamePath = path).isFailure).isTrue()
    }

    @Test
    fun `403 pauses detail requests and uses the official API only with a configured token`() = runTest {
        every { settings.getBggDataSource() } returns BggDataSource.SCRAPER
        every { settings.hasBggApiToken() } returnsMany listOf(false, true)
        every { network.isCurrentlyOnline() } returns true
        assertThat(repo.refreshBatchSize()).isEqualTo(1)
        coEvery { cache.getCachedGameDetails(any()) } returns null
        coEvery { scraper.getGameDetails(121, null) } returns Result.failure(BggError.NetworkError(null, 403))
        coEvery { api.getGameDetails(13) } returns Result.failure(BggError.NotFound)
        assertThat(repo.getGameDetails(121).isFailure).isTrue()
        assertThat(repo.getGameDetails(13).exceptionOrNull()).isEqualTo(BggError.NotFound)
        assertThat(repo.refreshBatchSize()).isEqualTo(20)
        coVerify(exactly = 1) { scraper.getGameDetails(any(), any()) }
        coVerify(exactly = 0) { api.getGameDetails(121) }
        coVerify(exactly = 1) { api.getGameDetails(13) }
    }
}
