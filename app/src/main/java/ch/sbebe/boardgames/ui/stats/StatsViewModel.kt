package ch.sbebe.boardgames.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.data.local.PlaySessionDao
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.PlaySessionRepository
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.ui.components.LineChartPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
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

data class DurationBreakdown(
    val quick: Int = 0,      // < 30 min
    val medium: Int = 0,     // 30-60 min
    val long: Int = 0,       // 60-120 min
    val epic: Int = 0        // > 120 min
)

data class PlayerCountCoverage(
    val one: Int = 0,
    val two: Int = 0,
    val three: Int = 0,
    val four: Int = 0,
    val five: Int = 0,
    val sixPlus: Int = 0
)

data class RatingDistribution(
    val oneStar: Int = 0,
    val twoStar: Int = 0,
    val threeStar: Int = 0,
    val fourStar: Int = 0,
    val fiveStar: Int = 0
)

data class StatsState(
    val isLoading: Boolean = true,

    // Section 1: Collection Overview
    val totalGames: Int = 0,
    val wishlistCount: Int = 0,
    val playedElsewhereCount: Int = 0,
    val baseGameCount: Int = 0,
    val expansionCount: Int = 0,
    val collectionGrowthPoints: List<LineChartPoint> = emptyList(),

    // Section 2: Rating Analytics
    val averageBggRating: Double? = null,
    val averageMyRating: Double? = null,
    val ratingDistribution: RatingDistribution = RatingDistribution(),
    val hiddenGems: List<Game> = emptyList(),
    val overratedGames: List<Game> = emptyList(),

    // Section 3: Player Count Analytics
    val playerCountCoverage: PlayerCountCoverage = PlayerCountCoverage(),
    val soloPlayableCount: Int = 0,
    val partyGameCount: Int = 0,

    // Section 4: Duration Analytics
    val durationBreakdown: DurationBreakdown = DurationBreakdown(),
    val averagePlayingTime: Double? = null,
    val totalShelfTime: Int = 0,  // Total time to play everything once

    // Section 5: Play Activity
    val totalPlaySessions: Int = 0,
    val playsThisMonth: Int = 0,
    val averagePlayersPerGame: Double? = null,
    val playTrendPoints: List<LineChartPoint> = emptyList(),
    val mostPlayedGames: List<MostPlayedGame> = emptyList(),

    // Section 6: Shelf of Shame
    val playedGames: Int = 0,
    val unplayedGames: Int = 0,
    val unplayedPercentage: Float = 0f,
    val oldestUnplayedGames: List<Game> = emptyList(),
    val dustyGames: List<Game> = emptyList(),

    // Section 7: Categories & Mechanics
    val topCategories: List<Pair<String, Int>> = emptyList(),
    val topMechanics: List<Pair<String, Int>> = emptyList(),

    // Existing
    val recentlyAddedGames: List<Game> = emptyList(),
    val complexityBreakdown: ComplexityBreakdown = ComplexityBreakdown(),
    val totalPlayingTimeMinutes: Int = 0
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val gameRepository: GameRepository,
    private val playSessionRepository: PlaySessionRepository,
    private val playSessionDao: PlaySessionDao
) : ViewModel() {

    private val _state = MutableStateFlow(StatsState())
    val state: StateFlow<StatsState> = _state.asStateFlow()

    init {
        loadStats()
    }

    private fun loadStats() {
        loadBasicStats()
        loadCollectionOverview()
        loadRatingAnalytics()
        loadPlayerCountAnalytics()
        loadDurationAnalytics()
        loadPlayActivity()
        loadShelfOfShame()
        loadCategoriesAndMechanics()
        loadRecentlyAdded()
        loadMostPlayed()
        loadComplexityBreakdown()
        loadCollectionGrowth()
        loadPlayTrend()
    }

    private fun loadBasicStats() {
        viewModelScope.launch {
            combine(
                gameRepository.getTotalGameCount(),
                gameRepository.getCountForPlayedGames(),
                gameRepository.getCountForUnplayedGames(),
                gameRepository.getAverageBggRating(),
                gameRepository.getTotalPlayingTime()
            ) { total, played, unplayed, avgRating, totalTime ->
                val unplayedPct = if (total > 0) (unplayed.toFloat() / total.toFloat()) * 100f else 0f
                _state.value.copy(
                    totalGames = total,
                    playedGames = played,
                    unplayedGames = unplayed,
                    unplayedPercentage = unplayedPct,
                    averageBggRating = avgRating,
                    totalPlayingTimeMinutes = totalTime ?: 0,
                    totalShelfTime = totalTime ?: 0,
                    isLoading = false
                )
            }.collect { newState ->
                _state.value = newState
            }
        }
    }

    private fun loadCollectionOverview() {
        viewModelScope.launch {
            combine(
                gameRepository.getWishlistCount(),
                gameRepository.getPlayedElsewhereCount(),
                gameRepository.getBaseGameCount(),
                gameRepository.getExpansionCount()
            ) { wishlist, playedElsewhere, baseGames, expansions ->
                _state.value.copy(
                    wishlistCount = wishlist,
                    playedElsewhereCount = playedElsewhere,
                    baseGameCount = baseGames,
                    expansionCount = expansions
                )
            }.collect { newState ->
                _state.value = newState
            }
        }
    }

    private fun loadRatingAnalytics() {
        viewModelScope.launch {
            gameRepository.getAverageMyRating().collect { avgMyRating ->
                _state.value = _state.value.copy(averageMyRating = avgMyRating)
            }
        }

        viewModelScope.launch {
            combine(
                gameRepository.getCountByMyRating(1),
                gameRepository.getCountByMyRating(2),
                gameRepository.getCountByMyRating(3),
                gameRepository.getCountByMyRating(4),
                gameRepository.getCountByMyRating(5)
            ) { one, two, three, four, five ->
                RatingDistribution(
                    oneStar = one,
                    twoStar = two,
                    threeStar = three,
                    fourStar = four,
                    fiveStar = five
                )
            }.collect { ratingDist ->
                _state.value = _state.value.copy(ratingDistribution = ratingDist)
            }
        }

        viewModelScope.launch {
            gameRepository.getHiddenGems(5).collect { gems ->
                _state.value = _state.value.copy(hiddenGems = gems)
            }
        }

        viewModelScope.launch {
            gameRepository.getOverratedGames(5).collect { overrated ->
                _state.value = _state.value.copy(overratedGames = overrated)
            }
        }
    }

    private fun loadPlayerCountAnalytics() {
        viewModelScope.launch {
            combine(
                gameRepository.getCountForPlayerCount(1),
                gameRepository.getCountForPlayerCount(2),
                gameRepository.getCountForPlayerCount(3),
                gameRepository.getCountForPlayerCount(4),
                gameRepository.getCountForPlayerCount(5)
            ) { one, two, three, four, five ->
                PlayerCountCoverage(
                    one = one,
                    two = two,
                    three = three,
                    four = four,
                    five = five,
                    sixPlus = 0 // Will be updated separately
                )
            }.collect { coverage ->
                _state.value = _state.value.copy(
                    playerCountCoverage = coverage.copy(sixPlus = _state.value.partyGameCount)
                )
            }
        }

        viewModelScope.launch {
            gameRepository.getPartyGameCount().collect { count ->
                _state.value = _state.value.copy(
                    partyGameCount = count,
                    playerCountCoverage = _state.value.playerCountCoverage.copy(sixPlus = count)
                )
            }
        }

        viewModelScope.launch {
            gameRepository.getSoloPlayableCount().collect { count ->
                _state.value = _state.value.copy(soloPlayableCount = count)
            }
        }
    }

    private fun loadDurationAnalytics() {
        viewModelScope.launch {
            combine(
                gameRepository.getCountForQuickGames(),
                gameRepository.getCountForMediumGames(),
                gameRepository.getCountForLongGames(),
                gameRepository.getCountForEpicGames(),
                gameRepository.getAveragePlayingTime()
            ) { quick, medium, long, epic, avgTime ->
                _state.value.copy(
                    durationBreakdown = DurationBreakdown(
                        quick = quick,
                        medium = medium,
                        long = long,
                        epic = epic
                    ),
                    averagePlayingTime = avgTime
                )
            }.collect { newState ->
                _state.value = newState
            }
        }
    }

    private fun loadPlayActivity() {
        viewModelScope.launch {
            val startOfMonth = LocalDate.now().withDayOfMonth(1)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()

            combine(
                playSessionRepository.getTotalPlaySessionCount(),
                playSessionRepository.getPlaySessionCountSince(startOfMonth),
                playSessionRepository.getAveragePlayerCount()
            ) { total, thisMonth, avgPlayers ->
                _state.value.copy(
                    totalPlaySessions = total,
                    playsThisMonth = thisMonth,
                    averagePlayersPerGame = avgPlayers
                )
            }.collect { newState ->
                _state.value = newState
            }
        }
    }

    private fun loadShelfOfShame() {
        viewModelScope.launch {
            gameRepository.getOldestUnplayedGames(5).collect { games ->
                _state.value = _state.value.copy(oldestUnplayedGames = games)
            }
        }

        viewModelScope.launch {
            // Dusty = played games not touched in 6+ months
            val sixMonthsAgo = Instant.now().minus(180, ChronoUnit.DAYS).toEpochMilli()
            gameRepository.getDustyGames(sixMonthsAgo, 5).collect { games ->
                _state.value = _state.value.copy(dustyGames = games)
            }
        }
    }

    private fun loadCategoriesAndMechanics() {
        viewModelScope.launch {
            gameRepository.getAllCategoriesAndMechanicsStats().collect { (categories, mechanics) ->
                val topCats = categories.entries
                    .sortedByDescending { it.value }
                    .take(5)
                    .map { it.key to it.value }

                val topMechs = mechanics.entries
                    .sortedByDescending { it.value }
                    .take(5)
                    .map { it.key to it.value }

                _state.value = _state.value.copy(
                    topCategories = topCats,
                    topMechanics = topMechs
                )
            }
        }
    }

    private fun loadRecentlyAdded() {
        viewModelScope.launch {
            gameRepository.getRecentlyAddedGames(5).collect { games ->
                _state.value = _state.value.copy(recentlyAddedGames = games)
            }
        }
    }

    private fun loadMostPlayed() {
        viewModelScope.launch {
            playSessionDao.getMostPlayedGameIds(5).collect { playCountList ->
                val mostPlayed = playCountList.mapNotNull { playCount ->
                    val game = gameRepository.getGameById(playCount.gameId)
                    game?.let { MostPlayedGame(it, playCount.playCount) }
                }
                _state.value = _state.value.copy(mostPlayedGames = mostPlayed)
            }
        }
    }

    private fun loadComplexityBreakdown() {
        viewModelScope.launch {
            combine(
                gameRepository.getCountForLightGames(),
                gameRepository.getCountForMediumLightGames(),
                gameRepository.getCountForMediumWeightGames(),
                gameRepository.getCountForHeavyGames()
            ) { light, mediumLight, medium, heavy ->
                _state.value.copy(
                    complexityBreakdown = ComplexityBreakdown(
                        light = light,
                        mediumLight = mediumLight,
                        medium = medium,
                        heavy = heavy
                    )
                )
            }.collect { newState ->
                _state.value = newState
            }
        }
    }

    private fun loadCollectionGrowth() {
        viewModelScope.launch {
            gameRepository.getAllGameCreationDates().collect { dates ->
                val points = calculateMonthlyGrowth(dates)
                _state.value = _state.value.copy(collectionGrowthPoints = points)
            }
        }
    }

    private fun loadPlayTrend() {
        viewModelScope.launch {
            playSessionRepository.getAllPlaySessionDates().collect { dates ->
                val points = calculateMonthlyPlayCounts(dates)
                _state.value = _state.value.copy(playTrendPoints = points)
            }
        }
    }

    private fun calculateMonthlyGrowth(dates: List<Long>): List<LineChartPoint> {
        if (dates.isEmpty()) return emptyList()

        val now = LocalDate.now()
        val monthFormatter = DateTimeFormatter.ofPattern("MMM")
        val points = mutableListOf<LineChartPoint>()

        // Get counts for last 12 months
        for (i in 11 downTo 0) {
            val month = now.minusMonths(i.toLong())
            val monthStart = month.withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val monthEnd = month.plusMonths(1).withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

            val count = dates.count { it >= monthStart && it < monthEnd }
            points.add(LineChartPoint(
                x = (11 - i).toFloat(),
                y = count.toFloat(),
                label = month.format(monthFormatter)
            ))
        }

        return points
    }

    private fun calculateMonthlyPlayCounts(dates: List<Long>): List<LineChartPoint> {
        if (dates.isEmpty()) return emptyList()

        val now = LocalDate.now()
        val monthFormatter = DateTimeFormatter.ofPattern("MMM")
        val points = mutableListOf<LineChartPoint>()

        // Get counts for last 12 months
        for (i in 11 downTo 0) {
            val month = now.minusMonths(i.toLong())
            val monthStart = month.withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val monthEnd = month.plusMonths(1).withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

            val count = dates.count { it >= monthStart && it < monthEnd }
            points.add(LineChartPoint(
                x = (11 - i).toFloat(),
                y = count.toFloat(),
                label = month.format(monthFormatter)
            ))
        }

        return points
    }
}
