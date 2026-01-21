package ch.sbebe.boardgames.ui.seenelsewhere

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

enum class SeenElsewhereSortOrder(override val label: String) : LabeledSortOrder {
    RECENTLY_ADDED("Recently Added"),
    ALPHABETICAL("A-Z"),
    BGG_RATING("BGG Rating"),
    MY_RATING("My Rating")
}

enum class BorrowedFilter(val label: String) {
    ALL("All Games"),
    BORROWED("Borrowed"),
    NOT_BORROWED("Not Borrowed");

    fun matches(isBorrowed: Boolean): Boolean {
        return when (this) {
            ALL -> true
            BORROWED -> isBorrowed
            NOT_BORROWED -> !isBorrowed
        }
    }
}

@HiltViewModel
class SeenElsewhereViewModel @Inject constructor(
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

    private val _sortOrder = MutableStateFlow(SeenElsewhereSortOrder.RECENTLY_ADDED)
    val sortOrder: StateFlow<SeenElsewhereSortOrder> = _sortOrder.asStateFlow()

    private val _borrowedFilter = MutableStateFlow(BorrowedFilter.ALL)
    val borrowedFilter: StateFlow<BorrowedFilter> = _borrowedFilter.asStateFlow()

    private val allSeenElsewhereGames = repository.getSeenElsewhereGames()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val hasBorrowedGames: StateFlow<Boolean> = allSeenElsewhereGames
        .map { games -> games.any { it.isBorrowed } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val seenElsewhereGames: StateFlow<List<Game>> = combine(
        allSeenElsewhereGames,
        _searchQuery,
        _sortOrder,
        _borrowedFilter
    ) { games, query, sortOrder, borrowedFilter ->
        val filtered = games.filter { game ->
            val matchesQuery = query.isBlank() ||
                game.title.contains(query, ignoreCase = true) ||
                game.normalizedTitle.contains(query.lowercase())
            val matchesBorrowed = borrowedFilter.matches(game.isBorrowed)
            matchesQuery && matchesBorrowed
        }

        when (sortOrder) {
            SeenElsewhereSortOrder.RECENTLY_ADDED -> filtered.sortedByDescending { it.createdAt }
            SeenElsewhereSortOrder.ALPHABETICAL -> filtered.sortedBy { it.title.lowercase() }
            SeenElsewhereSortOrder.BGG_RATING -> filtered.sortedWith(
                compareBy<Game> { it.bggRating == null }
                    .thenByDescending { it.bggRating }
                    .thenBy { it.title.lowercase() }
            )
            SeenElsewhereSortOrder.MY_RATING -> filtered.sortedWith(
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

    fun onSortOrderChange(order: SeenElsewhereSortOrder) {
        _sortOrder.value = order
    }

    fun onBorrowedFilterChange(filter: BorrowedFilter) {
        _borrowedFilter.value = filter
    }

    fun moveToInventory(gameId: String) {
        viewModelScope.launch {
            repository.moveToInventory(gameId)
        }
    }

    fun moveToWishlist(gameId: String) {
        viewModelScope.launch {
            repository.moveToWishlist(gameId)
        }
    }

    fun deleteGame(gameId: String) {
        viewModelScope.launch {
            repository.deleteGame(gameId)
        }
    }
}
