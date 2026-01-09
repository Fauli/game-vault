package ch.sbebe.boardgames.ai

import android.net.Uri

interface AiVisionProvider {
    suspend fun analyzeImage(imageUri: Uri): AiDetectionResult

    fun isConfigured(): Boolean
}
