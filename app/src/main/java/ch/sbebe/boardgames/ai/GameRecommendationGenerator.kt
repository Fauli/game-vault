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

    private fun parseRecommendations(response: String): List<String> =
        parseCollectionRecommendations(response).take(5).map { it.title }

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

    suspend fun generateCollectionRecommendations(
        ownedGames: List<String>,
        inspiration: List<String>,
        recent: List<String>
    ): Result<List<CollectionPick>> {
        if (ownedGames.isEmpty()) return Result.success(emptyList())

        val prompt = buildString {
            appendLine("Suggest nine real standalone board games for this collection.")
            appendLine("Take inspiration especially from: ${inspiration.joinToString(", ")}.")
            appendLine("Alternate between a close match, an overlooked gem and a different style of play.")
            appendLine("Give a specific reason for each pick in eight words or fewer.")
            appendLine("Return only one line per game in the format Title | Reason, without numbering.")
            appendLine("Exclude these owned or recently suggested games:")
            (ownedGames + recent).distinct().forEach { appendLine("- $it") }
        }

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
}

data class CollectionPick(val title: String, val reason: String = "", val bggId: Int? = null)

internal fun parseCollectionRecommendations(response: String): List<CollectionPick> =
    response.lineSequence().mapNotNull { line ->
        val title = line.substringBefore('|').trim()
            .replace(Regex("""^(?:[-•*]|\d{1,2}[.)])\s+"""), "")
            .trim(' ', '*')
        if (title.isEmpty()) null
        else CollectionPick(title, line.substringAfter('|', "").trim())
    }.distinctBy { it.title.lowercase() }.take(9).toList()
