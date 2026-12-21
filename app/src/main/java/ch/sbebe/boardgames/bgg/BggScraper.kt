package ch.sbebe.boardgames.bgg

import android.util.Log
import kotlinx.coroutines.CancellationException
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class BggSearchResponse(
    val items: List<BggSearchItem> = emptyList()
)

@Serializable
private data class BggSearchItem(
    val objectid: String,
    val subtype: String? = null,
    val name: String,
    val yearpublished: Int? = null,
    val href: String? = null
)

/**
 * Web scraper for BoardGameGeek as a fallback when API token is not available.
 * Uses BGG's internal JSON API endpoints.
 */
@Singleton
class BggScraper @Inject constructor(
    private val httpClient: HttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private const val TAG = "BggScraper"
        private const val BASE_URL = "https://boardgamegeek.com"
        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    }

    /**
     * Search for games using BGG's internal JSON API.
     */
    suspend fun searchGames(query: String): Result<List<BggSearchResult>> {
        return try {
            Log.d(TAG, "Searching BGG for: $query")
            val encodedQuery = java.net.URLEncoder.encode(query, "UTF-8")
            val url = "$BASE_URL/geeksearch.php?action=search&objecttype=boardgame&q=$encodedQuery"

            val response = httpClient.get(url) {
                header(HttpHeaders.UserAgent, USER_AGENT)
                header(HttpHeaders.Accept, "application/json")
            }

            if (!response.status.isSuccess()) {
                Log.e(TAG, "Search request failed with status: ${response.status}")
                return Result.failure(BggError.NetworkError(status = response.status.value))
            }

            val responseText = response.bodyAsText()
            Log.d(TAG, "Received response, length: ${responseText.length}")

            val searchResponse = json.decodeFromString<BggSearchResponse>(responseText)
            val results = searchResponse.items
                .filter { it.subtype == "boardgame" || it.subtype == "boardgameexpansion" }
                .mapNotNull { item ->
                    item.objectid.toIntOrNull()?.let { id ->
                        BggSearchResult(
                            id = id,
                            name = item.name,
                            yearPublished = item.yearpublished,
                            isExpansion = item.subtype == "boardgameexpansion",
                            gamePath = item.href
                        )
                    }
                }
                .take(20)

            Log.d(TAG, "Found ${results.size} search results")
            Result.success(results)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Result.failure(if (e is java.io.IOException) BggError.NetworkError(e) else BggError.BadResponse)
        }
    }

    /**
     * Get game details by scraping the BGG game page for embedded JSON data.
     */
    suspend fun getGameDetails(bggId: Int, gamePath: String? = null): Result<BggGameDetails> {
        return try {
            Log.d(TAG, "Fetching BGG game details for ID: $bggId")
            // Prefer the canonical path returned by search, restricted to this game on BGG.
            val path = gamePath?.takeIf { it.matches(Regex("/boardgame(?:expansion)?/$bggId/[a-zA-Z0-9-]+")) }
                ?: "/boardgame/$bggId"
            val url = BASE_URL + path

            val response = httpClient.get(url) {
                header(HttpHeaders.UserAgent, USER_AGENT)
                header(HttpHeaders.Accept, "text/html")
            }

            if (!response.status.isSuccess()) {
                Log.e(TAG, "Details request failed with status: ${response.status}")
                return Result.failure(BggError.NetworkError(
                    status = response.status.value,
                    retryAfterMillis = retryAfterMillis(response.headers[HttpHeaders.RetryAfter])
                ))
            }

            val html = response.bodyAsText()
            Log.d(TAG, "Received HTML response, length: ${html.length}")

            val details = parseHtmlGameDetails(bggId, html)

            if (details != null) {
                Log.d(TAG, "Parsed game details: ${details.name}")
                Result.success(details)
            } else {
                Log.e(TAG, "Failed to parse game details")
                Result.failure(BggError.BadResponse)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Result.failure(if (e is java.io.IOException) BggError.NetworkError(e) else BggError.BadResponse)
        }
    }

    private fun parseHtmlGameDetails(bggId: Int, html: String): BggGameDetails? {
        try {
            // Look for GEEK.geekitemPreload which contains game data as JSON
            // The JSON is complex with nested objects, so we extract specific fields directly from HTML
            val preloadStart = html.indexOf("GEEK.geekitemPreload")
            if (preloadStart != -1) {
                // Extract a larger chunk to capture all data (the actual values are deep in the JSON)
                val chunkEnd = minOf(html.length, preloadStart + 50000)
                val chunk = html.substring(preloadStart, chunkEnd)
                Log.d(TAG, "Found geekitemPreload, chunk size: ${chunk.length}")
                return parseGeekItemChunk(bggId, chunk, html)
            }

            // Fallback: extract from meta tags and page content
            Log.d(TAG, "No geekitemPreload found, using meta tag fallback")
            return parseMetaTagDetails(bggId, html)
        } catch (e: Exception) {
            Log.e(TAG, "HTML parsing error: ${e.message}", e)
            return null
        }
    }

    private fun parseGeekItemChunk(bggId: Int, chunk: String, fullHtml: String): BggGameDetails? {
        try {
            // Extract name from og:title (more reliable)
            val namePattern = Regex("""<meta\s+property="og:title"\s+content="([^"]+)"""")
            val fullTitle = namePattern.find(fullHtml)?.groupValues?.get(1)?.let { decodeHtmlEntities(it) }
            val name = fullTitle?.replace(Regex("""\s*\(\d{4}\)\s*$"""), "")?.trim()
                ?: return null

            // Extract year - BGG format is "yearpublished":"1995" (string value)
            val yearPattern = Regex(""""yearpublished"\s*:\s*"(\d{4})"""")
            val yearPublished = yearPattern.find(chunk)?.groupValues?.get(1)?.toIntOrNull()

            // Extract players - format is "minplayers":"3"
            val minPlayersPattern = Regex(""""minplayers"\s*:\s*"(\d+)"""")
            val maxPlayersPattern = Regex(""""maxplayers"\s*:\s*"(\d+)"""")
            val minPlayers = minPlayersPattern.find(chunk)?.groupValues?.get(1)?.toIntOrNull()
            val maxPlayers = maxPlayersPattern.find(chunk)?.groupValues?.get(1)?.toIntOrNull()

            // Extract playing time - format is "maxplaytime":"120"
            val maxPlaytimePattern = Regex(""""maxplaytime"\s*:\s*"(\d+)"""")
            val playingTime = maxPlaytimePattern.find(chunk)?.groupValues?.get(1)?.toIntOrNull()

            // Extract minimum age - format is "minage":"14"
            val minAgePattern = Regex(""""minage"\s*:\s*"(\d+)"""")
            val minAge = minAgePattern.find(chunk)?.groupValues?.get(1)?.toIntOrNull()

            // Extract rating - format is "average":"7.09144"
            val ratingPattern = Regex(""""average"\s*:\s*"([\d.]+)"""")
            val rating = ratingPattern.find(chunk)?.groupValues?.get(1)?.toDoubleOrNull()

            // Extract weight - format is "avgweight":"2.2845"
            val weightPattern = Regex(""""avgweight"\s*:\s*"([\d.]+)"""")
            val weight = weightPattern.find(chunk)?.groupValues?.get(1)?.toDoubleOrNull()

            // Extract image from og:image
            val imagePattern = Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""")
            val imageUrl = imagePattern.find(fullHtml)?.groupValues?.get(1)

            // Extract categories and mechanics from the links section in HTML
            val categories = extractLinksFromHtml(fullHtml, "boardgamecategory")
            val mechanics = extractLinksFromHtml(fullHtml, "boardgamemechanic")

            // Extract best player count from poll data
            val bestPlayerCount = extractBestPlayerCount(chunk)

            // Extract expansion info - check if item type is boardgameexpansion
            val subtypePattern = Regex(""""subtype"\s*:\s*"(boardgame|boardgameexpansion)"""")
            val subtype = subtypePattern.find(chunk)?.groupValues?.get(1)
            val isExpansion = subtype == "boardgameexpansion"

            // Extract parent game ID (if this is an expansion)
            val parentBggId = if (isExpansion) {
                extractLinkIdsFromHtml(fullHtml, "boardgame").firstOrNull()
            } else null

            // Extract expansion IDs (if this is a base game)
            val expansionBggIds = if (!isExpansion) {
                extractLinkIdsFromHtml(fullHtml, "boardgameexpansion")
            } else emptyList()

            Log.d(TAG, "Parsed chunk - name: $name, year: $yearPublished, rating: $rating, weight: $weight, players: $minPlayers-$maxPlayers, best: $bestPlayerCount, time: $playingTime, minAge: $minAge, isExpansion: $isExpansion, parentBggId: $parentBggId, expansions: ${expansionBggIds.size}, categories: ${categories.size}, mechanics: ${mechanics.size}")

            return BggGameDetails(
                id = bggId,
                name = name,
                yearPublished = yearPublished,
                rating = rating,
                weight = weight,
                minPlayers = minPlayers,
                maxPlayers = maxPlayers,
                bestPlayerCount = bestPlayerCount,
                playingTime = playingTime,
                minAge = minAge,
                thumbnailUrl = imageUrl,
                imageUrl = imageUrl,
                description = pageDescription(fullHtml),
                categories = categories,
                mechanics = mechanics,
                isExpansion = isExpansion,
                parentBggId = parentBggId,
                expansionBggIds = expansionBggIds
            )
        } catch (e: Exception) {
            Log.e(TAG, "Chunk parsing error: ${e.message}", e)
            return null
        }
    }

    /**
     * Extract the best player count from the userplayers poll in the embedded JSON.
     * BGG format: "polls":{"userplayers":{"best":[{"min":4,"max":4}],...}}
     */
    private fun extractBestPlayerCount(chunk: String): Int? {
        try {
            // First find the userplayers section to avoid matching "best" elsewhere
            // Must include colon to find the actual data, not just a reference
            val userPlayersStart = chunk.indexOf("\"userplayers\":{")
            if (userPlayersStart == -1) {
                Log.d(TAG, "No userplayers section found")
                return null
            }

            // Extract just the userplayers section (next ~500 chars should be enough)
            val userPlayersEnd = minOf(chunk.length, userPlayersStart + 500)
            val userPlayersChunk = chunk.substring(userPlayersStart, userPlayersEnd)
            Log.d(TAG, "userplayers chunk: ${userPlayersChunk.take(200)}")

            // Look for best player count: "best":[{"min":X,"max":X}]
            val bestPattern = Regex(""""best":\[?\{?"min":(\d+),"max":(\d+)""")
            val match = bestPattern.find(userPlayersChunk)

            if (match != null) {
                val min = match.groupValues[1].toIntOrNull()
                val max = match.groupValues[2].toIntOrNull()
                Log.d(TAG, "Found best player count: min=$min, max=$max")
                // If min == max, that's the best count. Otherwise return min as a reasonable choice.
                return if (min == max) min else min
            }

            Log.d(TAG, "No best pattern match in userplayers section")
            return null
        } catch (e: Exception) {
            Log.e(TAG, "Error extracting best player count: ${e.message}")
            return null
        }
    }

    /**
     * Extract category or mechanic links from the BGG HTML page.
     * BGG embeds these in the page as links with specific hrefs like /boardgamecategory/1234/name
     */
    private fun extractLinksFromHtml(html: String, linkType: String): List<String> {
        val results = mutableListOf<String>()
        try {
            // Pattern matches links like: <a href="/boardgamecategory/1029/negotiation">Negotiation</a>
            // or in the geekitemPreload JSON: "links":{"boardgamecategory":[{"name":"Negotiation",...}]}

            // First try to extract from the links JSON structure
            val linksStart = html.indexOf("\"$linkType\":[")
            if (linksStart != -1) {
                val linksEnd = html.indexOf("]", linksStart)
                if (linksEnd != -1) {
                    val linksSection = html.substring(linksStart, linksEnd + 1)
                    // Extract names from the JSON array
                    val namePattern = Regex(""""name"\s*:\s*"([^"]+)"""")
                    namePattern.findAll(linksSection).forEach { match ->
                        val name = decodeHtmlEntities(match.groupValues[1])
                        if (name.isNotBlank() && name !in results) {
                            results.add(name)
                        }
                    }
                }
            }

            // Fallback: extract from HTML links if JSON extraction didn't find any
            if (results.isEmpty()) {
                val linkPattern = Regex("""<a\s+href="/$linkType/\d+/[^"]*"[^>]*>([^<]+)</a>""", RegexOption.IGNORE_CASE)
                linkPattern.findAll(html).forEach { match ->
                    val name = decodeHtmlEntities(match.groupValues[1]).trim()
                    if (name.isNotBlank() && name !in results) {
                        results.add(name)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error extracting $linkType links: ${e.message}")
        }
        return results
    }

    /**
     * Extract BGG IDs from links of a specific type (e.g., boardgame, boardgameexpansion).
     * Used to find parent game ID or expansion IDs.
     */
    private fun extractLinkIdsFromHtml(html: String, linkType: String): List<Int> {
        val results = mutableListOf<Int>()
        try {
            // First try to extract from the links JSON structure
            // Format: "boardgame":[{"objectid":"1234",...},...]
            val linksStart = html.indexOf("\"$linkType\":[")
            if (linksStart != -1) {
                val linksEnd = html.indexOf("]", linksStart)
                if (linksEnd != -1) {
                    val linksSection = html.substring(linksStart, linksEnd + 1)
                    // Extract objectid from the JSON array
                    val idPattern = Regex(""""objectid"\s*:\s*"(\d+)"""")
                    idPattern.findAll(linksSection).forEach { match ->
                        match.groupValues[1].toIntOrNull()?.let { id ->
                            if (id !in results) {
                                results.add(id)
                            }
                        }
                    }
                }
            }

            // Fallback: extract from HTML links if JSON extraction didn't find any
            if (results.isEmpty()) {
                val linkPattern = Regex("""<a\s+href="/$linkType/(\d+)/[^"]*"""", RegexOption.IGNORE_CASE)
                linkPattern.findAll(html).forEach { match ->
                    match.groupValues[1].toIntOrNull()?.let { id ->
                        if (id !in results) {
                            results.add(id)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error extracting $linkType link IDs: ${e.message}")
        }
        return results
    }

    private fun parseMetaTagDetails(bggId: Int, html: String): BggGameDetails? {
        // Extract name from og:title
        val namePattern = Regex("""<meta\s+property="og:title"\s+content="([^"]+)"""")
        val fullTitle = namePattern.find(html)?.groupValues?.get(1)?.let { decodeHtmlEntities(it) }
        val name = fullTitle?.replace(Regex("""\s*\(\d{4}\)\s*$"""), "")?.trim()
            ?: return null

        // Extract year from title
        val yearPattern = Regex("""\((\d{4})\)""")
        val yearPublished = yearPattern.find(fullTitle)?.groupValues?.get(1)?.toIntOrNull()

        // Extract image from og:image
        val imagePattern = Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""")
        val imageUrl = imagePattern.find(html)?.groupValues?.get(1)

        // Try to extract categories and mechanics even in fallback mode
        val categories = extractLinksFromHtml(html, "boardgamecategory")
        val mechanics = extractLinksFromHtml(html, "boardgamemechanic")

        // Check if URL indicates this is an expansion
        val isExpansion = html.contains("/boardgameexpansion/$bggId")

        // Extract parent and expansion links
        val parentBggId = if (isExpansion) {
            extractLinkIdsFromHtml(html, "boardgame").firstOrNull()
        } else null
        val expansionBggIds = if (!isExpansion) {
            extractLinkIdsFromHtml(html, "boardgameexpansion")
        } else emptyList()

        Log.d(TAG, "Parsed meta tags - name: $name, year: $yearPublished, image: ${imageUrl?.take(50)}, isExpansion: $isExpansion, categories: ${categories.size}, mechanics: ${mechanics.size}")

        return BggGameDetails(
            id = bggId,
            name = name,
            yearPublished = yearPublished,
            rating = null,
            weight = null,
            minPlayers = null,
            maxPlayers = null,
            bestPlayerCount = null,
            playingTime = null,
            minAge = null,
            thumbnailUrl = imageUrl,
            imageUrl = imageUrl,
            description = pageDescription(html),
            categories = categories,
            mechanics = mechanics,
            isExpansion = isExpansion,
            parentBggId = parentBggId,
            expansionBggIds = expansionBggIds
        )
    }

    private fun pageDescription(html: String): String? =
        Regex("""<meta\s+(?:property|name)="(?:og:)?description"\s+content="([^"]+)"""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.let(::decodeHtmlEntities)?.trim()?.ifBlank { null }

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
            .replace(Regex("&#(\\d+);")) { match ->
                match.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: match.value
            }
    }

    /**
     * Get hot/trending games by scraping BGG's top ranked games page.
     * The /browse/boardgame page is server-rendered and contains the top games in HTML tables.
     * Note: This returns top-ranked games, not the "hotness" list (which requires the XML API).
     */
    suspend fun getHotGames(): Result<List<BggHotGame>> {
        return try {
            Log.d(TAG, "Fetching BGG top games via scraper")
            // Use the browse page which is server-rendered (unlike /hotness which is JS-rendered)
            val url = "$BASE_URL/browse/boardgame"

            val response = httpClient.get(url) {
                header(HttpHeaders.UserAgent, USER_AGENT)
                header(HttpHeaders.Accept, "text/html")
            }

            if (!response.status.isSuccess()) {
                Log.e(TAG, "Top games request failed with status: ${response.status}")
                return Result.failure(BggError.NetworkError(status = response.status.value))
            }

            val html = response.bodyAsText()
            Log.d(TAG, "Received HTML response, length: ${html.length}")

            val hotGames = parseTopGamesFromHtml(html)
            Log.d(TAG, "Parsed ${hotGames.size} top games")
            Result.success(hotGames)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Result.failure(if (e is java.io.IOException) BggError.NetworkError(e) else BggError.BadResponse)
        }
    }

    /**
     * Parse top games from the BGG browse page HTML.
     * Format: <tr> with rank, thumbnail, game link with ID, title, year, and ratings
     */
    private fun parseTopGamesFromHtml(html: String): List<BggHotGame> {
        val results = mutableListOf<BggHotGame>()
        var currentRank = 0

        try {
            // Split by table rows
            val rows = html.split(Regex("<tr[^>]*>", RegexOption.IGNORE_CASE))
            Log.d(TAG, "Found ${rows.size} potential rows")

            for (row in rows) {
                // Skip rows that don't contain a boardgame link
                if (!row.contains("/boardgame/")) continue

                // Extract game ID and name from the primary link (the one with the game title)
                // Look for the pattern: <a href="/boardgame/ID/slug">Game Name</a>
                val gameMatch = Regex(
                    """<a\s[^>]*href="/boardgame/(\d+)/([^"]*)"[^>]*>\s*([^<]+?)\s*</a>""",
                    RegexOption.IGNORE_CASE
                ).find(row)

                if (gameMatch == null) continue

                val bggId = gameMatch.groupValues[1].toIntOrNull() ?: continue
                val name = decodeHtmlEntities(gameMatch.groupValues[3].trim())

                if (name.isBlank()) continue

                // Increment rank for each valid game found
                currentRank++

                // Extract thumbnail - look for geekdo-images URL
                val thumbnailMatch = Regex(
                    """src="(https?://cf\.geekdo-images\.com[^"]+)"""",
                    RegexOption.IGNORE_CASE
                ).find(row)
                val thumbnail = thumbnailMatch?.groupValues?.get(1)

                // Extract year - usually in parentheses like (2018)
                val yearMatch = Regex("""\((\d{4})\)""").find(row)
                val year = yearMatch?.groupValues?.get(1)?.toIntOrNull()

                results.add(
                    BggHotGame(
                        rank = currentRank,
                        bggId = bggId,
                        name = name,
                        thumbnail = thumbnail,
                        yearPublished = year,
                        gamePath = "/boardgame/$bggId/${gameMatch.groupValues[2]}"
                    )
                )
                Log.d(TAG, "Parsed game: #$currentRank - $name (ID: $bggId, year: $year)")

                // Stop after 50 games
                if (results.size >= 50) break
            }

            Log.d(TAG, "Total games parsed: ${results.size}")
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing top games HTML: ${e.message}", e)
        }
        return results
    }
}
