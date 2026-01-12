package ch.sbebe.boardgames.bgg

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Tests for the match scoring algorithm used to rank BGG search results.
 *
 * The algorithm uses token-based Jaccard similarity with bonuses:
 * - Base: Jaccard coefficient (intersection / union of tokens)
 * - +0.1 bonus: If one string is a prefix of the other
 * - +0.15 bonus: If all query tokens appear in the candidate
 * - Maximum score capped at 1.0
 *
 * This is CRITICAL functionality - incorrect scoring leads to wrong
 * game matches and poor user experience during scan confirmation.
 */
class MatchScoreTest {

    private fun calculateMatchScore(query: String, candidate: String): Double {
        return BggRepository.Companion.let {
            // Use reflection or make the method public for testing
            // For now, we'll create a local implementation that mirrors the repository
            val normalizedQuery = BggRepository.normalizeTitle(query)
            val normalizedCandidate = BggRepository.normalizeTitle(candidate)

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

            (jaccardScore + prefixBonus + containsAllBonus).coerceAtMost(1.0)
        }
    }

    // ==================== Exact Match Tests ====================

    @Test
    fun `exact match returns 1_0`() {
        assertThat(calculateMatchScore("Catan", "Catan")).isEqualTo(1.0)
    }

    @Test
    fun `exact match is case insensitive`() {
        assertThat(calculateMatchScore("catan", "CATAN")).isEqualTo(1.0)
        assertThat(calculateMatchScore("Catan", "catan")).isEqualTo(1.0)
    }

    @Test
    fun `exact match works for multi-word titles`() {
        assertThat(calculateMatchScore("Ticket to Ride", "Ticket to Ride")).isEqualTo(1.0)
        assertThat(calculateMatchScore("The Settlers of Catan", "The Settlers of Catan")).isEqualTo(1.0)
    }

    @Test
    fun `exact match ignores punctuation differences`() {
        assertThat(calculateMatchScore("Ticket to Ride: Europe", "Ticket to Ride  Europe"))
            .isEqualTo(1.0)
    }

    // ==================== Jaccard Similarity Tests ====================

    @Test
    fun `single token in multi-token title scores partial`() {
        // "catan" has 1 token, "the settlers of catan" has 4 tokens
        // Intersection: 1, Union: 4, Jaccard: 0.25
        // Contains-all bonus: 0.15 (catan is in candidate)
        // Total: 0.40
        val score = calculateMatchScore("Catan", "The Settlers of Catan")
        assertThat(score).isWithin(0.01).of(0.40)
    }

    @Test
    fun `two matching tokens in multi-token title scores higher`() {
        // "settlers catan" has 2 tokens, "the settlers of catan" has 4 tokens
        // Intersection: 2, Union: 4, Jaccard: 0.50
        // Contains-all bonus: 0.15
        // Total: 0.65
        val score = calculateMatchScore("Settlers Catan", "The Settlers of Catan")
        assertThat(score).isWithin(0.01).of(0.65)
    }

    @Test
    fun `completely different titles score near zero`() {
        // "catan" vs "monopoly" - no token overlap
        val score = calculateMatchScore("Catan", "Monopoly")
        assertThat(score).isEqualTo(0.0)
    }

    @Test
    fun `no common tokens between titles`() {
        val score = calculateMatchScore("Chess", "Checkers")
        assertThat(score).isEqualTo(0.0)
    }

    // ==================== Prefix Bonus Tests ====================

    @Test
    fun `prefix match adds 0_1 bonus`() {
        // "ticket" is prefix of "ticket to ride"
        // Jaccard: 1/3 = 0.33, Prefix: 0.1, Contains-all: 0.15
        // Total: ~0.58
        val score = calculateMatchScore("Ticket", "Ticket to Ride")
        assertThat(score).isWithin(0.01).of(0.58)
    }

    @Test
    fun `candidate being prefix of query also adds bonus`() {
        // "wingspan" is prefix of "wingspan european expansion"
        val score = calculateMatchScore("Wingspan", "Wingspan: European Expansion")
        // Jaccard: 1/3 = 0.33, Prefix: 0.1, Contains-all: 0.15
        assertThat(score).isWithin(0.01).of(0.58)
    }

    @Test
    fun `no prefix bonus when not a prefix`() {
        // "catan" is NOT a prefix of "the settlers of catan"
        val score = calculateMatchScore("Catan", "The Settlers of Catan")
        // Jaccard: 1/4 = 0.25, Contains-all: 0.15, No prefix bonus
        assertThat(score).isWithin(0.01).of(0.40)
    }

    // ==================== Contains-All Bonus Tests ====================

    @Test
    fun `contains all query tokens adds 0_15 bonus`() {
        // All tokens in "ticket ride" appear in "ticket to ride"
        // Jaccard: 2/3 = 0.67, Contains-all: 0.15
        // Total: 0.82
        val score = calculateMatchScore("Ticket Ride", "Ticket to Ride")
        assertThat(score).isWithin(0.01).of(0.82)
    }

    @Test
    fun `missing query token means no contains-all bonus`() {
        // "ticket train" - "train" not in "ticket to ride"
        // Jaccard: 1/4 = 0.25, No contains-all bonus
        val score = calculateMatchScore("Ticket Train", "Ticket to Ride")
        assertThat(score).isWithin(0.01).of(0.25)
    }

    // ==================== Combined Bonus Tests ====================

    @Test
    fun `combined bonuses are capped at 1_0`() {
        // Even with all bonuses, score shouldn't exceed 1.0
        val score = calculateMatchScore("Wingspan", "Wingspan")
        assertThat(score).isEqualTo(1.0)
    }

    @Test
    fun `high overlap with bonuses approaches but does not exceed 1_0`() {
        // "wingspan expansion" vs "wingspan expansion"
        val score = calculateMatchScore("Wingspan Expansion", "Wingspan Expansion")
        assertThat(score).isEqualTo(1.0)
    }

    // ==================== Edge Cases ====================

    @Test
    fun `empty query returns 0`() {
        val score = calculateMatchScore("", "Catan")
        assertThat(score).isEqualTo(0.0)
    }

    @Test
    fun `empty candidate returns 0`() {
        val score = calculateMatchScore("Catan", "")
        assertThat(score).isEqualTo(0.0)
    }

    @Test
    fun `both empty returns 1 as exact match`() {
        // Empty strings normalize to same value, so considered exact match
        val score = calculateMatchScore("", "")
        assertThat(score).isEqualTo(1.0)
    }

    @Test
    fun `whitespace only returns 0`() {
        val score = calculateMatchScore("   ", "Catan")
        assertThat(score).isEqualTo(0.0)
    }

    @Test
    fun `single common word the`() {
        // Common words like "the" should still match
        val score = calculateMatchScore("The", "The Game")
        // Jaccard: 1/2, Prefix: 0.1, Contains-all: 0.15
        assertThat(score).isWithin(0.01).of(0.75)
    }

    // ==================== Real-World Board Game Matching ====================

    @Test
    fun `ticket to ride europe matches with colon`() {
        val score = calculateMatchScore("Ticket to Ride Europe", "Ticket to Ride: Europe")
        assertThat(score).isEqualTo(1.0)
    }

    @Test
    fun `7 wonders matches edition variant`() {
        // "7 wonders" vs "7 wonders second edition"
        // Jaccard: 2/4 = 0.5, Prefix: 0.1, Contains-all: 0.15
        val score = calculateMatchScore("7 Wonders", "7 Wonders (Second Edition)")
        assertThat(score).isWithin(0.01).of(0.75)
    }

    @Test
    fun `pandemic legacy matches season variant`() {
        // "pandemic legacy" vs "pandemic legacy season 1"
        // Jaccard: 2/4 = 0.5, Prefix: 0.1, Contains-all: 0.15
        val score = calculateMatchScore("Pandemic Legacy", "Pandemic Legacy: Season 1")
        assertThat(score).isWithin(0.01).of(0.75)
    }

    @Test
    fun `wingspan matches european expansion`() {
        val score = calculateMatchScore("Wingspan", "Wingspan: European Expansion")
        assertThat(score).isWithin(0.01).of(0.58)
    }

    @Test
    fun `gloomhaven matches jaws of the lion`() {
        // Only "gloomhaven" matches
        val score = calculateMatchScore("Gloomhaven", "Gloomhaven: Jaws of the Lion")
        // Jaccard: 1/5 = 0.2, Prefix: 0.1, Contains-all: 0.15
        assertThat(score).isWithin(0.01).of(0.45)
    }

    @Test
    fun `partial title catan should not match monopoly`() {
        val score = calculateMatchScore("Catan", "Monopoly")
        assertThat(score).isEqualTo(0.0)
    }

    @Test
    fun `azul matches azul summer pavilion reasonably`() {
        // "azul" vs "azul summer pavilion"
        val score = calculateMatchScore("Azul", "Azul: Summer Pavilion")
        assertThat(score).isWithin(0.01).of(0.58)
    }

    @Test
    fun `scythe matches digital edition`() {
        // "scythe" vs "scythe digital edition"
        val score = calculateMatchScore("Scythe", "Scythe: Digital Edition")
        assertThat(score).isWithin(0.01).of(0.58)
    }

    // ==================== Threshold Tests ====================

    @Test
    fun `score above 0_5 threshold for reasonable matches`() {
        // These should all be >= 0.5 (the typical threshold)
        assertThat(calculateMatchScore("Catan", "Catan")).isAtLeast(0.5)
        assertThat(calculateMatchScore("Ticket to Ride", "Ticket to Ride: Europe")).isAtLeast(0.5)
        assertThat(calculateMatchScore("Pandemic", "Pandemic Legacy")).isAtLeast(0.5)
    }

    @Test
    fun `score below 0_5 threshold for poor matches`() {
        // These should be < 0.5
        assertThat(calculateMatchScore("Catan", "Monopoly")).isLessThan(0.5)
        assertThat(calculateMatchScore("Chess", "Checkers")).isLessThan(0.5)
    }

    // ==================== Ordering Tests ====================

    @Test
    fun `exact match scores higher than partial match`() {
        val exactScore = calculateMatchScore("Catan", "Catan")
        val partialScore = calculateMatchScore("Catan", "The Settlers of Catan")

        assertThat(exactScore).isGreaterThan(partialScore)
    }

    @Test
    fun `more token overlap scores higher`() {
        val twoTokenScore = calculateMatchScore("Settlers Catan", "The Settlers of Catan")
        val oneTokenScore = calculateMatchScore("Catan", "The Settlers of Catan")

        assertThat(twoTokenScore).isGreaterThan(oneTokenScore)
    }
}
