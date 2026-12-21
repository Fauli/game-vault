package ch.sbebe.boardgames.ui.inventory

import app.cash.turbine.test
import ch.sbebe.boardgames.data.local.GamePlayCount
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.PlaySessionRepository
import ch.sbebe.boardgames.data.repository.TagRepository
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.domain.model.Tag
import ch.sbebe.boardgames.util.NetworkMonitor
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModelTest {

    private lateinit var gameRepository: GameRepository
    private lateinit var playSessionRepository: PlaySessionRepository
    private lateinit var tagRepository: TagRepository
    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var viewModel: InventoryViewModel

    private val testDispatcher = StandardTestDispatcher()

    // Test data
    private val testGame1 = createTestGame(
        id = "game-1",
        title = "Catan",
        bggRating = 7.2,
        myRating = 4,
        minPlayers = 3,
        maxPlayers = 4,
        playingTime = 90,
        weight = 2.3,
        played = true,
        categories = listOf("Strategy", "Negotiation"),
        mechanics = listOf("Trading", "Route Building")
    )

    private val testGame2 = createTestGame(
        id = "game-2",
        title = "Wingspan",
        bggRating = 8.1,
        myRating = 5,
        minPlayers = 1,
        maxPlayers = 5,
        playingTime = 60,
        weight = 2.4,
        played = false,
        categories = listOf("Animals", "Card Game"),
        mechanics = listOf("Engine Building", "Hand Management")
    )

    private val testGame3 = createTestGame(
        id = "game-3",
        title = "Gloomhaven",
        bggRating = 8.7,
        myRating = 5,
        minPlayers = 1,
        maxPlayers = 4,
        playingTime = 150,
        weight = 3.9,
        played = true,
        isExpansion = false,
        categories = listOf("Adventure", "Fantasy"),
        mechanics = listOf("Campaign", "Hand Management")
    )

    private val testGames = listOf(testGame1, testGame2, testGame3)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        gameRepository = mockk(relaxed = true)
        playSessionRepository = mockk()
        tagRepository = mockk(relaxed = true)
        networkMonitor = mockk(relaxed = true)

        // Setup default mock responses
        every { playSessionRepository.getAllGamePlayCounts() } returns flowOf(emptyList())
        every { networkMonitor.isOnline } returns MutableStateFlow(true)
        every { tagRepository.getAllTags() } returns flowOf(emptyList())
        every { tagRepository.getGameTagMappings() } returns flowOf(emptyMap())
        every { gameRepository.getInventoryGames() } returns flowOf(testGames)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): InventoryViewModel {
        return InventoryViewModel(gameRepository, tagRepository, playSessionRepository, networkMonitor, testDispatcher)
    }

    // ==================== Basic State Tests ====================

    @Test
    fun `initial state has default values`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.searchQuery.value).isEmpty()
        assertThat(viewModel.sortOrder.value).isEqualTo(SortOrder.ALPHABETICAL)
        assertThat(viewModel.filters.value).isEqualTo(InventoryFilters())
    }

    @Test
    fun `games are loaded from repository`() = runTest {
        viewModel = createViewModel()

        viewModel.games.test {
            testDispatcher.scheduler.advanceUntilIdle()
            val games = expectMostRecentItem()
            assertThat(games).hasSize(3)
        }
    }

    @Test
    fun `play counts are keyed by game and refresh after a new session`() = runTest {
        val counts = MutableStateFlow(listOf(GamePlayCount("game-1", 2)))
        every { playSessionRepository.getAllGamePlayCounts() } returns counts
        viewModel = createViewModel()

        viewModel.playCounts.test {
            assertThat(awaitItem()).isEmpty()
            assertThat(awaitItem()).containsExactly("game-1", 2)
            counts.value = listOf(GamePlayCount("game-1", 3), GamePlayCount("game-2", 1))
            assertThat(awaitItem()).containsExactly("game-1", 3, "game-2", 1)
        }
    }

    @Test
    fun `offline state defaults to online`() = runTest {
        // Default mock returns isOnline = true
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        // Initial value should be false (online) based on StateFlow initial value
        // Note: The actual network state transformation happens asynchronously
        // This test verifies the initial state is reasonable
        assertThat(viewModel.isOffline.value).isFalse()
    }

    // ==================== Search Tests ====================

    @Test
    fun `search query is updated`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onSearchQueryChange("Catan")

        assertThat(viewModel.searchQuery.value).isEqualTo("Catan")
    }

    @Test
    fun `search matches part of a shelf address regardless of case`() = runTest {
        val shelved = testGame1.copy(shelfLocation = "Kallax 2 · B3")
        every { gameRepository.getInventoryGames() } returns flowOf(listOf(shelved, testGame2))
        viewModel = createViewModel()
        viewModel.games.test {
            viewModel.onSearchQueryChange(" b3 ")
            testDispatcher.scheduler.runCurrent()
            assertThat(viewModel.games.value).containsExactly(shelved)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `300 games share one subscription across counts, sorting and immediate searches`() = runTest {
        var subscriptions = 0
        val games = MutableStateFlow((1..300).map { n ->
            testGame1.copy(id = "game-$n", title = "Catan: $n", normalizedTitle = "catan $n")
        })
        every { gameRepository.getInventoryGames() } returns games.onStart { subscriptions++ }
        viewModel = createViewModel()
        viewModel.filterOptions.test {
            viewModel.games.test {
                testDispatcher.scheduler.runCurrent()
                assertThat(viewModel.games.value).hasSize(300)
                viewModel.onSearchQueryChange("  CATAN 300 ")
                testDispatcher.scheduler.runCurrent()
                assertThat(viewModel.games.value.single().id).isEqualTo("game-300")
                assertThat(viewModel.filterOptions.value.playedCount).isEqualTo(300)
                games.value = games.value.dropLast(1)
                testDispatcher.scheduler.runCurrent()
                assertThat(viewModel.games.value).isEmpty()
                assertThat(viewModel.filterOptions.value.playedCount).isEqualTo(299)
                viewModel.onSortOrderChange(SortOrder.RECENT)
                viewModel.onSearchQueryChange("")
                testDispatcher.scheduler.runCurrent()
                assertThat(viewModel.games.value).hasSize(299)
                cancelAndIgnoreRemainingEvents()
            }
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(subscriptions).isEqualTo(1)
        verify(exactly = 0) { gameRepository.searchInventoryGames(any()) }
        verify(exactly = 0) { gameRepository.getCountForPlayerCount(any()) }
    }

    @Test
    fun `tags use the shared mapping for both display and filtering and react to edits`() = runTest {
        val tags = MutableStateFlow(listOf(Tag("a", "Alpha", 1L), Tag("z", "Zulu", 2L)))
        val assignments = MutableStateFlow(mapOf("game-1" to setOf("z", "a")))
        every { tagRepository.getAllTags() } returns tags
        every { tagRepository.getGameTagMappings() } returns assignments
        viewModel = createViewModel()
        viewModel.games.test {
            viewModel.onTagFilterToggle("z")
            testDispatcher.scheduler.runCurrent()
            assertThat(viewModel.tags.value.byGame["game-1"]).isEqualTo(tags.value)
            assertThat(viewModel.games.value).containsExactly(testGame1)
            assignments.value = mapOf("game-2" to setOf("z"))
            tags.value = listOf(Tag("z", "New name", 2L))
            testDispatcher.scheduler.runCurrent()
            assertThat(viewModel.games.value).containsExactly(testGame2)
            assertThat(viewModel.tags.value.byGame["game-2"]?.single()?.name).isEqualTo("New name")
            cancelAndIgnoreRemainingEvents()
        }
        verify(exactly = 0) { tagRepository.getTagsForGame(any()) }
    }

    @Test
    fun `dropdown counts match filtering at time, weight, age and player boundaries`() {
        val games = listOf(
            testGame1.copy(playingTime = 29, weight = 1.499, minAge = 3, lentToPersonName = "A"),
            testGame1.copy(playingTime = 30, weight = 1.5, minAge = 8),
            testGame1.copy(playingTime = 60, weight = 2.499, minAge = 10),
            testGame1.copy(playingTime = 61, weight = 2.5, minAge = 12),
            testGame1.copy(playingTime = 120, weight = 3.499, minAge = 14),
            testGame1.copy(playingTime = 121, weight = 3.5, minAge = 16, isExpansion = true),
            testGame1.copy(playingTime = null, weight = null, minAge = null, minPlayers = null, maxPlayers = null)
        )
        val options = inventoryFilterOptions(games)
        assertThat(options.playingTimeCounts.values).containsExactly(1, 2, 2, 1).inOrder()
        assertThat(options.complexityCounts.values).containsExactly(1, 2, 2, 1).inOrder()
        assertThat(options.minAgeCounts.values).containsExactly(1, 1, 2, 3, 4, 5).inOrder()
        assertThat(options.playerCounts[1]).isEqualTo(1)
        assertThat(options.playerCounts[4]).isEqualTo(7)
        assertThat(options.playerCounts[5]).isEqualTo(1)
        assertThat(options.lentOutCount).isEqualTo(1)
        assertThat(options.atHomeCount).isEqualTo(6)
        assertThat(options.expansionCount).isEqualTo(1)
        assertThat(options.categories).containsExactly("Negotiation", "Strategy").inOrder()
        assertThat(options.mechanics).containsExactly("Route Building", "Trading").inOrder()
    }

    // ==================== Sort Order Tests ====================

    @Test
    fun `sort order is updated`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onSortOrderChange(SortOrder.BGG_RATING)

        assertThat(viewModel.sortOrder.value).isEqualTo(SortOrder.BGG_RATING)
    }

    @Test
    fun `games are sorted alphabetically by default`() = runTest {
        viewModel = createViewModel()

        viewModel.games.test {
            testDispatcher.scheduler.advanceUntilIdle()
            val games = expectMostRecentItem()

            assertThat(games.map { it.title }).containsExactly("Catan", "Gloomhaven", "Wingspan").inOrder()
        }
    }

    @Test
    fun `games are sorted by BGG rating descending`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onSortOrderChange(SortOrder.BGG_RATING)

        viewModel.games.test {
            testDispatcher.scheduler.advanceUntilIdle()
            val games = expectMostRecentItem()

            // Gloomhaven (8.7), Wingspan (8.1), Catan (7.2)
            assertThat(games.map { it.title }).containsExactly("Gloomhaven", "Wingspan", "Catan").inOrder()
        }
    }

    @Test
    fun `games are sorted by my rating descending`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onSortOrderChange(SortOrder.MY_RATING)

        viewModel.games.test {
            testDispatcher.scheduler.advanceUntilIdle()
            val games = expectMostRecentItem()

            // Wingspan (5), Gloomhaven (5), Catan (4) - ties broken alphabetically
            assertThat(games.map { it.title }).containsExactly("Gloomhaven", "Wingspan", "Catan").inOrder()
        }
    }

    // ==================== Filter Tests ====================

    @Test
    fun `player count filter is applied`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onPlayerCountFilterChange(2)

        viewModel.games.test {
            testDispatcher.scheduler.advanceUntilIdle()
            val games = expectMostRecentItem()

            // Wingspan (1-5) and Gloomhaven (1-4) support 2 players, Catan (3-4) does not
            assertThat(games.map { it.title }).containsExactly("Gloomhaven", "Wingspan")
        }
    }

    @Test
    fun `player count filter is cleared`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onPlayerCountFilterChange(2)
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.clearPlayerCountFilter()

        viewModel.games.test {
            testDispatcher.scheduler.advanceUntilIdle()
            val games = expectMostRecentItem()

            assertThat(games).hasSize(3)
        }
    }

    @Test
    fun `playing time filter is applied`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onPlayingTimeFilterChange(PlayingTimeFilter.EPIC)

        viewModel.games.test {
            testDispatcher.scheduler.advanceUntilIdle()
            val games = expectMostRecentItem()

            // Only Gloomhaven has 150 min (> 120)
            assertThat(games.map { it.title }).containsExactly("Gloomhaven")
        }
    }

    @Test
    fun `complexity filter is applied`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onComplexityFilterChange(ComplexityFilter.HEAVY)

        viewModel.games.test {
            testDispatcher.scheduler.advanceUntilIdle()
            val games = expectMostRecentItem()

            // Only Gloomhaven has weight >= 3.5
            assertThat(games.map { it.title }).containsExactly("Gloomhaven")
        }
    }

    @Test
    fun `played filter shows only played games`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onPlayedFilterChange(PlayedFilter.PLAYED)

        viewModel.games.test {
            testDispatcher.scheduler.advanceUntilIdle()
            val games = expectMostRecentItem()

            // Catan and Gloomhaven are played
            assertThat(games.map { it.title }).containsExactly("Catan", "Gloomhaven")
        }
    }

    @Test
    fun `played filter shows only unplayed games`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onPlayedFilterChange(PlayedFilter.UNPLAYED)

        viewModel.games.test {
            testDispatcher.scheduler.advanceUntilIdle()
            val games = expectMostRecentItem()

            // Only Wingspan is unplayed
            assertThat(games.map { it.title }).containsExactly("Wingspan")
        }
    }

    @Test
    fun `category filter is toggled`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onCategoryFilterToggle("Strategy")

        assertThat(viewModel.filters.value.selectedCategories).containsExactly("Strategy")

        viewModel.onCategoryFilterToggle("Strategy")

        assertThat(viewModel.filters.value.selectedCategories).isEmpty()
    }

    @Test
    fun `mechanic filter is toggled`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onMechanicFilterToggle("Engine Building")

        assertThat(viewModel.filters.value.selectedMechanics).containsExactly("Engine Building")
    }

    @Test
    fun `clear all filters resets to defaults`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        // Set multiple filters
        viewModel.onPlayerCountFilterChange(4)
        viewModel.onPlayingTimeFilterChange(PlayingTimeFilter.LONG)
        viewModel.onComplexityFilterChange(ComplexityFilter.HEAVY)
        viewModel.onPlayedFilterChange(PlayedFilter.PLAYED)

        viewModel.clearAllFilters()

        assertThat(viewModel.filters.value).isEqualTo(InventoryFilters())
    }

    // ==================== Tag Filter Tests ====================

    @Test
    fun `tag filter is toggled`() = runTest {
        val testTags = listOf(
            Tag(id = "tag-1", name = "Favorites", color = 0xFFFF0000),
            Tag(id = "tag-2", name = "Party Games", color = 0xFF00FF00)
        )
        every { tagRepository.getAllTags() } returns flowOf(testTags)

        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onTagFilterToggle("tag-1")

        assertThat(viewModel.filters.value.selectedTagIds).containsExactly("tag-1")

        viewModel.onTagFilterToggle("tag-2")

        assertThat(viewModel.filters.value.selectedTagIds).containsExactly("tag-1", "tag-2")

        viewModel.onTagFilterToggle("tag-1")

        assertThat(viewModel.filters.value.selectedTagIds).containsExactly("tag-2")
    }

    @Test
    fun `clear tag filter removes all selected tags`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onTagFilterToggle("tag-1")
        viewModel.onTagFilterToggle("tag-2")
        viewModel.clearTagFilter()

        assertThat(viewModel.filters.value.selectedTagIds).isEmpty()
    }

    @Test
    fun `dice opens and closes Game Night`() = runTest {
        viewModel = createViewModel()
        viewModel.openGameNight()
        assertThat(viewModel.showGameNight.value).isTrue()
        viewModel.closeGameNight()
        assertThat(viewModel.showGameNight.value).isFalse()
    }

    @Test
    fun `Game Night respects player limits duration and availability`() {
        val candidate = testGame1.copy(minPlayers = 2, maxPlayers = 4, playingTime = 45)
        val games = listOf(
            candidate, candidate.copy(id = "lent", lentToPersonName = "Max"),
            candidate.copy(id = "long", playingTime = 120),
            candidate.copy(id = "small", maxPlayers = 3),
            candidate.copy(id = "expansion", isExpansion = true)
        )
        assertThat(gameNight(games, 4, 60, ComplexityFilter.ANY).map { it.game })
            .containsExactly(candidate)
    }

    @Test
    fun `saved filters retain tags and sorting and clear search on apply`() = runTest {
        viewModel = createViewModel()
        val preset = FilterPreset(InventoryFilters(playerCount = 4, selectedTagIds = setOf("x")), SortOrder.MY_RATING)
        val json = kotlinx.serialization.json.Json
        val copy = json.decodeFromString(FilterPreset.serializer(), json.encodeToString(FilterPreset.serializer(), preset))
        viewModel.onSearchQueryChange("abc")
        viewModel.applyPreset(copy)
        assertThat(viewModel.filters.value).isEqualTo(preset.filters)
        assertThat(viewModel.sortOrder.value).isEqualTo(preset.order)
        assertThat(viewModel.searchQuery.value).isEmpty()
    }

    // ==================== Game Action Tests ====================

    @Test
    fun `toggle played status updates game`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.togglePlayedStatus(testGame2)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { gameRepository.updateGame(match { it.played == true && it.id == "game-2" }) }
    }

    @Test
    fun `delete game calls repository`() = runTest {
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.deleteGame("game-1")
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { gameRepository.deleteGame("game-1") }
    }

    // ==================== Helper Functions ====================

    private fun createTestGame(
        id: String,
        title: String,
        bggRating: Double? = null,
        myRating: Int? = null,
        minPlayers: Int? = null,
        maxPlayers: Int? = null,
        playingTime: Int? = null,
        weight: Double? = null,
        played: Boolean = false,
        isExpansion: Boolean = false,
        categories: List<String> = emptyList(),
        mechanics: List<String> = emptyList()
    ): Game {
        val now = Instant.now()
        return Game(
            id = id,
            title = title,
            normalizedTitle = Game.normalizeTitle(title),
            bggRating = bggRating,
            myRating = myRating,
            minPlayers = minPlayers,
            maxPlayers = maxPlayers,
            playingTime = playingTime,
            weight = weight,
            played = played,
            isExpansion = isExpansion,
            categories = categories,
            mechanics = mechanics,
            createdAt = now,
            updatedAt = now
        )
    }
}
