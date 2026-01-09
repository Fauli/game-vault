package ch.sbebe.boardgames.ai.openai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OpenAiRequest(
    val model: String,
    val messages: List<OpenAiMessage>,
    @SerialName("max_tokens") val maxTokens: Int? = null,
    @SerialName("max_completion_tokens") val maxCompletionTokens: Int? = null
)

@Serializable
data class OpenAiMessage(
    val role: String,
    val content: List<OpenAiContent>
)

@Serializable
sealed class OpenAiContent {
    @Serializable
    @SerialName("text")
    data class Text(
        val text: String
    ) : OpenAiContent()

    @Serializable
    @SerialName("image_url")
    data class ImageUrl(
        @SerialName("image_url") val imageUrl: ImageUrlData
    ) : OpenAiContent()
}

@Serializable
data class ImageUrlData(
    val url: String,
    val detail: String = "high"
)

@Serializable
data class OpenAiResponse(
    val id: String? = null,
    val choices: List<OpenAiChoice>,
    val usage: OpenAiUsage? = null
)

@Serializable
data class OpenAiChoice(
    val index: Int,
    val message: OpenAiResponseMessage,
    @SerialName("finish_reason") val finishReason: String? = null
)

@Serializable
data class OpenAiResponseMessage(
    val role: String,
    val content: String?
)

@Serializable
data class OpenAiUsage(
    @SerialName("prompt_tokens") val promptTokens: Int,
    @SerialName("completion_tokens") val completionTokens: Int,
    @SerialName("total_tokens") val totalTokens: Int
)

@Serializable
data class OpenAiErrorResponse(
    val error: OpenAiError
)

@Serializable
data class OpenAiError(
    val message: String,
    val type: String? = null,
    val code: String? = null
)
