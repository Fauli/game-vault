package ch.sbebe.boardgames.bgg

import android.util.Xml
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BggApi @Inject constructor(
    private val httpClient: HttpClient
) {
    companion object {
        private const val BASE_URL = "https://boardgamegeek.com/xmlapi2"
    }

    suspend fun searchGames(query: String): Result<List<BggSearchResult>> {
        return try {
            val response = httpClient.get("$BASE_URL/search") {
                url {
                    parameters.append("query", query)
                    parameters.append("type", "boardgame")
                }
            }

            if (!response.status.isSuccess()) {
                return Result.failure(BggError.NetworkError(null))
            }

            val xml = response.bodyAsText()
            val results = parseSearchResults(xml)
            Result.success(results)
        } catch (e: Exception) {
            Result.failure(BggError.NetworkError(e))
        }
    }

    suspend fun getGameDetails(bggId: Int): Result<BggGameDetails> {
        return try {
            val response = httpClient.get("$BASE_URL/thing") {
                url {
                    parameters.append("id", bggId.toString())
                    parameters.append("stats", "1")
                }
            }

            if (!response.status.isSuccess()) {
                return Result.failure(BggError.NetworkError(null))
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

    private fun parseSearchResults(xml: String): List<BggSearchResult> {
        val results = mutableListOf<BggSearchResult>()
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))

        var eventType = parser.eventType
        var currentId: Int? = null
        var currentName: String? = null
        var currentYear: Int? = null

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "item" -> {
                            currentId = parser.getAttributeValue(null, "id")?.toIntOrNull()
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
        var thumbnailUrl: String? = null
        var imageUrl: String? = null
        var description: String? = null
        var inItem = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "item" -> {
                            id = parser.getAttributeValue(null, "id")?.toIntOrNull()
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
                                description = parser.nextText()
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
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item") {
                        inItem = false
                    }
                }
            }
            eventType = parser.next()
        }

        return if (id != null && name != null) {
            BggGameDetails(
                id = id,
                name = name,
                yearPublished = yearPublished,
                rating = rating,
                weight = weight,
                minPlayers = minPlayers,
                maxPlayers = maxPlayers,
                playingTime = playingTime,
                thumbnailUrl = thumbnailUrl,
                imageUrl = imageUrl,
                description = description
            )
        } else {
            null
        }
    }
}
