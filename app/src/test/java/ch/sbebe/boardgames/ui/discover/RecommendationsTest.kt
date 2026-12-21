package ch.sbebe.boardgames.ui.discover

import ch.sbebe.boardgames.ai.CollectionPick
import ch.sbebe.boardgames.ai.GameRecommendationGenerator
import ch.sbebe.boardgames.ai.parseCollectionRecommendations
import ch.sbebe.boardgames.bgg.BggHotGame
import ch.sbebe.boardgames.bgg.BggRepository
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.settings.SettingsRepository
import ch.sbebe.boardgames.domain.model.Game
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
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class RecommendationsTest {
    private val generator = mockk<GameRecommendationGenerator>()
    private val settings = mockk<SettingsRepository>(relaxUnitFun = true)
    private val wishlist = MutableStateFlow(listOf(game("Splendor")))

    private fun game(title: String) = Game(
        id = title, title = title, normalizedTitle = title.lowercase(),
        createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH
    )

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `parse reasons without stripping numbered titles and remove punctuation variants`() {
        val picks = parseCollectionRecommendations(
            "1. 7 Wonders | A quick draft\n- 1989\n• Café!\nCAFE\nTokyo\n東京\n| Missing title"
        ).excluding(listOf("tokyo"))
        assertThat(picks.map { it.title }).containsExactly("7 Wonders", "1989", "Café!", "東京").inOrder()
        assertThat(picks.first().reason).isEqualTo("A quick draft")
    }

    @Test
    fun `prioritize favorites and plays with a changing third game beyond the first twenty`() {
        val games = (1..30).map { game("Game $it") } + listOf(
            game("Played").copy(played = true), game("Favorite").copy(myRating = 9),
            game("Disliked").copy(myRating = 1), game("Expansion").copy(isExpansion = true)
        )
        val samples = (1..12).map { inspirationFor(games, Random(it)) }
        samples.forEach {
            assertThat(it.take(2)).containsExactly("Favorite", "Played")
            assertThat(it.last()).startsWith("Game ")
        }
        assertThat(samples.distinct().size).isGreaterThan(1)
    }

    private fun viewModel(hasAi: Boolean): DiscoverViewModel {
        val bgg = mockk<BggRepository>()
        val games = mockk<GameRepository>()
        val network = mockk<NetworkMonitor>()
        every { network.isOnline } returns flowOf(true)
        every { games.getInventoryGames() } returns flowOf(listOf(game("Azul")))
        every { games.getWishlistGames() } returns wishlist
        every { generator.hasAiProvider() } returns hasAi
        every { settings.recentRecommendations() } returns listOf("Dune")
        val chart = (listOf("Azul", "Splendor") + (1..9).map { "Game $it" }).mapIndexed { i, name ->
            BggHotGame(i + 1, i + 10, name, null, null)
        }
        coEvery { bgg.getHotGames(any()) } returns Result.success(chart)
        return DiscoverViewModel(bgg, games, network, settings, generator)
    }

    @Test
    fun `tab revisits rotate without spending additional requests and wishlist changes remove picks`() = runTest {
        val suggestions = listOf("AZUL!", "Splendor", "Dune", "A", "B", "C", "D", "E", "F")
        coEvery { generator.generateCollectionRecommendations(any(), any(), any()) } returns
            Result.success(suggestions.map { CollectionPick(it) })
        val vm = viewModel(true)
        runCurrent()
        coVerify(exactly = 0) { generator.generateCollectionRecommendations(any(), any(), any()) }
        vm.onDiscoverOpened()
        runCurrent()
        fun visible() = vm.state.value.recommendations.take(3).map { it.title }
        assertThat(visible()).containsExactly("A", "B", "C")
        verify { settings.rememberRecommendations(listOf("A", "B", "C", "D", "E", "F")) }
        vm.onDiscoverOpened()
        runCurrent()
        assertThat(visible()).containsExactly("D", "E", "F")
        wishlist.value += game("E")
        runCurrent()
        assertThat(visible()).doesNotContain("E")
        coVerify(exactly = 1) { generator.generateCollectionRecommendations(listOf("Azul"), listOf("Azul"), listOf("Dune")) }
    }

    @Test
    fun `Discover observes the library only while open and catches up on return`() = runTest {
        val vm = viewModel(false)
        runCurrent()
        assertThat(wishlist.subscriptionCount.value).isEqualTo(0)
        assertThat(vm.state.value.hotGames).isEmpty()
        vm.onDiscoverOpened()
        runCurrent()
        assertThat(wishlist.subscriptionCount.value).isEqualTo(1)
        vm.onDiscoverClosed()
        runCurrent()
        assertThat(wishlist.subscriptionCount.value).isEqualTo(0)
        wishlist.value += game("Game 4")
        vm.onDiscoverOpened()
        runCurrent()
        assertThat(vm.state.value.recommendations.map { it.title }).doesNotContain("Game 4")
    }

    @Test
    fun `chart mode rotates without AI and skips owned and wishlisted titles`() = runTest {
        val vm = viewModel(false)
        vm.onDiscoverOpened()
        runCurrent()
        val first = vm.state.value.recommendations
        assertThat(first).hasSize(9)
        assertThat(first.map { it.title }).containsNoneOf("Azul", "Splendor")
        vm.nextPicks()
        assertThat(vm.state.value.recommendations.take(3)).isEqualTo(first.drop(3).take(3))
        coVerify(exactly = 0) { generator.generateCollectionRecommendations(any(), any(), any()) }
    }
}
