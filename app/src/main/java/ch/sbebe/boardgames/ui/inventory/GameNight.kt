package ch.sbebe.boardgames.ui.inventory

import ch.sbebe.boardgames.domain.model.Game
import java.time.Duration
import java.time.Instant
import kotlin.random.Random

internal data class NightPick(val game: Game, val reason: String)

internal fun gameNight(
    games: List<Game>,
    players: Int?,
    minutes: Int?,
    complexity: ComplexityFilter,
    now: Instant = Instant.now(),
    random: Random = Random.Default
): List<NightPick> {
    val eligible = games.filter {
        !it.isLentOut && !it.isWishlist && !it.isSeenElsewhere && !it.isExpansion &&
            (players == null || ((it.minPlayers != null || it.maxPlayers != null) && it.supportsPlayerCount(players))) &&
            (minutes == null || (it.playingTime ?: Int.MAX_VALUE) <= minutes) &&
            complexity.matches(it.weight)
    }
    fun days(game: Game) = game.lastPlayedAt?.let { Duration.between(it, now).toDays() }
    return eligible.map { game ->
        val age = days(game)
        val best = players != null && game.bestPlayerCount == players
        val rating = game.myRating?.toDouble() ?: game.bggRating ?: 5.0
        val score = rating + (if (best) 3 else 0) + random.nextDouble(2.0) + when {
            !game.played -> 2
            age == null -> 0
            age < 7 -> -4
            age >= 90 -> 2
            else -> 0
        }
        val reason = when {
            best -> "Best with $players"
            !game.played -> "Try it for the first time"
            age != null && age >= 30 -> "Last played $age days ago"
            game.myRating != null -> "You rated it ${game.myRating}/10"
            else -> "From your collection"
        }
        score to NightPick(game, reason)
    }.sortedByDescending { it.first }.map { it.second }
}
