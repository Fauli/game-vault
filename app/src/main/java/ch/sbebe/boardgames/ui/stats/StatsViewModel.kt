package ch.sbebe.boardgames.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.data.local.PlaySessionDao
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.PlaySessionRepository
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.ui.components.LineChartPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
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
    val counts: Map<Int, Int> = emptyMap() // Rating (1-10) to count
)

// Advanced stats data classes (Data Nerd Mode 🤓)
data class CollectionAgeStats(
    val averageAge: Double? = null,
    val oldestGame: Game? = null,
    val newestGame: Game? = null,
    val vintageCount: Int = 0,      // Pre-2000
    val modernClassicsCount: Int = 0, // 2000-2014
    val recentCount: Int = 0,       // 2015+
    val decadeDistribution: Map<String, Int> = emptyMap()
)

data class SweetSpotAnalysis(
    val preferredWeight: Double? = null,
    val preferredDuration: Double? = null,
    val preferredPlayerCount: Int? = null,
    val ratingWeightCorrelation: Double? = null
)

data class PlayStreaks(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val longestDrySpell: Int = 0
)

data class TemporalPatterns(
    val playsByDayOfWeek: Map<String, Int> = emptyMap(),
    val favoriteDay: String? = null,
    val mostPlaysInDay: Int = 0,
    val mostPlaysDate: String? = null
)

data class ExpansionUtilization(
    val expansionsOwned: Int = 0,
    val expansionsPlayed: Int = 0,
    val unplayedExpansions: List<Game> = emptyList(),
    val orphanExpansions: List<Game> = emptyList()
)

data class QuirkyStats(
    val longestNamedGame: Game? = null,
    val shortestNamedGame: Game? = null,
    val mostContrarianPositive: Game? = null,    // You rated much higher than BGG
    val mostContrarianNegative: Game? = null,    // You rated much lower than BGG
    val longestInCollection: Game? = null,
    val fastestToTable: Game? = null,
    val totalMinutesToPlayAll: Int = 0
)

data class WishlistAnalysis(
    val avgBggRating: Double? = null,
    val avgWeight: Double? = null,
    val collectionAvgWeight: Double? = null  // For comparison
)

data class CollectionHealthMetrics(
    val healthScore: Int = 0,                // 0-100
    val playedPercentage: Float = 0f,
    val completeDataPercentage: Float = 0f,
    val avgRatingPlayed: Double? = null,
    val avgRatingUnplayed: Double? = null,
    val avgWeightPlayed: Double? = null,
    val avgWeightUnplayed: Double? = null
)

data class PlayEfficiency(
    val uniqueGamesPlayed: Int = 0,
    val oneAndDoneCount: Int = 0,
    val repeatPlayCount: Int = 0,
    val repeatPlayRatio: Float = 0f,
    val totalPlayTimeLogged: Int = 0,      // minutes
    val avgSessionDuration: Double? = null
)

// New advanced stats data classes
data class HIndexStats(
    val hIndex: Int = 0,
    val gamesAtHIndex: Int = 0,        // Number of games with >= hIndex plays
    val playsNeededForNext: Int = 0    // Plays needed to increase h-index
)

data class DiversityScore(
    val uniqueCategories: Int = 0,
    val uniqueMechanics: Int = 0,
    val topCategories: List<Pair<String, Int>> = emptyList(),
    val topMechanics: List<Pair<String, Int>> = emptyList(),
    val missingCommonCategories: List<String> = emptyList(),
    val diversityScore: Int = 0        // 0-100 based on variety
)

data class PlayerAnalytics(
    val topPlayers: List<Pair<String, Int>> = emptyList(),  // Player name to play count
    val uniquePlayerCount: Int = 0,
    val mostFrequentGroup: List<String> = emptyList()       // Most common player combo
)

data class SeasonalTrends(
    val seasonalPlays: Map<String, Int> = emptyMap(),  // Season name to play count
    val bestSeason: String? = null,
    val worstSeason: String? = null
)

data class AchievementBadge(
    val id: String,
    val name: String,
    val description: String,
    val icon: String,          // Emoji icon
    val isUnlocked: Boolean,
    val progress: Float = 0f,  // 0.0 to 1.0
    val tier: BadgeTier = BadgeTier.BRONZE
)

enum class BadgeTier { BRONZE, SILVER, GOLD, PLATINUM }

data class AchievementStats(
    val badges: List<AchievementBadge> = emptyList(),
    val unlockedCount: Int = 0,
    val totalCount: Int = 0
)

data class StatsState(
    val isLoading: Boolean = true,

    // Section 1: Collection Overview
    val totalGames: Int = 0,
    val wishlistCount: Int = 0,
    val seenElsewhereCount: Int = 0,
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
    val totalPlayingTimeMinutes: Int = 0,

    // ============================================
    // ADVANCED STATS (Data Nerd Mode 🤓)
    // ============================================
    val collectionAgeStats: CollectionAgeStats = CollectionAgeStats(),
    val sweetSpotAnalysis: SweetSpotAnalysis = SweetSpotAnalysis(),
    val playStreaks: PlayStreaks = PlayStreaks(),
    val temporalPatterns: TemporalPatterns = TemporalPatterns(),
    val expansionUtilization: ExpansionUtilization = ExpansionUtilization(),
    val quirkyStats: QuirkyStats = QuirkyStats(),
    val wishlistAnalysis: WishlistAnalysis = WishlistAnalysis(),
    val collectionHealth: CollectionHealthMetrics = CollectionHealthMetrics(),
    val playEfficiency: PlayEfficiency = PlayEfficiency(),
    val gamesBestAt2: List<Game> = emptyList(),
    val gamesBestAt3: List<Game> = emptyList(),
    val gamesBestAt4: List<Game> = emptyList(),
    val flexibleGames: List<Game> = emptyList(),

    // New advanced stats
    val hIndexStats: HIndexStats = HIndexStats(),
    val diversityScore: DiversityScore = DiversityScore(),
    val playerAnalytics: PlayerAnalytics = PlayerAnalytics(),
    val seasonalTrends: SeasonalTrends = SeasonalTrends(),
    val achievements: AchievementStats = AchievementStats()
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val gameRepository: GameRepository,
    private val playSessionRepository: PlaySessionRepository,
    private val playSessionDao: PlaySessionDao
) : ViewModel() {

    private val _state = MutableStateFlow(StatsState())
    // Several panels and achievements use the same relatively large query results.
    private val whileObserved = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)
    private val categoryStats = gameRepository.getAllCategoriesAndMechanicsStats()
        .shareIn(viewModelScope, whileObserved, replay = 1)
    private val gamePlayCountsFlow = playSessionRepository.getAllGamePlayCounts()
        .shareIn(viewModelScope, whileObserved, replay = 1)
    private val playerNamesFlow = playSessionRepository.getAllPlayerNames()
        .shareIn(viewModelScope, whileObserved, replay = 1)

    // Keep the last result for navigation, but stop the Room observers when the
    // tab is no longer in use. All panel jobs are children of this collection.
    val state: StateFlow<StatsState> = flow<StatsState> {
        coroutineScope {
            loadStats()
            emitAll(_state)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), _state.value)

    private fun CoroutineScope.loadStats() {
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
        // Advanced stats (Data Nerd Mode 🤓)
        loadCollectionAgeStats()
        loadSweetSpotAnalysis()
        loadPlayStreaks()
        loadTemporalPatterns()
        loadExpansionUtilization()
        loadQuirkyStats()
        loadWishlistAnalysis()
        loadCollectionHealth()
        loadPlayEfficiency()
        loadBestPlayerCountGames()
        // New advanced stats
        loadHIndex()
        loadDiversityScore()
        loadPlayerAnalytics()
        loadSeasonalTrends()
        loadAchievements()
    }

    private fun CoroutineScope.loadBasicStats() {
        launch {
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

    private fun CoroutineScope.loadCollectionOverview() {
        launch {
            combine(
                gameRepository.getWishlistCount(),
                gameRepository.getSeenElsewhereCount(),
                gameRepository.getBaseGameCount(),
                gameRepository.getExpansionCount()
            ) { wishlist, seenElsewhere, baseGames, expansions ->
                _state.value.copy(
                    wishlistCount = wishlist,
                    seenElsewhereCount = seenElsewhere,
                    baseGameCount = baseGames,
                    expansionCount = expansions
                )
            }.collect { newState ->
                _state.value = newState
            }
        }
    }

    private fun CoroutineScope.loadRatingAnalytics() {
        launch {
            gameRepository.getAverageMyRating().collect { avgMyRating ->
                _state.value = _state.value.copy(averageMyRating = avgMyRating)
            }
        }

        launch {
            gameRepository.getRatingDistribution().collect { ratingCounts ->
                val countsMap = ratingCounts.associate { it.myRating to it.count }
                _state.value = _state.value.copy(
                    ratingDistribution = RatingDistribution(counts = countsMap)
                )
            }
        }

        launch {
            gameRepository.getHiddenGems(5).collect { gems ->
                _state.value = _state.value.copy(hiddenGems = gems)
            }
        }

        launch {
            gameRepository.getOverratedGames(5).collect { overrated ->
                _state.value = _state.value.copy(overratedGames = overrated)
            }
        }
    }

    private fun CoroutineScope.loadPlayerCountAnalytics() {
        launch {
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

        launch {
            gameRepository.getPartyGameCount().collect { count ->
                _state.value = _state.value.copy(
                    partyGameCount = count,
                    playerCountCoverage = _state.value.playerCountCoverage.copy(sixPlus = count)
                )
            }
        }

        launch {
            gameRepository.getSoloPlayableCount().collect { count ->
                _state.value = _state.value.copy(soloPlayableCount = count)
            }
        }
    }

    private fun CoroutineScope.loadDurationAnalytics() {
        launch {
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

    private fun CoroutineScope.loadPlayActivity() {
        launch {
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

    private fun CoroutineScope.loadShelfOfShame() {
        launch {
            gameRepository.getOldestUnplayedGames(5).collect { games ->
                _state.value = _state.value.copy(oldestUnplayedGames = games)
            }
        }

        launch {
            // Dusty = played games not touched in 6+ months
            val sixMonthsAgo = Instant.now().minus(180, ChronoUnit.DAYS).toEpochMilli()
            gameRepository.getDustyGames(sixMonthsAgo, 5).collect { games ->
                _state.value = _state.value.copy(dustyGames = games)
            }
        }
    }

    private fun CoroutineScope.loadCategoriesAndMechanics() {
        launch {
            categoryStats.collect { (categories, mechanics) ->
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

    private fun CoroutineScope.loadRecentlyAdded() {
        launch {
            gameRepository.getRecentlyAddedGames(5).collect { games ->
                _state.value = _state.value.copy(recentlyAddedGames = games)
            }
        }
    }

    private fun CoroutineScope.loadMostPlayed() {
        launch {
            playSessionDao.getMostPlayedGameIds(5).collect { playCountList ->
                val mostPlayed = playCountList.mapNotNull { playCount ->
                    val game = gameRepository.getGameById(playCount.gameId)
                    game?.let { MostPlayedGame(it, playCount.playCount) }
                }
                _state.value = _state.value.copy(mostPlayedGames = mostPlayed)
            }
        }
    }

    private fun CoroutineScope.loadComplexityBreakdown() {
        launch {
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

    private fun CoroutineScope.loadCollectionGrowth() {
        launch {
            gameRepository.getAllGameCreationDates().collect { dates ->
                val points = calculateMonthlyGrowth(dates)
                _state.value = _state.value.copy(collectionGrowthPoints = points)
            }
        }
    }

    private fun CoroutineScope.loadPlayTrend() {
        launch {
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

    // ============================================
    // ADVANCED STATS LOADING (Data Nerd Mode 🤓)
    // ============================================

    private fun CoroutineScope.loadCollectionAgeStats() {
        launch {
            gameRepository.getAverageGameAge().collect { avgAge ->
                _state.value = _state.value.copy(
                    collectionAgeStats = _state.value.collectionAgeStats.copy(averageAge = avgAge)
                )
            }
        }
        launch {
            gameRepository.getOldestPublishedGame().collect { oldest ->
                _state.value = _state.value.copy(
                    collectionAgeStats = _state.value.collectionAgeStats.copy(oldestGame = oldest)
                )
            }
        }
        launch {
            gameRepository.getNewestPublishedGame().collect { newest ->
                _state.value = _state.value.copy(
                    collectionAgeStats = _state.value.collectionAgeStats.copy(newestGame = newest)
                )
            }
        }
        launch {
            combine(
                gameRepository.getVintageGameCount(),
                gameRepository.getModernClassicsCount(),
                gameRepository.getRecentGameCount()
            ) { vintage, modern, recent ->
                Triple(vintage, modern, recent)
            }.collect { (vintage, modern, recent) ->
                _state.value = _state.value.copy(
                    collectionAgeStats = _state.value.collectionAgeStats.copy(
                        vintageCount = vintage,
                        modernClassicsCount = modern,
                        recentCount = recent
                    )
                )
            }
        }
        launch {
            gameRepository.getDecadeDistribution().collect { decades ->
                val distribution = decades.associate { it.decade to it.count }
                _state.value = _state.value.copy(
                    collectionAgeStats = _state.value.collectionAgeStats.copy(
                        decadeDistribution = distribution
                    )
                )
            }
        }
    }

    private fun CoroutineScope.loadSweetSpotAnalysis() {
        launch {
            combine(
                gameRepository.getAverageWeightOfFavorites(),
                gameRepository.getAverageDurationOfFavorites(),
                gameRepository.getFavoritePlayerCount()
            ) { weight, duration, playerCount ->
                SweetSpotAnalysis(
                    preferredWeight = weight,
                    preferredDuration = duration,
                    preferredPlayerCount = playerCount?.bestPlayerCount
                )
            }.collect { sweetSpot ->
                _state.value = _state.value.copy(sweetSpotAnalysis = sweetSpot)
            }
        }

        // Calculate correlation separately
        launch {
            gameRepository.getRatingWeightPairs().collect { pairs ->
                val correlation = gameRepository.calculateCorrelation(
                    pairs.map { it.myRating.toDouble() to it.weight }
                )
                _state.value = _state.value.copy(
                    sweetSpotAnalysis = _state.value.sweetSpotAnalysis.copy(
                        ratingWeightCorrelation = correlation
                    )
                )
            }
        }
    }

    private fun CoroutineScope.loadPlayStreaks() {
        launch {
            playSessionRepository.getDistinctPlayDates().collect { dates ->
                val streakStats = playSessionRepository.calculatePlayStreaks(dates)
                _state.value = _state.value.copy(
                    playStreaks = PlayStreaks(
                        currentStreak = streakStats.currentStreak,
                        longestStreak = streakStats.longestStreak,
                        longestDrySpell = streakStats.longestDrySpell
                    )
                )
            }
        }
    }

    private fun CoroutineScope.loadTemporalPatterns() {
        launch {
            playSessionRepository.getPlaysByDayOfWeek().collect { dayOfWeekCounts ->
                val dayNames = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                // Build a map with all 7 days, defaulting to 0 plays
                val countsFromDb = dayOfWeekCounts.associate { count ->
                    val dayIndex = count.dayOfWeek.toIntOrNull() ?: 0
                    dayIndex to count.count
                }
                // Ensure all days are present in order
                val distribution = dayNames.mapIndexed { index, dayName ->
                    dayName to (countsFromDb[index] ?: 0)
                }.toMap()
                val favoriteDay = distribution.filter { it.value > 0 }.maxByOrNull { it.value }?.key
                _state.value = _state.value.copy(
                    temporalPatterns = _state.value.temporalPatterns.copy(
                        playsByDayOfWeek = distribution,
                        favoriteDay = favoriteDay
                    )
                )
            }
        }

        launch {
            playSessionRepository.getMostPlaysInSingleDay().collect { mostPlays ->
                mostPlays?.let {
                    _state.value = _state.value.copy(
                        temporalPatterns = _state.value.temporalPatterns.copy(
                            mostPlaysInDay = it.count,
                            mostPlaysDate = it.playDate
                        )
                    )
                }
            }
        }
    }

    private fun CoroutineScope.loadExpansionUtilization() {
        launch {
            combine(
                gameRepository.getExpansionCount(),
                gameRepository.getPlayedExpansionCount(),
                gameRepository.getUnplayedExpansions(),
                gameRepository.getOrphanExpansions()
            ) { owned, played, unplayed, orphans ->
                ExpansionUtilization(
                    expansionsOwned = owned,
                    expansionsPlayed = played,
                    unplayedExpansions = unplayed,
                    orphanExpansions = orphans
                )
            }.collect { expansion ->
                _state.value = _state.value.copy(expansionUtilization = expansion)
            }
        }
    }

    private fun CoroutineScope.loadQuirkyStats() {
        launch {
            gameRepository.getLongestNamedGame().collect { game ->
                _state.value = _state.value.copy(
                    quirkyStats = _state.value.quirkyStats.copy(longestNamedGame = game)
                )
            }
        }
        launch {
            gameRepository.getShortestNamedGame().collect { game ->
                _state.value = _state.value.copy(
                    quirkyStats = _state.value.quirkyStats.copy(shortestNamedGame = game)
                )
            }
        }
        launch {
            gameRepository.getMostContrarianPositive().collect { game ->
                _state.value = _state.value.copy(
                    quirkyStats = _state.value.quirkyStats.copy(mostContrarianPositive = game)
                )
            }
        }
        launch {
            gameRepository.getMostContrarianNegative().collect { game ->
                _state.value = _state.value.copy(
                    quirkyStats = _state.value.quirkyStats.copy(mostContrarianNegative = game)
                )
            }
        }
        launch {
            gameRepository.getLongestInCollection().collect { game ->
                _state.value = _state.value.copy(
                    quirkyStats = _state.value.quirkyStats.copy(longestInCollection = game)
                )
            }
        }
        launch {
            gameRepository.getFastestToTable().collect { game ->
                _state.value = _state.value.copy(
                    quirkyStats = _state.value.quirkyStats.copy(fastestToTable = game)
                )
            }
        }
    }

    private fun CoroutineScope.loadWishlistAnalysis() {
        launch {
            combine(
                gameRepository.getWishlistAverageBggRating(),
                gameRepository.getWishlistAverageWeight(),
                gameRepository.getAverageBggRating()
            ) { wishlistRating, wishlistWeight, collectionRating ->
                WishlistAnalysis(
                    avgBggRating = wishlistRating,
                    avgWeight = wishlistWeight,
                    collectionAvgWeight = null // Will be computed
                )
            }.collect { wishlist ->
                _state.value = _state.value.copy(wishlistAnalysis = wishlist)
            }
        }
    }

    private fun CoroutineScope.loadCollectionHealth() {
        launch {
            combine(
                gameRepository.getTotalGameCount(),
                gameRepository.getCompleteDataCount()
            ) { total, complete ->
                val playedPct = _state.value.unplayedPercentage.let { 100f - it }
                val dataPct = if (total > 0) (complete.toFloat() / total) * 100f else 0f
                val healthScore = (playedPct * 0.4f + dataPct * 0.6f).toInt().coerceIn(0, 100)

                _state.value.collectionHealth.copy(
                    healthScore = healthScore,
                    playedPercentage = playedPct,
                    completeDataPercentage = dataPct
                )
            }.collect { health ->
                _state.value = _state.value.copy(collectionHealth = health)
            }
        }
        launch {
            combine(
                gameRepository.getAverageRatingOfPlayed(),
                gameRepository.getAverageRatingOfUnplayed()
            ) { ratingPlayed, ratingUnplayed ->
                Pair(ratingPlayed, ratingUnplayed)
            }.collect { (ratingPlayed, ratingUnplayed) ->
                _state.value = _state.value.copy(
                    collectionHealth = _state.value.collectionHealth.copy(
                        avgRatingPlayed = ratingPlayed,
                        avgRatingUnplayed = ratingUnplayed
                    )
                )
            }
        }
        launch {
            combine(
                gameRepository.getAverageWeightOfPlayed(),
                gameRepository.getAverageWeightOfUnplayed()
            ) { weightPlayed, weightUnplayed ->
                Pair(weightPlayed, weightUnplayed)
            }.collect { (weightPlayed, weightUnplayed) ->
                _state.value = _state.value.copy(
                    collectionHealth = _state.value.collectionHealth.copy(
                        avgWeightPlayed = weightPlayed,
                        avgWeightUnplayed = weightUnplayed
                    )
                )
            }
        }
    }

    private fun CoroutineScope.loadPlayEfficiency() {
        launch {
            combine(
                playSessionRepository.getUniqueGamesPlayedCount(),
                playSessionRepository.getOneAndDoneGameIds(),
                playSessionRepository.getRepeatPlayGameIds(),
                playSessionRepository.getTotalPlayTimeLogged(),
                playSessionRepository.getAverageSessionDuration()
            ) { unique, oneAndDone, repeatPlay, totalTime, avgDuration ->
                val repeatRatio = if (unique > 0) {
                    repeatPlay.size.toFloat() / unique
                } else 0f

                PlayEfficiency(
                    uniqueGamesPlayed = unique,
                    oneAndDoneCount = oneAndDone.size,
                    repeatPlayCount = repeatPlay.size,
                    repeatPlayRatio = repeatRatio,
                    totalPlayTimeLogged = totalTime ?: 0,
                    avgSessionDuration = avgDuration
                )
            }.collect { efficiency ->
                _state.value = _state.value.copy(playEfficiency = efficiency)
            }
        }
    }

    private fun CoroutineScope.loadBestPlayerCountGames() {
        launch {
            gameRepository.getGamesBestAt(2, 3).collect { games ->
                _state.value = _state.value.copy(gamesBestAt2 = games)
            }
        }
        launch {
            gameRepository.getGamesBestAt(3, 3).collect { games ->
                _state.value = _state.value.copy(gamesBestAt3 = games)
            }
        }
        launch {
            gameRepository.getGamesBestAt(4, 3).collect { games ->
                _state.value = _state.value.copy(gamesBestAt4 = games)
            }
        }
        launch {
            gameRepository.getFlexibleGames(3).collect { games ->
                _state.value = _state.value.copy(flexibleGames = games)
            }
        }
    }

    // ============================================
    // NEW ADVANCED STATS LOADING
    // ============================================

    private fun CoroutineScope.loadHIndex() {
        launch {
            gamePlayCountsFlow.collect { playCounts ->
                val counts = playCounts.map { it.playCount }
                val hIndex = playSessionRepository.calculateHIndex(counts)

                // Calculate games at h-index level
                val gamesAtHIndex = counts.count { it >= hIndex }

                // Calculate plays needed for next h-index level
                val playsNeededForNext = if (counts.isEmpty()) 0 else {
                    val sortedCounts = counts.sortedDescending()
                    val nextH = hIndex + 1
                    // Count how many games need more plays to reach nextH
                    val gamesNeedingPlays = sortedCounts.take(nextH).count { it < nextH }
                    if (gamesNeedingPlays == 0 && sortedCounts.size >= nextH) 0
                    else sortedCounts.take(nextH).sumOf { maxOf(0, nextH - it) }
                }

                _state.value = _state.value.copy(
                    hIndexStats = HIndexStats(
                        hIndex = hIndex,
                        gamesAtHIndex = gamesAtHIndex,
                        playsNeededForNext = playsNeededForNext
                    )
                )
            }
        }
    }

    private fun CoroutineScope.loadDiversityScore() {
        launch {
            categoryStats.collect { (categories, mechanics) ->
                val uniqueCategories = categories.size
                val uniqueMechanics = mechanics.size

                val topCats = categories.entries
                    .sortedByDescending { it.value }
                    .take(5)
                    .map { it.key to it.value }

                val topMechs = mechanics.entries
                    .sortedByDescending { it.value }
                    .take(5)
                    .map { it.key to it.value }

                // Common BGG categories that a well-rounded collection might have
                val commonCategories = listOf(
                    "Card Game", "Economic", "Fantasy", "Fighting",
                    "Science Fiction", "Wargame", "Abstract Strategy",
                    "Adventure", "Puzzle", "Party Game"
                )
                val missingCommon = commonCategories.filter { common ->
                    categories.keys.none { it.equals(common, ignoreCase = true) }
                }

                // Calculate diversity score (0-100)
                // Based on: unique categories, unique mechanics, coverage of common types
                val categoryScore = minOf(uniqueCategories * 3, 40)  // Max 40 points
                val mechanicScore = minOf(uniqueMechanics * 2, 40)   // Max 40 points
                val coverageScore = ((commonCategories.size - missingCommon.size).toFloat() / commonCategories.size * 20).toInt()
                val diversityTotal = (categoryScore + mechanicScore + coverageScore).coerceIn(0, 100)

                _state.value = _state.value.copy(
                    diversityScore = DiversityScore(
                        uniqueCategories = uniqueCategories,
                        uniqueMechanics = uniqueMechanics,
                        topCategories = topCats,
                        topMechanics = topMechs,
                        missingCommonCategories = missingCommon,
                        diversityScore = diversityTotal
                    )
                )
            }
        }
    }

    private fun CoroutineScope.loadPlayerAnalytics() {
        launch {
            playerNamesFlow.collect { playerStrings ->
                val playerStats = playSessionRepository.calculatePlayerStats(playerStrings)

                val topPlayers = playerStats.entries
                    .take(10)
                    .map { it.key to it.value }

                _state.value = _state.value.copy(
                    playerAnalytics = PlayerAnalytics(
                        topPlayers = topPlayers,
                        uniquePlayerCount = playerStats.size,
                        mostFrequentGroup = emptyList() // Would need more complex analysis
                    )
                )
            }
        }
    }

    private fun CoroutineScope.loadSeasonalTrends() {
        launch {
            playSessionRepository.getPlaysByMonth().collect { monthlyPlays ->
                val monthlyPairs = monthlyPlays.map { it.month to it.count }
                val seasonalStats = playSessionRepository.calculateSeasonalTrends(monthlyPairs)

                val bestSeason = seasonalStats.maxByOrNull { it.value }?.key
                val worstSeason = seasonalStats.filter { it.value > 0 }.minByOrNull { it.value }?.key

                _state.value = _state.value.copy(
                    seasonalTrends = SeasonalTrends(
                        seasonalPlays = seasonalStats,
                        bestSeason = bestSeason,
                        worstSeason = worstSeason
                    )
                )
            }
        }
    }

    private fun CoroutineScope.loadAchievements() {
        launch {
            // First combine: 5 flows (max for combine)
            combine(
                gameRepository.getTotalGameCount(),
                gameRepository.getCountForPlayedGames(),
                gameRepository.getRatedGameCount(),
                playSessionRepository.getTotalPlaySessionCount(),
                playSessionRepository.getDistinctPlayDates()
            ) { totalGames, playedGames, ratedGames, totalPlays, playDates ->
                val streakStats = playSessionRepository.calculatePlayStreaks(playDates)
                AchievementDataPart1(
                    totalGames = totalGames,
                    playedGames = playedGames,
                    ratedGames = ratedGames,
                    totalPlays = totalPlays,
                    longestStreak = streakStats.longestStreak
                )
            }.combine(
                // Second combine: additional flows
                combine(
                    categoryStats,
                    playerNamesFlow,
                    gamePlayCountsFlow
                ) { categoriesAndMechanics, playerStrings, gamePlayCounts ->
                    val uniqueCategories = categoriesAndMechanics.first.size
                    val uniquePlayers = playSessionRepository.calculatePlayerStats(playerStrings).size
                    val hIndex = playSessionRepository.calculateHIndex(gamePlayCounts.map { it.playCount })
                    AchievementDataPart2(
                        uniqueCategories = uniqueCategories,
                        uniquePlayers = uniquePlayers,
                        hIndex = hIndex
                    )
                }
            ) { part1, part2 ->
                AchievementData(
                    totalGames = part1.totalGames,
                    playedGames = part1.playedGames,
                    ratedGames = part1.ratedGames,
                    totalPlays = part1.totalPlays,
                    longestStreak = part1.longestStreak,
                    uniqueCategories = part2.uniqueCategories,
                    uniquePlayers = part2.uniquePlayers,
                    hIndex = part2.hIndex
                )
            }.collect { data ->
                val playedPct = if (data.totalGames > 0) {
                    (data.playedGames.toFloat() / data.totalGames) * 100f
                } else 0f

                val badges = listOf(
                    createCollectionBadge(data.totalGames),
                    createPlayCountBadge(data.totalPlays),
                    createStreakBadge(data.longestStreak),
                    createDiversityBadge(data.uniqueCategories),
                    createExplorerBadge(playedPct),
                    createSocialBadge(data.uniquePlayers),
                    createHIndexBadge(data.hIndex),
                    createRatingBadge(data.ratedGames, data.totalGames)
                )

                val unlockedCount = badges.count { it.isUnlocked }

                _state.value = _state.value.copy(
                    achievements = AchievementStats(
                        badges = badges,
                        unlockedCount = unlockedCount,
                        totalCount = badges.size
                    )
                )
            }
        }
    }

    private data class AchievementDataPart1(
        val totalGames: Int,
        val playedGames: Int,
        val ratedGames: Int,
        val totalPlays: Int,
        val longestStreak: Int
    )

    private data class AchievementDataPart2(
        val uniqueCategories: Int,
        val uniquePlayers: Int,
        val hIndex: Int
    )

    private data class AchievementData(
        val totalGames: Int,
        val playedGames: Int,
        val ratedGames: Int,
        val totalPlays: Int,
        val longestStreak: Int,
        val uniqueCategories: Int,
        val uniquePlayers: Int,
        val hIndex: Int
    )

    // Achievement badge creation helpers
    private fun createCollectionBadge(size: Int): AchievementBadge {
        val (tier, threshold, nextThreshold) = when {
            size >= 200 -> Triple(BadgeTier.PLATINUM, 200, 200)
            size >= 100 -> Triple(BadgeTier.GOLD, 100, 200)
            size >= 50 -> Triple(BadgeTier.SILVER, 50, 100)
            size >= 10 -> Triple(BadgeTier.BRONZE, 10, 50)
            else -> Triple(BadgeTier.BRONZE, 0, 10)
        }
        return AchievementBadge(
            id = "collector",
            name = "Collector",
            description = "Own $threshold+ games",
            icon = "📦",
            isUnlocked = size >= 10,
            progress = (size.toFloat() / nextThreshold).coerceIn(0f, 1f),
            tier = tier
        )
    }

    private fun createPlayCountBadge(plays: Int): AchievementBadge {
        val (tier, threshold, nextThreshold) = when {
            plays >= 500 -> Triple(BadgeTier.PLATINUM, 500, 500)
            plays >= 200 -> Triple(BadgeTier.GOLD, 200, 500)
            plays >= 50 -> Triple(BadgeTier.SILVER, 50, 200)
            plays >= 10 -> Triple(BadgeTier.BRONZE, 10, 50)
            else -> Triple(BadgeTier.BRONZE, 0, 10)
        }
        return AchievementBadge(
            id = "player",
            name = "Player",
            description = "Log $threshold+ play sessions",
            icon = "🎲",
            isUnlocked = plays >= 10,
            progress = (plays.toFloat() / nextThreshold).coerceIn(0f, 1f),
            tier = tier
        )
    }

    private fun createStreakBadge(streak: Int): AchievementBadge {
        val (tier, threshold, nextThreshold) = when {
            streak >= 30 -> Triple(BadgeTier.PLATINUM, 30, 30)
            streak >= 14 -> Triple(BadgeTier.GOLD, 14, 30)
            streak >= 7 -> Triple(BadgeTier.SILVER, 7, 14)
            streak >= 3 -> Triple(BadgeTier.BRONZE, 3, 7)
            else -> Triple(BadgeTier.BRONZE, 0, 3)
        }
        return AchievementBadge(
            id = "streak",
            name = "Dedicated",
            description = "$threshold+ day play streak",
            icon = "🔥",
            isUnlocked = streak >= 3,
            progress = (streak.toFloat() / nextThreshold).coerceIn(0f, 1f),
            tier = tier
        )
    }

    private fun createDiversityBadge(categories: Int): AchievementBadge {
        val (tier, threshold, nextThreshold) = when {
            categories >= 20 -> Triple(BadgeTier.PLATINUM, 20, 20)
            categories >= 15 -> Triple(BadgeTier.GOLD, 15, 20)
            categories >= 10 -> Triple(BadgeTier.SILVER, 10, 15)
            categories >= 5 -> Triple(BadgeTier.BRONZE, 5, 10)
            else -> Triple(BadgeTier.BRONZE, 0, 5)
        }
        return AchievementBadge(
            id = "diverse",
            name = "Diverse",
            description = "Games in $threshold+ categories",
            icon = "🌈",
            isUnlocked = categories >= 5,
            progress = (categories.toFloat() / nextThreshold).coerceIn(0f, 1f),
            tier = tier
        )
    }

    private fun createExplorerBadge(playedPct: Float): AchievementBadge {
        val (tier, threshold, nextThreshold) = when {
            playedPct >= 90f -> Triple(BadgeTier.PLATINUM, 90, 90)
            playedPct >= 75f -> Triple(BadgeTier.GOLD, 75, 90)
            playedPct >= 50f -> Triple(BadgeTier.SILVER, 50, 75)
            playedPct >= 25f -> Triple(BadgeTier.BRONZE, 25, 50)
            else -> Triple(BadgeTier.BRONZE, 0, 25)
        }
        return AchievementBadge(
            id = "explorer",
            name = "Explorer",
            description = "Play $threshold%+ of collection",
            icon = "🧭",
            isUnlocked = playedPct >= 25f,
            progress = (playedPct / nextThreshold).coerceIn(0f, 1f),
            tier = tier
        )
    }

    private fun createSocialBadge(players: Int): AchievementBadge {
        val (tier, threshold, nextThreshold) = when {
            players >= 50 -> Triple(BadgeTier.PLATINUM, 50, 50)
            players >= 25 -> Triple(BadgeTier.GOLD, 25, 50)
            players >= 10 -> Triple(BadgeTier.SILVER, 10, 25)
            players >= 5 -> Triple(BadgeTier.BRONZE, 5, 10)
            else -> Triple(BadgeTier.BRONZE, 0, 5)
        }
        return AchievementBadge(
            id = "social",
            name = "Social",
            description = "Play with $threshold+ unique people",
            icon = "👥",
            isUnlocked = players >= 5,
            progress = (players.toFloat() / nextThreshold).coerceIn(0f, 1f),
            tier = tier
        )
    }

    private fun createHIndexBadge(hIndex: Int): AchievementBadge {
        val (tier, threshold, nextThreshold) = when {
            hIndex >= 10 -> Triple(BadgeTier.PLATINUM, 10, 10)
            hIndex >= 7 -> Triple(BadgeTier.GOLD, 7, 10)
            hIndex >= 5 -> Triple(BadgeTier.SILVER, 5, 7)
            hIndex >= 3 -> Triple(BadgeTier.BRONZE, 3, 5)
            else -> Triple(BadgeTier.BRONZE, 0, 3)
        }
        return AchievementBadge(
            id = "hindex",
            name = "Deep Diver",
            description = "Achieve H-Index of $threshold",
            icon = "📊",
            isUnlocked = hIndex >= 3,
            progress = (hIndex.toFloat() / nextThreshold).coerceIn(0f, 1f),
            tier = tier
        )
    }

    private fun createRatingBadge(ratedGames: Int, totalGames: Int): AchievementBadge {
        val pct = if (totalGames > 0) (ratedGames.toFloat() / totalGames * 100) else 0f
        val (tier, threshold, nextThreshold) = when {
            pct >= 90f -> Triple(BadgeTier.PLATINUM, 90, 90)
            pct >= 75f -> Triple(BadgeTier.GOLD, 75, 90)
            pct >= 50f -> Triple(BadgeTier.SILVER, 50, 75)
            pct >= 25f -> Triple(BadgeTier.BRONZE, 25, 50)
            else -> Triple(BadgeTier.BRONZE, 0, 25)
        }
        return AchievementBadge(
            id = "rater",
            name = "Critic",
            description = "Rate $threshold%+ of games",
            icon = "⭐",
            isUnlocked = pct >= 25f,
            progress = (pct / nextThreshold).coerceIn(0f, 1f),
            tier = tier
        )
    }
}
