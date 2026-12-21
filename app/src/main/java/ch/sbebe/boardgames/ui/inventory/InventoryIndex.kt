package ch.sbebe.boardgames.ui.inventory

import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.domain.model.Tag

// The dropdowns describe the whole inventory, independent of the current search or filters.
internal fun inventoryFilterOptions(games: List<Game>): InventoryFilterOptions {
    val played = games.count { it.played }
    val lent = games.count { it.isLentOut }
    return InventoryFilterOptions(
        playerCounts = (1..10).associateWith { players -> games.count { it.supportsPlayerCount(players) } },
        playingTimeCounts = PlayingTimeFilter.entries.filterNot { it == PlayingTimeFilter.ANY }
            .associateWith { filter -> games.count { filter.matches(it.playingTime) } },
        complexityCounts = ComplexityFilter.entries.filterNot { it == ComplexityFilter.ANY }
            .associateWith { filter -> games.count { filter.matches(it.weight) } },
        minAgeCounts = MinAgeFilter.entries.filterNot { it == MinAgeFilter.ANY }
            .associateWith { filter -> games.count { filter.matches(it.minAge) } },
        playedCount = played,
        unplayedCount = games.size - played,
        lentOutCount = lent,
        atHomeCount = games.size - lent,
        expansionCount = games.count { it.isExpansion },
        categories = games.flatMapTo(sortedSetOf()) { it.categories }.toList(),
        mechanics = games.flatMapTo(sortedSetOf()) { it.mechanics }.toList()
    )
}

data class InventoryTags(
    val all: List<Tag> = emptyList(),
    val byGame: Map<String, List<Tag>> = emptyMap()
)

internal fun inventoryTags(tags: List<Tag>, mappings: Map<String, Set<String>>): InventoryTags {
    val byId = tags.associateBy { it.id }
    val byGame = mappings.mapValues { (_, ids) ->
        ids.mapNotNull { byId[it] }.sortedBy { it.name }
    }
    return InventoryTags(tags, byGame)
}

private val byTitle = compareBy<Game, String>(String.CASE_INSENSITIVE_ORDER) { it.title }

// Sorting changes only with the source data or the selected order, never on each keystroke.
internal fun sortedInventory(games: List<Game>, order: SortOrder): List<Game> = when (order) {
    SortOrder.ALPHABETICAL -> games.sortedWith(byTitle)
    SortOrder.RECENT -> games.sortedByDescending { it.createdAt }
    SortOrder.RECENTLY_PLAYED -> games.sortedWith(compareByDescending<Game> { it.lastPlayedAt }.then(byTitle))
    SortOrder.BGG_RATING -> games.sortedWith(compareByDescending<Game> { it.bggRating }.then(byTitle))
    SortOrder.MY_RATING -> games.sortedWith(compareByDescending<Game> { it.myRating }.then(byTitle))
}
