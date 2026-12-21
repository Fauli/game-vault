package ch.sbebe.boardgames.bgg

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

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

sealed class BggError(override val message: String) : Exception(message) {
    class NetworkError(
        error: Throwable? = null,
        val status: Int? = null,
        val api: Boolean = false,
        val retryAfterMillis: Long? = null
    ) : BggError(networkMessage(error, status, api))

    data object BadResponse : BggError("BGG returned an unexpected response. Try again later.")
    data object Offline : BggError("You’re offline. Reconnect to load data from BGG.")
    data object NotFound : BggError("BGG couldn’t find this game. Try another edition.")
    data object NotConfigured : BggError("No BGG token is saved on this device. Add one in Settings or choose Web Scraper.")
    data object InvalidFormat : BggError("Check the BGG token. Paste the token without quotes, spaces or line breaks.")
    data object CredentialsUnavailable : BggError("Couldn’t read saved credentials. Unlock your device and reopen Game Vault.")

    val suggestSettings get() = this == NotConfigured || this == InvalidFormat ||
        (this is NetworkError && (status == 401 || status == 403))

    val stopsRefresh get() = this != NotFound && !(this is NetworkError && status == 404)
}

// Retry-After can be a number of seconds or an HTTP date. Never expose raw headers.
internal fun retryAfterMillis(value: String?, now: Long = System.currentTimeMillis()): Long? {
    val text = value?.trim() ?: return null
    text.toLongOrNull()?.let { seconds ->
        return if (seconds in 0..(Long.MAX_VALUE - now) / 1000) seconds * 1000 else null
    }
    return try {
        (ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - now)
            .coerceAtLeast(0)
    } catch (_: DateTimeParseException) {
        null
    }
}

private fun networkMessage(error: Throwable?, status: Int?, api: Boolean): String {
    val source = if (api) "BGG API" else "BGG website"
    return when {
        status == 202 -> "BGG is preparing the result (202). Try again in a moment."
        status == 401 && api -> "The BGG API rejected the saved token (401). Replace it in Settings and test again."
        status == 403 && api -> "The BGG API denied access (403). Check your app’s access on BoardGameGeek and test the saved token in Settings."
        status == 401 || status == 403 -> "The BGG website blocked this request ($status). No token was sent. Try later or choose API (Token) in Settings."
        status == 429 -> "The $source is limiting requests (429). Wait a few minutes before trying again."
        status == 404 -> "The $source couldn’t find this page (404). Try another edition."
        status != null && status in 500..599 -> "The $source is temporarily unavailable ($status). Try again later."
        status != null -> "The $source couldn’t complete the request ($status). Try again later."
        error is java.net.SocketTimeoutException || error is io.ktor.client.plugins.HttpRequestTimeoutException ->
            "The $source took too long to respond. Check your connection and try again."
        else -> "Couldn’t reach the $source. Check your internet connection and try again."
    }
}

// Never display a response body, exception message or Authorization header.
fun Throwable.bggMessage(): String = (this as? BggError)?.message ?: BggError.BadResponse.message

private val bearerPrefix = Regex("""^(?:Authorization:\s*)?Bearer\s+""", RegexOption.IGNORE_CASE)

internal fun cleanBggToken(input: String): String = input.trim().replaceFirst(bearerPrefix, "")

internal fun validBggToken(token: String): Boolean =
    token.isNotEmpty() && !token.equals("Bearer", ignoreCase = true) &&
        token.all { it in '!'..'~' && it != '"' && it != '\'' }
