package ch.sbebe.boardgames.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import ch.sbebe.boardgames.ai.GameDescriptionGenerator
import ch.sbebe.boardgames.bgg.BggRepository
import ch.sbebe.boardgames.bgg.BggError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.worker.DescriptionGenerationWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DataQualityCategory {
    MISSING_DESCRIPTION,
    MISSING_IMAGE,
    MISSING_BGG,
    MISSING_RATING
}

data class DataQualityState(
    val missingDescriptionCount: Int = 0,
    val missingImageCount: Int = 0,
    val missingBggCount: Int = 0,
    val missingRatingCount: Int = 0,
    val totalGames: Int = 0,
    val selectedCategory: DataQualityCategory? = null,
    val selectedGames: List<Game> = emptyList(),
    val isGeneratingDescriptions: Boolean = false,
    val generationProgress: Int = 0,
    val generationTotal: Int = 0,
    val isFetchingImages: Boolean = false,
    val imageProgress: Int = 0,
    val imageTotal: Int = 0,
    val isRedownloadingImages: Boolean = false,
    val redownloadProgress: Int = 0,
    val redownloadTotal: Int = 0,
    val error: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class DataQualityViewModel @Inject constructor(
    private val gameRepository: GameRepository,
    private val descriptionGenerator: GameDescriptionGenerator,
    private val bggRepository: BggRepository,
    private val workManager: WorkManager
) : ViewModel() {

    private val _state = MutableStateFlow(DataQualityState())
    val state: StateFlow<DataQualityState> = _state.asStateFlow()

    init {
        loadCounts()
        observeDescriptionWork()
    }

    private fun loadCounts() {
        viewModelScope.launch {
            combine(
                gameRepository.getMissingDescriptionCount(),
                gameRepository.getMissingImageCount(),
                gameRepository.getMissingBggCount(),
                gameRepository.getMissingRatingCount(),
                gameRepository.getTotalGameCount()
            ) { descCount, imageCount, bggCount, ratingCount, total ->
                DataQualityState(
                    missingDescriptionCount = descCount,
                    missingImageCount = imageCount,
                    missingBggCount = bggCount,
                    missingRatingCount = ratingCount,
                    totalGames = total
                )
            }.collect { newState ->
                _state.update { current ->
                    current.copy(
                        missingDescriptionCount = newState.missingDescriptionCount,
                        missingImageCount = newState.missingImageCount,
                        missingBggCount = newState.missingBggCount,
                        missingRatingCount = newState.missingRatingCount,
                        totalGames = newState.totalGames
                    )
                }
            }
        }
    }

    private fun observeDescriptionWork() {
        viewModelScope.launch {
            workManager.getWorkInfosForUniqueWorkFlow(DescriptionGenerationWorker.WORK_NAME)
                .collect { workInfoList ->
                    val workInfo = workInfoList.firstOrNull()
                    when (workInfo?.state) {
                        WorkInfo.State.RUNNING -> {
                            val progress = workInfo.progress.getInt(DescriptionGenerationWorker.KEY_PROGRESS, 0)
                            val total = workInfo.progress.getInt(DescriptionGenerationWorker.KEY_TOTAL, 0)
                            _state.update {
                                it.copy(
                                    isGeneratingDescriptions = true,
                                    generationProgress = progress,
                                    generationTotal = total
                                )
                            }
                        }
                        WorkInfo.State.SUCCEEDED -> {
                            val successCount = workInfo.outputData.getInt(DescriptionGenerationWorker.KEY_SUCCESS_COUNT, 0)
                            _state.update {
                                it.copy(
                                    isGeneratingDescriptions = false,
                                    successMessage = if (successCount > 0) "Generated $successCount description(s)" else null
                                )
                            }
                        }
                        WorkInfo.State.FAILED -> {
                            _state.update {
                                it.copy(
                                    isGeneratingDescriptions = false,
                                    error = "Description generation failed"
                                )
                            }
                        }
                        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> {
                            _state.update {
                                it.copy(isGeneratingDescriptions = true)
                            }
                        }
                        else -> {
                            // CANCELLED or null - do nothing
                        }
                    }
                }
        }
    }

    fun selectCategory(category: DataQualityCategory) {
        viewModelScope.launch {
            val flow = when (category) {
                DataQualityCategory.MISSING_DESCRIPTION -> gameRepository.getGamesMissingDescription()
                DataQualityCategory.MISSING_IMAGE -> gameRepository.getGamesMissingImage()
                DataQualityCategory.MISSING_BGG -> gameRepository.getGamesMissingBgg()
                DataQualityCategory.MISSING_RATING -> gameRepository.getGamesMissingRating()
            }

            flow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
                .collect { games ->
                    _state.update {
                        it.copy(
                            selectedCategory = category,
                            selectedGames = games
                        )
                    }
                }
        }
    }

    fun clearSelection() {
        _state.update {
            it.copy(
                selectedCategory = null,
                selectedGames = emptyList()
            )
        }
    }

    fun generateAllDescriptions() {
        if (!descriptionGenerator.hasAiProvider()) {
            _state.update { it.copy(error = "No AI provider configured. Please add an API key in Settings.") }
            return
        }

        // Enqueue the work request - this will run in background even when screen locks
        val workRequest = OneTimeWorkRequestBuilder<DescriptionGenerationWorker>()
            .build()

        workManager.enqueueUniqueWork(
            DescriptionGenerationWorker.WORK_NAME,
            ExistingWorkPolicy.KEEP, // Don't start a new one if already running
            workRequest
        )

        _state.update {
            it.copy(
                isGeneratingDescriptions = true,
                generationProgress = 0,
                error = null
            )
        }
    }

    private suspend fun imageUrl(bggId: Int): String? {
        val result = bggRepository.getGameDetails(bggId)
        val error = result.exceptionOrNull() as? BggError
        if (error?.stopsRefresh == true) throw error
        return result.getOrNull()?.imageUrl
    }

    fun fetchMissingImages() {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isFetchingImages = true,
                    imageProgress = 0,
                    error = null
                )
            }

            try {
                // Get games that have BGG integration but missing images
                val games = _state.value.selectedGames.ifEmpty {
                    gameRepository.getGamesMissingImage().first()
                }.filter { it.bggId != null }

                _state.update { it.copy(imageTotal = games.size) }

                var successCount = 0
                for ((index, game) in games.withIndex()) {
                    game.bggId?.let { bggId ->
                        imageUrl(bggId)?.let { imageUrl ->
                            if (gameRepository.downloadBggImage(game.id, imageUrl) != null) successCount++
                        }
                    }

                    _state.update { it.copy(imageProgress = index + 1) }
                }

                _state.update {
                    it.copy(
                        isFetchingImages = false,
                        successMessage = "Downloaded $successCount image(s)"
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isFetchingImages = false,
                        error = (e as? BggError)?.message ?: "Couldn’t download images. Check your connection and storage."
                    )
                }
            }
        }
    }

    fun redownloadAllBggImages() {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isRedownloadingImages = true,
                    redownloadProgress = 0,
                    redownloadTotal = 0,
                    error = null
                )
            }

            try {
                var downloadedCount = 0

                // First, handle games that have bggId but no bggImageUrl
                // (need to fetch from BGG first)
                val gamesNeedingBggFetch = gameRepository.getGamesWithBggIdButNoImageUrl()
                val fetchTotal = gamesNeedingBggFetch.size

                for ((index, game) in gamesNeedingBggFetch.withIndex()) {
                    game.bggId?.let { bggId ->
                        imageUrl(bggId)?.let { imageUrl ->
                            // Update the bggImageUrl in database
                            gameRepository.updateBggImageUrl(game.id, imageUrl)
                            // Download the image
                            gameRepository.downloadBggImage(game.id, imageUrl)?.let {
                                downloadedCount++
                            }
                        }
                    }
                    _state.update {
                        it.copy(
                            redownloadProgress = index + 1,
                            redownloadTotal = fetchTotal
                        )
                    }
                }

                // Then, handle games that have bggImageUrl but local file is missing
                val redownloaded = gameRepository.redownloadAllBggImages { progress, total ->
                    _state.update {
                        it.copy(
                            redownloadProgress = fetchTotal + progress,
                            redownloadTotal = fetchTotal + total
                        )
                    }
                }
                downloadedCount += redownloaded

                _state.update {
                    it.copy(
                        isRedownloadingImages = false,
                        successMessage = if (downloadedCount > 0) {
                            "Downloaded $downloadedCount image(s)"
                        } else {
                            "All images are already downloaded"
                        }
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isRedownloadingImages = false,
                        error = (e as? BggError)?.message ?: "Couldn’t download images. Check your connection and storage."
                    )
                }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun clearSuccessMessage() {
        _state.update { it.copy(successMessage = null) }
    }
}
