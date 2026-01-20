package ch.sbebe.boardgames.data.backup

import ch.sbebe.boardgames.data.backup.BackupTestData.aBackupData
import ch.sbebe.boardgames.data.backup.BackupTestData.aComprehensiveBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aComprehensiveBackupWithImages
import ch.sbebe.boardgames.data.backup.BackupTestData.aFullyPopulatedGameBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aGameBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aGameTagBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aMinimalGameBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aPlaySessionBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aPlaySessionImageBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aTagBackup
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Before
import org.junit.Test

/**
 * Tests for backup data serialization and deserialization.
 *
 * These tests verify that:
 * 1. All fields are correctly serialized to JSON
 * 2. All fields are correctly deserialized from JSON
 * 3. Round-trip serialization preserves all data
 * 4. Optional/null fields are handled correctly
 * 5. Backward compatibility with different backup versions
 */
class BackupSerializationTest {

    private lateinit var json: Json

    @Before
    fun setUp() {
        json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        }
    }

    // ==================== GameBackup Tests ====================

    @Test
    fun `should serialize and deserialize a minimal game backup`() {
        // Arrange
        val original = aMinimalGameBackup()

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<GameBackup>(jsonString)

        // Assert
        assertThat(restored).isEqualTo(original)
    }

    @Test
    fun `should serialize and deserialize a fully populated game backup`() {
        // Arrange
        val original = aFullyPopulatedGameBackup()

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<GameBackup>(jsonString)

        // Assert - verify all fields survive round-trip
        assertThat(restored.id).isEqualTo(original.id)
        assertThat(restored.title).isEqualTo(original.title)
        assertThat(restored.normalizedTitle).isEqualTo(original.normalizedTitle)
        assertThat(restored.bggId).isEqualTo(original.bggId)
        assertThat(restored.bggRating).isEqualTo(original.bggRating)
        assertThat(restored.minPlayers).isEqualTo(original.minPlayers)
        assertThat(restored.maxPlayers).isEqualTo(original.maxPlayers)
        assertThat(restored.bestPlayerCount).isEqualTo(original.bestPlayerCount)
        assertThat(restored.yearPublished).isEqualTo(original.yearPublished)
        assertThat(restored.playingTime).isEqualTo(original.playingTime)
        assertThat(restored.weight).isEqualTo(original.weight)
        assertThat(restored.description).isEqualTo(original.description)
        assertThat(restored.myRating).isEqualTo(original.myRating)
        assertThat(restored.played).isEqualTo(original.played)
        assertThat(restored.lastPlayedAt).isEqualTo(original.lastPlayedAt)
        assertThat(restored.isWishlist).isEqualTo(original.isWishlist)
        assertThat(restored.isSeenElsewhere).isEqualTo(original.isSeenElsewhere)
        assertThat(restored.nicePhotoUri).isEqualTo(original.nicePhotoUri)
        assertThat(restored.notes).isEqualTo(original.notes)
        assertThat(restored.categoriesJson).isEqualTo(original.categoriesJson)
        assertThat(restored.mechanicsJson).isEqualTo(original.mechanicsJson)
        assertThat(restored.bggImageUrl).isEqualTo(original.bggImageUrl)
        assertThat(restored.localBggImagePath).isEqualTo(original.localBggImagePath)
        assertThat(restored.isExpansion).isEqualTo(original.isExpansion)
        assertThat(restored.parentGameId).isEqualTo(original.parentGameId)
        assertThat(restored.parentBggId).isEqualTo(original.parentBggId)
        assertThat(restored.createdAt).isEqualTo(original.createdAt)
        assertThat(restored.updatedAt).isEqualTo(original.updatedAt)
    }

    @Test
    fun `should handle null optional fields in game backup`() {
        // Arrange
        val original = aGameBackup(
            bggId = null,
            bggRating = null,
            minPlayers = null,
            maxPlayers = null,
            description = null,
            myRating = null,
            lastPlayedAt = null,
            nicePhotoUri = null,
            notes = null
        )

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<GameBackup>(jsonString)

        // Assert
        assertThat(restored.bggId).isNull()
        assertThat(restored.bggRating).isNull()
        assertThat(restored.minPlayers).isNull()
        assertThat(restored.maxPlayers).isNull()
        assertThat(restored.description).isNull()
        assertThat(restored.myRating).isNull()
        assertThat(restored.lastPlayedAt).isNull()
        assertThat(restored.nicePhotoUri).isNull()
        assertThat(restored.notes).isNull()
    }

    @Test
    fun `should handle special characters in game title`() {
        // Arrange - various special characters that might cause JSON issues
        val original = aGameBackup(
            title = "Game with \"quotes\" and 'apostrophes' & special <chars>",
            notes = "Notes with\nnewlines\tand\ttabs"
        )

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<GameBackup>(jsonString)

        // Assert
        assertThat(restored.title).isEqualTo(original.title)
        assertThat(restored.notes).isEqualTo(original.notes)
    }

    @Test
    fun `should handle unicode characters in game data`() {
        // Arrange - games with non-ASCII names
        val original = aGameBackup(
            title = "Bohnanza: Das Duell - Müller Edition",
            description = "Ein Spiel für die ganze Familie! \uD83C\uDFB2"
        )

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<GameBackup>(jsonString)

        // Assert
        assertThat(restored.title).isEqualTo(original.title)
        assertThat(restored.description).isEqualTo(original.description)
    }

    @Test
    fun `should handle expansion game with parent references`() {
        // Arrange
        val original = aGameBackup(
            id = "expansion-1",
            title = "Catan: Seafarers",
            isExpansion = true,
            parentGameId = "parent-1",
            parentBggId = 13
        )

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<GameBackup>(jsonString)

        // Assert
        assertThat(restored.isExpansion).isTrue()
        assertThat(restored.parentGameId).isEqualTo("parent-1")
        assertThat(restored.parentBggId).isEqualTo(13)
    }

    // ==================== TagBackup Tests ====================

    @Test
    fun `should serialize and deserialize tag backup`() {
        // Arrange
        val original = aTagBackup(
            id = "tag-1",
            name = "Favorites",
            color = 0xFF4CAF50
        )

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<TagBackup>(jsonString)

        // Assert
        assertThat(restored.id).isEqualTo(original.id)
        assertThat(restored.name).isEqualTo(original.name)
        assertThat(restored.color).isEqualTo(original.color)
        assertThat(restored.createdAt).isEqualTo(original.createdAt)
    }

    @Test
    fun `should preserve tag color values correctly`() {
        // Arrange - test various color values including edge cases
        val colors = listOf(
            0xFF000000L, // Black with full alpha
            0xFFFFFFFF, // White with full alpha
            0x00000000L, // Transparent
            0xFF4CAF50, // Material Green
            0xFFE91E63  // Material Pink
        )

        for (color in colors) {
            val original = aTagBackup(color = color)

            // Act
            val jsonString = json.encodeToString(original)
            val restored = json.decodeFromString<TagBackup>(jsonString)

            // Assert
            assertThat(restored.color).isEqualTo(color)
        }
    }

    // ==================== PlaySessionBackup Tests ====================

    @Test
    fun `should serialize and deserialize play session backup`() {
        // Arrange
        val original = aPlaySessionBackup(
            id = "session-1",
            gameId = "game-1",
            playerCount = 4,
            players = "Alice, Bob, Charlie, David",
            winner = "Alice",
            notes = "Epic game night!",
            durationMinutes = 120
        )

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<PlaySessionBackup>(jsonString)

        // Assert
        assertThat(restored.id).isEqualTo(original.id)
        assertThat(restored.gameId).isEqualTo(original.gameId)
        assertThat(restored.playedAt).isEqualTo(original.playedAt)
        assertThat(restored.playerCount).isEqualTo(original.playerCount)
        assertThat(restored.players).isEqualTo(original.players)
        assertThat(restored.winner).isEqualTo(original.winner)
        assertThat(restored.notes).isEqualTo(original.notes)
        assertThat(restored.durationMinutes).isEqualTo(original.durationMinutes)
        assertThat(restored.createdAt).isEqualTo(original.createdAt)
    }

    @Test
    fun `should handle play session with null optional fields`() {
        // Arrange
        val original = PlaySessionBackup(
            id = "session-1",
            gameId = "game-1",
            playedAt = System.currentTimeMillis(),
            playerCount = null,
            players = null,
            winner = null,
            notes = null,
            durationMinutes = null,
            createdAt = System.currentTimeMillis()
        )

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<PlaySessionBackup>(jsonString)

        // Assert
        assertThat(restored.playerCount).isNull()
        assertThat(restored.players).isNull()
        assertThat(restored.winner).isNull()
        assertThat(restored.notes).isNull()
        assertThat(restored.durationMinutes).isNull()
    }

    // ==================== BackupData Tests ====================

    @Test
    fun `should serialize and deserialize empty backup`() {
        // Arrange
        val original = aBackupData(
            games = emptyList(),
            tags = emptyList(),
            gameTags = emptyList(),
            playSessions = emptyList()
        )

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.version).isEqualTo(3)
        assertThat(restored.games).isEmpty()
        assertThat(restored.tags).isEmpty()
        assertThat(restored.gameTags).isEmpty()
        assertThat(restored.playSessions).isEmpty()
        assertThat(restored.loans).isEmpty()
    }

    @Test
    fun `should serialize and deserialize comprehensive backup`() {
        // Arrange
        val original = aComprehensiveBackup()

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.games).hasSize(original.games.size)
        assertThat(restored.tags).hasSize(original.tags.size)
        assertThat(restored.gameTags).hasSize(original.gameTags.size)
        assertThat(restored.playSessions).hasSize(original.playSessions.size)
        assertThat(restored.loans).hasSize(original.loans.size)

        // Verify game relationships are preserved
        val restoredGame = restored.games.first()
        assertThat(restoredGame.id).isEqualTo(original.games.first().id)
    }

    @Test
    fun `should preserve backup version number`() {
        // Arrange
        val original = aBackupData(version = 3)

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.version).isEqualTo(3)
    }

    @Test
    fun `should preserve export timestamp`() {
        // Arrange
        val timestamp = 1700000000000L
        val original = aBackupData(exportedAt = timestamp)

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.exportedAt).isEqualTo(timestamp)
    }

    // ==================== Backward Compatibility Tests ====================

    @Test
    fun `should deserialize backup without optional new fields`() {
        // Arrange - simulate an older backup format missing newer fields
        val oldFormatJson = """
            {
                "version": 1,
                "exportedAt": 1700000000000,
                "games": [
                    {
                        "id": "game-1",
                        "title": "Test Game",
                        "normalizedTitle": "test game",
                        "played": false,
                        "isWishlist": false,
                        "createdAt": 1700000000000,
                        "updatedAt": 1700000000000
                    }
                ]
            }
        """.trimIndent()

        // Act
        val restored = json.decodeFromString<BackupData>(oldFormatJson)

        // Assert - should use defaults for missing fields
        assertThat(restored.games).hasSize(1)
        assertThat(restored.tags).isEmpty() // Default for missing field
        assertThat(restored.gameTags).isEmpty()
        assertThat(restored.playSessions).isEmpty()
        assertThat(restored.games.first().isSeenElsewhere).isFalse() // Default
        assertThat(restored.games.first().isExpansion).isFalse() // Default
    }

    @Test
    fun `should handle unknown fields in JSON gracefully`() {
        // Arrange - JSON with extra fields that don't exist in our model
        val jsonWithExtraFields = """
            {
                "version": 2,
                "exportedAt": 1700000000000,
                "games": [],
                "tags": [],
                "gameTags": [],
                "playSessions": [],
                "unknownField": "should be ignored",
                "anotherUnknown": 12345
            }
        """.trimIndent()

        // Act - should not throw
        val restored = json.decodeFromString<BackupData>(jsonWithExtraFields)

        // Assert
        assertThat(restored.version).isEqualTo(2)
        assertThat(restored.games).isEmpty()
    }

    // ==================== Large Data Tests ====================

    @Test
    fun `should handle backup with many games`() {
        // Arrange - create a backup with 100 games
        val games = (1..100).map { i ->
            aGameBackup(
                id = "game-$i",
                title = "Game $i",
                normalizedTitle = "game $i"
            )
        }
        val original = aBackupData(games = games)

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.games).hasSize(100)
        assertThat(restored.games.map { it.id }).containsExactlyElementsIn(games.map { it.id })
    }

    @Test
    fun `should handle game with long description`() {
        // Arrange - game with a very long description
        val longDescription = "A".repeat(10_000)
        val original = aGameBackup(description = longDescription)

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<GameBackup>(jsonString)

        // Assert
        assertThat(restored.description).isEqualTo(longDescription)
        assertThat(restored.description).hasLength(10_000)
    }

    // ==================== Game-Tag Relationship Tests ====================

    @Test
    fun `should serialize and deserialize game-tag relationships`() {
        // Arrange
        val gameTagBackup = aGameTagBackup(gameId = "game-1", tagId = "tag-1")
        val original = aBackupData(gameTags = listOf(gameTagBackup))

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.gameTags).hasSize(1)
        assertThat(restored.gameTags.first().gameId).isEqualTo("game-1")
        assertThat(restored.gameTags.first().tagId).isEqualTo("tag-1")
    }

    @Test
    fun `should handle game with multiple tags`() {
        // Arrange
        val gameId = "game-1"
        val gameTags = listOf(
            aGameTagBackup(gameId = gameId, tagId = "tag-1"),
            aGameTagBackup(gameId = gameId, tagId = "tag-2"),
            aGameTagBackup(gameId = gameId, tagId = "tag-3")
        )
        val original = aBackupData(gameTags = gameTags)

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.gameTags).hasSize(3)
        assertThat(restored.gameTags.map { it.tagId }).containsExactly("tag-1", "tag-2", "tag-3")
    }

    // ==================== PlaySessionImageBackup Tests ====================

    @Test
    fun `should serialize and deserialize play session image backup`() {
        // Arrange
        val original = aPlaySessionImageBackup(
            id = "img-1",
            playSessionId = "session-1",
            imageUri = "file:///data/user/0/app/files/session_photos/img-1.jpg"
        )

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<PlaySessionImageBackup>(jsonString)

        // Assert
        assertThat(restored.id).isEqualTo(original.id)
        assertThat(restored.playSessionId).isEqualTo(original.playSessionId)
        assertThat(restored.imageUri).isEqualTo(original.imageUri)
        assertThat(restored.createdAt).isEqualTo(original.createdAt)
    }

    @Test
    fun `should serialize and deserialize backup with play session images`() {
        // Arrange
        val sessionId = "session-1"
        val backup = BackupData(
            version = 4,
            exportedAt = System.currentTimeMillis(),
            games = listOf(aGameBackup(id = "game-1")),
            playSessions = listOf(aPlaySessionBackup(id = sessionId, gameId = "game-1")),
            playSessionImages = listOf(
                aPlaySessionImageBackup(id = "img-1", playSessionId = sessionId),
                aPlaySessionImageBackup(id = "img-2", playSessionId = sessionId)
            )
        )

        // Act
        val jsonString = json.encodeToString(backup)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.version).isEqualTo(4)
        assertThat(restored.playSessionImages).hasSize(2)
        assertThat(restored.playSessionImages.map { it.playSessionId }).containsExactly(sessionId, sessionId)
    }

    @Test
    fun `should handle backup with empty play session images`() {
        // Arrange
        val backup = BackupData(
            version = 4,
            exportedAt = System.currentTimeMillis(),
            games = listOf(aGameBackup(id = "game-1")),
            playSessions = listOf(aPlaySessionBackup(id = "session-1", gameId = "game-1")),
            playSessionImages = emptyList()
        )

        // Act
        val jsonString = json.encodeToString(backup)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.playSessionImages).isEmpty()
    }

    @Test
    fun `should deserialize version 3 backup without playSessionImages field`() {
        // Arrange - simulate a version 3 backup without the new field
        val oldFormatJson = """
            {
                "version": 3,
                "exportedAt": 1700000000000,
                "games": [],
                "tags": [],
                "gameTags": [],
                "playSessions": [],
                "loans": []
            }
        """.trimIndent()

        // Act
        val restored = json.decodeFromString<BackupData>(oldFormatJson)

        // Assert - should use default empty list for missing playSessionImages
        assertThat(restored.version).isEqualTo(3)
        assertThat(restored.playSessionImages).isEmpty()
    }

    @Test
    fun `should preserve version 4 with comprehensive backup including images`() {
        // Arrange
        val original = aComprehensiveBackupWithImages()

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.version).isEqualTo(4)
        assertThat(restored.games).hasSize(original.games.size)
        assertThat(restored.playSessions).hasSize(original.playSessions.size)
        assertThat(restored.playSessionImages).hasSize(original.playSessionImages.size)

        // Verify image URIs are preserved
        val originalUris = original.playSessionImages.map { it.imageUri }
        val restoredUris = restored.playSessionImages.map { it.imageUri }
        assertThat(restoredUris).containsExactlyElementsIn(originalUris)
    }

    @Test
    fun `should handle special characters in image URI`() {
        // Arrange - URI with spaces and special characters
        val original = aPlaySessionImageBackup(
            id = "img-1",
            playSessionId = "session-1",
            imageUri = "file:///data/user/0/app/files/session photos/image with spaces.jpg"
        )

        // Act
        val jsonString = json.encodeToString(original)
        val restored = json.decodeFromString<PlaySessionImageBackup>(jsonString)

        // Assert
        assertThat(restored.imageUri).isEqualTo(original.imageUri)
    }
}
