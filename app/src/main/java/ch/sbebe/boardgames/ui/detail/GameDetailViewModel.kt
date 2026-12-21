package ch.sbebe.boardgames.ui.detail

import androidx.core.net.toUri
import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.ai.GameDescriptionGenerator
import ch.sbebe.boardgames.ai.GameRecommendationGenerator
import ch.sbebe.boardgames.bgg.BggError
import ch.sbebe.boardgames.bgg.bggMessage
import ch.sbebe.boardgames.bgg.BggEnrichedMatch
import ch.sbebe.boardgames.bgg.BggEnrichedSearchResult
import ch.sbebe.boardgames.bgg.BggGameDetails
import ch.sbebe.boardgames.bgg.BggRepository
import ch.sbebe.boardgames.data.report.ReportRepository
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.PlaySessionRepository
import ch.sbebe.boardgames.data.repository.TagRepository
import ch.sbebe.boardgames.domain.error.toUserMessage
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.domain.model.PlaySession
import ch.sbebe.boardgames.domain.model.PlaySessionImage
import ch.sbebe.boardgames.domain.model.Tag
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class BggExpansionInfo(
    val bggId: Int,
    val name: String,
    val yearPublished: Int? = null,
    val isOwned: Boolean = false,
    val ownedGameId: String? = null
)

data class BggSearchResultWithOwnership(
    val match: BggEnrichedMatch,
    val existsInLibrary: Boolean
)

data class GameDetailState(
    val isLoading: Boolean = true,
    val isNewGame: Boolean = false,
    val isEditing: Boolean = false,
    val isWishlistMode: Boolean = false,
    val isSeenElsewhereMode: Boolean = false,
    val title: String = "",
    // Validation errors
    val titleError: String? = null,
    val playerCountError: String? = null,
    val playingTimeError: String? = null,
    val myRating: Int? = null,
    val played: Boolean = false,
    val lastPlayedAt: java.time.Instant? = null,
    val shelfLocation: String = "",
    val notes: String = "",
    val nicePhotoUri: String? = null,
    val bggRating: Double? = null,
    val bggId: Int? = null,
    val minPlayers: Int? = null,
    val maxPlayers: Int? = null,
    val bestPlayerCount: Int? = null,
    val yearPublished: Int? = null,
    val playingTime: Int? = null,
    val minAge: Int? = null,
    val weight: Double? = null,
    val description: String? = null,
    val categories: List<String> = emptyList(),
    val mechanics: List<String> = emptyList(),
    val bggImageUrl: String? = null,
    val localBggImagePath: String? = null,
    val isFetchingImage: Boolean = false,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
    val error: String? = null,
    // BGG Search state
    val bggSearchQuery: String = "",
    val bggSearchMessage: String? = null,
    val showBggSettings: Boolean = false,
    val isSearchingBgg: Boolean = false,
    val bggSearchResults: List<BggSearchResultWithOwnership> = emptyList(),
    val showBggSearchDialog: Boolean = false,
    // Play session state
    val playSessions: List<PlaySession> = emptyList(),
    val playSessionImages: Map<String, List<SessionImageData>> = emptyMap(), // sessionId -> images
    val totalPlayCount: Int = 0,
    val playMessage: String? = null,
    val showLogPlayDialog: Boolean = false,
    val sessionToEdit: PlaySession? = null,
    val sessionToEditImages: List<SessionImageData> = emptyList(),
    // Tag state
    val availableTags: List<Tag> = emptyList(),
    val selectedTagIds: Set<String> = emptySet(),
    val showTagPicker: Boolean = false,
    // Description generation state
    val isGeneratingDescription: Boolean = false,
    val hasAiProvider: Boolean = false,
    // Recommendations state
    val recommendations: List<String> = emptyList(),
    val isGeneratingRecommendations: Boolean = false,
    // Expansion state
    val isExpansion: Boolean = false,
    val parentBggId: Int? = null,
    val parentGameId: String? = null,
    val parentGame: Game? = null,
    val parentGameName: String? = null,  // From BGG, shown when parent not in collection
    val expansions: List<Game> = emptyList(),  // Owned expansions
    val bggExpansions: List<BggExpansionInfo> = emptyList(),  // All expansions from BGG
    val isLoadingBggExpansions: Boolean = false,
    // Parent picker dialog state
    val showParentPickerDialog: Boolean = false,
    val parentPickerResults: List<Game> = emptyList(),
    val isSearchingParent: Boolean = false,
    val isAddingExpansion: Boolean = false,
    // Share state
    val isGeneratingShareImage: Boolean = false,
    val shareImageUri: Uri? = null,
    // Loan tracking state
    val lentToPersonName: String? = null,
    val lentAt: java.time.Instant? = null,
    val borrowedFromPersonName: String? = null,
    val borrowedAt: java.time.Instant? = null,
    val showLendDialog: Boolean = false,
    val showReturnBorrowedDialog: Boolean = false,
    val showBorrowDialog: Boolean = false
) {
    val isLentOut: Boolean get() = lentToPersonName != null
    val isBorrowed: Boolean get() = borrowedFromPersonName != null

    val lastPlayedDisplay: String
        get() {
            if (lastPlayedAt == null) return "Never"

            val now = java.time.Instant.now()
            val duration = java.time.Duration.between(lastPlayedAt, now)
            val days = duration.toDays()

            return when {
                days == 0L -> "Today"
                days == 1L -> "Yesterday"
                days < 7 -> "$days days ago"
                days < 14 -> "1 week ago"
                days < 30 -> "${days / 7} weeks ago"
                days < 60 -> "1 month ago"
                days < 365 -> "${days / 30} months ago"
                days < 730 -> "1 year ago"
                else -> "${days / 365} years ago"
            }
        }

    val playerCountDisplay: String?
        get() = when {
            minPlayers == null && maxPlayers == null -> null
            minPlayers == maxPlayers -> "$minPlayers player${if (minPlayers == 1) "" else "s"}"
            maxPlayers == null -> "$minPlayers+ players"
            minPlayers == null -> "Up to $maxPlayers players"
            else -> "$minPlayers-$maxPlayers players"
        }

    val playingTimeDisplay: String?
        get() = playingTime?.let { time ->
            when {
                time < 60 -> "$time min"
                time == 60 -> "1 hour"
                time % 60 == 0 -> "${time / 60} hours"
                else -> "${time / 60}h ${time % 60}m"
            }
        }

    val minAgeDisplay: String?
        get() = minAge?.let { age -> "Ages $age+" }

    val complexityLabel: String?
        get() = weight?.let { w ->
            when {
                w < 1.5 -> "Light"
                w < 2.5 -> "Medium Light"
                w < 3.5 -> "Medium"
                w < 4.5 -> "Heavy"
                else -> "Very Heavy"
            }
        }

    val isValid: Boolean
        get() = titleError == null && playerCountError == null && playingTimeError == null
}

@HiltViewModel
class GameDetailViewModel @Inject constructor(
    private val repository: GameRepository,
    private val playSessionRepository: PlaySessionRepository,
    private val bggRepository: BggRepository,
    private val tagRepository: TagRepository,
    private val reportRepository: ReportRepository,
    private val descriptionGenerator: GameDescriptionGenerator,
    private val recommendationGenerator: GameRecommendationGenerator,
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val gameId: String? = savedStateHandle.get<String>("gameId")

    private val _state = MutableStateFlow(GameDetailState())
    val state: StateFlow<GameDetailState> = _state.asStateFlow()

    private var existingGame: Game? = null

    init {
        loadAvailableTags()
        _state.update { it.copy(hasAiProvider = descriptionGenerator.hasAiProvider()) }
        if (gameId == null || gameId == "new") {
            // New games start in edit mode
            _state.update { it.copy(isLoading = false, isNewGame = true, isEditing = true) }
        } else {
            // Existing games start in view mode
            loadGame(gameId)
            loadPlaySessions(gameId)
            loadGameTags(gameId)
        }
    }

    private fun loadAvailableTags() {
        viewModelScope.launch {
            tagRepository.getAllTags().collect { tags ->
                _state.update { it.copy(availableTags = tags) }
            }
        }
    }

    private fun loadGameTags(id: String) {
        viewModelScope.launch {
            tagRepository.getTagsForGame(id).collect { tags ->
                _state.update { it.copy(selectedTagIds = tags.map { it.id }.toSet()) }
            }
        }
    }

    private fun loadExpansions(id: String) {
        viewModelScope.launch {
            repository.getExpansionsForGame(id).collect { expansions ->
                _state.update { it.copy(expansions = expansions) }
            }
        }
    }

    private fun loadParentGameName(parentBggId: Int) {
        viewModelScope.launch {
            val result = bggRepository.getGameDetails(parentBggId)
            result.onSuccess { details ->
                _state.update { it.copy(parentGameName = details.name) }
            }
        }
    }

    private fun loadBggExpansions(bggId: Int) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingBggExpansions = true) }

            val result = bggRepository.getGameDetails(bggId)
            result.onSuccess { details ->
                if (details.expansionBggIds.isNotEmpty()) {
                    // Fetch details for each expansion
                    val expansionInfos = mutableListOf<BggExpansionInfo>()
                    for (expBggId in details.expansionBggIds.take(50)) { // Limit to 50 expansions
                        val expResult = bggRepository.getGameDetails(expBggId)
                        expResult.onSuccess { expDetails ->
                            // Check if we own this expansion
                            val ownedGame = repository.findByBggId(expBggId)
                            expansionInfos.add(
                                BggExpansionInfo(
                                    bggId = expBggId,
                                    name = expDetails.name,
                                    yearPublished = expDetails.yearPublished,
                                    isOwned = ownedGame != null,
                                    ownedGameId = ownedGame?.id
                                )
                            )
                        }
                    }
                    // Sort: owned first, then alphabetically
                    val sorted = expansionInfos.sortedWith(
                        compareByDescending<BggExpansionInfo> { it.isOwned }
                            .thenBy { it.name }
                    )
                    _state.update { it.copy(bggExpansions = sorted, isLoadingBggExpansions = false) }
                } else {
                    _state.update { it.copy(isLoadingBggExpansions = false) }
                }
            }.onFailure {
                _state.update { it.copy(isLoadingBggExpansions = false) }
            }
        }
    }

    private fun loadPlaySessions(id: String) {
        viewModelScope.launch {
            playSessionRepository.getPlaySessionsForGame(id).collect { sessions ->
                val previous = _state.value.playSessions.firstOrNull()?.playedAt
                _state.update { it.copy(playSessions = sessions, totalPlayCount = sessions.size) }
                // A change can come from the full history screen while this detail view is retained.
                if (previous != sessions.firstOrNull()?.playedAt && existingGame != null) refreshPlayedStatus(id)
            }
        }
        viewModelScope.launch {
            playSessionRepository.getImagesForGame(id).collect { images ->
                val grouped = images.groupBy({ it.playSessionId }, { SessionImageData(it.id, it.imageUri) })
                _state.update { it.copy(playSessionImages = grouped) }
            }
        }
    }

    private fun loadGame(id: String) {
        viewModelScope.launch {
            try {
                val game = repository.getGameById(id)
                if (game != null) {
                    existingGame = game
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isNewGame = false,
                            title = game.title,
                            myRating = game.myRating,
                            played = game.played,
                            lastPlayedAt = game.lastPlayedAt,
                            shelfLocation = game.shelfLocation.orEmpty(),
                            notes = game.notes ?: "",
                            nicePhotoUri = game.nicePhotoUri,
                            bggRating = game.bggRating,
                            bggId = game.bggId,
                            minPlayers = game.minPlayers,
                            maxPlayers = game.maxPlayers,
                            bestPlayerCount = game.bestPlayerCount,
                            yearPublished = game.yearPublished,
                            playingTime = game.playingTime,
                            minAge = game.minAge,
                            weight = game.weight,
                            description = game.description,
                            categories = game.categories,
                            mechanics = game.mechanics,
                            bggImageUrl = game.bggImageUrl,
                            localBggImagePath = game.localBggImagePath,
                            isExpansion = game.isExpansion,
                            parentBggId = game.parentBggId,
                            parentGameId = game.parentGameId,
                            lentToPersonName = game.lentToPersonName,
                            lentAt = game.lentAt,
                            borrowedFromPersonName = game.borrowedFromPersonName,
                            borrowedAt = game.borrowedAt
                        )
                    }
                    // Load parent game info if this is an expansion
                    if (game.isExpansion) {
                        if (game.parentGameId != null) {
                            // Parent is in collection
                            val parent = repository.getParentGame(game)
                            _state.update { it.copy(parentGame = parent) }
                        } else if (game.parentBggId != null) {
                            // Parent not in collection, fetch name from BGG
                            loadParentGameName(game.parentBggId)
                        }
                    }

                    // Load owned expansions
                    loadExpansions(id)

                    // Load all BGG expansions if this is a base game with BGG ID
                    if (!game.isExpansion && game.bggId != null) {
                        loadBggExpansions(game.bggId)
                    }
                } else {
                    _state.update {
                        it.copy(isLoading = false, error = "Game not found")
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(isLoading = false, error = e.message ?: "Unknown error")
                }
            }
        }
    }

    fun onTitleChange(title: String) {
        val error = validateTitle(title)
        _state.update { it.copy(title = title, titleError = error) }
    }

    private fun validateTitle(title: String): String? {
        return when {
            title.isBlank() -> "Title is required"
            title.length > 200 -> "Title is too long (max 200 characters)"
            else -> null
        }
    }

    fun onRatingChange(rating: Int?) {
        _state.update { it.copy(myRating = rating) }
    }

    /**
     * Save only the rating field (for view mode quick rating updates).
     * Does not navigate or show save feedback.
     */
    fun saveRatingOnly() {
        val currentState = _state.value
        if (currentState.isNewGame || gameId == null) return

        viewModelScope.launch {
            existingGame?.let { game ->
                val updatedGame = game.copy(myRating = currentState.myRating)
                repository.updateGame(updatedGame)
                existingGame = updatedGame
            }
        }
    }

    fun onPlayedChange(played: Boolean) {
        _state.update {
            it.copy(
                played = played,
                // Set lastPlayedAt to now when marking as played
                lastPlayedAt = if (played) java.time.Instant.now() else it.lastPlayedAt
            )
        }
    }

    suspend fun getShelfLocations() = repository.getShelfLocations()

    fun onShelfChange(value: String) {
        _state.update { it.copy(shelfLocation = value.take(100)) }
    }

    fun onNotesChange(notes: String) {
        _state.update { it.copy(notes = notes) }
    }

    fun onIsExpansionChange(isExpansion: Boolean) {
        _state.update { it.copy(isExpansion = isExpansion) }
    }

    // Parent picker functions
    fun showParentPicker() {
        _state.update { it.copy(showParentPickerDialog = true) }
        loadBaseGamesForPicker("")
    }

    fun hideParentPicker() {
        _state.update {
            it.copy(
                showParentPickerDialog = false,
                parentPickerResults = emptyList(),
                isSearchingParent = false
            )
        }
    }

    fun searchBaseGames(query: String) {
        _state.update { it.copy(isSearchingParent = true) }
        loadBaseGamesForPicker(query)
    }

    private fun loadBaseGamesForPicker(query: String) {
        viewModelScope.launch {
            val flow = if (query.isBlank()) {
                repository.getInventoryGames()
            } else {
                repository.searchInventoryGames(query)
            }
            val games = flow.first()
            // Filter to only non-expansions (potential parents)
            val baseGames = games.filter { !it.isExpansion }
            _state.update {
                it.copy(
                    parentPickerResults = baseGames,
                    isSearchingParent = false
                )
            }
        }
    }

    fun selectParentGame(parent: Game) {
        viewModelScope.launch {
            if (gameId != null && gameId != "new") {
                repository.setParentGame(gameId, parent.id)
            }
            _state.update {
                it.copy(
                    parentGameId = parent.id,
                    parentGame = parent,
                    parentBggId = parent.bggId,
                    showParentPickerDialog = false,
                    parentPickerResults = emptyList()
                )
            }
        }
    }

    fun clearParentGame() {
        viewModelScope.launch {
            if (gameId != null && gameId != "new") {
                repository.setParentGame(gameId, null)
            }
            _state.update {
                it.copy(
                    parentGameId = null,
                    parentGame = null,
                    showParentPickerDialog = false,
                    parentPickerResults = emptyList()
                )
            }
        }
    }

    fun addExpansionToCollection(bggExpansion: BggExpansionInfo) {
        viewModelScope.launch {
            _state.update { it.copy(isAddingExpansion = true) }
            try {
                val detailsResult = bggRepository.getGameDetails(bggExpansion.bggId)
                detailsResult.onSuccess { details ->
                    // Create the game in collection
                    val newGame = repository.createGameWithBgg(
                        title = details.name,
                        bggId = bggExpansion.bggId,
                        bggRating = details.rating,
                        minPlayers = details.minPlayers,
                        maxPlayers = details.maxPlayers,
                        yearPublished = details.yearPublished,
                        playingTime = details.playingTime,
                        minAge = details.minAge,
                        weight = details.weight,
                        description = details.description,
                        bggImageUrl = details.imageUrl,
                        categories = details.categories,
                        mechanics = details.mechanics,
                        isExpansion = true,
                        parentBggId = _state.value.bggId
                    )
                    // Download the image
                    details.imageUrl?.let { url ->
                        repository.downloadBggImage(newGame.id, url)
                    }
                    // Link to this game as parent
                    if (gameId != null && gameId != "new") {
                        repository.setParentGame(newGame.id, gameId)
                    }
                    // Refresh BGG expansions list to show updated ownership
                    _state.value.bggId?.let { loadBggExpansions(it) }
                }.onFailure { error ->
                    _state.update { it.copy(error = error.bggMessage()) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Failed to add expansion: ${e.message}") }
            } finally {
                _state.update { it.copy(isAddingExpansion = false) }
            }
        }
    }

    fun onMinPlayersChange(minPlayers: Int?) {
        val currentMax = _state.value.maxPlayers
        val error = validatePlayerCount(minPlayers, currentMax)
        _state.update { it.copy(minPlayers = minPlayers, playerCountError = error) }
    }

    fun onMaxPlayersChange(maxPlayers: Int?) {
        val currentMin = _state.value.minPlayers
        val error = validatePlayerCount(currentMin, maxPlayers)
        _state.update { it.copy(maxPlayers = maxPlayers, playerCountError = error) }
    }

    private fun validatePlayerCount(min: Int?, max: Int?): String? {
        return when {
            min != null && min < 1 -> "Min players must be at least 1"
            max != null && max < 1 -> "Max players must be at least 1"
            min != null && max != null && min > max -> "Min players cannot exceed max"
            min != null && min > 100 -> "Player count seems too high"
            max != null && max > 100 -> "Player count seems too high"
            else -> null
        }
    }

    fun onPlayingTimeChange(playingTime: Int?) {
        val error = validatePlayingTime(playingTime)
        _state.update { it.copy(playingTime = playingTime, playingTimeError = error) }
    }

    private fun validatePlayingTime(time: Int?): String? {
        return when {
            time != null && time < 0 -> "Playing time cannot be negative"
            time != null && time > 10000 -> "Playing time seems too high"
            else -> null
        }
    }

    // The search dialog owns one pending lookup or selection at a time.
    private var bggSearchJob: Job? = null

    fun showBggSearch() {
        _state.update { it.copy(showBggSearchDialog = true, bggSearchQuery = it.title) }
        searchBgg()
    }

    fun hideBggSearch() {
        updateBggQuery("")
        _state.update { it.copy(showBggSearchDialog = false) }
    }

    fun updateBggQuery(query: String) {
        bggSearchJob?.cancel()
        _state.update {
            it.copy(
                bggSearchQuery = query,
                bggSearchResults = emptyList(),
                bggSearchMessage = null,
                showBggSettings = false,
                isSearchingBgg = false
            )
        }
    }

    fun searchBgg() {
        val query = _state.value.bggSearchQuery.trim()
        if (query.isEmpty()) return
        bggSearchJob?.cancel()
        _state.update { it.copy(isSearchingBgg = true, bggSearchMessage = null, showBggSettings = false) }
        bggSearchJob = viewModelScope.launch {
            val result = bggRepository.searchAndEnrich(query)
            ensureActive()
            result.onSuccess { matches ->
                val owned = repository.getOwnedBggIds(matches.map { it.enrichedResult.id })
                ensureActive()
                _state.update {
                    it.copy(
                        isSearchingBgg = false,
                        bggSearchResults = matches.map { match ->
                            BggSearchResultWithOwnership(match, match.enrichedResult.id in owned)
                        },
                        bggSearchMessage = if (matches.isEmpty()) "No matches. Try a shorter title." else null
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isSearchingBgg = false,
                        bggSearchResults = emptyList(),
                        bggSearchMessage = error.bggMessage(),
                        showBggSettings = (error as? BggError)?.suggestSettings == true
                    )
                }
            }
        }
    }

    suspend fun previewBggGame(id: Int): Result<BggGameDetails> {
        val game = _state.value.bggSearchResults.firstOrNull { it.match.enrichedResult.id == id }
            ?.match?.enrichedResult ?: return Result.failure(BggError.NotFound)
        val result = bggRepository.getGameDetails(id, gamePath = game.gamePath)
        currentCoroutineContext().ensureActive()
        val details = result.getOrNull() ?: return result
        _state.update { state ->
            state.copy(bggSearchResults = state.bggSearchResults.map { row ->
                if (row.match.enrichedResult.id != id) row
                else row.copy(match = row.match.copy(enrichedResult = BggEnrichedSearchResult.fromDetails(details)))
            })
        }
        return result
    }

    fun selectBggGame(match: BggEnrichedMatch) {
        bggSearchJob?.cancel()
        bggSearchJob = viewModelScope.launch {
            _state.update { it.copy(isSearchingBgg = true) }
            val game = match.enrichedResult
            val detailsResult = bggRepository.getGameDetails(game.id, gamePath = game.gamePath)
            ensureActive()
            detailsResult.onSuccess { details ->
                _state.update {
                    // Only overwrite description if BGG has one and we don't, or BGG has a better one
                    val newDescription = when {
                        !details.description.isNullOrBlank() -> details.description
                        else -> it.description // Keep existing description
                    }
                    it.copy(
                        title = details.name,
                        bggId = details.id,
                        bggRating = details.rating,
                        minPlayers = details.minPlayers,
                        maxPlayers = details.maxPlayers,
                        bestPlayerCount = details.bestPlayerCount,
                        yearPublished = details.yearPublished ?: game.yearPublished,
                        playingTime = details.playingTime,
                        minAge = details.minAge,
                        weight = details.weight,
                        description = newDescription,
                        categories = details.categories,
                        mechanics = details.mechanics,
                        bggImageUrl = details.imageUrl,
                        isExpansion = details.isExpansion,
                        parentBggId = details.parentBggId,
                        showBggSearchDialog = false,
                        bggSearchResults = emptyList(),
                        isSearchingBgg = false
                    )
                }

                // Auto-generate description if AI provider is available and still no description
                if (_state.value.description.isNullOrBlank() && descriptionGenerator.hasAiProvider()) {
                    generateDescription()
                }
            }.onFailure { error ->
                // Still apply basic info even if details fetch fails
                _state.update {
                    it.copy(
                        title = game.name,
                        bggId = game.id,
                        yearPublished = game.yearPublished,
                        isExpansion = game.isExpansion,
                        showBggSearchDialog = false,
                        bggSearchResults = emptyList(),
                        isSearchingBgg = false,
                        error = error.bggMessage()
                    )
                }
            }
        }
    }

    fun onPhotoSelected(uri: Uri) {
        viewModelScope.launch {
            try {
                val savedUri = copyPhotoToAppStorage(uri)
                _state.update { it.copy(nicePhotoUri = savedUri) }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Failed to save photo: ${e.message}") }
            }
        }
    }

    fun removePhoto() {
        val currentPhotoUri = _state.value.nicePhotoUri
        if (currentPhotoUri != null) {
            // Delete the file if it's in our app storage
            try {
                val file = File(currentPhotoUri.toUri().path ?: "")
                if (file.exists() && file.absolutePath.contains(context.filesDir.absolutePath)) {
                    file.delete()
                }
            } catch (e: Exception) {
                // Ignore deletion errors
            }
        }
        _state.update { it.copy(nicePhotoUri = null) }
    }

    fun fetchBggImage() {
        val currentState = _state.value
        val bggId = currentState.bggId ?: return

        _state.update { it.copy(isFetchingImage = true) }

        viewModelScope.launch {
            val result = bggRepository.getGameDetails(bggId)
            result.onSuccess { details ->
                val imageUrl = details.imageUrl
                if (imageUrl != null) {
                    // Save to database and download locally if not a new game
                    if (gameId != null && gameId != "new") {
                        repository.updateBggImageUrl(gameId, imageUrl)
                        // Download the image locally
                        val localPath = withContext(Dispatchers.IO) {
                            repository.downloadBggImage(gameId, imageUrl)
                        }
                        existingGame = existingGame?.copy(
                            bggImageUrl = imageUrl,
                            localBggImagePath = localPath
                        )
                        _state.update {
                            it.copy(
                                bggImageUrl = imageUrl,
                                localBggImagePath = localPath,
                                isFetchingImage = false
                            )
                        }
                    } else {
                        // New game - just store URL, download will happen on save
                        _state.update {
                            it.copy(
                                bggImageUrl = imageUrl,
                                isFetchingImage = false
                            )
                        }
                    }
                } else {
                    _state.update {
                        it.copy(
                            isFetchingImage = false,
                            error = "No image available from BGG"
                        )
                    }
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isFetchingImage = false,
                        error = error.bggMessage()
                    )
                }
            }
        }
    }

    private suspend fun copyPhotoToAppStorage(sourceUri: Uri): String = withContext(Dispatchers.IO) {
        val photosDir = File(context.filesDir, "game_photos")
        if (!photosDir.exists()) {
            photosDir.mkdirs()
        }

        val fileName = "game_${UUID.randomUUID()}.jpg"
        val destFile = File(photosDir, fileName)

        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: throw Exception("Could not open source file")

        Uri.fromFile(destFile).toString()
    }

    fun save() {
        val currentState = _state.value

        // Run all validations
        val titleError = validateTitle(currentState.title)
        val playerCountError = validatePlayerCount(currentState.minPlayers, currentState.maxPlayers)
        val playingTimeError = validatePlayingTime(currentState.playingTime)

        // Update state with any errors
        _state.update {
            it.copy(
                titleError = titleError,
                playerCountError = playerCountError,
                playingTimeError = playingTimeError
            )
        }

        // Check if there are any validation errors
        if (titleError != null || playerCountError != null || playingTimeError != null) {
            _state.update { it.copy(error = "Please fix the validation errors") }
            return
        }

        viewModelScope.launch {
            try {
                val savedGameId: String
                if (currentState.isNewGame) {
                    val game = repository.createGame(
                        title = currentState.title,
                        notes = currentState.notes.ifBlank { null }
                    )
                    savedGameId = game.id
                    // Update with all fields
                    val updatedGame = game.copy(
                        shelfLocation = currentState.shelfLocation.trim().ifBlank { null },
                        myRating = currentState.myRating,
                        played = currentState.played,
                        lastPlayedAt = currentState.lastPlayedAt,
                        nicePhotoUri = currentState.nicePhotoUri,
                        bggId = currentState.bggId,
                        bggRating = currentState.bggRating,
                        minPlayers = currentState.minPlayers,
                        maxPlayers = currentState.maxPlayers,
                        bestPlayerCount = currentState.bestPlayerCount,
                        yearPublished = currentState.yearPublished,
                        playingTime = currentState.playingTime,
                        minAge = currentState.minAge,
                        weight = currentState.weight,
                        description = currentState.description,
                        categories = currentState.categories,
                        mechanics = currentState.mechanics,
                        bggImageUrl = currentState.bggImageUrl,
                        localBggImagePath = currentState.localBggImagePath,
                        isWishlist = currentState.isWishlistMode,
                        isSeenElsewhere = currentState.isSeenElsewhereMode,
                        isExpansion = currentState.isExpansion,
                        parentBggId = currentState.parentBggId
                    )
                    repository.updateGame(updatedGame)
                    // Auto-link expansions
                    repository.autoLinkExpansion(updatedGame)
                    repository.linkOrphanExpansions(updatedGame)

                    // Download BGG image if we have URL but no local path
                    if (currentState.bggImageUrl != null && currentState.localBggImagePath == null) {
                        withContext(Dispatchers.IO) {
                            repository.downloadBggImage(savedGameId, currentState.bggImageUrl)
                        }
                    }
                } else {
                    savedGameId = gameId!!
                    existingGame?.let { game ->
                        val updatedGame = game.copy(
                            title = currentState.title,
                            normalizedTitle = Game.normalizeTitle(currentState.title),
                            myRating = currentState.myRating,
                            played = currentState.played,
                            lastPlayedAt = currentState.lastPlayedAt,
                            shelfLocation = currentState.shelfLocation.trim().ifBlank { null },
                            notes = currentState.notes.ifBlank { null },
                            nicePhotoUri = currentState.nicePhotoUri,
                            bggId = currentState.bggId,
                            bggRating = currentState.bggRating,
                            minPlayers = currentState.minPlayers,
                            maxPlayers = currentState.maxPlayers,
                            bestPlayerCount = currentState.bestPlayerCount,
                            yearPublished = currentState.yearPublished,
                            playingTime = currentState.playingTime,
                            minAge = currentState.minAge,
                            weight = currentState.weight,
                            description = currentState.description,
                            categories = currentState.categories,
                            mechanics = currentState.mechanics,
                            bggImageUrl = currentState.bggImageUrl,
                            localBggImagePath = currentState.localBggImagePath,
                            isExpansion = currentState.isExpansion,
                            parentBggId = currentState.parentBggId
                        )
                        repository.updateGame(updatedGame)
                        // Auto-link expansions
                        repository.autoLinkExpansion(updatedGame)
                        repository.linkOrphanExpansions(updatedGame)
                    }
                }
                // Save tags
                saveTags(savedGameId)

                // After successful save, switch to view mode
                if (currentState.isNewGame) {
                    // For new games, update state to be an existing game and switch to view mode
                    existingGame = repository.getGameById(savedGameId)
                    _state.update {
                        it.copy(
                            isNewGame = false,
                            isEditing = false,
                            isSaved = true
                        )
                    }
                } else {
                    // For existing games, just switch to view mode
                    _state.update { it.copy(isEditing = false) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = e.toUserMessage()) }
            }
        }
    }

    fun delete() {
        if (gameId == null || gameId == "new") return

        viewModelScope.launch {
            try {
                repository.deleteGame(gameId)
                _state.update { it.copy(isDeleted = true) }
            } catch (e: Exception) {
                _state.update { it.copy(error = e.toUserMessage()) }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun enterEditMode() {
        _state.update { it.copy(isEditing = true) }
    }

    fun exitEditMode() {
        // Reload from DB to discard unsaved changes
        if (gameId != null && gameId != "new") {
            loadGame(gameId)
            loadGameTags(gameId)
        }
        _state.update { it.copy(isEditing = false) }
    }

    fun setWishlistMode(isWishlist: Boolean) {
        _state.update { it.copy(isWishlistMode = isWishlist) }
    }

    fun setSeenElsewhereMode(isSeenElsewhere: Boolean) {
        _state.update { it.copy(isSeenElsewhereMode = isSeenElsewhere) }
    }

    // Play session functions
    fun clearPlayMessage() = _state.update { it.copy(playMessage = null) }

    fun showLogPlayDialog() {
        _state.update { it.copy(showLogPlayDialog = true) }
    }

    fun hideLogPlayDialog() {
        _state.update { it.copy(showLogPlayDialog = false, sessionToEdit = null, sessionToEditImages = emptyList()) }
    }

    fun startEditSession(session: PlaySession) {
        viewModelScope.launch {
            // Load images for the session
            val images = playSessionRepository.getImagesForSessionOnce(session.id)
            val imageData = images.map { SessionImageData(it.id, it.imageUri) }
            _state.update {
                it.copy(
                    sessionToEdit = session,
                    sessionToEditImages = imageData,
                    showLogPlayDialog = true
                )
            }
        }
    }

    fun logPlay(
        sessionId: String?,
        playerCount: Int?,
        players: String,
        winner: String,
        notes: String,
        playedAt: java.time.Instant,
        expansionNames: List<String>,
        durationMinutes: Int?,
        newImageUris: List<Uri> = emptyList(),
        deletedImageIds: List<String> = emptyList()
    ) {
        if (gameId == null || gameId == "new") return

        viewModelScope.launch {
            try {
                val playerList = players.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }

                var savedPhotos = 0
                if (sessionId != null) {
                    // Update existing session
                    val existingSession = _state.value.sessionToEdit
                    if (existingSession != null) {
                        val updatedSession = existingSession.copy(
                            playedAt = playedAt,
                            expansionNames = expansionNames,
                            playerCount = playerCount,
                            players = playerList,
                            winner = winner.ifBlank { null },
                            notes = notes.ifBlank { null },
                            durationMinutes = durationMinutes
                        )
                        playSessionRepository.updatePlaySession(updatedSession)

                        // Handle image changes
                        // Delete removed images
                        deletedImageIds.forEach { imageId ->
                            playSessionRepository.deleteSessionImage(imageId)
                        }
                        // Add new images
                        if (newImageUris.isNotEmpty()) {
                            savedPhotos = playSessionRepository.addImagesToSession(sessionId, newImageUris).size
                        }
                    }
                } else {
                    // Create new session
                    val createdSession = playSessionRepository.createPlaySession(
                        playedAt = playedAt,
                        expansionNames = expansionNames,
                        gameId = gameId,
                        playerCount = playerCount,
                        players = playerList,
                        winner = winner.ifBlank { null },
                        notes = notes.ifBlank { null },
                        durationMinutes = durationMinutes
                    )

                    // Add images to the new session
                    if (newImageUris.isNotEmpty()) {
                        savedPhotos = playSessionRepository.addImagesToSession(createdSession.id, newImageUris).size
                    }

                }
                _state.update {
                    it.copy(
                        showLogPlayDialog = false,
                        sessionToEdit = null,
                        sessionToEditImages = emptyList(),
                        playMessage = when {
                            savedPhotos < newImageUris.size -> "Play saved with $savedPhotos of ${newImageUris.size} new photos."
                            sessionId == null -> "Play logged"
                            else -> "Play updated"
                        }
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        showLogPlayDialog = false,
                        sessionToEdit = null,
                        sessionToEditImages = emptyList(),
                        error = "Failed to ${if (sessionId != null) "update" else "log"} play: ${e.message}"
                    )
                }
            }
        }
    }

    private suspend fun refreshPlayedStatus(id: String) {
        val saved = repository.getGameById(id) ?: return
        existingGame = saved
        _state.update { it.copy(played = saved.played, lastPlayedAt = saved.lastPlayedAt) }
    }

    fun deletePlaySession(session: PlaySession) {
        viewModelScope.launch {
            try {
                playSessionRepository.deletePlaySession(session.id)
            } catch (e: Exception) {
                _state.update { it.copy(error = "Failed to delete play: ${e.message}") }
            }
        }
    }

    // Tag functions
    fun showTagPicker() {
        _state.update { it.copy(showTagPicker = true) }
    }

    fun hideTagPicker() {
        _state.update { it.copy(showTagPicker = false) }
    }

    fun toggleTag(tagId: String) {
        _state.update { state ->
            val newSelectedIds = if (tagId in state.selectedTagIds) {
                state.selectedTagIds - tagId
            } else {
                state.selectedTagIds + tagId
            }
            state.copy(selectedTagIds = newSelectedIds)
        }
    }

    private suspend fun saveTags(savedGameId: String) {
        val selectedTagIds = _state.value.selectedTagIds.toList()
        tagRepository.setTagsForGame(savedGameId, selectedTagIds)
    }

    // Description generation
    fun generateDescription() {
        val currentState = _state.value
        if (currentState.title.isBlank()) {
            _state.update { it.copy(error = "Cannot generate description without a game title") }
            return
        }

        _state.update { it.copy(isGeneratingDescription = true) }

        viewModelScope.launch {
            val result = descriptionGenerator.generateDescription(
                title = currentState.title,
                year = currentState.yearPublished,
                playerCount = currentState.playerCountDisplay,
                playingTime = currentState.playingTimeDisplay,
                complexity = currentState.complexityLabel,
                bggRating = currentState.bggRating
            )

            result.onSuccess { description ->
                _state.update {
                    it.copy(
                        description = description,
                        isGeneratingDescription = false
                    )
                }
                // Also save to database if not a new game
                if (gameId != null && gameId != "new") {
                    repository.updateDescription(gameId, description)
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isGeneratingDescription = false,
                        error = error.message ?: "Failed to generate description"
                    )
                }
            }
        }
    }

    // Recommendation generation
    fun generateRecommendations() {
        val currentState = _state.value
        if (currentState.title.isBlank()) {
            _state.update { it.copy(error = "Cannot generate recommendations without a game title") }
            return
        }

        _state.update { it.copy(isGeneratingRecommendations = true) }

        viewModelScope.launch {
            val result = recommendationGenerator.generateRecommendations(
                title = currentState.title,
                year = currentState.yearPublished,
                playerCount = currentState.playerCountDisplay,
                playingTime = currentState.playingTimeDisplay,
                complexity = currentState.complexityLabel,
                bggRating = currentState.bggRating
            )

            result.onSuccess { recommendations ->
                _state.update {
                    it.copy(
                        recommendations = recommendations,
                        isGeneratingRecommendations = false
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isGeneratingRecommendations = false,
                        error = error.message ?: "Failed to generate recommendations"
                    )
                }
            }
        }
    }

    // Share game as image
    fun shareGame() {
        val game = existingGame ?: return

        _state.update { it.copy(isGeneratingShareImage = true) }

        viewModelScope.launch {
            val result = reportRepository.generateGameShareImage(game)
            result.onSuccess { uri ->
                _state.update {
                    it.copy(
                        isGeneratingShareImage = false,
                        shareImageUri = uri
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isGeneratingShareImage = false,
                        error = "Failed to generate share image: ${error.message}"
                    )
                }
            }
        }
    }

    fun clearShareUri() {
        _state.update { it.copy(shareImageUri = null) }
    }

    // Loan tracking methods
    fun showLendDialog() {
        _state.update { it.copy(showLendDialog = true) }
    }

    fun hideLendDialog() {
        _state.update { it.copy(showLendDialog = false) }
    }

    fun lendGame(personName: String) {
        if (gameId == null || gameId == "new") return

        viewModelScope.launch {
            val now = java.time.Instant.now()
            repository.lendGame(gameId, personName)
            _state.update {
                it.copy(
                    lentToPersonName = personName,
                    lentAt = now,
                    showLendDialog = false
                )
            }
            // Update existingGame to reflect the change
            existingGame = existingGame?.copy(
                lentToPersonName = personName,
                lentAt = now
            )
        }
    }

    fun markLentGameReturned() {
        if (gameId == null || gameId == "new") return

        viewModelScope.launch {
            repository.markLentGameReturned(gameId)
            _state.update {
                it.copy(
                    lentToPersonName = null,
                    lentAt = null
                )
            }
            existingGame = existingGame?.copy(
                lentToPersonName = null,
                lentAt = null
            )
        }
    }

    fun showReturnBorrowedDialog() {
        _state.update { it.copy(showReturnBorrowedDialog = true) }
    }

    fun hideReturnBorrowedDialog() {
        _state.update { it.copy(showReturnBorrowedDialog = false) }
    }

    fun showBorrowDialog() {
        _state.update { it.copy(showBorrowDialog = true) }
    }

    fun hideBorrowDialog() {
        _state.update { it.copy(showBorrowDialog = false) }
    }

    /**
     * Return a borrowed game and keep it in Seen Elsewhere.
     */
    fun returnBorrowedGameKeepSeenElsewhere() {
        if (gameId == null || gameId == "new") return

        viewModelScope.launch {
            repository.markBorrowedGameReturned(gameId)
            _state.update {
                it.copy(
                    borrowedFromPersonName = null,
                    borrowedAt = null,
                    showReturnBorrowedDialog = false
                )
            }
            existingGame = existingGame?.copy(
                borrowedFromPersonName = null,
                borrowedAt = null
            )
        }
    }

    /**
     * Return a borrowed game and move it to the wishlist.
     */
    fun returnBorrowedGameMoveToWishlist() {
        if (gameId == null || gameId == "new") return

        viewModelScope.launch {
            repository.markBorrowedGameReturned(gameId)
            repository.moveToWishlist(gameId)
            _state.update {
                it.copy(
                    borrowedFromPersonName = null,
                    borrowedAt = null,
                    isSeenElsewhereMode = false,
                    isWishlistMode = true,
                    showReturnBorrowedDialog = false
                )
            }
            existingGame = existingGame?.copy(
                borrowedFromPersonName = null,
                borrowedAt = null,
                isSeenElsewhere = false,
                isWishlist = true
            )
        }
    }

    /**
     * Return a borrowed game and move it to the inventory (user bought it).
     */
    fun returnBorrowedGameMoveToInventory() {
        if (gameId == null || gameId == "new") return

        viewModelScope.launch {
            repository.markBorrowedGameReturned(gameId)
            repository.moveToInventory(gameId)
            _state.update {
                it.copy(
                    borrowedFromPersonName = null,
                    borrowedAt = null,
                    isSeenElsewhereMode = false,
                    isWishlistMode = false,
                    showReturnBorrowedDialog = false
                )
            }
            existingGame = existingGame?.copy(
                borrowedFromPersonName = null,
                borrowedAt = null,
                isSeenElsewhere = false,
                isWishlist = false
            )
        }
    }

    /**
     * Return a borrowed game and delete it from the collection.
     */
    fun returnBorrowedGameAndDelete() {
        if (gameId == null || gameId == "new") return

        viewModelScope.launch {
            repository.markBorrowedGameReturned(gameId)
            repository.deleteGame(gameId)
            _state.update {
                it.copy(showReturnBorrowedDialog = false)
            }
        }
    }

    fun borrowGame(personName: String) {
        if (gameId == null || gameId == "new") return

        viewModelScope.launch {
            val now = java.time.Instant.now()
            repository.borrowGame(gameId, personName)
            _state.update {
                it.copy(
                    borrowedFromPersonName = personName,
                    borrowedAt = now,
                    showBorrowDialog = false
                )
            }
            existingGame = existingGame?.copy(
                borrowedFromPersonName = personName,
                borrowedAt = now
            )
        }
    }
}
