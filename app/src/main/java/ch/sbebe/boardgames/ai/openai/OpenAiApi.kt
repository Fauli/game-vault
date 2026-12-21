package ch.sbebe.boardgames.ai.openai

import android.util.Log
import ch.sbebe.boardgames.BuildConfig
import ch.sbebe.boardgames.ai.AiError
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OpenAiApi @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json
) {
    companion object {
        private const val TAG = "OpenAiApi"
        private const val OPENAI_API_URL = "https://api.openai.com/v1/chat/completions"
        private const val USER_AGENT = "GameVault/${BuildConfig.VERSION_NAME} (Android Board Game Inventory App)"
        const val MODEL_GPT4O = "gpt-4o"
        const val MODEL_GPT4O_MINI = "gpt-4o-mini"
        const val MODEL_GPT5 = "gpt-5.2"
    }

    suspend fun sendMessage(
        apiKey: String,
        request: OpenAiRequest
    ): Result<OpenAiResponse> {
        return try {
            Log.d(TAG, "Sending request to OpenAI API, model: ${request.model}")
            val response = httpClient.post(OPENAI_API_URL) {
                contentType(ContentType.Application.Json)
                header(HttpHeaders.UserAgent, USER_AGENT)
                header(HttpHeaders.Authorization, "Bearer $apiKey")
                setBody(request)
            }

            Log.d(TAG, "OpenAI API response status: ${response.status}")

            if (response.status.isSuccess()) {
                val openAiResponse: OpenAiResponse = response.body()
                Log.d(TAG, "OpenAI API success, finish_reason: ${openAiResponse.choices.firstOrNull()?.finishReason}")
                Result.success(openAiResponse)
            } else {
                val errorBody = response.bodyAsText()
                Log.e(TAG, "OpenAI API error: ${response.status.value}")
                val errorMessage = try {
                    val errorResponse = json.decodeFromString<OpenAiErrorResponse>(errorBody)
                    errorResponse.error.message
                } catch (e: Exception) {
                    "API error: ${response.status.value}"
                }
                Result.failure(AiError.ApiError(errorMessage))
            }
        } catch (e: Exception) {
            Log.e(TAG, "OpenAI API network error: ${e::class.simpleName}")
            Result.failure(AiError.NetworkError(e))
        }
    }

    fun buildVisionRequest(
        base64Image: String,
        mediaType: String,
        prompt: String,
        model: String = MODEL_GPT4O,
        maxTokens: Int = 1024
    ): OpenAiRequest {
        val imageUrl = "data:$mediaType;base64,$base64Image"
        val useCompletionTokens = model.startsWith("gpt-5")

        return OpenAiRequest(
            model = model,
            maxTokens = if (useCompletionTokens) null else maxTokens,
            maxCompletionTokens = if (useCompletionTokens) maxTokens else null,
            messages = listOf(
                OpenAiMessage(
                    role = "user",
                    content = listOf(
                        OpenAiContent.ImageUrl(
                            imageUrl = ImageUrlData(
                                url = imageUrl,
                                detail = "high"
                            )
                        ),
                        OpenAiContent.Text(text = prompt)
                    )
                )
            )
        )
    }

    fun buildTextRequest(
        prompt: String,
        model: String = MODEL_GPT4O_MINI,
        maxTokens: Int = 256
    ): OpenAiRequest {
        val useCompletionTokens = model.startsWith("gpt-5")

        return OpenAiRequest(
            model = model,
            maxTokens = if (useCompletionTokens) null else maxTokens,
            maxCompletionTokens = if (useCompletionTokens) maxTokens else null,
            messages = listOf(
                OpenAiMessage(
                    role = "user",
                    content = listOf(
                        OpenAiContent.Text(text = prompt)
                    )
                )
            )
        )
    }
}
