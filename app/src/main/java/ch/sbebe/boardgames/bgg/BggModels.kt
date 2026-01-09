package ch.sbebe.boardgames.bgg

data class BggSearchResult(
    val id: Int,
    val name: String,
    val yearPublished: Int?
)

data class BggGameDetails(
    val id: Int,
    val name: String,
    val yearPublished: Int?,
    val rating: Double?,
    val weight: Double?,
    val minPlayers: Int?,
    val maxPlayers: Int?,
    val playingTime: Int?,
    val thumbnailUrl: String?,
    val imageUrl: String?,
    val description: String?
)

sealed class BggError : Exception() {
    data class NetworkError(override val cause: Throwable?) : BggError()
    data class ParseError(override val message: String) : BggError()
    data object NotFound : BggError()
}
