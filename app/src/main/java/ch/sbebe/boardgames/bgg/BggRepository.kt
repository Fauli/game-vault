package ch.sbebe.boardgames.bgg

import javax.inject.Inject
import javax.inject.Singleton

data class BggMatch(
    val searchResult: BggSearchResult,
    val matchScore: Double
)

@Singleton
class BggRepository @Inject constructor(
    private val bggApi: BggApi
) {
    suspend fun searchAndMatch(title: String): Result<List<BggMatch>> {
        val searchResult = bggApi.searchGames(title)

        return searchResult.map { results ->
            results.map { result ->
                BggMatch(
                    searchResult = result,
                    matchScore = calculateMatchScore(title, result.name)
                )
            }.sortedByDescending { it.matchScore }
        }
    }

    suspend fun getGameDetails(bggId: Int): Result<BggGameDetails> {
        return bggApi.getGameDetails(bggId)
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
        fun normalizeTitle(title: String): String {
            return title
                .lowercase()
                .replace(Regex("[^a-z0-9\\s]"), " ")  // Remove punctuation
                .replace(Regex("\\s+"), " ")          // Collapse whitespace
                .trim()
        }
    }
}
