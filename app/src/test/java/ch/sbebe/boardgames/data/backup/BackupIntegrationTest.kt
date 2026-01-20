package ch.sbebe.boardgames.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ch.sbebe.boardgames.data.backup.BackupTestData.aGameBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aGameEntity
import ch.sbebe.boardgames.data.backup.BackupTestData.aGameTagBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aPlaySessionBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aPlaySessionEntity
import ch.sbebe.boardgames.data.backup.BackupTestData.aPlaySessionImageBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aTagBackup
import ch.sbebe.boardgames.data.backup.BackupTestData.aTagEntity
import ch.sbebe.boardgames.data.local.AppDatabase
import ch.sbebe.boardgames.data.local.GameDao
import ch.sbebe.boardgames.data.local.PlaySessionDao
import ch.sbebe.boardgames.data.local.PlaySessionImageDao
import ch.sbebe.boardgames.data.local.TagDao
import ch.sbebe.boardgames.data.local.entity.PlaySessionImageEntity
import ch.sbebe.boardgames.data.local.entity.GameTagCrossRef
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * Integration tests for backup/restore functionality.
 *
 * These tests verify the complete round-trip:
 * Database -> Export to JSON -> Import from JSON -> Database
 *
 * Using Robolectric to provide an Android context for Room database.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], manifest = Config.NONE)
class BackupIntegrationTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var gameDao: GameDao
    private lateinit var tagDao: TagDao
    private lateinit var playSessionDao: PlaySessionDao
    private lateinit var playSessionImageDao: PlaySessionImageDao
    private lateinit var json: Json

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        gameDao = database.gameDao()
        tagDao = database.tagDao()
        playSessionDao = database.playSessionDao()
        playSessionImageDao = database.playSessionImageDao()
        json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    // ==================== Export Tests ====================

    @Test
    fun `should export empty database`() = runTest {
        // Act
        val games = gameDao.getAllGames().first()
        val tags = tagDao.getAllTags().first()
        val playSessions = playSessionDao.getAllPlaySessions().first()

        val backup = BackupData(
            games = games.map { it.toBackup() },
            tags = tags.map { it.toBackup() },
            gameTags = emptyList(),
            playSessions = playSessions.map { it.toBackup() }
        )

        val jsonString = json.encodeToString(backup)

        // Assert
        assertThat(jsonString).isNotEmpty()
        val restored = json.decodeFromString<BackupData>(jsonString)
        assertThat(restored.games).isEmpty()
        assertThat(restored.tags).isEmpty()
        assertThat(restored.playSessions).isEmpty()
    }

    @Test
    fun `should export single game with all fields`() = runTest {
        // Arrange
        val game = aGameEntity(
            id = "game-1",
            title = "Catan",
            bggId = 13,
            bggRating = 7.2,
            myRating = 8,
            played = true
        )
        gameDao.insertGame(game)

        // Act
        val games = gameDao.getAllGames().first()
        val backup = BackupData(
            games = games.map { it.toBackup() }
        )
        val jsonString = json.encodeToString(backup)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.games).hasSize(1)
        val restoredGame = restored.games.first()
        assertThat(restoredGame.id).isEqualTo("game-1")
        assertThat(restoredGame.title).isEqualTo("Catan")
        assertThat(restoredGame.bggId).isEqualTo(13)
        assertThat(restoredGame.bggRating).isEqualTo(7.2)
        assertThat(restoredGame.myRating).isEqualTo(8)
        assertThat(restoredGame.played).isTrue()
    }

    @Test
    fun `should export games with tags and relationships`() = runTest {
        // Arrange
        val game = aGameEntity(id = "game-1", title = "Catan")
        val tag = aTagEntity(id = "tag-1", name = "Favorites")
        gameDao.insertGame(game)
        tagDao.insertTag(tag)
        tagDao.addTagToGame(GameTagCrossRef("game-1", "tag-1"))

        // Act
        val games = gameDao.getAllGames().first()
        val tags = tagDao.getAllTags().first()
        val gameTags = tagDao.getAllGameTagMappings().first()

        val backup = BackupData(
            games = games.map { it.toBackup() },
            tags = tags.map { it.toBackup() },
            gameTags = gameTags.map { GameTagBackup(it.gameId, it.tagId) }
        )
        val jsonString = json.encodeToString(backup)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.games).hasSize(1)
        assertThat(restored.tags).hasSize(1)
        assertThat(restored.gameTags).hasSize(1)
        assertThat(restored.gameTags.first().gameId).isEqualTo("game-1")
        assertThat(restored.gameTags.first().tagId).isEqualTo("tag-1")
    }

    @Test
    fun `should export play sessions`() = runTest {
        // Arrange
        val game = aGameEntity(id = "game-1", title = "Catan")
        gameDao.insertGame(game)

        val session = aPlaySessionEntity(
            id = "session-1",
            gameId = "game-1",
            playerCount = 4,
            winner = "Alice"
        )
        playSessionDao.insertPlaySession(session)

        // Act
        val games = gameDao.getAllGames().first()
        val playSessions = playSessionDao.getAllPlaySessions().first()

        val backup = BackupData(
            games = games.map { it.toBackup() },
            playSessions = playSessions.map { it.toBackup() }
        )
        val jsonString = json.encodeToString(backup)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.playSessions).hasSize(1)
        val restoredSession = restored.playSessions.first()
        assertThat(restoredSession.gameId).isEqualTo("game-1")
        assertThat(restoredSession.playerCount).isEqualTo(4)
        assertThat(restoredSession.winner).isEqualTo("Alice")
    }

    // ==================== Import Tests (Empty Database) ====================

    @Test
    fun `should import games into empty database`() = runTest {
        // Arrange
        val backup = BackupData(
            games = listOf(
                aGameBackup(id = "game-1", title = "Catan"),
                aGameBackup(id = "game-2", title = "Ticket to Ride")
            )
        )
        val jsonString = json.encodeToString(backup)

        // Act
        val parsedBackup = json.decodeFromString<BackupData>(jsonString)
        for (gameBackup in parsedBackup.games) {
            gameDao.insertGame(gameBackup.toEntity())
        }

        // Assert
        val games = gameDao.getAllGames().first()
        assertThat(games).hasSize(2)
        assertThat(games.map { it.title }).containsExactly("Catan", "Ticket to Ride")
    }

    @Test
    fun `should import tags and game-tag relationships`() = runTest {
        // Arrange
        val gameId = "game-1"
        val tagId = "tag-1"

        val backup = BackupData(
            games = listOf(aGameBackup(id = gameId, title = "Catan")),
            tags = listOf(aTagBackup(id = tagId, name = "Favorites")),
            gameTags = listOf(aGameTagBackup(gameId = gameId, tagId = tagId))
        )
        val jsonString = json.encodeToString(backup)

        // Act
        val parsedBackup = json.decodeFromString<BackupData>(jsonString)

        // Import games
        for (gameBackup in parsedBackup.games) {
            gameDao.insertGame(gameBackup.toEntity())
        }

        // Import tags
        for (tagBackup in parsedBackup.tags) {
            tagDao.insertTag(tagBackup.toEntity())
        }

        // Import relationships
        for (gameTagBackup in parsedBackup.gameTags) {
            tagDao.addTagToGame(GameTagCrossRef(gameTagBackup.gameId, gameTagBackup.tagId))
        }

        // Assert
        val tags = tagDao.getAllTags().first()
        assertThat(tags).hasSize(1)
        assertThat(tags.first().name).isEqualTo("Favorites")

        val gameTags = tagDao.getTagsForGame(gameId).first()
        assertThat(gameTags).hasSize(1)
        assertThat(gameTags.first().id).isEqualTo(tagId)
    }

    @Test
    fun `should import play sessions`() = runTest {
        // Arrange
        val gameId = "game-1"
        val backup = BackupData(
            games = listOf(aGameBackup(id = gameId, title = "Catan")),
            playSessions = listOf(
                aPlaySessionBackup(id = "session-1", gameId = gameId, playerCount = 3),
                aPlaySessionBackup(id = "session-2", gameId = gameId, playerCount = 4)
            )
        )

        // Act
        val parsedBackup = json.decodeFromString<BackupData>(json.encodeToString(backup))

        for (gameBackup in parsedBackup.games) {
            gameDao.insertGame(gameBackup.toEntity())
        }
        for (sessionBackup in parsedBackup.playSessions) {
            playSessionDao.insertPlaySession(sessionBackup.toEntity())
        }

        // Assert
        val sessions = playSessionDao.getPlaySessionsForGame(gameId).first()
        assertThat(sessions).hasSize(2)
    }

    // ==================== Import Tests (Merge Scenarios) ====================

    @Test
    fun `should skip existing games with SKIP_EXISTING strategy`() = runTest {
        // Arrange - existing game in database
        val existingGame = aGameEntity(
            id = "game-1",
            title = "Catan",
            normalizedTitle = "catan",
            myRating = 9 // Local rating
        )
        gameDao.insertGame(existingGame)

        // Backup with same game but different rating
        val backup = BackupData(
            games = listOf(
                aGameBackup(
                    id = "different-id", // Different ID
                    title = "Catan",
                    normalizedTitle = "catan",
                    myRating = 7 // Different rating
                )
            )
        )

        // Act - implement skip logic
        for (gameBackup in backup.games) {
            val existingByTitle = gameDao.getGameByNormalizedTitle(gameBackup.normalizedTitle)
            if (existingByTitle == null) {
                gameDao.insertGame(gameBackup.toEntity())
            }
            // SKIP_EXISTING: do nothing if exists
        }

        // Assert - rating should remain 9 (not overwritten)
        val games = gameDao.getAllGames().first()
        assertThat(games).hasSize(1)
        assertThat(games.first().myRating).isEqualTo(9)
    }

    @Test
    fun `should overwrite existing games with OVERWRITE strategy`() = runTest {
        // Arrange
        val existingGame = aGameEntity(
            id = "game-1",
            title = "Catan",
            normalizedTitle = "catan",
            myRating = 9
        )
        gameDao.insertGame(existingGame)

        val backup = BackupData(
            games = listOf(
                aGameBackup(
                    id = "game-1",
                    title = "Catan",
                    normalizedTitle = "catan",
                    myRating = 7,
                    description = "Updated description"
                )
            )
        )

        // Act - implement overwrite logic
        for (gameBackup in backup.games) {
            val existing = gameDao.getGameByNormalizedTitle(gameBackup.normalizedTitle)
            if (existing != null) {
                gameDao.updateGame(gameBackup.toEntity().copy(id = existing.id))
            } else {
                gameDao.insertGame(gameBackup.toEntity())
            }
        }

        // Assert - rating should be 7 (overwritten)
        val games = gameDao.getAllGames().first()
        assertThat(games).hasSize(1)
        assertThat(games.first().myRating).isEqualTo(7)
        assertThat(games.first().description).isEqualTo("Updated description")
    }

    @Test
    fun `should merge existing games with MERGE strategy`() = runTest {
        // Arrange
        val existingGame = aGameEntity(
            id = "game-1",
            title = "Catan",
            normalizedTitle = "catan",
            myRating = 9,
            notes = "My notes",
            description = null, // No description locally
            played = false
        )
        gameDao.insertGame(existingGame)

        val backup = BackupData(
            games = listOf(
                aGameBackup(
                    id = "game-1",
                    title = "Catan",
                    normalizedTitle = "catan",
                    myRating = null, // No rating in backup
                    notes = null, // No notes in backup
                    description = "Description from backup",
                    played = true // Played in backup
                )
            )
        )

        // Act - implement merge logic
        for (gameBackup in backup.games) {
            val existing = gameDao.getGameByNormalizedTitle(gameBackup.normalizedTitle)
            if (existing != null) {
                val merged = existing.copy(
                    description = gameBackup.description ?: existing.description,
                    myRating = gameBackup.myRating ?: existing.myRating,
                    notes = gameBackup.notes ?: existing.notes,
                    played = gameBackup.played || existing.played
                )
                gameDao.updateGame(merged)
            } else {
                gameDao.insertGame(gameBackup.toEntity())
            }
        }

        // Assert - should have merged values
        val games = gameDao.getAllGames().first()
        assertThat(games).hasSize(1)
        val game = games.first()
        assertThat(game.myRating).isEqualTo(9) // Kept from existing
        assertThat(game.notes).isEqualTo("My notes") // Kept from existing
        assertThat(game.description).isEqualTo("Description from backup") // Filled from backup
        assertThat(game.played).isTrue() // OR logic
    }

    // ==================== Full Round-Trip Tests ====================

    @Test
    fun `should perform complete round-trip export and import`() = runTest {
        // Arrange - create a complete database state
        val game1 = aGameEntity(id = "game-1", title = "Catan", bggId = 13, myRating = 8)
        val game2 = aGameEntity(id = "game-2", title = "Ticket to Ride", bggId = 9209)
        val tag = aTagEntity(id = "tag-1", name = "Favorites")
        val session = aPlaySessionEntity(id = "session-1", gameId = "game-1", playerCount = 4)

        gameDao.insertGame(game1)
        gameDao.insertGame(game2)
        tagDao.insertTag(tag)
        tagDao.addTagToGame(GameTagCrossRef("game-1", "tag-1"))
        playSessionDao.insertPlaySession(session)

        // Export
        val games = gameDao.getAllGames().first()
        val tags = tagDao.getAllTags().first()
        val gameTags = tagDao.getAllGameTagMappings().first()
        val playSessions = playSessionDao.getAllPlaySessions().first()

        val backup = BackupData(
            games = games.map { it.toBackup() },
            tags = tags.map { it.toBackup() },
            gameTags = gameTags.map { GameTagBackup(it.gameId, it.tagId) },
            playSessions = playSessions.map { it.toBackup() }
        )
        val jsonString = json.encodeToString(backup)

        // Clear database (simulate reinstall)
        database.clearAllTables()

        // Verify empty
        assertThat(gameDao.getAllGames().first()).isEmpty()

        // Import
        val parsedBackup = json.decodeFromString<BackupData>(jsonString)

        for (gameBackup in parsedBackup.games) {
            gameDao.insertGame(gameBackup.toEntity())
        }
        for (tagBackup in parsedBackup.tags) {
            tagDao.insertTag(tagBackup.toEntity())
        }
        for (gameTagBackup in parsedBackup.gameTags) {
            tagDao.addTagToGame(GameTagCrossRef(gameTagBackup.gameId, gameTagBackup.tagId))
        }
        for (sessionBackup in parsedBackup.playSessions) {
            playSessionDao.insertPlaySession(sessionBackup.toEntity())
        }

        // Assert - all data restored
        val restoredGames = gameDao.getAllGames().first()
        val restoredTags = tagDao.getAllTags().first()
        val restoredGameTags = tagDao.getAllGameTagMappings().first()
        val restoredSessions = playSessionDao.getAllPlaySessions().first()

        assertThat(restoredGames).hasSize(2)
        assertThat(restoredGames.map { it.title }).containsExactly("Catan", "Ticket to Ride")
        assertThat(restoredGames.find { it.id == "game-1" }?.myRating).isEqualTo(8)

        assertThat(restoredTags).hasSize(1)
        assertThat(restoredTags.first().name).isEqualTo("Favorites")

        assertThat(restoredGameTags).hasSize(1)

        assertThat(restoredSessions).hasSize(1)
        assertThat(restoredSessions.first().playerCount).isEqualTo(4)
    }

    @Test
    fun `should handle large collection backup and restore`() = runTest {
        // Arrange - create 100 games
        val games = (1..100).map { i ->
            aGameEntity(
                id = "game-$i",
                title = "Game $i",
                normalizedTitle = "game $i",
                bggId = i,
                played = i % 2 == 0
            )
        }
        games.forEach { gameDao.insertGame(it) }

        // Export
        val exportedGames = gameDao.getAllGames().first()
        val backup = BackupData(games = exportedGames.map { it.toBackup() })
        val jsonString = json.encodeToString(backup)

        // Clear and import
        database.clearAllTables()
        val parsedBackup = json.decodeFromString<BackupData>(jsonString)
        for (gameBackup in parsedBackup.games) {
            gameDao.insertGame(gameBackup.toEntity())
        }

        // Assert
        val restoredGames = gameDao.getAllGames().first()
        assertThat(restoredGames).hasSize(100)
        assertThat(restoredGames.count { it.played }).isEqualTo(50)
    }

    // ==================== Error Handling Tests ====================

    @Test
    fun `should handle orphaned play sessions gracefully`() = runTest {
        // Arrange - backup with play session but missing game
        val backup = BackupData(
            games = emptyList(), // No games!
            playSessions = listOf(
                aPlaySessionBackup(id = "session-1", gameId = "non-existent-game")
            )
        )

        // Act - try to import
        val parsedBackup = json.decodeFromString<BackupData>(json.encodeToString(backup))

        for (sessionBackup in parsedBackup.playSessions) {
            // Check if game exists before inserting session
            val gameExists = gameDao.getGameById(sessionBackup.gameId) != null
            if (gameExists) {
                playSessionDao.insertPlaySession(sessionBackup.toEntity())
            }
            // Skip if game doesn't exist
        }

        // Assert - no sessions imported (game doesn't exist)
        val sessions = playSessionDao.getAllPlaySessions().first()
        assertThat(sessions).isEmpty()
    }

    @Test
    fun `should handle orphaned game-tag relationships gracefully`() = runTest {
        // Arrange - backup with game-tag but missing tag
        val backup = BackupData(
            games = listOf(aGameBackup(id = "game-1", title = "Catan")),
            tags = emptyList(), // No tags!
            gameTags = listOf(aGameTagBackup(gameId = "game-1", tagId = "non-existent-tag"))
        )

        // Act
        val parsedBackup = json.decodeFromString<BackupData>(json.encodeToString(backup))

        for (gameBackup in parsedBackup.games) {
            gameDao.insertGame(gameBackup.toEntity())
        }

        for (gameTagBackup in parsedBackup.gameTags) {
            val gameExists = gameDao.getGameById(gameTagBackup.gameId) != null
            val tagExists = tagDao.getTagById(gameTagBackup.tagId) != null

            if (gameExists && tagExists) {
                tagDao.addTagToGame(GameTagCrossRef(gameTagBackup.gameId, gameTagBackup.tagId))
            }
        }

        // Assert - game imported but relationship skipped
        val games = gameDao.getAllGames().first()
        assertThat(games).hasSize(1)

        val gameTags = tagDao.getAllGameTagMappings().first()
        assertThat(gameTags).isEmpty()
    }

    // ==================== Play Session Image Tests ====================

    @Test
    fun `should export play session images`() = runTest {
        // Arrange
        val game = aGameEntity(id = "game-1", title = "Catan")
        gameDao.insertGame(game)

        val session = aPlaySessionEntity(id = "session-1", gameId = "game-1")
        playSessionDao.insertPlaySession(session)

        val image1 = PlaySessionImageEntity(
            id = "img-1",
            playSessionId = "session-1",
            imageUri = "file:///data/app/photos/img-1.jpg"
        )
        val image2 = PlaySessionImageEntity(
            id = "img-2",
            playSessionId = "session-1",
            imageUri = "file:///data/app/photos/img-2.jpg"
        )
        playSessionImageDao.insertImage(image1)
        playSessionImageDao.insertImage(image2)

        // Act
        val images = playSessionImageDao.getAllImages()
        val backup = BackupData(
            version = 4,
            games = gameDao.getAllGames().first().map { it.toBackup() },
            playSessions = playSessionDao.getAllPlaySessions().first().map { it.toBackup() },
            playSessionImages = images.map { it.toBackup() }
        )
        val jsonString = json.encodeToString(backup)
        val restored = json.decodeFromString<BackupData>(jsonString)

        // Assert
        assertThat(restored.playSessionImages).hasSize(2)
        assertThat(restored.playSessionImages.map { it.id }).containsExactly("img-1", "img-2")
    }

    @Test
    fun `should import play session images`() = runTest {
        // Arrange
        val gameId = "game-1"
        val sessionId = "session-1"
        val backup = BackupData(
            version = 4,
            games = listOf(aGameBackup(id = gameId, title = "Catan")),
            playSessions = listOf(aPlaySessionBackup(id = sessionId, gameId = gameId)),
            playSessionImages = listOf(
                aPlaySessionImageBackup(id = "img-1", playSessionId = sessionId),
                aPlaySessionImageBackup(id = "img-2", playSessionId = sessionId)
            )
        )

        // Act
        val parsedBackup = json.decodeFromString<BackupData>(json.encodeToString(backup))

        for (gameBackup in parsedBackup.games) {
            gameDao.insertGame(gameBackup.toEntity())
        }
        for (sessionBackup in parsedBackup.playSessions) {
            playSessionDao.insertPlaySession(sessionBackup.toEntity())
        }
        for (imageBackup in parsedBackup.playSessionImages) {
            playSessionImageDao.insertImage(imageBackup.toEntity())
        }

        // Assert
        val images = playSessionImageDao.getImagesForSessionOnce(sessionId)
        assertThat(images).hasSize(2)
        assertThat(images.map { it.id }).containsExactly("img-1", "img-2")
    }

    @Test
    fun `should handle orphaned play session images gracefully`() = runTest {
        // Arrange - backup with images but missing session
        val backup = BackupData(
            version = 4,
            games = listOf(aGameBackup(id = "game-1", title = "Catan")),
            playSessions = emptyList(), // No sessions!
            playSessionImages = listOf(
                aPlaySessionImageBackup(id = "img-1", playSessionId = "non-existent-session")
            )
        )

        // Act
        val parsedBackup = json.decodeFromString<BackupData>(json.encodeToString(backup))

        for (gameBackup in parsedBackup.games) {
            gameDao.insertGame(gameBackup.toEntity())
        }

        for (imageBackup in parsedBackup.playSessionImages) {
            // Check if session exists before inserting image
            val sessionExists = playSessionDao.getPlaySessionById(imageBackup.playSessionId) != null
            if (sessionExists) {
                playSessionImageDao.insertImage(imageBackup.toEntity())
            }
        }

        // Assert - no images imported (session doesn't exist)
        val images = playSessionImageDao.getAllImages()
        assertThat(images).isEmpty()
    }

    @Test
    fun `should perform complete round-trip with play session images`() = runTest {
        // Arrange - create complete database state with images
        val game = aGameEntity(id = "game-1", title = "Catan", bggId = 13, myRating = 8)
        val session = aPlaySessionEntity(id = "session-1", gameId = "game-1", playerCount = 4)
        val image1 = PlaySessionImageEntity(
            id = "img-1",
            playSessionId = "session-1",
            imageUri = "file:///data/app/photos/img-1.jpg"
        )
        val image2 = PlaySessionImageEntity(
            id = "img-2",
            playSessionId = "session-1",
            imageUri = "file:///data/app/photos/img-2.jpg"
        )

        gameDao.insertGame(game)
        playSessionDao.insertPlaySession(session)
        playSessionImageDao.insertImage(image1)
        playSessionImageDao.insertImage(image2)

        // Export
        val backup = BackupData(
            version = 4,
            games = gameDao.getAllGames().first().map { it.toBackup() },
            playSessions = playSessionDao.getAllPlaySessions().first().map { it.toBackup() },
            playSessionImages = playSessionImageDao.getAllImages().map { it.toBackup() }
        )
        val jsonString = json.encodeToString(backup)

        // Clear database
        database.clearAllTables()
        assertThat(playSessionImageDao.getAllImages()).isEmpty()

        // Import
        val parsedBackup = json.decodeFromString<BackupData>(jsonString)

        for (gameBackup in parsedBackup.games) {
            gameDao.insertGame(gameBackup.toEntity())
        }
        for (sessionBackup in parsedBackup.playSessions) {
            playSessionDao.insertPlaySession(sessionBackup.toEntity())
        }
        for (imageBackup in parsedBackup.playSessionImages) {
            playSessionImageDao.insertImage(imageBackup.toEntity())
        }

        // Assert - all data restored
        val restoredImages = playSessionImageDao.getImagesForSessionOnce("session-1")
        assertThat(restoredImages).hasSize(2)
        assertThat(restoredImages.map { it.imageUri }).containsExactly(
            "file:///data/app/photos/img-1.jpg",
            "file:///data/app/photos/img-2.jpg"
        )
    }

    // ==================== Helper Extensions ====================

    private fun PlaySessionImageEntity.toBackup() = PlaySessionImageBackup(
        id = id,
        playSessionId = playSessionId,
        imageUri = imageUri,
        createdAt = createdAt
    )

    private fun PlaySessionImageBackup.toEntity() = PlaySessionImageEntity(
        id = id,
        playSessionId = playSessionId,
        imageUri = imageUri,
        createdAt = createdAt
    )

    private fun ch.sbebe.boardgames.data.local.entity.GameEntity.toBackup() = GameBackup(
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
        isSeenElsewhere = isSeenElsewhere,
        nicePhotoUri = nicePhotoUri,
        notes = notes,
        categoriesJson = categoriesJson,
        mechanicsJson = mechanicsJson,
        bggImageUrl = bggImageUrl,
        localBggImagePath = localBggImagePath,
        isExpansion = isExpansion,
        parentGameId = parentGameId,
        parentBggId = parentBggId,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun ch.sbebe.boardgames.data.local.entity.TagEntity.toBackup() = TagBackup(
        id = id,
        name = name,
        color = color,
        createdAt = createdAt
    )

    private fun ch.sbebe.boardgames.data.local.entity.PlaySessionEntity.toBackup() = PlaySessionBackup(
        id = id,
        gameId = gameId,
        playedAt = playedAt,
        playerCount = playerCount,
        players = players,
        winner = winner,
        notes = notes,
        durationMinutes = durationMinutes,
        createdAt = createdAt
    )

    private fun GameBackup.toEntity() = ch.sbebe.boardgames.data.local.entity.GameEntity(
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
        isSeenElsewhere = isSeenElsewhere,
        nicePhotoUri = nicePhotoUri,
        notes = notes,
        categoriesJson = categoriesJson,
        mechanicsJson = mechanicsJson,
        bggImageUrl = bggImageUrl,
        localBggImagePath = localBggImagePath,
        isExpansion = isExpansion,
        parentGameId = parentGameId,
        parentBggId = parentBggId,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun TagBackup.toEntity() = ch.sbebe.boardgames.data.local.entity.TagEntity(
        id = id,
        name = name,
        color = color,
        createdAt = createdAt
    )

    private fun PlaySessionBackup.toEntity() = ch.sbebe.boardgames.data.local.entity.PlaySessionEntity(
        id = id,
        gameId = gameId,
        playedAt = playedAt,
        playerCount = playerCount,
        players = players,
        winner = winner,
        notes = notes,
        durationMinutes = durationMinutes,
        createdAt = createdAt
    )
}
