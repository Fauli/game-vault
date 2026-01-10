package ch.sbebe.boardgames.ui.playedelsewhere

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.domain.model.Game
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayedElsewhereViewModel @Inject constructor(
    private val repository: GameRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val allPlayedElsewhereGames = repository.getPlayedElsewhereGames()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val playedElsewhereGames: StateFlow<List<Game>> = combine(
        allPlayedElsewhereGames,
        _searchQuery
    ) { games, query ->
        if (query.isBlank()) {
            games
        } else {
            games.filter { game ->
                game.title.contains(query, ignoreCase = true) ||
                    game.normalizedTitle.contains(query.lowercase())
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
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
