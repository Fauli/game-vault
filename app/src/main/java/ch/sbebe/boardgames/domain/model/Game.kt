package ch.sbebe.boardgames.domain.model

import java.time.Instant

data class Game(
    val id: String,
    val title: String,
    val normalizedTitle: String,
    val bggId: Int? = null,
    val bggRating: Double? = null,
    val minPlayers: Int? = null,
    val maxPlayers: Int? = null,
    val bestPlayerCount: Int? = null,
    val yearPublished: Int? = null,
    val playingTime: Int? = null,
    val minAge: Int? = null,
    val weight: Double? = null,
    val description: String? = null,
    val myRating: Int? = null,
    val played: Boolean = false,
    val lastPlayedAt: Instant? = null,
    val isWishlist: Boolean = false,
    val isSeenElsewhere: Boolean = false,
    val nicePhotoUri: String? = null,
    val shelfLocation: String? = null,
    val notes: String? = null,
    val categories: List<String> = emptyList(),
    val mechanics: List<String> = emptyList(),
    val bggImageUrl: String? = null,
    val localBggImagePath: String? = null,
    val isExpansion: Boolean = false,
    val parentGameId: String? = null,
    val parentBggId: Int? = null,
    // Loan tracking - for owned games lent to others
    val lentToPersonName: String? = null,
    val lentAt: Instant? = null,
    // Loan tracking - for borrowed games (typically seen elsewhere)
    val borrowedFromPersonName: String? = null,
    val borrowedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant
) {
    /**
     * Whether this game is currently lent out to someone.
     */
    val isLentOut: Boolean get() = lentToPersonName != null

    /**
     * Whether this game is currently borrowed from someone.
     */
    val isBorrowed: Boolean get() = borrowedFromPersonName != null

    /**
     * Returns a formatted string for player count display.
     * Examples: "2-4 players", "1 player", "2+ players"
     */
    val playerCountDisplay: String?
        get() = when {
            minPlayers == null && maxPlayers == null -> null
            minPlayers == maxPlayers -> "$minPlayers player${if (minPlayers == 1) "" else "s"}"
            maxPlayers == null -> "$minPlayers+ players"
            minPlayers == null -> "Up to $maxPlayers players"
            else -> "$minPlayers-$maxPlayers players"
        }

    /**
     * Returns a formatted string for minimum age display.
     * Example: "Ages 10+"
     */
    val minAgeDisplay: String?
        get() = minAge?.let { age -> "Ages $age+" }

    /**
     * Returns a formatted string for playing time display.
     * Examples: "45 min", "1-2 hours"
     */
    val playingTimeDisplay: String?
        get() = playingTime?.let { time ->
            when {
                time < 60 -> "$time min"
                time == 60 -> "1 hour"
                time % 60 == 0 -> "${time / 60} hours"
                else -> "${time / 60}h ${time % 60}m"
            }
        }

    /**
     * Returns a complexity label based on BGG weight.
     * Weight is 1-5 scale on BGG.
     */
    val complexityLabel: String?
        get() = weight?.let { w ->
            when {
                w < 1.5 -> "Light"
                w < 2.5 -> "Medium Light"
                w < 3.5 -> "Medium"
                w < 4.5 -> "Heavy"
                else -> "Very Heavy"
            }
        }

    /**
     * Returns a human-readable string for last played time.
     * Examples: "Today", "Yesterday", "3 days ago", "2 weeks ago", "Never"
     */
    val lastPlayedDisplay: String
        get() {
            if (lastPlayedAt == null) return "Never"

            val zone = java.time.ZoneId.systemDefault()
            val days = java.time.temporal.ChronoUnit.DAYS.between(
                lastPlayedAt.atZone(zone).toLocalDate(), java.time.LocalDate.now(zone)
            )

            return when {
                days == 0L -> "Today"
                days == 1L -> "Yesterday"
                days < 7 -> "$days days ago"
                days < 14 -> "1 week ago"
                days < 30 -> "${days / 7} weeks ago"
                days < 60 -> "1 month ago"
                days < 365 -> "${days / 30} months ago"
                days < 730 -> "1 year ago"
                else -> "${days / 365} years ago"
            }
        }

    /**
     * Check if this game supports the given player count.
     */
    fun supportsPlayerCount(playerCount: Int): Boolean {
        if (minPlayers == null && maxPlayers == null) return true
        val min = minPlayers ?: 1
        val max = maxPlayers ?: Int.MAX_VALUE
        return playerCount in min..max
    }
    companion object {
        fun normalizeTitle(title: String): String {
            return title
                .lowercase()
                .replace(Regex("[^a-z0-9\\s]"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }
}
