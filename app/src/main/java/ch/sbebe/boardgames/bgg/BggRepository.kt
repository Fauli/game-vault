package ch.sbebe.boardgames.bgg

import android.util.Log
import ch.sbebe.boardgames.data.local.BggCacheDao
import ch.sbebe.boardgames.data.local.entity.BggCacheEntity
import ch.sbebe.boardgames.data.local.entity.BggSearchCacheEntity
import ch.sbebe.boardgames.data.settings.BggDataSource
import ch.sbebe.boardgames.data.settings.SettingsRepository
import ch.sbebe.boardgames.util.NetworkMonitor
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

data class BggMatch(
    val searchResult: BggSearchResult,
    val matchScore: Double
)

/**
 * Match result with enriched data (thumbnail, rating, player count, etc.)
 */
data class BggEnrichedMatch(
    val enrichedResult: BggEnrichedSearchResult,
    val matchScore: Double
)

@Serializable
private data class CachedSearchResult(
    val id: Int,
    val name: String,
    val yearPublished: Int?,
    val isExpansion: Boolean = false
)

@Singleton
class BggRepository @Inject constructor(
    private val bggApi: BggApi,
    private val bggScraper: BggScraper,
    private val bggCacheDao: BggCacheDao,
    private val networkMonitor: NetworkMonitor,
    private val settingsRepository: SettingsRepository
) {
    private val json = Json { ignoreUnknownKeys = true }

    // In-memory cache for hot games (1 hour TTL)
    private var cachedHotGames: List<BggHotGame>? = null
    private var hotGamesCacheTime: Long = 0
    private val hotGamesCacheTtl = 60 * 60 * 1000L // 1 hour

    private fun shouldUseScraper(): Boolean {
        val source = settingsRepository.getBggDataSource()
        Log.d(TAG, "BGG data source: $source, shouldUseScraper: ${source == BggDataSource.SCRAPER}")
        return source == BggDataSource.SCRAPER
    }

    suspend fun searchAndMatch(title: String): Result<List<BggMatch>> {
        Log.d(TAG, "searchAndMatch called with title: $title")
        val normalizedQuery = normalizeTitle(title)

        // Check cache first - only use if we have actual results
        val cachedSearch = bggCacheDao.getCachedSearchResults(normalizedQuery)
        if (cachedSearch != null && !cachedSearch.isExpired()) {
            val cachedResults = parseCachedResults(cachedSearch.resultsJson)
            if (cachedResults.isNotEmpty()) {
                Log.d(TAG, "Returning ${cachedResults.size} cached results")
                return Result.success(
                    cachedResults.map { result ->
                        BggMatch(
                            searchResult = result,
                            matchScore = calculateMatchScore(title, result.name)
                        )
                    }.sortedByDescending { it.matchScore }
                )
            } else {
                Log.d(TAG, "Cache exists but is empty, fetching from network")
            }
        }

        // If offline and no valid cache, return error
        if (!networkMonitor.isCurrentlyOnline()) {
            Log.d(TAG, "Offline and no valid cache")
            return Result.failure(BggError.NetworkError(Exception("No internet connection and no cached results")))
        }

        // Fetch from network using configured data source
        Log.d(TAG, "Fetching from network, using scraper: ${shouldUseScraper()}")
        val searchResult = if (shouldUseScraper()) {
            Log.d(TAG, "Using BggScraper")
            bggScraper.searchGames(title)
        } else {
            Log.d(TAG, "Using BggApi")
            bggApi.searchGames(title)
        }
        Log.d(TAG, "Search result: $searchResult")

        // Only cache non-empty results
        searchResult.onSuccess { results ->
            if (results.isNotEmpty()) {
                Log.d(TAG, "Caching ${results.size} results")
                val resultsJson = json.encodeToString(
                    results.map { CachedSearchResult(it.id, it.name, it.yearPublished, it.isExpansion) }
                )
                bggCacheDao.insertSearchCache(
                    BggSearchCacheEntity(
                        normalizedQuery = normalizedQuery,
                        resultsJson = resultsJson
                    )
                )
            } else {
                Log.d(TAG, "Not caching empty results")
            }
        }

        return searchResult.map { results ->
            results.map { result ->
                BggMatch(
                    searchResult = result,
                    matchScore = calculateMatchScore(title, result.name)
                )
            }.sortedByDescending { it.matchScore }
        }
    }

    /**
     * Search BGG and return enriched results with thumbnails and metadata.
     * Uses batch fetching to minimize API calls:
     * 1. Perform search (returns basic results)
     * 2. Check cache for each result
     * 3. Batch-fetch uncached details in a single API call
     * 4. Return enriched results
     */
    suspend fun searchAndEnrich(query: String): Result<List<BggEnrichedMatch>> {
        Log.d(TAG, "searchAndEnrich called with query: $query")

        // First perform the regular search
        val searchResult = searchAndMatch(query)

        return searchResult.fold(
            onSuccess = { matches ->
                if (matches.isEmpty()) {
                    return Result.success(emptyList())
                }

                // Take top 10 results for enrichment
                val topMatches = matches.take(10)
                val bggIds = topMatches.map { it.searchResult.id }

                // Check cache for each result
                val cachedDetails = mutableMapOf<Int, BggGameDetails>()
                val uncachedIds = mutableListOf<Int>()

                for (bggId in bggIds) {
                    val cached = bggCacheDao.getCachedGameDetails(bggId)
                    if (cached != null && !cached.isExpired()) {
                        cachedDetails[bggId] = cached.toGameDetails()
                    } else {
                        uncachedIds.add(bggId)
                    }
                }

                Log.d(TAG, "Found ${cachedDetails.size} cached, ${uncachedIds.size} need fetching")

                // Batch-fetch uncached details if online
                if (uncachedIds.isNotEmpty() && networkMonitor.isCurrentlyOnline()) {
                    val batchResult = if (shouldUseScraper()) {
                        // Scraper doesn't support batch fetch, fetch individually
                        val fetchedDetails = mutableListOf<BggGameDetails>()
                        for (id in uncachedIds) {
                            bggScraper.getGameDetails(id).onSuccess { details ->
                                fetchedDetails.add(details)
                                bggCacheDao.insertGameCache(details.toCacheEntity())
                            }
                        }
                        Result.success(fetchedDetails)
                    } else {
                        bggApi.getGameDetailsBatch(uncachedIds)
                    }

                    batchResult.onSuccess { detailsList ->
                        for (details in detailsList) {
                            cachedDetails[details.id] = details
                            // Cache the fetched details
                            bggCacheDao.insertGameCache(details.toCacheEntity())
                        }
                    }
                }

                // Build enriched results
                val enrichedMatches = topMatches.map { match ->
                    val details = cachedDetails[match.searchResult.id]
                    val enrichedResult = if (details != null) {
                        BggEnrichedSearchResult.fromDetails(details)
                    } else {
                        BggEnrichedSearchResult.fromSearchResult(match.searchResult)
                    }
                    BggEnrichedMatch(
                        enrichedResult = enrichedResult,
                        matchScore = match.matchScore
                    )
                }

                Result.success(enrichedMatches.sortedByDescending { it.matchScore })
            },
            onFailure = { error ->
                Result.failure(error)
            }
        )
    }

    suspend fun getGameDetails(bggId: Int, forceRefresh: Boolean = false): Result<BggGameDetails> {
        // Check cache first (unless forcing refresh)
        val cached = bggCacheDao.getCachedGameDetails(bggId)
        if (!forceRefresh) {
            // Return cache only if not expired AND has bestPlayerCount AND has minAge
            if (cached != null && !cached.isExpired() && cached.bestPlayerCount != null && cached.minAge != null) {
                return Result.success(cached.toGameDetails())
            }
        }

        // If offline and no valid cache, return error
        if (!networkMonitor.isCurrentlyOnline()) {
            // Return expired cache if available
            if (cached != null) {
                return Result.success(cached.toGameDetails())
            }
            return Result.failure(BggError.NetworkError(Exception("No internet connection and no cached data")))
        }

        // Fetch from network using configured data source
        val result = if (shouldUseScraper()) {
            bggScraper.getGameDetails(bggId)
        } else {
            bggApi.getGameDetails(bggId)
        }

        // Cache the result
        result.onSuccess { details ->
            bggCacheDao.insertGameCache(details.toCacheEntity())
        }

        return result
    }

    suspend fun getHotGames(forceRefresh: Boolean = false): Result<List<BggHotGame>> {
        // Check in-memory cache first
        if (!forceRefresh && cachedHotGames != null) {
            val cacheAge = System.currentTimeMillis() - hotGamesCacheTime
            if (cacheAge < hotGamesCacheTtl) {
                Log.d(TAG, "Returning ${cachedHotGames!!.size} cached hot games")
                return Result.success(cachedHotGames!!)
            }
        }

        // If offline and we have any cached data, return it
        if (!networkMonitor.isCurrentlyOnline()) {
            if (cachedHotGames != null) {
                Log.d(TAG, "Offline, returning stale cached hot games")
                return Result.success(cachedHotGames!!)
            }
            return Result.failure(BggError.NetworkError(Exception("No internet connection")))
        }

        // Fetch from network using configured data source
        Log.d(TAG, "Fetching hot games from network, using scraper: ${shouldUseScraper()}")
        val result = if (shouldUseScraper()) {
            bggScraper.getHotGames()
        } else {
            bggApi.getHotGames()
        }

        // Cache the result
        result.onSuccess { games ->
            cachedHotGames = games
            hotGamesCacheTime = System.currentTimeMillis()
            Log.d(TAG, "Cached ${games.size} hot games")
        }

        return result
    }

    private fun parseCachedResults(json: String): List<BggSearchResult> {
        return try {
            this.json.decodeFromString<List<CachedSearchResult>>(json).map {
                BggSearchResult(it.id, it.name, it.yearPublished, it.isExpansion)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun BggCacheEntity.toGameDetails(): BggGameDetails {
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
            thumbnailUrl = thumbnailUrl,
            imageUrl = imageUrl,
            description = description,
            categories = categoriesJson?.let {
                try { json.decodeFromString<List<String>>(it) }
                catch (e: Exception) { emptyList() }
            } ?: emptyList(),
            mechanics = mechanicsJson?.let {
                try { json.decodeFromString<List<String>>(it) }
                catch (e: Exception) { emptyList() }
            } ?: emptyList(),
            isExpansion = isExpansion,
            parentBggId = parentBggId,
            expansionBggIds = emptyList()  // Not cached, fetched on demand
        )
    }

    private fun BggGameDetails.toCacheEntity(): BggCacheEntity {
        return BggCacheEntity(
            bggId = id,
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
            categoriesJson = if (categories.isNotEmpty()) json.encodeToString(categories) else null,
            mechanicsJson = if (mechanics.isNotEmpty()) json.encodeToString(mechanics) else null,
            isExpansion = isExpansion,
            parentBggId = parentBggId
        )
    }

    suspend fun clearExpiredCache() {
        val gameExpirationTime = System.currentTimeMillis() - BggCacheEntity.CACHE_TTL_MS
        val searchExpirationTime = System.currentTimeMillis() - BggSearchCacheEntity.CACHE_TTL_MS
        bggCacheDao.deleteExpiredGameCache(gameExpirationTime)
        bggCacheDao.deleteExpiredSearchCache(searchExpirationTime)
    }

    suspend fun clearAllCache() {
        bggCacheDao.clearAllGameCache()
        bggCacheDao.clearAllSearchCache()
    }

    fun calculateMatchScore(query: String, candidate: String): Double {
        val normalizedQuery = normalizeTitle(query)
        val normalizedCandidate = normalizeTitle(candidate)

        // Exact match
        if (normalizedQuery == normalizedCandidate) {
            return 1.0
        }

        // Calculate token-based similarity (Jaccard)
        val queryTokens = normalizedQuery.split(" ").filter { it.isNotBlank() }.toSet()
        val candidateTokens = normalizedCandidate.split(" ").filter { it.isNotBlank() }.toSet()

        if (queryTokens.isEmpty() || candidateTokens.isEmpty()) {
            return 0.0
        }

        val intersection = queryTokens.intersect(candidateTokens).size
        val union = queryTokens.union(candidateTokens).size

        val jaccardScore = intersection.toDouble() / union.toDouble()

        // Bonus for prefix match
        val prefixBonus = if (normalizedCandidate.startsWith(normalizedQuery) ||
                              normalizedQuery.startsWith(normalizedCandidate)) {
            0.1
        } else {
            0.0
        }

        // Bonus for containing all query tokens
        val containsAllBonus = if (queryTokens.all { it in candidateTokens }) {
            0.15
        } else {
            0.0
        }

        return (jaccardScore + prefixBonus + containsAllBonus).coerceAtMost(1.0)
    }

    companion object {
        private const val TAG = "BggRepository"

        fun normalizeTitle(title: String): String {
            return title
                .lowercase()
                .replace(Regex("[^a-z0-9\\s]"), " ")  // Remove punctuation
                .replace(Regex("\\s+"), " ")          // Collapse whitespace
                .trim()
        }
    }
}
