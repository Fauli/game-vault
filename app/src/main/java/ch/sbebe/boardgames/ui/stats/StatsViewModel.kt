package ch.sbebe.boardgames.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.data.local.GamePlayCount
import ch.sbebe.boardgames.data.local.PlaySessionDao
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.domain.model.Game
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MostPlayedGame(
    val game: Game,
    val playCount: Int
)

data class ComplexityBreakdown(
    val light: Int = 0,
    val mediumLight: Int = 0,
    val medium: Int = 0,
    val heavy: Int = 0
)

data class StatsState(
    val isLoading: Boolean = true,
    val totalGames: Int = 0,
    val playedGames: Int = 0,
    val unplayedGames: Int = 0,
    val averageBggRating: Double? = null,
    val totalPlayingTimeMinutes: Int = 0,
    val recentlyAddedGames: List<Game> = emptyList(),
    val mostPlayedGames: List<MostPlayedGame> = emptyList(),
    val complexityBreakdown: ComplexityBreakdown = ComplexityBreakdown()
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val gameRepository: GameRepository,
    private val playSessionDao: PlaySessionDao
) : ViewModel() {

    private val _state = MutableStateFlow(StatsState())
    val state: StateFlow<StatsState> = _state.asStateFlow()

    init {
        loadStats()
    }

    private fun loadStats() {
        // Combine basic stats
        viewModelScope.launch {
            combine(
                gameRepository.getTotalGameCount(),
                gameRepository.getPlayedGameCount(),
                gameRepository.getUnplayedGameCount(),
                gameRepository.getAverageBggRating(),
                gameRepository.getTotalPlayingTime()
            ) { total, played, unplayed, avgRating, totalTime ->
                _state.value.copy(
                    totalGames = total,
                    playedGames = played,
                    unplayedGames = unplayed,
                    averageBggRating = avgRating,
                    totalPlayingTimeMinutes = totalTime ?: 0,
                    isLoading = false
                )
            }.collect { newState ->
                _state.value = newState
            }
        }

        // Load recently added games
        viewModelScope.launch {
            gameRepository.getRecentlyAddedGames(5).collect { games ->
                _state.value = _state.value.copy(recentlyAddedGames = games)
            }
        }

        // Load most played games
        viewModelScope.launch {
            playSessionDao.getMostPlayedGameIds(5).collect { playCountList ->
                val mostPlayed = playCountList.mapNotNull { playCount ->
                    val game = gameRepository.getGameById(playCount.gameId)
                    game?.let { MostPlayedGame(it, playCount.playCount) }
                }
                _state.value = _state.value.copy(mostPlayedGames = mostPlayed)
            }
        }

        // Load complexity breakdown
        viewModelScope.launch {
            gameRepository.getAllGames().collect { games ->
                val breakdown = ComplexityBreakdown(
                    light = games.count { it.weight != null && it.weight < 1.5 },
                    mediumLight = games.count { it.weight != null && it.weight >= 1.5 && it.weight < 2.5 },
                    medium = games.count { it.weight != null && it.weight >= 2.5 && it.weight < 3.5 },
                    heavy = games.count { it.weight != null && it.weight >= 3.5 }
                )
                _state.value = _state.value.copy(complexityBreakdown = breakdown)
            }
        }
    }
}
