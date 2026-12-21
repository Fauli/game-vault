package ch.sbebe.boardgames.domain.model

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class PlaySession(
    val id: String,
    val gameId: String,
    val playedAt: Instant,
    val playerCount: Int? = null,
    val players: List<String> = emptyList(),
    val winner: String? = null,
    val notes: String? = null,
    val expansionNames: List<String> = emptyList(),
    val durationMinutes: Int? = null,
    val createdAt: Instant
) {
    /**
     * Returns a formatted date string for when the session was played.
     * Examples: "Jan 15, 2025", "Today", "Yesterday"
     */
    val playedAtDisplay: String
        get() {
            val zone = ZoneId.systemDefault()
            val days = java.time.temporal.ChronoUnit.DAYS.between(
                playedAt.atZone(zone).toLocalDate(), java.time.LocalDate.now(zone)
            )
            return when {
                days == 0L -> "Today"
                days == 1L -> "Yesterday"
                days < 7 -> "$days days ago"
                else -> {
                    val formatter = DateTimeFormatter.ofPattern("MMM d, yyyy")
                        .withZone(ZoneId.systemDefault())
                    formatter.format(playedAt)
                }
            }
        }

    /**
     * Returns a short formatted date string.
     * Examples: "Jan 15", "Dec 3"
     */
    val playedAtShort: String
        get() {
            val formatter = DateTimeFormatter.ofPattern("MMM d")
                .withZone(ZoneId.systemDefault())
            return formatter.format(playedAt)
        }

    /**
     * Returns a formatted string for duration display.
     * Examples: "45 min", "1h 30m", null if not set
     */
    val durationDisplay: String?
        get() = durationMinutes?.let { minutes ->
            when {
                minutes < 60 -> "$minutes min"
                minutes == 60 -> "1 hour"
                minutes % 60 == 0 -> "${minutes / 60} hours"
                else -> "${minutes / 60}h ${minutes % 60}m"
            }
        }

    /**
     * Returns a formatted string for player count display.
     * Examples: "4 players", "Solo", null if not set
     */
    val playerCountDisplay: String?
        get() = playerCount?.let { count ->
            when (count) {
                1 -> "Solo"
                else -> "$count players"
            }
        }

    /**
     * Returns a comma-separated string of player names.
     */
    val playersDisplay: String
        get() = players.joinToString(", ")
}
