package ch.sbebe.boardgames.ui.discover

import ch.sbebe.boardgames.ai.CollectionPick
import ch.sbebe.boardgames.domain.model.Game
import java.text.Normalizer
import kotlin.random.Random

internal const val PICKS_PER_PAGE = 3

// Give favorites and played games a head start, with room for a changing wildcard.
internal fun inspirationFor(games: List<Game>, random: Random = Random.Default): List<String> {
    val baseGames = games.filterNot { it.isExpansion }.ifEmpty { games }
    val pool = baseGames.filter { (it.myRating ?: 5) >= 5 }.ifEmpty { baseGames }.shuffled(random)
    val favorites = pool.filter { (it.myRating ?: 0) >= 8 }
    val played = pool.filter { it.played && (it.myRating ?: 0) < 8 }
    return ((favorites + played).take(2) + pool).map { it.title }.distinct().take(3)
}

private fun titleKey(title: String) =
    Normalizer.normalize(title.lowercase(), Normalizer.Form.NFD).filter { it.isLetterOrDigit() }

internal fun List<CollectionPick>.excluding(titles: List<String>): List<CollectionPick> {
    val seen = titles.mapTo(mutableSetOf(), ::titleKey)
    return filter { pick ->
        val key = titleKey(pick.title)
        key.isNotEmpty() && seen.add(key)
    }
}

internal fun List<CollectionPick>.nextPicks(): List<CollectionPick> =
    if (size <= PICKS_PER_PAGE) this else drop(PICKS_PER_PAGE) + take(PICKS_PER_PAGE)
