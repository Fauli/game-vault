package ch.sbebe.boardgames.bgg

import android.text.Html
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.ktor.client.plugins.timeout
import ch.sbebe.boardgames.BuildConfig
import android.util.Xml
import ch.sbebe.boardgames.data.settings.SettingsRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BggApi @Inject constructor(
    private val httpClient: HttpClient,
    private val settingsRepository: SettingsRepository
) {
    companion object {
        const val MAX_THING_IDS = 20
        private const val BASE_URL = "https://boardgamegeek.com/xmlapi2"
        private const val USER_AGENT = "GameVault/${BuildConfig.VERSION_NAME} (Android Board Game Inventory App)"
    }

    suspend fun searchGames(query: String): Result<List<BggSearchResult>> =
        request("search", mapOf("query" to query, "type" to "boardgame,boardgameexpansion"), ::parseSearchResults)

    suspend fun getGameDetails(bggId: Int): Result<BggGameDetails> =
        request("thing", mapOf("id" to bggId.toString(), "stats" to "1")) {
            parseGameDetails(it) ?: throw BggError.NotFound
        }

    suspend fun getGameDetailsBatch(bggIds: List<Int>): Result<List<BggGameDetails>> {
        if (bggIds.isEmpty()) return Result.success(emptyList())
        require(bggIds.size <= MAX_THING_IDS)
        return withContext(Dispatchers.Default) {
            request("thing", mapOf("id" to bggIds.joinToString(","), "stats" to "1"), ::parseGameDetailsBatch)
        }
    }

    suspend fun getHotGames(): Result<List<BggHotGame>> =
        request("hot", mapOf("type" to "boardgame"), ::parseHotGames)

    private suspend fun <T> request(
        endpoint: String,
        params: Map<String, String>,
        parse: (String) -> T
    ): Result<T> {
        val raw = settingsRepository.getBggApiToken()
        if (raw.isNullOrBlank()) {
            return Result.failure(
                if (settingsRepository.credentialsUnavailable) BggError.CredentialsUnavailable else BggError.NotConfigured
            )
        }
        val token = cleanBggToken(raw)
        if (!validBggToken(token)) return Result.failure(BggError.InvalidFormat)
        val xml = try {
            val response = httpClient.get("$BASE_URL/$endpoint") {
                header(HttpHeaders.UserAgent, USER_AGENT)
                header(HttpHeaders.Authorization, "Bearer $token")
                timeout { requestTimeoutMillis = 20_000 }
                url { params.forEach { (key, value) -> parameters.append(key, value) } }
            }
            if (!response.status.isSuccess() || response.status.value == 202) {
                return Result.failure(BggError.NetworkError(
                    status = response.status.value, api = true,
                    retryAfterMillis = retryAfterMillis(response.headers[HttpHeaders.RetryAfter])
                ))
            }
            response.bodyAsText()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return Result.failure(BggError.NetworkError(error, api = true))
        }

        // Some BGG errors arrive in a successful HTTP response. Never cache these as empty results.
        return try {
            val root = Xml.newPullParser().apply {
                setInput(StringReader(xml))
                nextTag()
            }
            if (root.name != "items" || root.nextTag() == XmlPullParser.START_TAG && root.name != "item") {
                return Result.failure(BggError.BadResponse)
            }
            Result.success(parse(xml))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: BggError) {
            Result.failure(error)
        } catch (_: Exception) {
            Result.failure(BggError.BadResponse)
        }
    }

    private fun parseHotGames(xml: String): List<BggHotGame> {
        val results = mutableListOf<BggHotGame>()
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))

        var eventType = parser.eventType
        var currentRank: Int? = null
        var currentId: Int? = null
        var currentName: String? = null
        var currentThumbnail: String? = null
        var currentYear: Int? = null

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "item" -> {
                            currentRank = parser.getAttributeValue(null, "rank")?.toIntOrNull()
                            currentId = parser.getAttributeValue(null, "id")?.toIntOrNull()
                            currentName = null
                            currentThumbnail = null
                            currentYear = null
                        }
                        "name" -> {
                            currentName = parser.getAttributeValue(null, "value")
                        }
                        "thumbnail" -> {
                            currentThumbnail = parser.getAttributeValue(null, "value")
                        }
                        "yearpublished" -> {
                            currentYear = parser.getAttributeValue(null, "value")?.toIntOrNull()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item" && currentRank != null && currentId != null && currentName != null) {
                        results.add(
                            BggHotGame(
                                rank = currentRank,
                                bggId = currentId,
                                name = currentName,
                                thumbnail = currentThumbnail,
                                yearPublished = currentYear
                            )
                        )
                    }
                }
            }
            eventType = parser.next()
        }

        return results
    }

    private fun parseSearchResults(xml: String): List<BggSearchResult> {
        val results = mutableListOf<BggSearchResult>()
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))

        var eventType = parser.eventType
        var currentId: Int? = null
        var currentName: String? = null
        var currentYear: Int? = null
        var currentIsExpansion: Boolean = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "item" -> {
                            currentId = parser.getAttributeValue(null, "id")?.toIntOrNull()
                            currentIsExpansion = parser.getAttributeValue(null, "type") == "boardgameexpansion"
                            currentName = null
                            currentYear = null
                        }
                        "name" -> {
                            if (parser.getAttributeValue(null, "type") == "primary") {
                                currentName = parser.getAttributeValue(null, "value")
                            }
                        }
                        "yearpublished" -> {
                            currentYear = parser.getAttributeValue(null, "value")?.toIntOrNull()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item" && currentId != null && currentName != null) {
                        results.add(
                            BggSearchResult(
                                id = currentId,
                                name = currentName,
                                yearPublished = currentYear,
                                isExpansion = currentIsExpansion
                            )
                        )
                    }
                }
            }
            eventType = parser.next()
        }

        return results
    }

    private fun parseGameDetails(xml: String): BggGameDetails? {
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))

        var eventType = parser.eventType
        var id: Int? = null
        var name: String? = null
        var yearPublished: Int? = null
        var rating: Double? = null
        var weight: Double? = null
        var minPlayers: Int? = null
        var maxPlayers: Int? = null
        var playingTime: Int? = null
        var minAge: Int? = null
        var thumbnailUrl: String? = null
        var imageUrl: String? = null
        var description: String? = null
        val categories = mutableListOf<String>()
        val mechanics = mutableListOf<String>()
        var inItem = false
        var isExpansion = false
        var parentBggId: Int? = null
        val expansionBggIds = mutableListOf<Int>()

        // For tracking best player count poll
        var inNumPlayersPoll = false
        var currentPollNumPlayers: Int? = null
        val bestVotesByPlayerCount = mutableMapOf<Int, Int>()

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "item" -> {
                            id = parser.getAttributeValue(null, "id")?.toIntOrNull()
                            isExpansion = parser.getAttributeValue(null, "type") == "boardgameexpansion"
                            inItem = true
                        }
                        "name" -> {
                            if (inItem && parser.getAttributeValue(null, "type") == "primary") {
                                name = parser.getAttributeValue(null, "value")
                            }
                        }
                        "yearpublished" -> {
                            if (inItem) {
                                yearPublished = parser.getAttributeValue(null, "value")?.toIntOrNull()
                            }
                        }
                        "minplayers" -> {
                            if (inItem) {
                                minPlayers = parser.getAttributeValue(null, "value")?.toIntOrNull()
                            }
                        }
                        "maxplayers" -> {
                            if (inItem) {
                                maxPlayers = parser.getAttributeValue(null, "value")?.toIntOrNull()
                            }
                        }
                        "playingtime" -> {
                            if (inItem) {
                                playingTime = parser.getAttributeValue(null, "value")?.toIntOrNull()
                            }
                        }
                        "minage" -> {
                            if (inItem) {
                                minAge = parser.getAttributeValue(null, "value")?.toIntOrNull()
                            }
                        }
                        "thumbnail" -> {
                            if (inItem) {
                                thumbnailUrl = parser.nextText()
                            }
                        }
                        "image" -> {
                            if (inItem) {
                                imageUrl = parser.nextText()
                            }
                        }
                        "description" -> {
                            if (inItem) {
                                val rawDescription = parser.nextText()
                                // Decode HTML entities like &mdash; &amp; etc.
                                description = Html.fromHtml(rawDescription, Html.FROM_HTML_MODE_LEGACY).toString()
                            }
                        }
                        "average" -> {
                            if (inItem) {
                                rating = parser.getAttributeValue(null, "value")?.toDoubleOrNull()
                            }
                        }
                        "averageweight" -> {
                            if (inItem) {
                                weight = parser.getAttributeValue(null, "value")?.toDoubleOrNull()
                            }
                        }
                        "link" -> {
                            if (inItem) {
                                val linkType = parser.getAttributeValue(null, "type")
                                val linkValue = parser.getAttributeValue(null, "value")
                                val linkId = parser.getAttributeValue(null, "id")?.toIntOrNull()
                                when (linkType) {
                                    "boardgamecategory" -> linkValue?.let { categories.add(it) }
                                    "boardgamemechanic" -> linkValue?.let { mechanics.add(it) }
                                    "boardgameexpansion" -> linkId?.let { expansionBggIds.add(it) }
                                    "boardgame" -> {
                                        // This is the parent game (only present if current item is an expansion)
                                        if (isExpansion && linkId != null) {
                                            parentBggId = linkId
                                        }
                                    }
                                }
                            }
                        }
                        "poll" -> {
                            if (inItem && parser.getAttributeValue(null, "name") == "suggested_numplayers") {
                                inNumPlayersPoll = true
                            }
                        }
                        "results" -> {
                            if (inNumPlayersPoll) {
                                // Handle "X+" format (e.g., "6+") by taking just the number
                                val numPlayersStr = parser.getAttributeValue(null, "numplayers")
                                currentPollNumPlayers = numPlayersStr?.replace("+", "")?.toIntOrNull()
                            }
                        }
                        "result" -> {
                            if (inNumPlayersPoll && currentPollNumPlayers != null) {
                                val voteType = parser.getAttributeValue(null, "value")
                                if (voteType == "Best") {
                                    val numVotes = parser.getAttributeValue(null, "numvotes")?.toIntOrNull() ?: 0
                                    bestVotesByPlayerCount[currentPollNumPlayers!!] = numVotes
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "item" -> inItem = false
                        "poll" -> inNumPlayersPoll = false
                        "results" -> currentPollNumPlayers = null
                    }
                }
            }
            eventType = parser.next()
        }

        // Find player count with most "Best" votes (minimum 1 vote to count)
        val bestPlayerCount = bestVotesByPlayerCount
            .filter { it.value > 0 }
            .maxByOrNull { it.value }
            ?.key

        return if (id != null && name != null) {
            BggGameDetails(
                id = id,
                name = name,
                yearPublished = yearPublished,
                rating = rating,
                weight = weight,
                minPlayers = minPlayers,
                maxPlayers = maxPlayers,
                bestPlayerCount = bestPlayerCount,
                playingTime = playingTime,
                minAge = minAge,
                thumbnailUrl = thumbnailUrl,
                imageUrl = imageUrl,
                description = description,
                categories = categories,
                mechanics = mechanics,
                isExpansion = isExpansion,
                parentBggId = parentBggId,
                expansionBggIds = expansionBggIds
            )
        } else {
            null
        }
    }

    /**
     * Parse multiple game details from a batch XML response.
     * The response contains multiple <item> elements, one per game.
     */
    private fun parseGameDetailsBatch(xml: String): List<BggGameDetails> {
        val results = mutableListOf<BggGameDetails>()
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))

        var eventType = parser.eventType
        var id: Int? = null
        var name: String? = null
        var yearPublished: Int? = null
        var rating: Double? = null
        var weight: Double? = null
        var minPlayers: Int? = null
        var maxPlayers: Int? = null
        var playingTime: Int? = null
        var minAge: Int? = null
        var thumbnailUrl: String? = null
        var imageUrl: String? = null
        var description: String? = null
        var categories = mutableListOf<String>()
        var mechanics = mutableListOf<String>()
        var inItem = false
        var isExpansion = false
        var parentBggId: Int? = null
        var expansionBggIds = mutableListOf<Int>()

        // For tracking best player count poll
        var inNumPlayersPoll = false
        var currentPollNumPlayers: Int? = null
        var bestVotesByPlayerCount = mutableMapOf<Int, Int>()

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "item" -> {
                            id = parser.getAttributeValue(null, "id")?.toIntOrNull()
                            isExpansion = parser.getAttributeValue(null, "type") == "boardgameexpansion"
                            inItem = true
                            // Reset per-item fields
                            name = null
                            yearPublished = null
                            rating = null
                            weight = null
                            minPlayers = null
                            maxPlayers = null
                            playingTime = null
                            minAge = null
                            thumbnailUrl = null
                            imageUrl = null
                            description = null
                            categories = mutableListOf()
                            mechanics = mutableListOf()
                            parentBggId = null
                            expansionBggIds = mutableListOf()
                            bestVotesByPlayerCount = mutableMapOf()
                        }
                        "name" -> {
                            if (inItem && parser.getAttributeValue(null, "type") == "primary") {
                                name = parser.getAttributeValue(null, "value")
                            }
                        }
                        "yearpublished" -> {
                            if (inItem) {
                                yearPublished = parser.getAttributeValue(null, "value")?.toIntOrNull()
                            }
                        }
                        "minplayers" -> {
                            if (inItem) {
                                minPlayers = parser.getAttributeValue(null, "value")?.toIntOrNull()
                            }
                        }
                        "maxplayers" -> {
                            if (inItem) {
                                maxPlayers = parser.getAttributeValue(null, "value")?.toIntOrNull()
                            }
                        }
                        "playingtime" -> {
                            if (inItem) {
                                playingTime = parser.getAttributeValue(null, "value")?.toIntOrNull()
                            }
                        }
                        "minage" -> {
                            if (inItem) {
                                minAge = parser.getAttributeValue(null, "value")?.toIntOrNull()
                            }
                        }
                        "thumbnail" -> {
                            if (inItem) {
                                thumbnailUrl = parser.nextText()
                            }
                        }
                        "image" -> {
                            if (inItem) {
                                imageUrl = parser.nextText()
                            }
                        }
                        "description" -> {
                            if (inItem) {
                                val rawDescription = parser.nextText()
                                description = Html.fromHtml(rawDescription, Html.FROM_HTML_MODE_LEGACY).toString()
                            }
                        }
                        "average" -> {
                            if (inItem) {
                                rating = parser.getAttributeValue(null, "value")?.toDoubleOrNull()
                            }
                        }
                        "averageweight" -> {
                            if (inItem) {
                                weight = parser.getAttributeValue(null, "value")?.toDoubleOrNull()
                            }
                        }
                        "link" -> {
                            if (inItem) {
                                val linkType = parser.getAttributeValue(null, "type")
                                val linkValue = parser.getAttributeValue(null, "value")
                                val linkId = parser.getAttributeValue(null, "id")?.toIntOrNull()
                                when (linkType) {
                                    "boardgamecategory" -> linkValue?.let { categories.add(it) }
                                    "boardgamemechanic" -> linkValue?.let { mechanics.add(it) }
                                    "boardgameexpansion" -> linkId?.let { expansionBggIds.add(it) }
                                    "boardgame" -> {
                                        if (isExpansion && linkId != null) {
                                            parentBggId = linkId
                                        }
                                    }
                                }
                            }
                        }
                        "poll" -> {
                            if (inItem && parser.getAttributeValue(null, "name") == "suggested_numplayers") {
                                inNumPlayersPoll = true
                            }
                        }
                        "results" -> {
                            if (inNumPlayersPoll) {
                                val numPlayersStr = parser.getAttributeValue(null, "numplayers")
                                currentPollNumPlayers = numPlayersStr?.replace("+", "")?.toIntOrNull()
                            }
                        }
                        "result" -> {
                            if (inNumPlayersPoll && currentPollNumPlayers != null) {
                                val voteType = parser.getAttributeValue(null, "value")
                                if (voteType == "Best") {
                                    val numVotes = parser.getAttributeValue(null, "numvotes")?.toIntOrNull() ?: 0
                                    bestVotesByPlayerCount[currentPollNumPlayers!!] = numVotes
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "item" -> {
                            if (id != null && name != null) {
                                val bestPlayerCount = bestVotesByPlayerCount
                                    .filter { it.value > 0 }
                                    .maxByOrNull { it.value }
                                    ?.key

                                results.add(
                                    BggGameDetails(
                                        id = id,
                                        name = name,
                                        yearPublished = yearPublished,
                                        rating = rating,
                                        weight = weight,
                                        minPlayers = minPlayers,
                                        maxPlayers = maxPlayers,
                                        bestPlayerCount = bestPlayerCount,
                                        playingTime = playingTime,
                                        minAge = minAge,
                                        thumbnailUrl = thumbnailUrl,
                                        imageUrl = imageUrl,
                                        description = description,
                                        categories = categories.toList(),
                                        mechanics = mechanics.toList(),
                                        isExpansion = isExpansion,
                                        parentBggId = parentBggId,
                                        expansionBggIds = expansionBggIds.toList()
                                    )
                                )
                            }
                            inItem = false
                        }
                        "poll" -> inNumPlayersPoll = false
                        "results" -> currentPollNumPlayers = null
                    }
                }
            }
            eventType = parser.next()
        }

        return results
    }
}
