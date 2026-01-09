package ch.sbebe.boardgames.ai.openai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import ch.sbebe.boardgames.ai.AiDetection
import ch.sbebe.boardgames.ai.AiDetectionResult
import ch.sbebe.boardgames.ai.AiError
import ch.sbebe.boardgames.ai.AiVisionProvider
import ch.sbebe.boardgames.ai.ImageQuality
import ch.sbebe.boardgames.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OpenAiVisionProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val openAiApi: OpenAiApi,
    private val settingsRepository: SettingsRepository,
    private val json: Json
) : AiVisionProvider {

    companion object {
        private const val TAG = "OpenAiVisionProvider"
        private const val MAX_IMAGE_SIZE = 1568  // Same as Claude for consistency
        private const val JPEG_QUALITY = 95

        private val DETECTION_PROMPT = """
You are analyzing a photo of board games on a shelf or cabinet. Your task is to identify every board game visible by carefully reading the text on game boxes and spines.

Instructions:
1. Examine ALL visible text on boxes, spines, and covers
2. Read titles that may be vertical (on spines) or horizontal (on box fronts)
3. Include partially visible games with lower confidence
4. Use the official/full game name when identifiable
5. Look for recognizable game artwork even if text is unclear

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

Confidence scoring:
- 0.9-1.0: Title clearly readable, certain identification
- 0.7-0.9: Most of title visible, high confidence
- 0.5-0.7: Partial text or recognized by artwork/design
- 0.3-0.5: Uncertain, best guess based on visible elements
""".trim()
    }

    override suspend fun analyzeImage(imageUri: Uri): AiDetectionResult {
        Log.d(TAG, "Starting image analysis for: $imageUri")

        val apiKey = settingsRepository.getOpenAIApiKey()
        if (apiKey == null) {
            Log.e(TAG, "API key not configured")
            throw AiError.NotConfigured
        }
        Log.d(TAG, "API key found (length: ${apiKey.length})")

        Log.d(TAG, "Encoding image to base64...")
        val (base64Image, mediaType) = encodeImageToBase64(imageUri)
        Log.d(TAG, "Image encoded, base64 length: ${base64Image.length}, mediaType: $mediaType")

        val request = openAiApi.buildVisionRequest(
            base64Image = base64Image,
            mediaType = mediaType,
            prompt = DETECTION_PROMPT
        )

        Log.d(TAG, "Sending request to OpenAI API...")
        val result = openAiApi.sendMessage(apiKey, request)

        return result.fold(
            onSuccess = { response ->
                Log.d(TAG, "Received successful response, parsing...")
                parseDetectionResponse(response)
            },
            onFailure = { error ->
                Log.e(TAG, "API call failed: ${error::class.simpleName}: ${error.message}", error)
                throw error
            }
        )
    }

    override fun isConfigured(): Boolean {
        return settingsRepository.hasOpenAIApiKey()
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

    private fun parseDetectionResponse(response: OpenAiResponse): AiDetectionResult {
        val textContent = response.choices.firstOrNull()?.message?.content
            ?: throw AiError.ParseError("No text content in response")

        val jsonText = extractJson(textContent)

        return try {
            val parsed = json.decodeFromString<OpenAiDetectionResponse>(jsonText)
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

@Serializable
private data class OpenAiDetectionResponse(
    val detections: List<OpenAiDetectionItem>,
    @kotlinx.serialization.SerialName("image_quality")
    val imageQuality: OpenAiImageQuality? = null,
    val suggestions: List<String> = emptyList()
)

@Serializable
private data class OpenAiDetectionItem(
    val title: String,
    val confidence: Double
)

@Serializable
private data class OpenAiImageQuality(
    val blurry: Boolean = false,
    val glare: Boolean = false,
    @kotlinx.serialization.SerialName("too_dark")
    val tooDark: Boolean = false
)
