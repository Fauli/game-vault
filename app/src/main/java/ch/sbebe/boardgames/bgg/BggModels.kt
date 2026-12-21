package ch.sbebe.boardgames.bgg

data class BggSearchResult(
    val id: Int,
    val name: String,
    val yearPublished: Int?,
    val isExpansion: Boolean = false,
    val gamePath: String? = null
)

/**
 * Enriched search result with additional metadata from BGG details API.
 * Used for displaying richer search results with thumbnails and metadata.
 */
data class BggEnrichedSearchResult(
    val id: Int,
    val name: String,
    val yearPublished: Int?,
    val isExpansion: Boolean = false,
    val thumbnailUrl: String? = null,
    val rating: Double? = null,
    val minPlayers: Int? = null,
    val maxPlayers: Int? = null,
    val playingTime: Int? = null,
    val gamePath: String? = null
) {
    companion object {
        fun fromSearchResult(result: BggSearchResult) = BggEnrichedSearchResult(
            id = result.id,
            name = result.name,
            yearPublished = result.yearPublished,
            isExpansion = result.isExpansion,
            gamePath = result.gamePath
        )

        fun fromDetails(details: BggGameDetails) = BggEnrichedSearchResult(
            id = details.id,
            name = details.name,
            yearPublished = details.yearPublished,
            isExpansion = details.isExpansion,
            thumbnailUrl = details.thumbnailUrl,
            rating = details.rating,
            minPlayers = details.minPlayers,
            maxPlayers = details.maxPlayers,
            playingTime = details.playingTime
        )
    }
}

data class BggHotGame(
    val rank: Int,
    val bggId: Int,
    val name: String,
    val thumbnail: String?,
    val yearPublished: Int?,
    val minPlayers: Int? = null,
    val maxPlayers: Int? = null,
    val gamePath: String? = null
)

data class BggGameDetails(
    val id: Int,
    val name: String,
    val yearPublished: Int?,
    val rating: Double?,
    val weight: Double?,
    val minPlayers: Int?,
    val maxPlayers: Int?,
    val bestPlayerCount: Int?,
    val playingTime: Int?,
    val minAge: Int?,
    val thumbnailUrl: String?,
    val imageUrl: String?,
    val description: String?,
    val categories: List<String> = emptyList(),
    val mechanics: List<String> = emptyList(),
    val isExpansion: Boolean = false,
    val parentBggId: Int? = null,
    val expansionBggIds: List<Int> = emptyList()
)

sealed class BggError : Exception() {
    data class NetworkError(override val cause: Throwable?, val status: Int? = null) : BggError() {
        override val message: String
            get() = cause?.let { "${it::class.simpleName}: ${it.message}" } ?: "Unknown network error"
    }
    data class ParseError(override val message: String) : BggError()
    data object NotFound : BggError()
    data object NotConfigured : BggError() {
        override val message: String = "BGG API token not configured. Please add your token in Settings."
    }
}
