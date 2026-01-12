package ch.sbebe.boardgames.ai

import android.util.Log
import ch.sbebe.boardgames.ai.claude.ClaudeApi
import ch.sbebe.boardgames.ai.openai.OpenAiApi
import ch.sbebe.boardgames.data.settings.AiModel
import ch.sbebe.boardgames.data.settings.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GameRecommendationGenerator @Inject constructor(
    private val claudeApi: ClaudeApi,
    private val openAiApi: OpenAiApi,
    private val settingsRepository: SettingsRepository
) {
    companion object {
        private const val TAG = "GameRecommendationGen"
    }

    suspend fun generateRecommendations(
        title: String,
        year: Int? = null,
        playerCount: String? = null,
        playingTime: String? = null,
        complexity: String? = null,
        bggRating: Double? = null
    ): Result<List<String>> {
        val prompt = buildPrompt(title, year, playerCount, playingTime, complexity, bggRating)

        val selectedModel = settingsRepository.getAiModel()
        val claudeKey = settingsRepository.getAnthropicApiKey()
        val openAiKey = settingsRepository.getOpenAIApiKey()

        // Use the selected model if its API key is available, otherwise fall back to the other
        val result = when (selectedModel) {
            AiModel.CLAUDE_HAIKU -> when {
                !claudeKey.isNullOrBlank() -> generateWithClaude(claudeKey, prompt)
                !openAiKey.isNullOrBlank() -> generateWithOpenAi(openAiKey, prompt)
                else -> return Result.failure(AiError.NoApiKey("Claude API key not configured. Please add it in Settings."))
            }
            AiModel.GPT_5 -> when {
                !openAiKey.isNullOrBlank() -> generateWithOpenAi(openAiKey, prompt, OpenAiApi.MODEL_GPT5)
                !claudeKey.isNullOrBlank() -> generateWithClaude(claudeKey, prompt)
                else -> return Result.failure(AiError.NoApiKey("OpenAI API key not configured. Please add it in Settings."))
            }
        }

        return result.map { parseRecommendations(it) }
    }

    private fun buildPrompt(
        title: String,
        year: Int?,
        playerCount: String?,
        playingTime: String?,
        complexity: String?,
        bggRating: Double?
    ): String {
        val gameInfo = buildString {
            append("\"$title\"")
            year?.let { append(" ($it)") }
        }

        val context = buildString {
            playerCount?.let { append("Player count: $it. ") }
            playingTime?.let { append("Playing time: $it. ") }
            complexity?.let { append("Complexity: $it. ") }
            bggRating?.let { append("BGG rating: ${"%.1f".format(it)}/10. ") }
        }.trim()

        return buildString {
            append("If someone likes the board game $gameInfo, recommend 5 similar board games they might also enjoy.\n")
            if (context.isNotEmpty()) {
                append("Game details: $context\n")
            }
            append("\nConsider similar mechanics, themes, complexity, and player experience.\n")
            append("Respond with ONLY 5 game titles, one per line, no numbering or bullets.")
        }
    }

    private fun parseRecommendations(response: String): List<String> {
        return response
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { line ->
                // Clean up common formatting artifacts
                line.removePrefix("-")
                    .removePrefix("•")
                    .trim()
                    .let { if (it.matches(Regex("^\\d+\\.?\\s*"))) it.replace(Regex("^\\d+\\.?\\s*"), "") else it }
                    .trim()
            }
            .filter { it.isNotBlank() }
            .take(5)
    }

    private suspend fun generateWithClaude(apiKey: String, prompt: String): Result<String> {
        Log.d(TAG, "Generating recommendations with Claude")
        val request = claudeApi.buildTextRequest(prompt)
        return claudeApi.sendMessage(apiKey, request).mapCatching { response ->
            val text = response.content.firstOrNull { it.type == "text" }?.text
            text?.trim() ?: throw AiError.ParseError("No text in Claude response")
        }
    }

    private suspend fun generateWithOpenAi(
        apiKey: String,
        prompt: String,
        model: String = OpenAiApi.MODEL_GPT4O_MINI
    ): Result<String> {
        Log.d(TAG, "Generating recommendations with OpenAI ($model)")
        val request = openAiApi.buildTextRequest(prompt, model)
        return openAiApi.sendMessage(apiKey, request).mapCatching { response ->
            val text = response.choices.firstOrNull()?.message?.content
            text?.trim() ?: throw AiError.ParseError("No text in OpenAI response")
        }
    }

    fun hasAiProvider(): Boolean {
        return settingsRepository.hasAnthropicApiKey() || settingsRepository.hasOpenAIApiKey()
    }

    /**
     * Generate recommendations based on a collection of games the user owns.
     * Takes a list of game titles and generates recommendations for games they might enjoy.
     */
    suspend fun generateCollectionRecommendations(
        ownedGames: List<String>,
        categories: List<String> = emptyList(),
        mechanics: List<String> = emptyList()
    ): Result<List<String>> {
        if (ownedGames.isEmpty()) {
            return Result.success(emptyList())
        }

        val prompt = buildCollectionPrompt(ownedGames, categories, mechanics)

        val selectedModel = settingsRepository.getAiModel()
        val claudeKey = settingsRepository.getAnthropicApiKey()
        val openAiKey = settingsRepository.getOpenAIApiKey()

        val result = when (selectedModel) {
            AiModel.CLAUDE_HAIKU -> when {
                !claudeKey.isNullOrBlank() -> generateWithClaude(claudeKey, prompt)
                !openAiKey.isNullOrBlank() -> generateWithOpenAi(openAiKey, prompt)
                else -> return Result.failure(AiError.NoApiKey("Claude API key not configured. Please add it in Settings."))
            }
            AiModel.GPT_5 -> when {
                !openAiKey.isNullOrBlank() -> generateWithOpenAi(openAiKey, prompt, OpenAiApi.MODEL_GPT5)
                !claudeKey.isNullOrBlank() -> generateWithClaude(claudeKey, prompt)
                else -> return Result.failure(AiError.NoApiKey("OpenAI API key not configured. Please add it in Settings."))
            }
        }

        return result.map { parseCollectionRecommendations(it) }
    }

    private fun buildCollectionPrompt(
        ownedGames: List<String>,
        categories: List<String>,
        mechanics: List<String>
    ): String {
        // Show a sample of games for collection context
        val sampleGames = ownedGames.take(20)

        return buildString {
            append("Based on this board game collection:\n")
            sampleGames.forEach { append("- $it\n") }
            if (ownedGames.size > 20) {
                append("(and ${ownedGames.size - 20} more games)\n")
            }
            append("\n")

            if (categories.isNotEmpty()) {
                append("Favorite categories: ${categories.take(5).joinToString(", ")}\n")
            }
            if (mechanics.isNotEmpty()) {
                append("Favorite mechanics: ${mechanics.take(5).joinToString(", ")}\n")
            }

            // Explicit exclusion list with ALL owned games
            append("\nDO NOT RECOMMEND any of these games (already owned):\n")
            ownedGames.forEach { append("- $it\n") }

            append("\nRecommend 10 board games this person would likely enjoy.\n")
            append("Consider the themes, mechanics, and complexity of their collection.\n")
            append("Focus on well-rated games that complement their existing games.\n")
            append("Respond with ONLY game titles, one per line, no numbering or bullets.")
        }
    }

    private fun parseCollectionRecommendations(response: String): List<String> {
        return response
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { line ->
                // Clean up common formatting artifacts
                line.removePrefix("-")
                    .removePrefix("•")
                    .trim()
                    .let { if (it.matches(Regex("^\\d+\\.?\\s*"))) it.replace(Regex("^\\d+\\.?\\s*"), "") else it }
                    .trim()
            }
            .filter { it.isNotBlank() }
            .take(10)  // Allow up to 10 recommendations for collection-based
    }
}
