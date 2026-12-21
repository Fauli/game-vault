package ch.sbebe.boardgames.bgg

import ch.sbebe.boardgames.data.settings.SettingsRepository
import com.google.common.truth.Truth.assertThat
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class BggApiTest {
    private val settings = mockk<SettingsRepository>(relaxed = true)

    @Test
    fun `invalid missing and unavailable tokens never make a request`() = runBlocking {
        val engine = MockEngine { error("Unexpected network access") }
        HttpClient(engine).use {
            val api = BggApi(it, settings)
            every { settings.getBggApiToken() } returns null
            assertThat(api.getHotGames().exceptionOrNull()).isEqualTo(BggError.NotConfigured)
            every { settings.credentialsUnavailable } returns true
            assertThat(api.getHotGames().exceptionOrNull()).isEqualTo(BggError.CredentialsUnavailable)
            every { settings.getBggApiToken() } returns "bad\r\nheader"
            assertThat(api.searchGames("Dune").exceptionOrNull()).isEqualTo(BggError.InvalidFormat)
            assertThat(engine.requestHistory).isEmpty()
        }
    }

    @Test
    fun `prefixed token is sent once and only as an authorization header`() = runBlocking {
        every { settings.getBggApiToken() } returns "  Authorization: Bearer mock-token  "
        val engine = MockEngine { request ->
            assertThat(request.headers.getAll(HttpHeaders.Authorization)).containsExactly("Bearer mock-token")
            assertThat(request.url.toString()).doesNotContain("mock-token")
            respond("""<items><item id="13"><name type="primary" value="Catan"/></item></items>""")
        }
        HttpClient(engine).use {
            assertThat(BggApi(it, settings).getGameDetails(13).getOrThrow().name).isEqualTo("Catan")
        }
    }

    @Test
    fun `each endpoint keeps the API status and never exposes the body or token`() = runBlocking {
        every { settings.getBggApiToken() } returns "mock-token"
        var status = 401
        val engine = MockEngine { respond("sensitive mock-token", HttpStatusCode.fromValue(status)) }
        HttpClient(engine).use {
            val api = BggApi(it, settings)
            for (code in listOf(401, 403, 429, 503, 202)) {
                status = code
                val results = listOf(api.getGameDetails(13), api.getGameDetailsBatch(listOf(13)),
                    api.getHotGames(), api.searchGames("Dune"))
                for (result in results) {
                    val problem = result.exceptionOrNull() as BggError.NetworkError
                    assertThat(problem.api).isTrue()
                    assertThat(problem.status).isEqualTo(code)
                    assertThat(problem.stopsRefresh).isTrue()
                    assertThat(problem.message).contains(code.toString())
                    assertThat(problem.message).doesNotContain("mock-token")
                    assertThat(problem.suggestSettings).isEqualTo(code == 401 || code == 403)
                }
            }
        }
        assertThat(BggError.NetworkError(status = 403).message).contains("No token was sent")
        assertThat(BggError.NetworkError(status = 403, api = true).message).contains("API denied access")
        assertThat(BggError.NetworkError(IllegalArgumentException("mock-token")).message).doesNotContain("mock-token")
    }

    @Test
    fun `unexpected errors inside successful responses are not empty searches`() = runBlocking {
        every { settings.getBggApiToken() } returns "mock-token"
        var payload = "<errors><error message='mock-token'/></errors>"
        HttpClient(MockEngine { respond(payload) }).use {
            val api = BggApi(it, settings)
            assertThat(api.searchGames("Dune").exceptionOrNull()).isEqualTo(BggError.BadResponse)
            payload = "<items><error message='mock-token'/></items>"
            assertThat(api.getGameDetails(13).exceptionOrNull()).isEqualTo(BggError.BadResponse)
            payload = "<items total='0'/>"
            assertThat(api.searchGames("Dune").getOrThrow()).isEmpty()
            assertThat(api.getGameDetails(13).exceptionOrNull()).isEqualTo(BggError.NotFound)
        }
    }
}
