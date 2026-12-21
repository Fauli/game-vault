package ch.sbebe.boardgames.ui.stats

import app.cash.turbine.test
import ch.sbebe.boardgames.data.local.PlaySessionDao
import ch.sbebe.boardgames.data.local.RatingCount
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.PlaySessionRepository
import ch.sbebe.boardgames.domain.model.Game
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModelTest {

    private lateinit var gameRepository: GameRepository
    private lateinit var playSessionRepository: PlaySessionRepository
    private lateinit var playSessionDao: PlaySessionDao
    private lateinit var viewModel: StatsViewModel

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        gameRepository = mockk(relaxed = true)
        playSessionRepository = mockk(relaxed = true)
        playSessionDao = mockk(relaxed = true)

        // Setup default mock responses for basic stats
        every { gameRepository.getTotalGameCount() } returns flowOf(10)
        every { gameRepository.getCountForPlayedGames() } returns flowOf(7)
        every { gameRepository.getCountForUnplayedGames() } returns flowOf(3)
        every { gameRepository.getAverageBggRating() } returns flowOf(7.5)
        every { gameRepository.getTotalPlayingTime() } returns flowOf(600)

        // Collection overview
        every { gameRepository.getWishlistCount() } returns flowOf(5)
        every { gameRepository.getSeenElsewhereCount() } returns flowOf(2)
        every { gameRepository.getBaseGameCount() } returns flowOf(8)
        every { gameRepository.getExpansionCount() } returns flowOf(2)

        // Rating analytics
        every { gameRepository.getAverageMyRating() } returns flowOf(4.2)
        every { gameRepository.getRatingDistribution() } returns flowOf(listOf(
            RatingCount(myRating = 2, count = 1),
            RatingCount(myRating = 3, count = 2),
            RatingCount(myRating = 4, count = 4),
            RatingCount(myRating = 5, count = 3)
        ))
        every { gameRepository.getHiddenGems(any()) } returns flowOf(emptyList())
        every { gameRepository.getOverratedGames(any()) } returns flowOf(emptyList())

        // Player count analytics
        for (i in 1..5) {
            every { gameRepository.getCountForPlayerCount(i) } returns flowOf(i * 2)
        }
        every { gameRepository.getPartyGameCount() } returns flowOf(3)
        every { gameRepository.getSoloPlayableCount() } returns flowOf(4)

        // Duration analytics
        every { gameRepository.getCountForQuickGames() } returns flowOf(2)
        every { gameRepository.getCountForMediumGames() } returns flowOf(4)
        every { gameRepository.getCountForLongGames() } returns flowOf(3)
        every { gameRepository.getCountForEpicGames() } returns flowOf(1)
        every { gameRepository.getAveragePlayingTime() } returns flowOf(60.0)

        // Play activity
        every { playSessionRepository.getTotalPlaySessionCount() } returns flowOf(25)
        every { playSessionRepository.getPlaySessionCountSince(any()) } returns flowOf(5)
        every { playSessionRepository.getAveragePlayerCount() } returns flowOf(3.2)
        every { playSessionRepository.getAllPlaySessionDates() } returns flowOf(emptyList())

        // Shelf of shame
        every { gameRepository.getOldestUnplayedGames(any()) } returns flowOf(emptyList())
        every { gameRepository.getDustyGames(any(), any()) } returns flowOf(emptyList())

        // Categories and mechanics
        every { gameRepository.getAllCategoriesAndMechanicsStats() } returns flowOf(
            Pair(
                mapOf("Strategy" to 5, "Card Game" to 4, "Adventure" to 3),
                mapOf("Hand Management" to 6, "Deck Building" to 4, "Worker Placement" to 3)
            )
        )

        // Complexity breakdown
        every { gameRepository.getCountForLightGames() } returns flowOf(2)
        every { gameRepository.getCountForMediumLightGames() } returns flowOf(3)
        every { gameRepository.getCountForMediumWeightGames() } returns flowOf(4)
        every { gameRepository.getCountForHeavyGames() } returns flowOf(1)

        // Recently added
        every { gameRepository.getRecentlyAddedGames(any()) } returns flowOf(emptyList())
        every { gameRepository.getAllGameCreationDates() } returns flowOf(emptyList())

        every { playSessionRepository.getAllGamePlayCounts() } returns flowOf(emptyList())
        every { playSessionRepository.getAllPlayerNames() } returns flowOf(emptyList())

        // Most played
        every { playSessionDao.getMostPlayedGameIds(any()) } returns flowOf(emptyList())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): StatsViewModel {
        return StatsViewModel(gameRepository, playSessionRepository, playSessionDao)
    }

    // ==================== Basic Stats Tests ====================

    @Test
    fun `expensive analytics use a single subscription and stop when the tab is inactive`() = runTest {
        val categories = MutableStateFlow(emptyMap<String, Int>() to emptyMap<String, Int>())
        val totals = MutableStateFlow(12)
        every { gameRepository.getAllCategoriesAndMechanicsStats() } returns categories
        every { gameRepository.getTotalGameCount() } returns totals
        viewModel = createViewModel()
        testDispatcher.scheduler.runCurrent()
        assertThat(totals.subscriptionCount.value).isEqualTo(0)
        viewModel.state.test {
            testDispatcher.scheduler.runCurrent()
            assertThat(categories.subscriptionCount.value).isEqualTo(1)
            assertThat(expectMostRecentItem().totalGames).isEqualTo(12)
        }
        testDispatcher.scheduler.advanceUntilIdle()
        assertThat(categories.subscriptionCount.value).isEqualTo(0)
        assertThat(totals.subscriptionCount.value).isEqualTo(0)
        totals.value = 13
        viewModel.state.test {
            testDispatcher.scheduler.runCurrent()
            assertThat(expectMostRecentItem().totalGames).isEqualTo(13)
        }
    }

    @Test
    fun `initial state shows loading`() = runTest {
        viewModel = createViewModel()

        assertThat(viewModel.state.value.isLoading).isTrue()
    }

    @Test
    fun `basic stats are loaded correctly`() = runTest {
        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.totalGames).isEqualTo(10)
            assertThat(state.playedGames).isEqualTo(7)
            assertThat(state.unplayedGames).isEqualTo(3)
            assertThat(state.averageBggRating).isEqualTo(7.5)
            assertThat(state.totalPlayingTimeMinutes).isEqualTo(600)
            assertThat(state.isLoading).isFalse()
        }
    }

    @Test
    fun `unplayed percentage is calculated correctly`() = runTest {
        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            // 3 unplayed out of 10 = 30%
            assertThat(state.unplayedPercentage).isWithin(0.1f).of(30f)
        }
    }

    // ==================== Collection Overview Tests ====================

    @Test
    fun `collection overview stats are loaded`() = runTest {
        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.wishlistCount).isEqualTo(5)
            assertThat(state.seenElsewhereCount).isEqualTo(2)
            assertThat(state.baseGameCount).isEqualTo(8)
            assertThat(state.expansionCount).isEqualTo(2)
        }
    }

    // ==================== Rating Analytics Tests ====================

    @Test
    fun `rating distribution is loaded`() = runTest {
        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.ratingDistribution.counts[1]).isNull()
            assertThat(state.ratingDistribution.counts[2]).isEqualTo(1)
            assertThat(state.ratingDistribution.counts[3]).isEqualTo(2)
            assertThat(state.ratingDistribution.counts[4]).isEqualTo(4)
            assertThat(state.ratingDistribution.counts[5]).isEqualTo(3)
        }
    }

    @Test
    fun `average my rating is loaded`() = runTest {
        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.averageMyRating).isEqualTo(4.2)
        }
    }

    // ==================== Player Count Analytics Tests ====================

    @Test
    fun `player count coverage is calculated`() = runTest {
        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.playerCountCoverage.one).isEqualTo(2)
            assertThat(state.playerCountCoverage.two).isEqualTo(4)
            assertThat(state.playerCountCoverage.three).isEqualTo(6)
            assertThat(state.playerCountCoverage.four).isEqualTo(8)
            assertThat(state.playerCountCoverage.five).isEqualTo(10)
            assertThat(state.soloPlayableCount).isEqualTo(4)
            assertThat(state.partyGameCount).isEqualTo(3)
        }
    }

    // ==================== Duration Analytics Tests ====================

    @Test
    fun `duration breakdown is calculated`() = runTest {
        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.durationBreakdown.quick).isEqualTo(2)
            assertThat(state.durationBreakdown.medium).isEqualTo(4)
            assertThat(state.durationBreakdown.long).isEqualTo(3)
            assertThat(state.durationBreakdown.epic).isEqualTo(1)
            assertThat(state.averagePlayingTime).isEqualTo(60.0)
        }
    }

    // ==================== Play Activity Tests ====================

    @Test
    fun `play activity stats are loaded`() = runTest {
        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.totalPlaySessions).isEqualTo(25)
            assertThat(state.playsThisMonth).isEqualTo(5)
            assertThat(state.averagePlayersPerGame).isEqualTo(3.2)
        }
    }

    // ==================== Complexity Breakdown Tests ====================

    @Test
    fun `complexity breakdown is calculated`() = runTest {
        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.complexityBreakdown.light).isEqualTo(2)
            assertThat(state.complexityBreakdown.mediumLight).isEqualTo(3)
            assertThat(state.complexityBreakdown.medium).isEqualTo(4)
            assertThat(state.complexityBreakdown.heavy).isEqualTo(1)
        }
    }

    // ==================== Categories & Mechanics Tests ====================

    @Test
    fun `top categories are calculated`() = runTest {
        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.topCategories).hasSize(3)
            assertThat(state.topCategories[0]).isEqualTo("Strategy" to 5)
            assertThat(state.topCategories[1]).isEqualTo("Card Game" to 4)
            assertThat(state.topCategories[2]).isEqualTo("Adventure" to 3)
        }
    }

    @Test
    fun `top mechanics are calculated`() = runTest {
        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.topMechanics).hasSize(3)
            assertThat(state.topMechanics[0]).isEqualTo("Hand Management" to 6)
            assertThat(state.topMechanics[1]).isEqualTo("Deck Building" to 4)
            assertThat(state.topMechanics[2]).isEqualTo("Worker Placement" to 3)
        }
    }

    // ==================== Edge Cases ====================

    @Test
    fun `empty collection shows zero stats`() = runTest {
        every { gameRepository.getTotalGameCount() } returns flowOf(0)
        every { gameRepository.getCountForPlayedGames() } returns flowOf(0)
        every { gameRepository.getCountForUnplayedGames() } returns flowOf(0)

        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.totalGames).isEqualTo(0)
            assertThat(state.unplayedPercentage).isEqualTo(0f)
        }
    }

    @Test
    fun `null averages are handled`() = runTest {
        every { gameRepository.getAverageBggRating() } returns flowOf(null)
        every { gameRepository.getAverageMyRating() } returns flowOf(null)
        every { playSessionRepository.getAveragePlayerCount() } returns flowOf(null)

        viewModel = createViewModel()

        viewModel.state.test {
            testDispatcher.scheduler.advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.averageBggRating).isNull()
            assertThat(state.averageMyRating).isNull()
            assertThat(state.averagePlayersPerGame).isNull()
        }
    }

    // ==================== Data Class Tests ====================

    @Test
    fun `StatsState has correct default values`() {
        val state = StatsState()

        assertThat(state.isLoading).isTrue()
        assertThat(state.totalGames).isEqualTo(0)
        assertThat(state.playedGames).isEqualTo(0)
        assertThat(state.unplayedGames).isEqualTo(0)
        assertThat(state.averageBggRating).isNull()
        assertThat(state.averageMyRating).isNull()
        assertThat(state.collectionGrowthPoints).isEmpty()
        assertThat(state.playTrendPoints).isEmpty()
    }

    @Test
    fun `ComplexityBreakdown has correct default values`() {
        val breakdown = ComplexityBreakdown()

        assertThat(breakdown.light).isEqualTo(0)
        assertThat(breakdown.mediumLight).isEqualTo(0)
        assertThat(breakdown.medium).isEqualTo(0)
        assertThat(breakdown.heavy).isEqualTo(0)
    }

    @Test
    fun `DurationBreakdown has correct default values`() {
        val breakdown = DurationBreakdown()

        assertThat(breakdown.quick).isEqualTo(0)
        assertThat(breakdown.medium).isEqualTo(0)
        assertThat(breakdown.long).isEqualTo(0)
        assertThat(breakdown.epic).isEqualTo(0)
    }

    @Test
    fun `PlayerCountCoverage has correct default values`() {
        val coverage = PlayerCountCoverage()

        assertThat(coverage.one).isEqualTo(0)
        assertThat(coverage.two).isEqualTo(0)
        assertThat(coverage.three).isEqualTo(0)
        assertThat(coverage.four).isEqualTo(0)
        assertThat(coverage.five).isEqualTo(0)
        assertThat(coverage.sixPlus).isEqualTo(0)
    }

    @Test
    fun `RatingDistribution has correct default values`() {
        val distribution = RatingDistribution()

        assertThat(distribution.counts).isEmpty()
    }

    @Test
    fun `MostPlayedGame holds correct data`() {
        val game = createTestGame("game-1", "Catan")
        val mostPlayed = MostPlayedGame(game = game, playCount = 15)

        assertThat(mostPlayed.game.title).isEqualTo("Catan")
        assertThat(mostPlayed.playCount).isEqualTo(15)
    }

    // ==================== Helper Functions ====================

    private fun createTestGame(id: String, title: String): Game {
        val now = Instant.now()
        return Game(
            id = id,
            title = title,
            normalizedTitle = Game.normalizeTitle(title),
            createdAt = now,
            updatedAt = now
        )
    }
}
