package ch.sbebe.boardgames.ui.settings

import androidx.test.core.app.ApplicationProvider
import ch.sbebe.boardgames.bgg.BggError
import ch.sbebe.boardgames.bgg.BggRepository
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.TagRepository
import ch.sbebe.boardgames.data.settings.CredentialStore
import ch.sbebe.boardgames.data.settings.SettingsRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkConstructor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.SerializationException
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsErrorTest {
    private val bgg = mockk<BggRepository>()
    private val games = mockk<GameRepository>()

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() {
        unmockkConstructor(CredentialStore::class)
        Dispatchers.resetMain()
    }

    private fun viewModel(): SettingsViewModel {
        val settings = SettingsRepository(ApplicationProvider.getApplicationContext())
        val tags = mockk<TagRepository>()
        every { tags.getAllTags() } returns flowOf(emptyList())
        return SettingsViewModel(settings, mockk(), tags, mockk(), games, bgg)
    }

    @Test
    fun `a rejected token stops a large refresh and reports the number skipped`() = runTest {
        coEvery { games.getAllBggIds() } returns (1..300).toList()
        every { bgg.refreshBatchSize() } returns 20
        val problem = BggError.NetworkError(status = 401, api = true)
        coEvery { bgg.refreshBatch(any()) } returns Result.failure(problem)
        val vm = viewModel()
        vm.refreshBggDataForAllGames()
        runCurrent()
        assertThat(vm.state.value.bggRefreshResult).isEqualTo(BggRefreshResult(0, 1, problem.message, 299))
        assertThat(vm.state.value.isRefreshingBgg).isFalse()
        coVerify(exactly = 1) { bgg.refreshBatch((1..20).toList()) }
    }

    @Test
    fun `double tap starts one refresh and pause keeps the throttled games for resume`() = runTest {
        coEvery { games.getAllBggIds() } returns listOf(13, 14)
        every { bgg.refreshBatchSize() } returns 20
        coEvery { bgg.refreshBatch(any()) } returns Result.failure(
            BggError.NetworkError(status = 429, api = true, retryAfterMillis = 55_000)
        )
        val vm = viewModel()
        vm.refreshBggDataForAllGames()
        vm.refreshBggDataForAllGames()
        runCurrent()
        assertThat(vm.state.value.bggRetrySeconds).isEqualTo(55L)
        vm.pauseBggRefresh()
        runCurrent()
        assertThat(vm.state.value.isRefreshingBgg).isFalse()
        assertThat(viewModel().state.value.canResumeBgg).isTrue()
        coVerify(exactly = 1) { bgg.refreshBatch(any()) }
    }

    @Test
    fun `test only uses the saved token and editing clears stale results`() = runTest {
        // Robolectric has no Android Keystore. Keep the actual SettingsRepository flows.
        mockkConstructor(CredentialStore::class)
        every { anyConstructed<CredentialStore>().get("bgg_api_token") } returns "old"
        every { anyConstructed<CredentialStore>().set("bgg_api_token", "mock-token") } returns true
        coEvery { bgg.testSavedToken() } returns Result.success(Unit)
        val vm = viewModel()
        vm.onBggTokenChange("Bearer mock-token")
        vm.testBggToken()
        runCurrent()
        coVerify(exactly = 0) { bgg.testSavedToken() }
        vm.saveBggToken()
        vm.testBggToken()
        runCurrent()
        assertThat(vm.state.value.tokenMessage).contains("returned game details")
        vm.onBggTokenChange("changed")
        assertThat(vm.state.value.tokenMessage).isNull()
        coVerify(exactly = 1) { bgg.testSavedToken() }
    }

    @Test
    fun `backup errors do not expose file paths or records`() {
        assertThat(SecurityException("private folder").backupMessage()).doesNotContain("private folder")
        assertThat(SerializationException("personal notes").backupMessage()).doesNotContain("personal notes")
        assertThat(IllegalArgumentException("Unsupported backup version").backupMessage()).contains("newer version")
    }
}
