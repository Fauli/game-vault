package ch.sbebe.boardgames.ai

import android.util.Log
import ch.sbebe.boardgames.ai.claude.ClaudeApi
import ch.sbebe.boardgames.ai.openai.OpenAiApi
import ch.sbebe.boardgames.data.settings.AiModel
import ch.sbebe.boardgames.data.settings.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GameDescriptionGenerator @Inject constructor(
    private val claudeApi: ClaudeApi,
    private val openAiApi: OpenAiApi,
    private val settingsRepository: SettingsRepository
) {
    companion object {
        private const val TAG = "GameDescriptionGen"
    }

    suspend fun generateDescription(
        title: String,
        year: Int? = null,
        playerCount: String? = null,
        playingTime: String? = null,
        complexity: String? = null,
        bggRating: Double? = null
    ): Result<String> {
        val prompt = buildPrompt(title, year, playerCount, playingTime, complexity, bggRating)

        val selectedModel = settingsRepository.getAiModel()
        val claudeKey = settingsRepository.getAnthropicApiKey()
        val openAiKey = settingsRepository.getOpenAIApiKey()

        // Use the selected model if its API key is available, otherwise fall back to the other
        return when (selectedModel) {
            AiModel.CLAUDE_HAIKU -> when {
                !claudeKey.isNullOrBlank() -> generateWithClaude(claudeKey, prompt)
                !openAiKey.isNullOrBlank() -> generateWithOpenAi(openAiKey, prompt)
                else -> Result.failure(AiError.NoApiKey("Claude API key not configured. Please add it in Settings."))
            }
            AiModel.GPT_5 -> when {
                !openAiKey.isNullOrBlank() -> generateWithOpenAi(openAiKey, prompt, OpenAiApi.MODEL_GPT5)
                !claudeKey.isNullOrBlank() -> generateWithClaude(claudeKey, prompt)
                else -> Result.failure(AiError.NoApiKey("OpenAI API key not configured. Please add it in Settings."))
            }
        }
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

        // Context for the AI (helps quality, but shouldn't be repeated in output)
        val context = buildString {
            playerCount?.let { append("Player count: $it. ") }
            playingTime?.let { append("Playing time: $it. ") }
            complexity?.let { append("Complexity: $it. ") }
            bggRating?.let { append("BGG rating: ${"%.1f".format(it)}/10. ") }
        }.trim()

        return buildString {
            append("Write a 2-4 sentence description for the board game $gameInfo.\n\n")
            if (context.isNotEmpty()) {
                append("Context (for your understanding, don't repeat): $context\n\n")
            }
            append("Focus on:\n")
            append("- The theme/setting and what you DO in the game, what is it about, whats the core gameplay\n")
            append("- The vibe: competitive, cooperative, social, thinky, chaotic, relaxed?\n")
            append("- Who it's great for: party groups, strategy lovers, families, couples?\n\n")
            append("- Keep it crisp and helpful for someone deciding what to play\n\n")
            append("DO NOT mention: playing time, BGG rating - I already have that info.\n\n")
            append("Respond with ONLY the description, no quotes or labels.")
        }
    }

    private suspend fun generateWithClaude(apiKey: String, prompt: String): Result<String> {
        Log.d(TAG, "Generating description with Claude")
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
        Log.d(TAG, "Generating description with OpenAI ($model)")
        val request = openAiApi.buildTextRequest(prompt, model)
        return openAiApi.sendMessage(apiKey, request).mapCatching { response ->
            val text = response.choices.firstOrNull()?.message?.content
            text?.trim() ?: throw AiError.ParseError("No text in OpenAI response")
        }
    }

    fun hasAiProvider(): Boolean {
        return settingsRepository.hasAnthropicApiKey() || settingsRepository.hasOpenAIApiKey()
    }
}
