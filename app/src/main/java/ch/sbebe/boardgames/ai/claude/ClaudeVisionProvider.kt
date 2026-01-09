package ch.sbebe.boardgames.ai.claude

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import ch.sbebe.boardgames.ai.AiDetection
import ch.sbebe.boardgames.ai.AiDetectionResult
import ch.sbebe.boardgames.ai.AiError
import ch.sbebe.boardgames.ai.AiVisionProvider
import ch.sbebe.boardgames.ai.ImageQuality
import ch.sbebe.boardgames.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ClaudeVisionProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val claudeApi: ClaudeApi,
    private val settingsRepository: SettingsRepository,
    private val json: Json
) : AiVisionProvider {

    companion object {
        private const val MAX_IMAGE_SIZE = 1024
        private const val JPEG_QUALITY = 85

        private val DETECTION_PROMPT = """
Analyze this image of a board game shelf/cabinet. Identify all visible board games.

Return ONLY valid JSON in this exact format:
{
  "detections": [
    {"title": "Game Name", "confidence": 0.95}
  ],
  "image_quality": {
    "blurry": false,
    "glare": false,
    "too_dark": false
  },
  "suggestions": []
}

Rules:
- confidence: 0.0-1.0 based on how clearly you can read the title
- If unsure, use lower confidence rather than guessing
- Only include games you can actually see
- For partially visible titles, include them with lower confidence
- Use the official/full game name when possible
""".trim()
    }

    override suspend fun analyzeImage(imageUri: Uri): AiDetectionResult {
        val apiKey = settingsRepository.getAnthropicApiKey()
            ?: throw AiError.NotConfigured

        val (base64Image, mediaType) = encodeImageToBase64(imageUri)

        val request = claudeApi.buildVisionRequest(
            base64Image = base64Image,
            mediaType = mediaType,
            prompt = DETECTION_PROMPT
        )

        val result = claudeApi.sendMessage(apiKey, request)

        return result.fold(
            onSuccess = { response ->
                parseDetectionResponse(response)
            },
            onFailure = { error ->
                throw error
            }
        )
    }

    override fun isConfigured(): Boolean {
        return settingsRepository.hasAnthropicApiKey()
    }

    private fun encodeImageToBase64(imageUri: Uri): Pair<String, String> {
        val inputStream = context.contentResolver.openInputStream(imageUri)
            ?: throw AiError.ApiError("Could not open image file")

        val originalBitmap = BitmapFactory.decodeStream(inputStream)
        inputStream.close()

        val scaledBitmap = scaleDownBitmap(originalBitmap)

        val outputStream = ByteArrayOutputStream()
        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)

        if (scaledBitmap != originalBitmap) {
            scaledBitmap.recycle()
        }
        originalBitmap.recycle()

        val base64 = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
        return Pair(base64, "image/jpeg")
    }

    private fun scaleDownBitmap(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        if (width <= MAX_IMAGE_SIZE && height <= MAX_IMAGE_SIZE) {
            return bitmap
        }

        val scale = minOf(
            MAX_IMAGE_SIZE.toFloat() / width,
            MAX_IMAGE_SIZE.toFloat() / height
        )

        val newWidth = (width * scale).toInt()
        val newHeight = (height * scale).toInt()

        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    private fun parseDetectionResponse(response: ClaudeResponse): AiDetectionResult {
        val textContent = response.content.firstOrNull { it.type == "text" }?.text
            ?: throw AiError.ParseError("No text content in response")

        val jsonText = extractJson(textContent)

        return try {
            val parsed = json.decodeFromString<ClaudeDetectionResponse>(jsonText)
            AiDetectionResult(
                detections = parsed.detections.map { detection ->
                    AiDetection(
                        title = detection.title,
                        confidence = detection.confidence
                    )
                },
                imageQuality = parsed.imageQuality?.let { quality ->
                    ImageQuality(
                        blurry = quality.blurry,
                        glare = quality.glare,
                        tooDark = quality.tooDark
                    )
                },
                suggestions = parsed.suggestions
            )
        } catch (e: Exception) {
            throw AiError.ParseError("Failed to parse response: ${e.message}")
        }
    }

    private fun extractJson(text: String): String {
        val trimmed = text.trim()

        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            return trimmed
        }

        val jsonStart = trimmed.indexOf("{")
        val jsonEnd = trimmed.lastIndexOf("}")

        if (jsonStart != -1 && jsonEnd != -1 && jsonEnd > jsonStart) {
            return trimmed.substring(jsonStart, jsonEnd + 1)
        }

        throw AiError.ParseError("No valid JSON found in response")
    }
}

@kotlinx.serialization.Serializable
private data class ClaudeDetectionResponse(
    val detections: List<ClaudeDetectionItem>,
    @kotlinx.serialization.SerialName("image_quality")
    val imageQuality: ClaudeImageQuality? = null,
    val suggestions: List<String> = emptyList()
)

@kotlinx.serialization.Serializable
private data class ClaudeDetectionItem(
    val title: String,
    val confidence: Double
)

@kotlinx.serialization.Serializable
private data class ClaudeImageQuality(
    val blurry: Boolean = false,
    val glare: Boolean = false,
    @kotlinx.serialization.SerialName("too_dark")
    val tooDark: Boolean = false
)
