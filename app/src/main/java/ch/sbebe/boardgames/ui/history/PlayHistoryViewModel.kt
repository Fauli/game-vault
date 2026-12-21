package ch.sbebe.boardgames.ui.history

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.data.repository.PlaySessionRepository
import ch.sbebe.boardgames.domain.model.PlaySession
import ch.sbebe.boardgames.domain.model.PlaySessionWithGameInfo
import ch.sbebe.boardgames.navigation.LabeledSortOrder
import ch.sbebe.boardgames.ui.detail.SessionImageData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PlayHistorySortOrder(override val label: String) : LabeledSortOrder {
    DATE_NEWEST("Newest First"),
    DATE_OLDEST("Oldest First"),
    GAME_NAME("Game Name A-Z")
}

data class PlayHistoryState(
    val isLoading: Boolean = true,
    val sessions: List<PlaySessionWithGameInfo> = emptyList(),
    val searchQuery: String = "",
    val sortOrder: PlayHistorySortOrder = PlayHistorySortOrder.DATE_NEWEST,
    val sessionToDelete: PlaySessionWithGameInfo? = null,
    val sessionToEdit: PlaySessionWithGameInfo? = null
)

@HiltViewModel
class PlayHistoryViewModel @Inject constructor(
    private val playSessionRepository: PlaySessionRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(PlayHistorySortOrder.DATE_NEWEST)
    val sortOrder: StateFlow<PlayHistorySortOrder> = _sortOrder.asStateFlow()

    private val _sessionToDelete = MutableStateFlow<PlaySessionWithGameInfo?>(null)
    val sessionToDelete: StateFlow<PlaySessionWithGameInfo?> = _sessionToDelete.asStateFlow()

    private val _sessionToEdit = MutableStateFlow<PlaySessionWithGameInfo?>(null)
    val sessionToEdit: StateFlow<PlaySessionWithGameInfo?> = _sessionToEdit.asStateFlow()

    private val _sessionToEditImages = MutableStateFlow<List<SessionImageData>>(emptyList())
    val sessionToEditImages: StateFlow<List<SessionImageData>> = _sessionToEditImages.asStateFlow()

    @OptIn(FlowPreview::class)
    private val debouncedSearchQuery = _searchQuery
        .debounce { if (it.isBlank()) 0L else 90L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    @OptIn(ExperimentalCoroutinesApi::class)
    val sessions: StateFlow<List<PlaySessionWithGameInfo>> = combine(
        playSessionRepository.getAllPlaySessionsWithGames(),
        debouncedSearchQuery,
        _sortOrder
    ) { allSessions, query, sortOrder ->
        // Filter by search query
        val filtered = if (query.isBlank()) {
            allSessions
        } else {
            allSessions.filter { session ->
                session.gameTitle.contains(query, ignoreCase = true)
            }
        }

        // Sort based on sort order
        when (sortOrder) {
            PlayHistorySortOrder.DATE_NEWEST -> filtered.sortedByDescending { it.playedAt }
            PlayHistorySortOrder.DATE_OLDEST -> filtered.sortedBy { it.playedAt }
            PlayHistorySortOrder.GAME_NAME -> filtered.sortedBy { it.gameTitle.lowercase() }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val isLoading: StateFlow<Boolean> = combine(
        playSessionRepository.getAllPlaySessionsWithGames(),
        _searchQuery
    ) { _, _ ->
        false
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onSortOrderChange(order: PlayHistorySortOrder) {
        _sortOrder.value = order
    }

    fun requestDeleteSession(session: PlaySessionWithGameInfo) {
        _sessionToDelete.value = session
    }

    fun cancelDeleteSession() {
        _sessionToDelete.value = null
    }

    fun confirmDeleteSession() {
        _sessionToDelete.value?.let { session ->
            viewModelScope.launch {
                playSessionRepository.deletePlaySession(session.id)
                _sessionToDelete.value = null
            }
        }
    }

    private val _photos = MutableStateFlow<List<String>>(emptyList())
    val photos = _photos.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    fun dismissPhotos() { _photos.value = emptyList() }
    fun clearMessage() { _message.value = null }

    fun showPhotos(sessionId: String) {
        viewModelScope.launch {
            _photos.value = playSessionRepository.getImagesForSessionOnce(sessionId).map { it.imageUri }
        }
    }

    fun startEditSession(session: PlaySessionWithGameInfo) {
        viewModelScope.launch {
            val images = playSessionRepository.getImagesForSessionOnce(session.id)
            _sessionToEditImages.value = images.map { SessionImageData(it.id, it.imageUri) }
            _sessionToEdit.value = session
        }
    }

    fun cancelEditSession() {
        _sessionToEdit.value = null
        _sessionToEditImages.value = emptyList()
    }

    fun updatePlaySession(
        sessionId: String?,
        playerCount: Int?,
        players: String,
        winner: String,
        notes: String,
        durationMinutes: Int?,
        newImageUris: List<Uri> = emptyList(),
        deletedImageIds: List<String> = emptyList()
    ) {
        val sessionInfo = _sessionToEdit.value ?: return
        if (sessionId == null) return

        viewModelScope.launch {
            val playerList = players.split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val updatedSession = PlaySession(
                id = sessionId,
                gameId = sessionInfo.gameId,
                playedAt = sessionInfo.playedAt,
                playerCount = playerCount,
                players = playerList,
                winner = winner.ifBlank { null },
                notes = notes.ifBlank { null },
                durationMinutes = durationMinutes,
                createdAt = sessionInfo.createdAt
            )
            playSessionRepository.updatePlaySession(updatedSession)

            // Handle image changes
            deletedImageIds.forEach { imageId ->
                playSessionRepository.deleteSessionImage(imageId)
            }
            if (newImageUris.isNotEmpty()) {
                val saved = playSessionRepository.addImagesToSession(sessionId, newImageUris)
                if (saved.size < newImageUris.size) {
                    _message.value = "Play saved with ${saved.size} of ${newImageUris.size} new photos."
                }
            }

            _sessionToEdit.value = null
            _sessionToEditImages.value = emptyList()
        }
    }
}
