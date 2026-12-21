package ch.sbebe.boardgames.bgg

import android.text.Html
import android.util.Log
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
        private const val TAG = "BggApi"
        private const val BASE_URL = "https://boardgamegeek.com/xmlapi2"
        private const val USER_AGENT = "GameVault/${BuildConfig.VERSION_NAME} (Android Board Game Inventory App)"
    }

    suspend fun searchGames(query: String): Result<List<BggSearchResult>> {
        return try {
            Log.d(TAG, "Searching BGG for: $query")
            val apiKey = settingsRepository.getBggApiToken()
            val response = httpClient.get("$BASE_URL/search") {
                header(HttpHeaders.UserAgent, USER_AGENT)
                apiKey?.let { header("Authorization", "Bearer $it") }
                url {
                    parameters.append("query", query)
                    parameters.append("type", "boardgame,boardgameexpansion")
                }
            }

            Log.d(TAG, "BGG response status: ${response.status}")

            if (!response.status.isSuccess()) {
                Log.e(TAG, "BGG request failed with status: ${response.status}")
                return Result.failure(BggError.NetworkError(Exception("HTTP ${response.status.value}")))
            }

            val xml = response.bodyAsText()
            Log.d(TAG, "BGG response length: ${xml.length}")
            val results = parseSearchResults(xml)
            Log.d(TAG, "Parsed ${results.size} results")
            Result.success(results)
        } catch (e: Exception) {
            Log.e(TAG, "BGG search error: ${e::class.simpleName}: ${e.message}", e)
            Result.failure(BggError.NetworkError(e))
        }
    }

    suspend fun getGameDetails(bggId: Int): Result<BggGameDetails> {
        return try {
            val apiKey = settingsRepository.getBggApiToken()
            val response = httpClient.get("$BASE_URL/thing") {
                header(HttpHeaders.UserAgent, USER_AGENT)
                apiKey?.let { header("Authorization", "Bearer $it") }
                url {
                    parameters.append("id", bggId.toString())
                    parameters.append("stats", "1")
                }
            }

            if (!response.status.isSuccess()) {
                return Result.failure(BggError.NetworkError(Exception("HTTP ${response.status.value}")))
            }

            val xml = response.bodyAsText()
            val details = parseGameDetails(xml)
            if (details != null) {
                Result.success(details)
            } else {
                Result.failure(BggError.NotFound)
            }
        } catch (e: Exception) {
            Result.failure(BggError.NetworkError(e))
        }
    }

    /**
     * Fetch details for multiple games in a single API call.
     * BGG API supports comma-separated IDs: /xmlapi2/thing?id=1,2,3,4,5&stats=1
     */
    suspend fun getGameDetailsBatch(bggIds: List<Int>): Result<List<BggGameDetails>> {
        if (bggIds.isEmpty()) {
            return Result.success(emptyList())
        }

        return try {
            Log.d(TAG, "Fetching batch details for ${bggIds.size} games")
            val apiKey = settingsRepository.getBggApiToken()
            val idsParam = bggIds.joinToString(",")
            val response = httpClient.get("$BASE_URL/thing") {
                header(HttpHeaders.UserAgent, USER_AGENT)
                apiKey?.let { header("Authorization", "Bearer $it") }
                url {
                    parameters.append("id", idsParam)
                    parameters.append("stats", "1")
                }
            }

            if (!response.status.isSuccess()) {
                Log.e(TAG, "BGG batch request failed with status: ${response.status}")
                return Result.failure(BggError.NetworkError(Exception("HTTP ${response.status.value}")))
            }

            val xml = response.bodyAsText()
            Log.d(TAG, "BGG batch response length: ${xml.length}")
            val details = parseGameDetailsBatch(xml)
            Log.d(TAG, "Parsed ${details.size} game details")
            Result.success(details)
        } catch (e: Exception) {
            Log.e(TAG, "BGG batch fetch error: ${e::class.simpleName}: ${e.message}", e)
            Result.failure(BggError.NetworkError(e))
        }
    }

    suspend fun getHotGames(): Result<List<BggHotGame>> {
        return try {
            Log.d(TAG, "Fetching BGG hot games")
            val apiKey = settingsRepository.getBggApiToken()
            val response = httpClient.get("$BASE_URL/hot") {
                header(HttpHeaders.UserAgent, USER_AGENT)
                apiKey?.let { header("Authorization", "Bearer $it") }
                url {
                    parameters.append("type", "boardgame")
                }
            }

            if (!response.status.isSuccess()) {
                Log.e(TAG, "BGG hot games request failed with status: ${response.status}")
                return Result.failure(BggError.NetworkError(Exception("HTTP ${response.status.value}")))
            }

            val xml = response.bodyAsText()
            Log.d(TAG, "BGG hot response length: ${xml.length}")
            val results = parseHotGames(xml)
            Log.d(TAG, "Parsed ${results.size} hot games")
            Result.success(results)
        } catch (e: Exception) {
            Log.e(TAG, "BGG hot games error: ${e::class.simpleName}: ${e.message}", e)
            Result.failure(BggError.NetworkError(e))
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
