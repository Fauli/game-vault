package ch.sbebe.boardgames.domain

import ch.sbebe.boardgames.domain.model.Game
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Duration
import java.time.Instant

/**
 * Tests for Game domain model computed properties.
 *
 * These properties format data for display in the UI.
 * Incorrect formatting leads to confusing user experience.
 */
class GameModelTest {

    // ==================== Test Data Builder ====================

    private fun aGame(
        id: String = "test-id",
        title: String = "Test Game",
        normalizedTitle: String = "test game",
        bggId: Int? = null,
        bggRating: Double? = null,
        minPlayers: Int? = null,
        maxPlayers: Int? = null,
        bestPlayerCount: Int? = null,
        yearPublished: Int? = null,
        playingTime: Int? = null,
        weight: Double? = null,
        description: String? = null,
        myRating: Int? = null,
        played: Boolean = false,
        lastPlayedAt: Instant? = null,
        isWishlist: Boolean = false,
        isPlayedElsewhere: Boolean = false,
        nicePhotoUri: String? = null,
        notes: String? = null,
        categories: List<String> = emptyList(),
        mechanics: List<String> = emptyList(),
        bggImageUrl: String? = null,
        localBggImagePath: String? = null,
        isExpansion: Boolean = false,
        parentGameId: String? = null,
        parentBggId: Int? = null,
        createdAt: Instant = Instant.now(),
        updatedAt: Instant = Instant.now()
    ) = Game(
        id = id,
        title = title,
        normalizedTitle = normalizedTitle,
        bggId = bggId,
        bggRating = bggRating,
        minPlayers = minPlayers,
        maxPlayers = maxPlayers,
        bestPlayerCount = bestPlayerCount,
        yearPublished = yearPublished,
        playingTime = playingTime,
        weight = weight,
        description = description,
        myRating = myRating,
        played = played,
        lastPlayedAt = lastPlayedAt,
        isWishlist = isWishlist,
        isPlayedElsewhere = isPlayedElsewhere,
        nicePhotoUri = nicePhotoUri,
        notes = notes,
        categories = categories,
        mechanics = mechanics,
        bggImageUrl = bggImageUrl,
        localBggImagePath = localBggImagePath,
        isExpansion = isExpansion,
        parentGameId = parentGameId,
        parentBggId = parentBggId,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    // ==================== playerCountDisplay Tests ====================

    @Test
    fun `playerCountDisplay shows range for different min and max`() {
        val game = aGame(minPlayers = 2, maxPlayers = 4)
        assertThat(game.playerCountDisplay).isEqualTo("2-4 players")
    }

    @Test
    fun `playerCountDisplay shows singular player for 1-1`() {
        val game = aGame(minPlayers = 1, maxPlayers = 1)
        assertThat(game.playerCountDisplay).isEqualTo("1 player")
    }

    @Test
    fun `playerCountDisplay shows same number when min equals max`() {
        val game = aGame(minPlayers = 4, maxPlayers = 4)
        assertThat(game.playerCountDisplay).isEqualTo("4 players")
    }

    @Test
    fun `playerCountDisplay shows plus when only min is set`() {
        val game = aGame(minPlayers = 2, maxPlayers = null)
        assertThat(game.playerCountDisplay).isEqualTo("2+ players")
    }

    @Test
    fun `playerCountDisplay shows up to when only max is set`() {
        val game = aGame(minPlayers = null, maxPlayers = 6)
        assertThat(game.playerCountDisplay).isEqualTo("Up to 6 players")
    }

    @Test
    fun `playerCountDisplay returns null when both are null`() {
        val game = aGame(minPlayers = null, maxPlayers = null)
        assertThat(game.playerCountDisplay).isNull()
    }

    @Test
    fun `playerCountDisplay handles large player counts`() {
        val game = aGame(minPlayers = 1, maxPlayers = 100)
        assertThat(game.playerCountDisplay).isEqualTo("1-100 players")
    }

    // ==================== playingTimeDisplay Tests ====================

    @Test
    fun `playingTimeDisplay shows minutes for under 60`() {
        val game = aGame(playingTime = 45)
        assertThat(game.playingTimeDisplay).isEqualTo("45 min")
    }

    @Test
    fun `playingTimeDisplay shows 1 hour for exactly 60`() {
        val game = aGame(playingTime = 60)
        assertThat(game.playingTimeDisplay).isEqualTo("1 hour")
    }

    @Test
    fun `playingTimeDisplay shows hours for exact multiples of 60`() {
        val game = aGame(playingTime = 120)
        assertThat(game.playingTimeDisplay).isEqualTo("2 hours")
    }

    @Test
    fun `playingTimeDisplay shows hours and minutes for mixed`() {
        val game = aGame(playingTime = 90)
        assertThat(game.playingTimeDisplay).isEqualTo("1h 30m")
    }

    @Test
    fun `playingTimeDisplay shows hours and minutes for 150`() {
        val game = aGame(playingTime = 150)
        assertThat(game.playingTimeDisplay).isEqualTo("2h 30m")
    }

    @Test
    fun `playingTimeDisplay returns null when playingTime is null`() {
        val game = aGame(playingTime = null)
        assertThat(game.playingTimeDisplay).isNull()
    }

    @Test
    fun `playingTimeDisplay handles very short games`() {
        val game = aGame(playingTime = 5)
        assertThat(game.playingTimeDisplay).isEqualTo("5 min")
    }

    @Test
    fun `playingTimeDisplay handles very long games`() {
        val game = aGame(playingTime = 480)  // 8 hours
        assertThat(game.playingTimeDisplay).isEqualTo("8 hours")
    }

    @Test
    fun `playingTimeDisplay handles zero`() {
        val game = aGame(playingTime = 0)
        assertThat(game.playingTimeDisplay).isEqualTo("0 min")
    }

    // ==================== complexityLabel Tests ====================

    @Test
    fun `complexityLabel returns Light for weight under 1_5`() {
        assertThat(aGame(weight = 1.0).complexityLabel).isEqualTo("Light")
        assertThat(aGame(weight = 1.49).complexityLabel).isEqualTo("Light")
    }

    @Test
    fun `complexityLabel returns Medium Light for weight 1_5 to 2_49`() {
        assertThat(aGame(weight = 1.5).complexityLabel).isEqualTo("Medium Light")
        assertThat(aGame(weight = 2.0).complexityLabel).isEqualTo("Medium Light")
        assertThat(aGame(weight = 2.49).complexityLabel).isEqualTo("Medium Light")
    }

    @Test
    fun `complexityLabel returns Medium for weight 2_5 to 3_49`() {
        assertThat(aGame(weight = 2.5).complexityLabel).isEqualTo("Medium")
        assertThat(aGame(weight = 3.0).complexityLabel).isEqualTo("Medium")
        assertThat(aGame(weight = 3.49).complexityLabel).isEqualTo("Medium")
    }

    @Test
    fun `complexityLabel returns Heavy for weight 3_5 to 4_49`() {
        assertThat(aGame(weight = 3.5).complexityLabel).isEqualTo("Heavy")
        assertThat(aGame(weight = 4.0).complexityLabel).isEqualTo("Heavy")
        assertThat(aGame(weight = 4.49).complexityLabel).isEqualTo("Heavy")
    }

    @Test
    fun `complexityLabel returns Very Heavy for weight 4_5 and above`() {
        assertThat(aGame(weight = 4.5).complexityLabel).isEqualTo("Very Heavy")
        assertThat(aGame(weight = 5.0).complexityLabel).isEqualTo("Very Heavy")
    }

    @Test
    fun `complexityLabel returns null when weight is null`() {
        assertThat(aGame(weight = null).complexityLabel).isNull()
    }

    @Test
    fun `complexityLabel handles boundary values precisely`() {
        // Test exact boundaries
        assertThat(aGame(weight = 1.4999).complexityLabel).isEqualTo("Light")
        assertThat(aGame(weight = 1.5).complexityLabel).isEqualTo("Medium Light")
        assertThat(aGame(weight = 2.4999).complexityLabel).isEqualTo("Medium Light")
        assertThat(aGame(weight = 2.5).complexityLabel).isEqualTo("Medium")
        assertThat(aGame(weight = 3.4999).complexityLabel).isEqualTo("Medium")
        assertThat(aGame(weight = 3.5).complexityLabel).isEqualTo("Heavy")
        assertThat(aGame(weight = 4.4999).complexityLabel).isEqualTo("Heavy")
        assertThat(aGame(weight = 4.5).complexityLabel).isEqualTo("Very Heavy")
    }

    // ==================== supportsPlayerCount Tests ====================

    @Test
    fun `supportsPlayerCount returns true within range`() {
        val game = aGame(minPlayers = 2, maxPlayers = 4)
        assertThat(game.supportsPlayerCount(2)).isTrue()
        assertThat(game.supportsPlayerCount(3)).isTrue()
        assertThat(game.supportsPlayerCount(4)).isTrue()
    }

    @Test
    fun `supportsPlayerCount returns false below min`() {
        val game = aGame(minPlayers = 2, maxPlayers = 4)
        assertThat(game.supportsPlayerCount(1)).isFalse()
    }

    @Test
    fun `supportsPlayerCount returns false above max`() {
        val game = aGame(minPlayers = 2, maxPlayers = 4)
        assertThat(game.supportsPlayerCount(5)).isFalse()
    }

    @Test
    fun `supportsPlayerCount returns true for any count when both null`() {
        val game = aGame(minPlayers = null, maxPlayers = null)
        assertThat(game.supportsPlayerCount(1)).isTrue()
        assertThat(game.supportsPlayerCount(100)).isTrue()
    }

    @Test
    fun `supportsPlayerCount uses 1 as default min when null`() {
        val game = aGame(minPlayers = null, maxPlayers = 4)
        assertThat(game.supportsPlayerCount(1)).isTrue()
        assertThat(game.supportsPlayerCount(4)).isTrue()
        assertThat(game.supportsPlayerCount(5)).isFalse()
    }

    @Test
    fun `supportsPlayerCount uses MAX_VALUE as default max when null`() {
        val game = aGame(minPlayers = 2, maxPlayers = null)
        assertThat(game.supportsPlayerCount(1)).isFalse()
        assertThat(game.supportsPlayerCount(2)).isTrue()
        assertThat(game.supportsPlayerCount(1000)).isTrue()
    }

    // ==================== lastPlayedDisplay Tests ====================

    @Test
    fun `lastPlayedDisplay shows Never when null`() {
        val game = aGame(lastPlayedAt = null)
        assertThat(game.lastPlayedDisplay).isEqualTo("Never")
    }

    @Test
    fun `lastPlayedDisplay shows Today for same day`() {
        val game = aGame(lastPlayedAt = Instant.now())
        assertThat(game.lastPlayedDisplay).isEqualTo("Today")
    }

    @Test
    fun `lastPlayedDisplay shows Yesterday for 1 day ago`() {
        val game = aGame(lastPlayedAt = Instant.now().minus(Duration.ofDays(1)))
        assertThat(game.lastPlayedDisplay).isEqualTo("Yesterday")
    }

    @Test
    fun `lastPlayedDisplay shows days ago for 2-6 days`() {
        val game = aGame(lastPlayedAt = Instant.now().minus(Duration.ofDays(5)))
        assertThat(game.lastPlayedDisplay).isEqualTo("5 days ago")
    }

    @Test
    fun `lastPlayedDisplay shows 1 week ago for 7-13 days`() {
        val game = aGame(lastPlayedAt = Instant.now().minus(Duration.ofDays(10)))
        assertThat(game.lastPlayedDisplay).isEqualTo("1 week ago")
    }

    @Test
    fun `lastPlayedDisplay shows weeks ago for 14-29 days`() {
        val game = aGame(lastPlayedAt = Instant.now().minus(Duration.ofDays(21)))
        assertThat(game.lastPlayedDisplay).isEqualTo("3 weeks ago")
    }

    @Test
    fun `lastPlayedDisplay shows 1 month ago for 30-59 days`() {
        val game = aGame(lastPlayedAt = Instant.now().minus(Duration.ofDays(45)))
        assertThat(game.lastPlayedDisplay).isEqualTo("1 month ago")
    }

    @Test
    fun `lastPlayedDisplay shows months ago for 60-364 days`() {
        val game = aGame(lastPlayedAt = Instant.now().minus(Duration.ofDays(120)))
        assertThat(game.lastPlayedDisplay).isEqualTo("4 months ago")
    }

    @Test
    fun `lastPlayedDisplay shows 1 year ago for 365-729 days`() {
        val game = aGame(lastPlayedAt = Instant.now().minus(Duration.ofDays(400)))
        assertThat(game.lastPlayedDisplay).isEqualTo("1 year ago")
    }

    @Test
    fun `lastPlayedDisplay shows years ago for 730+ days`() {
        val game = aGame(lastPlayedAt = Instant.now().minus(Duration.ofDays(1000)))
        assertThat(game.lastPlayedDisplay).isEqualTo("2 years ago")
    }

    // ==================== Edge Cases ====================

    @Test
    fun `game with all null optional fields`() {
        val game = aGame(
            minPlayers = null,
            maxPlayers = null,
            playingTime = null,
            weight = null,
            lastPlayedAt = null
        )

        assertThat(game.playerCountDisplay).isNull()
        assertThat(game.playingTimeDisplay).isNull()
        assertThat(game.complexityLabel).isNull()
        assertThat(game.lastPlayedDisplay).isEqualTo("Never")
        assertThat(game.supportsPlayerCount(3)).isTrue()
    }

    @Test
    fun `game with all fields populated`() {
        val game = aGame(
            minPlayers = 2,
            maxPlayers = 4,
            playingTime = 90,
            weight = 2.5,
            lastPlayedAt = Instant.now()
        )

        assertThat(game.playerCountDisplay).isEqualTo("2-4 players")
        assertThat(game.playingTimeDisplay).isEqualTo("1h 30m")
        assertThat(game.complexityLabel).isEqualTo("Medium")
        assertThat(game.lastPlayedDisplay).isEqualTo("Today")
        assertThat(game.supportsPlayerCount(3)).isTrue()
    }
}
