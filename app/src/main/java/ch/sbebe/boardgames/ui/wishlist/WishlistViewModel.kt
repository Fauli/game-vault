package ch.sbebe.boardgames.ui.wishlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.PlaySessionRepository
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.util.NetworkMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ch.sbebe.boardgames.navigation.LabeledSortOrder
import javax.inject.Inject

enum class WishlistSortOrder(override val label: String) : LabeledSortOrder {
    RECENTLY_ADDED("Recently Added"),
    ALPHABETICAL("A-Z"),
    BGG_RATING("BGG Rating"),
    MY_RATING("My Rating")
}

@HiltViewModel
class WishlistViewModel @Inject constructor(
    private val repository: GameRepository,
    private val playSessionRepository: PlaySessionRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    val isOffline: StateFlow<Boolean> = networkMonitor.isOnline
        .map { !it }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    // Play counts for badge display (gameId -> count)
    val playCounts: StateFlow<Map<String, Int>> = playSessionRepository.getAllGamePlayCounts()
        .map { counts -> counts.associate { it.gameId to it.playCount } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(WishlistSortOrder.RECENTLY_ADDED)
    val sortOrder: StateFlow<WishlistSortOrder> = _sortOrder.asStateFlow()

    private val allWishlistGames = repository.getWishlistGames()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val wishlistGames: StateFlow<List<Game>> = combine(
        allWishlistGames,
        _searchQuery,
        _sortOrder
    ) { games, query, sortOrder ->
        val filtered = if (query.isBlank()) {
            games
        } else {
            games.filter { game ->
                game.title.contains(query, ignoreCase = true) ||
                    game.normalizedTitle.contains(query.lowercase())
            }
        }

        when (sortOrder) {
            WishlistSortOrder.RECENTLY_ADDED -> filtered.sortedByDescending { it.createdAt }
            WishlistSortOrder.ALPHABETICAL -> filtered.sortedBy { it.title.lowercase() }
            WishlistSortOrder.BGG_RATING -> filtered.sortedWith(
                compareBy<Game> { it.bggRating == null }
                    .thenByDescending { it.bggRating }
                    .thenBy { it.title.lowercase() }
            )
            WishlistSortOrder.MY_RATING -> filtered.sortedWith(
                compareBy<Game> { it.myRating == null }
                    .thenByDescending { it.myRating }
                    .thenBy { it.title.lowercase() }
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onSortOrderChange(order: WishlistSortOrder) {
        _sortOrder.value = order
    }

    fun moveToInventory(gameId: String) {
        viewModelScope.launch {
            repository.moveToInventory(gameId)
        }
    }

    fun deleteGame(gameId: String) {
        viewModelScope.launch {
            repository.deleteGame(gameId)
        }
    }
}
