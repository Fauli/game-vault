package ch.sbebe.boardgames.ai

import kotlinx.serialization.Serializable

@Serializable
data class AiDetectionResult(
    val detections: List<AiDetection>,
    val imageQuality: ImageQuality? = null,
    val suggestions: List<String> = emptyList()
)

@Serializable
data class AiDetection(
    val title: String,
    val confidence: Double
)

@Serializable
data class ImageQuality(
    val blurry: Boolean = false,
    val glare: Boolean = false,
    val tooDark: Boolean = false
)

sealed class AiError : Exception() {
    data object NotConfigured : AiError()
    data class NoApiKey(override val message: String) : AiError()
    data class ApiError(override val message: String) : AiError()
    data class NetworkError(override val cause: Throwable?) : AiError()
    data class ParseError(override val message: String) : AiError()
}
