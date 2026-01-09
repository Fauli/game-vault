package ch.sbebe.boardgames.ai.claude

import ch.sbebe.boardgames.ai.AiError
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ClaudeApi @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json
) {
    companion object {
        private const val CLAUDE_API_URL = "https://api.anthropic.com/v1/messages"
        private const val ANTHROPIC_VERSION = "2023-06-01"
        const val MODEL_SONNET = "claude-sonnet-4-20250514"
        const val MODEL_HAIKU = "claude-3-haiku-20240307"
    }

    suspend fun sendMessage(
        apiKey: String,
        request: ClaudeRequest
    ): Result<ClaudeResponse> {
        return try {
            val response = httpClient.post(CLAUDE_API_URL) {
                contentType(ContentType.Application.Json)
                header("x-api-key", apiKey)
                header("anthropic-version", ANTHROPIC_VERSION)
                setBody(request)
            }

            if (response.status.isSuccess()) {
                val claudeResponse: ClaudeResponse = response.body()
                Result.success(claudeResponse)
            } else {
                val errorBody = response.bodyAsText()
                val errorMessage = try {
                    val errorResponse = json.decodeFromString<ClaudeErrorResponse>(errorBody)
                    errorResponse.error.message
                } catch (e: Exception) {
                    "API error: ${response.status.value} - $errorBody"
                }
                Result.failure(AiError.ApiError(errorMessage))
            }
        } catch (e: Exception) {
            Result.failure(AiError.NetworkError(e))
        }
    }

    fun buildVisionRequest(
        base64Image: String,
        mediaType: String,
        prompt: String,
        model: String = MODEL_SONNET,
        maxTokens: Int = 1024
    ): ClaudeRequest {
        return ClaudeRequest(
            model = model,
            maxTokens = maxTokens,
            messages = listOf(
                ClaudeMessage(
                    role = "user",
                    content = listOf(
                        ClaudeContent.Image(
                            source = ImageSource(
                                mediaType = mediaType,
                                data = base64Image
                            )
                        ),
                        ClaudeContent.Text(text = prompt)
                    )
                )
            )
        )
    }
}
