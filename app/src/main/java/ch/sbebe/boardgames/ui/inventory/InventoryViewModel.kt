package ch.sbebe.boardgames.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.domain.model.Game
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class SortOrder {
    ALPHABETICAL,
    RECENT,
    PLAYED,
    UNPLAYED
}

@HiltViewModel
class InventoryViewModel @Inject constructor(
    private val repository: GameRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.ALPHABETICAL)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val games: StateFlow<List<Game>> = _searchQuery
        .flatMapLatest { query ->
            if (query.isBlank()) {
                when (_sortOrder.value) {
                    SortOrder.ALPHABETICAL -> repository.getAllGames()
                    SortOrder.RECENT -> repository.getAllGamesByRecent()
                    SortOrder.PLAYED -> repository.getGamesByPlayedStatus(true)
                    SortOrder.UNPLAYED -> repository.getGamesByPlayedStatus(false)
                }
            } else {
                repository.searchGames(query)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onSortOrderChange(order: SortOrder) {
        _sortOrder.value = order
    }
}
