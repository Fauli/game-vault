package ch.sbebe.boardgames.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.PlaySessionRepository
import ch.sbebe.boardgames.data.repository.TagRepository
import ch.sbebe.boardgames.di.DefaultDispatcher
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.navigation.LabeledSortOrder
import ch.sbebe.boardgames.util.NetworkMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
            MEDIUM_LIGHT -> weight >= 1.5 && weight < 2.5
            MEDIUM -> weight >= 2.5 && weight < 3.5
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

@kotlinx.serialization.Serializable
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

data class InventoryFilterOptions(
    val categories: List<String> = emptyList(),
    val mechanics: List<String> = emptyList(),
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
    tagRepository: TagRepository,
    private val playSessionRepository: PlaySessionRepository,
    networkMonitor: NetworkMonitor,
    @DefaultDispatcher computation: CoroutineDispatcher
) : ViewModel() {

    val isOffline: StateFlow<Boolean> = networkMonitor.isOnline
        .map { !it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Decode each Room emission once, off the main thread. The UI consumers
    // below keep this shared stream alive across short navigation changes.
    private val inventory = repository.getInventoryGames()
        .flowOn(computation)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), replay = 1)

    val filterOptions = inventory.map(::inventoryFilterOptions)
        .flowOn(computation)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InventoryFilterOptions())

    val tags = combine(tagRepository.getAllTags(), tagRepository.getGameTagMappings(), ::inventoryTags)
        .flowOn(computation)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InventoryTags())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.ALPHABETICAL)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _filters = MutableStateFlow(InventoryFilters())
    val filters: StateFlow<InventoryFilters> = _filters.asStateFlow()

    private val _showGameNight = MutableStateFlow(false)
    val showGameNight = _showGameNight.asStateFlow()

    // Keep for backwards compatibility with existing UI
    val playerCountFilter: StateFlow<PlayerCountFilter> = _filters
        .map { PlayerCountFilter(it.playerCount) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerCountFilter())

    val playCounts: StateFlow<Map<String, Int>> = playSessionRepository.getAllGamePlayCounts()
        .map { counts -> counts.associate { it.gameId to it.playCount } }
        .flowOn(computation)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val games: StateFlow<List<Game>> = combine(
        combine(inventory, _sortOrder, ::sortedInventory),
        _searchQuery,
        _filters,
        tags
    ) { gamesList, query, filters, gameTags ->
        val term = query.trim()
        gamesList.filter { game ->
            if (!filters.showExpansions && game.isExpansion) return@filter false
            if (term.isNotEmpty() && !game.title.contains(term, ignoreCase = true) &&
                !game.normalizedTitle.contains(term, ignoreCase = true) &&
                game.shelfLocation?.contains(term, ignoreCase = true) != true
            ) return@filter false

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
                gameTags.byGame[game.id]?.any { it.id in filters.selectedTagIds } == true
            val matchesCategories = filters.selectedCategories.isEmpty() ||
                game.categories.any { it in filters.selectedCategories }
            val matchesMechanics = filters.selectedMechanics.isEmpty() ||
                game.mechanics.any { it in filters.selectedMechanics }

            matchesPlayerCount && matchesPlayingTime && matchesComplexity &&
                matchesPlayed && matchesMinAge && matchesLentOut && matchesTags && matchesCategories && matchesMechanics
        }
    }
        .flowOn(computation)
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

    fun applyPreset(preset: FilterPreset) {
        _searchQuery.value = ""
        _filters.value = preset.filters
        _sortOrder.value = preset.order
    }

    fun clearAllFilters() {
        _filters.value = InventoryFilters()
    }

    fun openGameNight() { _showGameNight.value = true }
    fun closeGameNight() { _showGameNight.value = false }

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
