package ch.sbebe.boardgames.data.backup

import ch.sbebe.boardgames.data.backup.BackupTestData.aGameBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aGameEntity
import ch.sbebe.boardgames.data.local.entity.GameEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Tests for the merge strategy logic used during backup import.
 *
 * The merge strategy determines how to handle conflicts when importing
 * a backup that contains games already in the local database.
 *
 * This is CRITICAL functionality - incorrect merge behavior could:
 * - Overwrite user data with stale backup data
 * - Lose user ratings, play history, or notes
 * - Create duplicate entries
 *
 * Three strategies exist:
 * - SKIP_EXISTING: Don't import games that already exist locally
 * - OVERWRITE: Replace local data with backup data
 * - MERGE: Intelligently combine data, preferring non-null backup values
 */
class MergeStrategyTest {

    /**
     * Helper that implements the same merge logic as BackupRepository.
     * This allows us to unit test the merge logic without the full repository.
     */
    private fun mergeGameEntity(existing: GameEntity, backup: GameBackup): GameEntity {
        return existing.copy(
            bggId = backup.bggId ?: existing.bggId,
            bggRating = backup.bggRating ?: existing.bggRating,
            minPlayers = backup.minPlayers ?: existing.minPlayers,
            maxPlayers = backup.maxPlayers ?: existing.maxPlayers,
            bestPlayerCount = backup.bestPlayerCount ?: existing.bestPlayerCount,
            yearPublished = backup.yearPublished ?: existing.yearPublished,
            playingTime = backup.playingTime ?: existing.playingTime,
            weight = backup.weight ?: existing.weight,
            description = backup.description ?: existing.description,
            myRating = backup.myRating ?: existing.myRating,
            played = backup.played || existing.played,
            lastPlayedAt = maxOf(backup.lastPlayedAt ?: 0L, existing.lastPlayedAt ?: 0L).takeIf { it > 0 },
            isWishlist = backup.isWishlist || existing.isWishlist,
            isPlayedElsewhere = backup.isPlayedElsewhere || existing.isPlayedElsewhere,
            nicePhotoUri = backup.nicePhotoUri ?: existing.nicePhotoUri,
            notes = backup.notes ?: existing.notes,
            categoriesJson = backup.categoriesJson ?: existing.categoriesJson,
            mechanicsJson = backup.mechanicsJson ?: existing.mechanicsJson,
            bggImageUrl = backup.bggImageUrl ?: existing.bggImageUrl,
            localBggImagePath = backup.localBggImagePath ?: existing.localBggImagePath,
            isExpansion = backup.isExpansion || existing.isExpansion,
            parentGameId = backup.parentGameId ?: existing.parentGameId,
            parentBggId = backup.parentBggId ?: existing.parentBggId,
            updatedAt = System.currentTimeMillis()
        )
    }

    // ==================== Null Value Handling Tests ====================

    @Test
    fun `merge should prefer backup value when backup has value and existing is null`() {
        // Arrange - existing game has no BGG data, backup has it
        val existing = aGameEntity(
            bggId = null,
            bggRating = null,
            description = null
        )
        val backup = aGameBackup(
            bggId = 13,
            bggRating = 7.5,
            description = "A great game"
        )

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - backup values should be used
        assertThat(merged.bggId).isEqualTo(13)
        assertThat(merged.bggRating).isEqualTo(7.5)
        assertThat(merged.description).isEqualTo("A great game")
    }

    @Test
    fun `merge should keep existing value when backup is null`() {
        // Arrange - existing has data, backup doesn't
        val existing = aGameEntity(
            bggId = 13,
            bggRating = 7.5,
            description = "Local description",
            myRating = 8
        )
        val backup = aGameBackup(
            bggId = null,
            bggRating = null,
            description = null,
            myRating = null
        )

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - existing values should be preserved
        assertThat(merged.bggId).isEqualTo(13)
        assertThat(merged.bggRating).isEqualTo(7.5)
        assertThat(merged.description).isEqualTo("Local description")
        assertThat(merged.myRating).isEqualTo(8)
    }

    @Test
    fun `merge should prefer backup value when both have values`() {
        // Arrange - both have values
        val existing = aGameEntity(
            description = "Old description",
            notes = "Old notes"
        )
        val backup = aGameBackup(
            description = "New description from backup",
            notes = "New notes from backup"
        )

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - backup values should win (non-null backup preferred)
        assertThat(merged.description).isEqualTo("New description from backup")
        assertThat(merged.notes).isEqualTo("New notes from backup")
    }

    // ==================== Boolean OR Logic Tests ====================

    @Test
    fun `merge should use OR logic for played status - backup played`() {
        // Arrange - backup says played, existing says not played
        val existing = aGameEntity(played = false)
        val backup = aGameBackup(played = true)

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - should be played (OR logic: true || false = true)
        assertThat(merged.played).isTrue()
    }

    @Test
    fun `merge should use OR logic for played status - existing played`() {
        // Arrange - existing says played, backup says not played
        val existing = aGameEntity(played = true)
        val backup = aGameBackup(played = false)

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - should be played (OR logic: false || true = true)
        assertThat(merged.played).isTrue()
    }

    @Test
    fun `merge should use OR logic for played status - neither played`() {
        // Arrange - neither says played
        val existing = aGameEntity(played = false)
        val backup = aGameBackup(played = false)

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - should not be played (OR logic: false || false = false)
        assertThat(merged.played).isFalse()
    }

    @Test
    fun `merge should use OR logic for wishlist status`() {
        // Arrange
        val existing = aGameEntity(isWishlist = false)
        val backup = aGameBackup(isWishlist = true)

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert
        assertThat(merged.isWishlist).isTrue()
    }

    @Test
    fun `merge should use OR logic for playedElsewhere status`() {
        // Arrange
        val existing = aGameEntity(isPlayedElsewhere = true)
        val backup = aGameBackup(isPlayedElsewhere = false)

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert
        assertThat(merged.isPlayedElsewhere).isTrue()
    }

    @Test
    fun `merge should use OR logic for expansion status`() {
        // Arrange
        val existing = aGameEntity(isExpansion = false)
        val backup = aGameBackup(isExpansion = true)

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert
        assertThat(merged.isExpansion).isTrue()
    }

    // ==================== Timestamp MAX Logic Tests ====================

    @Test
    fun `merge should use most recent lastPlayedAt when backup is newer`() {
        // Arrange
        val olderTimestamp = 1700000000000L
        val newerTimestamp = 1700000001000L

        val existing = aGameEntity(lastPlayedAt = olderTimestamp)
        val backup = aGameBackup(lastPlayedAt = newerTimestamp)

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - should use the newer timestamp
        assertThat(merged.lastPlayedAt).isEqualTo(newerTimestamp)
    }

    @Test
    fun `merge should use most recent lastPlayedAt when existing is newer`() {
        // Arrange
        val olderTimestamp = 1700000000000L
        val newerTimestamp = 1700000001000L

        val existing = aGameEntity(lastPlayedAt = newerTimestamp)
        val backup = aGameBackup(lastPlayedAt = olderTimestamp)

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - should use the newer timestamp
        assertThat(merged.lastPlayedAt).isEqualTo(newerTimestamp)
    }

    @Test
    fun `merge should handle null lastPlayedAt in backup`() {
        // Arrange
        val existing = aGameEntity(lastPlayedAt = 1700000000000L)
        val backup = aGameBackup(lastPlayedAt = null)

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - should keep existing timestamp
        assertThat(merged.lastPlayedAt).isEqualTo(1700000000000L)
    }

    @Test
    fun `merge should handle null lastPlayedAt in existing`() {
        // Arrange
        val existing = aGameEntity(lastPlayedAt = null)
        val backup = aGameBackup(lastPlayedAt = 1700000000000L)

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - should use backup timestamp
        assertThat(merged.lastPlayedAt).isEqualTo(1700000000000L)
    }

    @Test
    fun `merge should return null lastPlayedAt when both are null`() {
        // Arrange
        val existing = aGameEntity(lastPlayedAt = null)
        val backup = aGameBackup(lastPlayedAt = null)

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - should remain null
        assertThat(merged.lastPlayedAt).isNull()
    }

    // ==================== ID Preservation Tests ====================

    @Test
    fun `merge should preserve existing game id`() {
        // Arrange - this is critical: we never change the primary key
        val existingId = "existing-game-id"
        val backupId = "backup-game-id"

        val existing = aGameEntity(id = existingId)
        val backup = aGameBackup(id = backupId)

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - must keep the existing ID
        assertThat(merged.id).isEqualTo(existingId)
    }

    @Test
    fun `merge should preserve existing title and normalized title`() {
        // Arrange - title is the identity, should not change
        val existing = aGameEntity(
            title = "Catan",
            normalizedTitle = "catan"
        )
        val backup = aGameBackup(
            title = "Settlers of Catan", // Different title
            normalizedTitle = "settlers of catan"
        )

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - existing title should be preserved
        // Note: In actual implementation, title is not merged, only metadata is
        assertThat(merged.title).isEqualTo("Catan")
        assertThat(merged.normalizedTitle).isEqualTo("catan")
    }

    // ==================== Complex Scenario Tests ====================

    @Test
    fun `merge should handle comprehensive scenario with mixed data`() {
        // Arrange - realistic scenario with mixed null/non-null values
        val existing = aGameEntity(
            id = "game-1",
            title = "Catan",
            bggId = 13,
            bggRating = 7.2,
            minPlayers = 3,
            maxPlayers = 4,
            myRating = null, // User hasn't rated locally
            played = false,
            lastPlayedAt = null,
            notes = "My favorite game",
            description = null
        )

        val backup = aGameBackup(
            id = "backup-game-1",
            title = "Catan",
            bggId = 13,
            bggRating = 7.3, // Slightly different BGG rating
            minPlayers = 3,
            maxPlayers = 4,
            myRating = 9, // User rated on another device
            played = true,
            lastPlayedAt = 1700000000000L,
            notes = null, // No notes in backup
            description = "Trade and build in this classic game"
        )

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert
        assertThat(merged.id).isEqualTo("game-1") // Keep existing ID
        assertThat(merged.bggRating).isEqualTo(7.3) // Backup value preferred
        assertThat(merged.myRating).isEqualTo(9) // Backup fills in missing
        assertThat(merged.played).isTrue() // OR logic
        assertThat(merged.lastPlayedAt).isEqualTo(1700000000000L) // MAX with existing null
        assertThat(merged.notes).isEqualTo("My favorite game") // Keep existing (backup null)
        assertThat(merged.description).isEqualTo("Trade and build in this classic game") // Backup fills in
    }

    @Test
    fun `merge should handle game that was played on two devices`() {
        // Arrange - game played on two devices at different times
        val deviceALastPlayed = 1700000000000L
        val deviceBLastPlayed = 1700000002000L // Later

        val existing = aGameEntity(
            played = true,
            lastPlayedAt = deviceALastPlayed,
            myRating = 7
        )

        val backup = aGameBackup(
            played = true,
            lastPlayedAt = deviceBLastPlayed,
            myRating = 8 // User changed rating on device B
        )

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert
        assertThat(merged.played).isTrue()
        assertThat(merged.lastPlayedAt).isEqualTo(deviceBLastPlayed) // Most recent
        assertThat(merged.myRating).isEqualTo(8) // From backup (non-null preferred)
    }

    @Test
    fun `merge should handle expansion linking across devices`() {
        // Arrange - expansion was linked on one device
        val existing = aGameEntity(
            isExpansion = false,
            parentGameId = null,
            parentBggId = null
        )

        val backup = aGameBackup(
            isExpansion = true,
            parentGameId = "catan-base",
            parentBggId = 13
        )

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert
        assertThat(merged.isExpansion).isTrue() // OR logic
        assertThat(merged.parentGameId).isEqualTo("catan-base")
        assertThat(merged.parentBggId).isEqualTo(13)
    }

    // ==================== Edge Cases ====================

    @Test
    fun `merge should handle zero values correctly`() {
        // Arrange - ensure zero is not treated as null
        val existing = aGameEntity(
            minPlayers = 0, // Edge case: 0 players?
            playingTime = 0
        )

        val backup = aGameBackup(
            minPlayers = 2,
            playingTime = 60
        )

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - backup values preferred (non-null)
        assertThat(merged.minPlayers).isEqualTo(2)
        assertThat(merged.playingTime).isEqualTo(60)
    }

    @Test
    fun `merge should handle empty string vs null`() {
        // Arrange
        val existing = aGameEntity(
            notes = "", // Empty string
            description = null
        )

        val backup = aGameBackup(
            notes = null,
            description = "" // Empty string
        )

        // Act
        val merged = mergeGameEntity(existing, backup)

        // Assert - empty strings are preserved as-is, null fills from backup
        assertThat(merged.notes).isEqualTo("") // Existing empty preserved
        assertThat(merged.description).isEqualTo("") // Backup empty fills null
    }

    // ==================== Update Timestamp Tests ====================

    @Test
    fun `merge should update the updatedAt timestamp`() {
        // Arrange
        val oldTimestamp = 1700000000000L
        val existing = aGameEntity(updatedAt = oldTimestamp)
        val backup = aGameBackup(updatedAt = oldTimestamp)

        // Act
        val beforeMerge = System.currentTimeMillis()
        val merged = mergeGameEntity(existing, backup)
        val afterMerge = System.currentTimeMillis()

        // Assert - updatedAt should be set to now
        assertThat(merged.updatedAt).isAtLeast(beforeMerge)
        assertThat(merged.updatedAt).isAtMost(afterMerge)
    }
}
