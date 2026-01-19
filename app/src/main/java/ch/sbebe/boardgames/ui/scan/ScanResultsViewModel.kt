package ch.sbebe.boardgames.ui.scan

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.ai.AiError
import ch.sbebe.boardgames.ai.AiVisionProvider
import ch.sbebe.boardgames.bgg.BggMatch
import ch.sbebe.boardgames.bgg.BggRepository
import ch.sbebe.boardgames.data.local.entity.ScanDetectionEntity
import ch.sbebe.boardgames.data.local.entity.MatchType as EntityMatchType
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.ScanRepository
import ch.sbebe.boardgames.domain.model.ScanDetection
import ch.sbebe.boardgames.domain.model.ScanStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named

data class DetectionWithBgg(
    val detection: ScanDetection,
    val bggMatch: BggMatch? = null,
    val existsInLibrary: Boolean = false
)

data class ScanResultsState(
    val isLoading: Boolean = true,
    val sessionId: String = "",
    val imageUri: String? = null,
    val detections: List<DetectionWithBgg> = emptyList(),
    val isAnalyzing: Boolean = false,
    val isFetchingBgg: Boolean = false,
    val isComplete: Boolean = false,
    val error: String? = null,
    val needsClaudeApiKey: Boolean = false,
    val needsOpenAiApiKey: Boolean = false,
    val hasAnalysisFailed: Boolean = false,
    val hasAnalyzed: Boolean = false,
    val gamesAddedCount: Int = 0
)

@HiltViewModel
class ScanResultsViewModel @Inject constructor(
    private val scanRepository: ScanRepository,
    private val gameRepository: GameRepository,
    @Named("claude") private val claudeProvider: AiVisionProvider,
    @Named("openai") private val openAiProvider: AiVisionProvider,
    private val bggRepository: BggRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val sessionId: String = checkNotNull(savedStateHandle["sessionId"])
    private val targetList: String = savedStateHandle["targetList"] ?: "inventory"

    // Determine which list to add games to
    private val isWishlist: Boolean = targetList == "wishlist"
    private val isPlayedElsewhere: Boolean = targetList == "played-elsewhere"

    private val _state = MutableStateFlow(ScanResultsState(sessionId = sessionId))
    val state: StateFlow<ScanResultsState> = _state.asStateFlow()

    private var currentImageId: String? = null

    init {
        loadSession()
    }

    private fun loadSession() {
        viewModelScope.launch {
            try {
                val images = scanRepository.getImagesForSession(sessionId)
                if (images.isNotEmpty()) {
                    val image = images.first()
                    currentImageId = image.id
                    _state.update {
                        it.copy(
                            isLoading = false,
                            imageUri = image.imageUri,
                            needsClaudeApiKey = !claudeProvider.isConfigured(),
                            needsOpenAiApiKey = !openAiProvider.isConfigured()
                        )
                    }
                } else {
                    _state.update {
                        it.copy(isLoading = false, error = "No images found")
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(isLoading = false, error = e.message)
                }
            }
        }
    }

    fun analyzeWithClaude() {
        analyzeWith(claudeProvider)
    }

    fun analyzeWithOpenAi() {
        analyzeWith(openAiProvider)
    }

    private fun analyzeWith(provider: AiVisionProvider) {
        val imageId = currentImageId ?: return
        val imageUri = _state.value.imageUri ?: return

        _state.update { it.copy(isAnalyzing = true, error = null, hasAnalysisFailed = false) }

        viewModelScope.launch {
            try {
                val result = provider.analyzeImage(Uri.parse(imageUri))

                val detectionEntities = result.detections.map { detection ->
                    ScanDetectionEntity(
                        id = UUID.randomUUID().toString(),
                        scanImageId = imageId,
                        rawTitle = detection.title,
                        confidence = detection.confidence,
                        matchType = EntityMatchType.NEEDS_REVIEW
                    )
                }

                if (detectionEntities.isNotEmpty()) {
                    scanRepository.addDetections(detectionEntities)
                }
                scanRepository.updateSessionStatus(sessionId, ScanStatus.DONE)

                val domainDetections = detectionEntities.map { entity ->
                    ScanDetection(
                        id = entity.id,
                        imageId = entity.scanImageId,
                        rawTitle = entity.rawTitle,
                        confidence = entity.confidence,
                        boundingBox = null,
                        matchedGameId = null,
                        matchType = ch.sbebe.boardgames.domain.model.MatchType.NEEDS_REVIEW
                    )
                }

                // Initially show detections without BGG data
                _state.update {
                    it.copy(
                        isAnalyzing = false,
                        isFetchingBgg = true,
                        detections = domainDetections.map { d -> DetectionWithBgg(d) }
                    )
                }

                // Fetch BGG matches in parallel
                fetchBggMatches(domainDetections)

            } catch (e: AiError.NotConfigured) {
                _state.update {
                    it.copy(
                        isAnalyzing = false,
                        hasAnalysisFailed = true,
                        error = "Please configure your API key in Settings"
                    )
                }
            } catch (e: AiError.ApiError) {
                _state.update {
                    it.copy(
                        isAnalyzing = false,
                        hasAnalysisFailed = true,
                        error = "API Error: ${e.message}"
                    )
                }
            } catch (e: AiError.NetworkError) {
                val causeMessage = e.cause?.let { cause ->
                    "${cause::class.simpleName}: ${cause.message}"
                } ?: "Unknown network error"
                _state.update {
                    it.copy(
                        isAnalyzing = false,
                        hasAnalysisFailed = true,
                        error = "Network error: $causeMessage"
                    )
                }
            } catch (e: AiError.ParseError) {
                _state.update {
                    it.copy(
                        isAnalyzing = false,
                        hasAnalysisFailed = true,
                        error = "Failed to parse AI response: ${e.message}"
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isAnalyzing = false,
                        hasAnalysisFailed = true,
                        error = "Analysis failed: ${e.message}"
                    )
                }
            }
        }
    }

    private suspend fun fetchBggMatches(detections: List<ScanDetection>) {
        val detectionsWithBgg = detections.map { detection ->
            viewModelScope.async {
                val bggResult = bggRepository.searchAndMatch(detection.rawTitle)
                val bestMatch = bggResult.getOrNull()?.firstOrNull { it.matchScore >= 0.5 }
                val existsInLibrary = gameRepository.findExistingGame(
                    detection.rawTitle,
                    bestMatch?.searchResult?.id
                ) != null

                DetectionWithBgg(
                    detection = detection,
                    bggMatch = bestMatch,
                    existsInLibrary = existsInLibrary
                )
            }
        }.awaitAll()

        _state.update {
            it.copy(
                isFetchingBgg = false,
                detections = detectionsWithBgg,
                hasAnalyzed = true
            )
        }
    }

    fun confirmDetection(detectionWithBgg: DetectionWithBgg) {
        viewModelScope.launch {
            try {
                val detection = detectionWithBgg.detection
                val bggMatch = detectionWithBgg.bggMatch

                // Create game with BGG data if available
                val game: ch.sbebe.boardgames.domain.model.Game
                var imageUrl: String? = null

                if (bggMatch != null) {
                    // Fetch full details from BGG
                    val details = bggRepository.getGameDetails(bggMatch.searchResult.id).getOrNull()
                    imageUrl = details?.imageUrl
                    game = gameRepository.createGameWithBgg(
                        title = bggMatch.searchResult.name,
                        bggId = bggMatch.searchResult.id,
                        bggRating = details?.rating,
                        minPlayers = details?.minPlayers,
                        maxPlayers = details?.maxPlayers,
                        bestPlayerCount = details?.bestPlayerCount,
                        yearPublished = details?.yearPublished,
                        playingTime = details?.playingTime,
                        minAge = details?.minAge,
                        weight = details?.weight,
                        description = details?.description,
                        bggImageUrl = imageUrl,
                        categories = details?.categories ?: emptyList(),
                        mechanics = details?.mechanics ?: emptyList(),
                        isExpansion = details?.isExpansion ?: false,
                        parentBggId = details?.parentBggId,
                        isWishlist = isWishlist,
                        isPlayedElsewhere = isPlayedElsewhere
                    )
                } else {
                    game = gameRepository.createGame(
                        title = detection.rawTitle,
                        isWishlist = isWishlist,
                        isPlayedElsewhere = isPlayedElsewhere
                    )
                }

                scanRepository.confirmDetection(detection.id, game.id)

                // Download BGG image if available
                imageUrl?.let { url ->
                    gameRepository.downloadBggImage(game.id, url)
                }

                // Remove from list and increment count
                _state.update { state ->
                    state.copy(
                        detections = state.detections.filter { it.detection.id != detection.id },
                        gamesAddedCount = state.gamesAddedCount + 1
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Failed to add game: ${e.message}") }
            }
        }
    }

    fun rejectDetection(detectionWithBgg: DetectionWithBgg) {
        viewModelScope.launch {
            try {
                scanRepository.rejectDetection(detectionWithBgg.detection.id)

                // Remove from list
                _state.update { state ->
                    state.copy(
                        detections = state.detections.filter { it.detection.id != detectionWithBgg.detection.id }
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Failed to reject: ${e.message}") }
            }
        }
    }

    fun confirmAll() {
        viewModelScope.launch {
            val currentDetections = _state.value.detections.filter { !it.existsInLibrary }.toList()
            var addedCount = 0
            var failedCount = 0
            val failedTitles = mutableListOf<String>()

            for (detectionWithBgg in currentDetections) {
                try {
                    val detection = detectionWithBgg.detection
                    val bggMatch = detectionWithBgg.bggMatch

                    val game: ch.sbebe.boardgames.domain.model.Game
                    var imageUrl: String? = null

                    if (bggMatch != null) {
                        val details = bggRepository.getGameDetails(bggMatch.searchResult.id).getOrNull()
                        imageUrl = details?.imageUrl
                        game = gameRepository.createGameWithBgg(
                            title = bggMatch.searchResult.name,
                            bggId = bggMatch.searchResult.id,
                            bggRating = details?.rating,
                            minPlayers = details?.minPlayers,
                            maxPlayers = details?.maxPlayers,
                            bestPlayerCount = details?.bestPlayerCount,
                            yearPublished = details?.yearPublished,
                            playingTime = details?.playingTime,
                            minAge = details?.minAge,
                            weight = details?.weight,
                            description = details?.description,
                            bggImageUrl = imageUrl,
                            categories = details?.categories ?: emptyList(),
                            mechanics = details?.mechanics ?: emptyList(),
                            isExpansion = details?.isExpansion ?: false,
                            parentBggId = details?.parentBggId,
                            isWishlist = isWishlist,
                            isPlayedElsewhere = isPlayedElsewhere
                        )
                    } else {
                        game = gameRepository.createGame(
                            title = detection.rawTitle,
                            isWishlist = isWishlist,
                            isPlayedElsewhere = isPlayedElsewhere
                        )
                    }

                    scanRepository.confirmDetection(detection.id, game.id)
                    addedCount++

                    // Download BGG image if available
                    imageUrl?.let { url ->
                        gameRepository.downloadBggImage(game.id, url)
                    }
                } catch (e: Exception) {
                    failedCount++
                    failedTitles.add(detectionWithBgg.detection.rawTitle)
                }
            }

            // Build error message if there were failures
            val errorMessage = when {
                failedCount == 0 -> null
                failedCount == currentDetections.size -> "Failed to add all games. Please try again."
                else -> "Added $addedCount games, but $failedCount failed: ${failedTitles.take(3).joinToString()}${if (failedTitles.size > 3) "..." else ""}"
            }

            _state.update {
                it.copy(
                    detections = emptyList(),
                    gamesAddedCount = it.gamesAddedCount + addedCount,
                    error = errorMessage
                )
            }
        }
    }

    fun done() {
        _state.update { it.copy(isComplete = true) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}
