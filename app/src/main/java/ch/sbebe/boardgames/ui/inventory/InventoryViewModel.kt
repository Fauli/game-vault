package ch.sbebe.boardgames.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.PlaySessionRepository
import ch.sbebe.boardgames.data.repository.TagRepository
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.domain.model.Tag
import ch.sbebe.boardgames.util.NetworkMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ch.sbebe.boardgames.navigation.LabeledSortOrder
import javax.inject.Inject

enum class SortOrder(override val label: String) : LabeledSortOrder {
    ALPHABETICAL("A-Z"),
    RECENT("Recently Added"),
    RECENTLY_PLAYED("Recently Played"),
    BGG_RATING("BGG Rating"),
    MY_RATING("My Rating")
}

enum class PlayingTimeFilter(val label: String, val maxMinutes: Int?) {
    ANY("Any", null),
    QUICK("< 30 min", 30),
    MEDIUM("30-60 min", 60),
    LONG("1-2 hours", 120),
    EPIC("2+ hours", Int.MAX_VALUE);

    fun matches(playingTime: Int?): Boolean {
        if (this == ANY) return true
        if (playingTime == null) return false
        return when (this) {
            QUICK -> playingTime < 30
            MEDIUM -> playingTime in 30..60
            LONG -> playingTime in 61..120
            EPIC -> playingTime > 120
            ANY -> true
        }
    }
}

enum class ComplexityFilter(val label: String) {
    ANY("Any"),
    LIGHT("Light"),
    MEDIUM_LIGHT("Medium Light"),
    MEDIUM("Medium"),
    HEAVY("Heavy+");

    fun matches(weight: Double?): Boolean {
        if (this == ANY) return true
        if (weight == null) return false
        return when (this) {
            LIGHT -> weight < 1.5
            MEDIUM_LIGHT -> weight in 1.5..2.49
            MEDIUM -> weight in 2.5..3.49
            HEAVY -> weight >= 3.5
            ANY -> true
        }
    }
}

enum class PlayedFilter(val label: String) {
    ALL("All"),
    PLAYED("Played"),
    UNPLAYED("Unplayed");

    fun matches(played: Boolean): Boolean {
        return when (this) {
            ALL -> true
            PLAYED -> played
            UNPLAYED -> !played
        }
    }
}

enum class LentOutFilter(val label: String) {
    ALL("All"),
    LENT_OUT("Lent Out"),
    NOT_LENT("At Home");

    fun matches(isLentOut: Boolean): Boolean {
        return when (this) {
            ALL -> true
            LENT_OUT -> isLentOut
            NOT_LENT -> !isLentOut
        }
    }
}

enum class MinAgeFilter(val label: String, val maxAge: Int?) {
    ANY("Any", null),
    AGE_3("3+", 3),
    AGE_6("6+", 6),
    AGE_8("8+", 8),
    AGE_10("10+", 10),
    AGE_12("12+", 12),
    AGE_14("14+", 14);

    fun matches(minAge: Int?): Boolean {
        if (this == ANY) return true
        if (minAge == null) return false
        val maxAllowedAge = maxAge ?: return true
        return minAge <= maxAllowedAge
    }
}

data class PlayerCountFilter(
    val playerCount: Int? = null
) {
    val isActive: Boolean get() = playerCount != null
}

data class InventoryFilters(
    val playerCount: Int? = null,
    val bestPlayerCountOnly: Boolean = false,
    val playingTime: PlayingTimeFilter = PlayingTimeFilter.ANY,
    val complexity: ComplexityFilter = ComplexityFilter.ANY,
    val played: PlayedFilter = PlayedFilter.ALL,
    val minAge: MinAgeFilter = MinAgeFilter.ANY,
    val lentOut: LentOutFilter = LentOutFilter.ALL,
    val selectedTagIds: Set<String> = emptySet(),
    val selectedCategories: Set<String> = emptySet(),
    val selectedMechanics: Set<String> = emptySet(),
    val showExpansions: Boolean = false  // Hidden by default
) {
    val activeCount: Int get() = listOf(
        playerCount != null,
        playingTime != PlayingTimeFilter.ANY,
        complexity != ComplexityFilter.ANY,
        played != PlayedFilter.ALL,
        minAge != MinAgeFilter.ANY,
        lentOut != LentOutFilter.ALL,
        selectedTagIds.isNotEmpty(),
        selectedCategories.isNotEmpty(),
        selectedMechanics.isNotEmpty(),
        showExpansions  // Only counts when actively showing expansions
    ).count { it }
}

data class FilterCounts(
    val playerCounts: Map<Int, Int> = emptyMap(),
    val playingTimeCounts: Map<PlayingTimeFilter, Int> = emptyMap(),
    val complexityCounts: Map<ComplexityFilter, Int> = emptyMap(),
    val minAgeCounts: Map<MinAgeFilter, Int> = emptyMap(),
    val playedCount: Int = 0,
    val unplayedCount: Int = 0,
    val lentOutCount: Int = 0,
    val atHomeCount: Int = 0,
    val expansionCount: Int = 0
)

@HiltViewModel
class InventoryViewModel @Inject constructor(
    private val repository: GameRepository,
    private val tagRepository: TagRepository,
    private val playSessionRepository: PlaySessionRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    val isOffline: StateFlow<Boolean> = networkMonitor.isOnline
        .map { !it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val allTags: StateFlow<List<Tag>> = tagRepository.getAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCategories: StateFlow<List<String>> = repository.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMechanics: StateFlow<List<String>> = repository.getAllMechanics()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.ALPHABETICAL)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _filters = MutableStateFlow(InventoryFilters())
    val filters: StateFlow<InventoryFilters> = _filters.asStateFlow()

    private val _suggestedGame = MutableStateFlow<Game?>(null)
    val suggestedGame: StateFlow<Game?> = _suggestedGame.asStateFlow()

    // Keep for backwards compatibility with existing UI
    val playerCountFilter: StateFlow<PlayerCountFilter> = _filters
        .map { PlayerCountFilter(it.playerCount) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerCountFilter())

    // Filter counts for showing in filter chips
    private val playerCountsFlow = combine(
        combine(
            repository.getCountForPlayerCount(1),
            repository.getCountForPlayerCount(2),
            repository.getCountForPlayerCount(3),
            repository.getCountForPlayerCount(4),
            repository.getCountForPlayerCount(5)
        ) { c1, c2, c3, c4, c5 -> mapOf(1 to c1, 2 to c2, 3 to c3, 4 to c4, 5 to c5) },
        combine(
            repository.getCountForPlayerCount(6),
            repository.getCountForPlayerCount(7),
            repository.getCountForPlayerCount(8),
            repository.getCountForPlayerCount(9),
            repository.getCountForPlayerCount(10)
        ) { c6, c7, c8, c9, c10 -> mapOf(6 to c6, 7 to c7, 8 to c8, 9 to c9, 10 to c10) }
    ) { first, second -> first + second }

    private val playingTimeCountsFlow = combine(
        repository.getCountForQuickGames(),
        repository.getCountForMediumGames(),
        repository.getCountForLongGames(),
        repository.getCountForEpicGames()
    ) { quick, medium, long, epic ->
        mapOf(
            PlayingTimeFilter.QUICK to quick,
            PlayingTimeFilter.MEDIUM to medium,
            PlayingTimeFilter.LONG to long,
            PlayingTimeFilter.EPIC to epic
        )
    }

    private val complexityCountsFlow = combine(
        repository.getCountForLightGames(),
        repository.getCountForMediumLightGames(),
        repository.getCountForMediumWeightGames(),
        repository.getCountForHeavyGames()
    ) { light, mediumLight, medium, heavy ->
        mapOf(
            ComplexityFilter.LIGHT to light,
            ComplexityFilter.MEDIUM_LIGHT to mediumLight,
            ComplexityFilter.MEDIUM to medium,
            ComplexityFilter.HEAVY to heavy
        )
    }

    private val minAgeCountsFlow = combine(
        repository.getCountForAge3Games(),
        repository.getCountForAge6Games(),
        repository.getCountForAge8Games(),
        repository.getCountForAge10Games(),
        repository.getCountForAge12Games(),
        repository.getCountForAge14Games()
    ) { counts ->
        mapOf(
            MinAgeFilter.AGE_3 to counts[0],
            MinAgeFilter.AGE_6 to counts[1],
            MinAgeFilter.AGE_8 to counts[2],
            MinAgeFilter.AGE_10 to counts[3],
            MinAgeFilter.AGE_12 to counts[4],
            MinAgeFilter.AGE_14 to counts[5]
        )
    }

    val filterCounts: StateFlow<FilterCounts> = combine(
        playerCountsFlow,
        playingTimeCountsFlow,
        complexityCountsFlow,
        minAgeCountsFlow,
        repository.getCountForPlayedGames(),
        repository.getCountForUnplayedGames(),
        repository.getLentOutCount(),
        repository.getAtHomeCount(),
        repository.getExpansionCount()
    ) { flows ->
        FilterCounts(
            playerCounts = flows[0] as Map<Int, Int>,
            playingTimeCounts = flows[1] as Map<PlayingTimeFilter, Int>,
            complexityCounts = flows[2] as Map<ComplexityFilter, Int>,
            minAgeCounts = flows[3] as Map<MinAgeFilter, Int>,
            playedCount = flows[4] as Int,
            unplayedCount = flows[5] as Int,
            lentOutCount = flows[6] as Int,
            atHomeCount = flows[7] as Int,
            expansionCount = flows[8] as Int
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FilterCounts())

    private val gameTagMappings: StateFlow<Map<String, Set<String>>> = tagRepository.getGameTagMappings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Play counts for badge display (gameId -> count)
    val playCounts: StateFlow<Map<String, Int>> = playSessionRepository.getAllGamePlayCounts()
        .map { counts -> counts.associate { it.gameId to it.playCount } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Debounced search query for better performance
    @OptIn(FlowPreview::class)
    private val debouncedSearchQuery = _searchQuery
        .debounce(300)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val games: StateFlow<List<Game>> = combine(
        combine(debouncedSearchQuery, _sortOrder) { query, sortOrder -> query to sortOrder }
            .flatMapLatest { (query, _) ->
                // Fetch inventory games only (excludes wishlist and seen elsewhere)
                if (query.isBlank()) {
                    repository.getInventoryGames()
                } else {
                    repository.searchInventoryGames(query)
                }
            },
        _sortOrder,
        _filters,
        gameTagMappings
    ) { gamesList, sortOrder, filters, tagMappings ->
        // First filter
        val filtered = gamesList.filter { game ->
            val matchesPlayerCount = when {
                filters.playerCount == null -> true
                filters.bestPlayerCountOnly -> {
                    // Only show games where this is the BEST player count
                    game.bestPlayerCount == filters.playerCount ||
                        (game.minPlayers == filters.playerCount && game.maxPlayers == filters.playerCount)
                }
                else -> game.supportsPlayerCount(filters.playerCount)
            }
            val matchesPlayingTime = filters.playingTime.matches(game.playingTime)
            val matchesComplexity = filters.complexity.matches(game.weight)
            val matchesPlayed = filters.played.matches(game.played)
            val matchesMinAge = filters.minAge.matches(game.minAge)
            val matchesLentOut = filters.lentOut.matches(game.isLentOut)
            val matchesTags = filters.selectedTagIds.isEmpty() ||
                tagMappings[game.id]?.any { it in filters.selectedTagIds } == true
            val matchesCategories = filters.selectedCategories.isEmpty() ||
                game.categories.any { it in filters.selectedCategories }
            val matchesMechanics = filters.selectedMechanics.isEmpty() ||
                game.mechanics.any { it in filters.selectedMechanics }
            val matchesExpansion = filters.showExpansions || !game.isExpansion

            matchesPlayerCount && matchesPlayingTime && matchesComplexity &&
                matchesPlayed && matchesMinAge && matchesLentOut && matchesTags && matchesCategories && matchesMechanics && matchesExpansion
        }

        // Then sort
        when (sortOrder) {
            SortOrder.ALPHABETICAL -> filtered.sortedBy { it.title.lowercase() }
            SortOrder.RECENT -> filtered.sortedByDescending { it.createdAt }
            SortOrder.RECENTLY_PLAYED -> filtered.sortedWith(
                compareBy<Game> { it.lastPlayedAt == null }
                    .thenByDescending { it.lastPlayedAt }
                    .thenBy { it.title.lowercase() }
            )
            SortOrder.BGG_RATING -> filtered.sortedWith(
                compareBy<Game> { it.bggRating == null }
                    .thenByDescending { it.bggRating }
                    .thenBy { it.title.lowercase() }
            )
            SortOrder.MY_RATING -> filtered.sortedWith(
                compareBy<Game> { it.myRating == null }
                    .thenByDescending { it.myRating }
                    .thenBy { it.title.lowercase() }
            )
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

    fun onPlayerCountFilterChange(playerCount: Int?) {
        _filters.value = _filters.value.copy(playerCount = playerCount)
    }

    fun clearPlayerCountFilter() {
        _filters.value = _filters.value.copy(playerCount = null, bestPlayerCountOnly = false)
    }

    fun onBestPlayerCountOnlyChange(bestOnly: Boolean) {
        _filters.value = _filters.value.copy(bestPlayerCountOnly = bestOnly)
    }

    fun onPlayingTimeFilterChange(filter: PlayingTimeFilter) {
        _filters.value = _filters.value.copy(playingTime = filter)
    }

    fun onComplexityFilterChange(filter: ComplexityFilter) {
        _filters.value = _filters.value.copy(complexity = filter)
    }

    fun onMinAgeFilterChange(filter: MinAgeFilter) {
        _filters.value = _filters.value.copy(minAge = filter)
    }

    fun onPlayedFilterChange(filter: PlayedFilter) {
        _filters.value = _filters.value.copy(played = filter)
    }

    fun onShowExpansionsChange(show: Boolean) {
        _filters.value = _filters.value.copy(showExpansions = show)
    }

    fun onLentOutFilterChange(filter: LentOutFilter) {
        _filters.value = _filters.value.copy(lentOut = filter)
    }

    fun onTagFilterToggle(tagId: String) {
        val currentTags = _filters.value.selectedTagIds
        val newTags = if (tagId in currentTags) {
            currentTags - tagId
        } else {
            currentTags + tagId
        }
        _filters.value = _filters.value.copy(selectedTagIds = newTags)
    }

    fun clearTagFilter() {
        _filters.value = _filters.value.copy(selectedTagIds = emptySet())
    }

    fun onCategoryFilterToggle(category: String) {
        val currentCategories = _filters.value.selectedCategories
        val newCategories = if (category in currentCategories) {
            currentCategories - category
        } else {
            currentCategories + category
        }
        _filters.value = _filters.value.copy(selectedCategories = newCategories)
    }

    fun clearCategoryFilter() {
        _filters.value = _filters.value.copy(selectedCategories = emptySet())
    }

    fun onMechanicFilterToggle(mechanic: String) {
        val currentMechanics = _filters.value.selectedMechanics
        val newMechanics = if (mechanic in currentMechanics) {
            currentMechanics - mechanic
        } else {
            currentMechanics + mechanic
        }
        _filters.value = _filters.value.copy(selectedMechanics = newMechanics)
    }

    fun clearMechanicFilter() {
        _filters.value = _filters.value.copy(selectedMechanics = emptySet())
    }

    fun clearAllFilters() {
        _filters.value = InventoryFilters()
    }

    fun suggestRandomGame() {
        val currentGames = games.value
        if (currentGames.isNotEmpty()) {
            _suggestedGame.value = currentGames.random()
        }
    }

    fun clearSuggestion() {
        _suggestedGame.value = null
    }

    fun getTagsForGame(gameId: String): Flow<List<Tag>> {
        return tagRepository.getTagsForGame(gameId)
    }

    fun togglePlayedStatus(game: Game) {
        viewModelScope.launch {
            val updatedGame = game.copy(played = !game.played)
            repository.updateGame(updatedGame)
        }
    }

    fun deleteGame(gameId: String) {
        viewModelScope.launch {
            repository.deleteGame(gameId)
        }
    }

    fun lendGame(gameId: String, personName: String) {
        viewModelScope.launch {
            repository.lendGame(gameId, personName)
        }
    }

    fun markLentGameReturned(gameId: String) {
        viewModelScope.launch {
            repository.markLentGameReturned(gameId)
        }
    }
}
