package ch.sbebe.boardgames.ui.detail

import androidx.lifecycle.SavedStateHandle
import ch.sbebe.boardgames.ai.GameDescriptionGenerator
import ch.sbebe.boardgames.bgg.BggEnrichedMatch
import ch.sbebe.boardgames.bgg.BggEnrichedSearchResult
import ch.sbebe.boardgames.bgg.BggGameDetails
import ch.sbebe.boardgames.bgg.BggRepository
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.TagRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameSearchTest {
    private val bgg = mockk<BggRepository>()
    private val games = mockk<GameRepository>()
    private val old = BggEnrichedMatch(BggEnrichedSearchResult(121, "Dune", 1979), 1.0)
    private val newer = BggEnrichedMatch(BggEnrichedSearchResult(283355, "Dune", 2019), 1.0)

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(): GameDetailViewModel {
        val tags = mockk<TagRepository>()
        val descriptions = mockk<GameDescriptionGenerator>()
        every { tags.getAllTags() } returns flowOf(emptyList())
        every { descriptions.hasAiProvider() } returns false
        coEvery { games.getOwnedBggIds(any()) } returns setOf(121)
        return GameDetailViewModel(
            games, mockk(), bgg, tags, mockk(), descriptions, mockk(), mockk(), SavedStateHandle()
        ).apply { showBggSearch() }
    }

    @Test
    fun `preview updates the right row while only selection changes the form`() = runTest {
        coEvery { bgg.searchAndEnrich("Dune") } returns Result.success(listOf(old, newer))
        coEvery { bgg.getGameDetails(283355) } returns Result.success(
            BggGameDetails(283355, "Dune", 2019, 8.0, 3.0, 2, 6, null, 120, 14, null, null, "New edition")
        )
        val vm = viewModel()
        vm.updateBggQuery("Dune")
        vm.searchBgg()
        runCurrent()
        assertThat(vm.previewBggGame(283355).getOrThrow().description).isEqualTo("New edition")
        val state = vm.state.value
        assertThat(state.title).isEmpty()
        assertThat(state.bggId).isNull()
        assertThat(state.bggSearchResults.map { it.existsInLibrary }).containsExactly(true, false).inOrder()
        assertThat(state.bggSearchResults.map { it.match.enrichedResult.rating }).containsExactly(null, 8.0).inOrder()
        vm.selectBggGame(newer)
        runCurrent()
        assertThat(vm.state.value.bggId).isEqualTo(283355)
        assertThat(vm.state.value.showBggSearchDialog).isFalse()
    }

    @Test
    fun `slow responses after query changes or dismissal cannot replace current results`() = runTest {
        coEvery { bgg.searchAndEnrich("old") } coAnswers {
            withContext(NonCancellable) { delay(500) }
            Result.success(listOf(old))
        }
        coEvery { bgg.searchAndEnrich("new") } returns Result.success(listOf(newer))
        val vm = viewModel()
        vm.updateBggQuery("old")
        vm.searchBgg()
        runCurrent()
        vm.updateBggQuery("new")
        vm.searchBgg()
        advanceUntilIdle()
        assertThat(vm.state.value.bggSearchResults.single().match).isEqualTo(newer)
        vm.updateBggQuery("old")
        vm.searchBgg()
        runCurrent()
        vm.hideBggSearch()
        advanceUntilIdle()
        assertThat(vm.state.value.bggSearchResults).isEmpty()
        assertThat(vm.state.value.isSearchingBgg).isFalse()
    }
}
