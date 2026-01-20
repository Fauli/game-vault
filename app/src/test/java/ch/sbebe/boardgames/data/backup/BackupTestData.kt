package ch.sbebe.boardgames.data.backup

import ch.sbebe.boardgames.data.local.entity.GameEntity
import ch.sbebe.boardgames.data.local.entity.GameTagCrossRef
import ch.sbebe.boardgames.data.local.entity.LoanEntity
import ch.sbebe.boardgames.data.local.entity.PlaySessionEntity
import ch.sbebe.boardgames.data.local.entity.TagEntity
import java.util.UUID

/**
 * Test data builders for backup/restore tests.
 * Following the test data builder pattern for readable, maintainable tests.
 */
object BackupTestData {

    // Default timestamps for consistent testing
    private const val DEFAULT_CREATED_AT = 1700000000000L
    private const val DEFAULT_UPDATED_AT = 1700000001000L
    private const val DEFAULT_PLAYED_AT = 1700000002000L

    /**
     * Creates a GameBackup with sensible defaults.
     * Override any field as needed for specific test scenarios.
     */
    fun aGameBackup(
        id: String = UUID.randomUUID().toString(),
        title: String = "Test Game",
        normalizedTitle: String = title.lowercase(),
        bggId: Int? = null,
        bggRating: Double? = null,
        minPlayers: Int? = 2,
        maxPlayers: Int? = 4,
        bestPlayerCount: Int? = null,
        yearPublished: Int? = 2020,
        playingTime: Int? = 60,
        weight: Double? = null,
        description: String? = null,
        myRating: Int? = null,
        played: Boolean = false,
        lastPlayedAt: Long? = null,
        isWishlist: Boolean = false,
        isSeenElsewhere: Boolean = false,
        nicePhotoUri: String? = null,
        notes: String? = null,
        categoriesJson: String? = null,
        mechanicsJson: String? = null,
        bggImageUrl: String? = null,
        localBggImagePath: String? = null,
        isExpansion: Boolean = false,
        parentGameId: String? = null,
        parentBggId: Int? = null,
        lentToPersonName: String? = null,
        lentAt: Long? = null,
        borrowedFromPersonName: String? = null,
        borrowedAt: Long? = null,
        createdAt: Long = DEFAULT_CREATED_AT,
        updatedAt: Long = DEFAULT_UPDATED_AT
    ) = GameBackup(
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
        lentToPersonName = lentToPersonName,
        lentAt = lentAt,
        borrowedFromPersonName = borrowedFromPersonName,
        borrowedAt = borrowedAt,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    /**
     * Creates a GameEntity with sensible defaults.
     */
    fun aGameEntity(
        id: String = UUID.randomUUID().toString(),
        title: String = "Test Game",
        normalizedTitle: String = title.lowercase(),
        bggId: Int? = null,
        bggRating: Double? = null,
        minPlayers: Int? = 2,
        maxPlayers: Int? = 4,
        bestPlayerCount: Int? = null,
        yearPublished: Int? = 2020,
        playingTime: Int? = 60,
        weight: Double? = null,
        description: String? = null,
        myRating: Int? = null,
        played: Boolean = false,
        lastPlayedAt: Long? = null,
        isWishlist: Boolean = false,
        isSeenElsewhere: Boolean = false,
        nicePhotoUri: String? = null,
        notes: String? = null,
        categoriesJson: String? = null,
        mechanicsJson: String? = null,
        bggImageUrl: String? = null,
        localBggImagePath: String? = null,
        isExpansion: Boolean = false,
        parentGameId: String? = null,
        parentBggId: Int? = null,
        lentToPersonName: String? = null,
        lentAt: Long? = null,
        borrowedFromPersonName: String? = null,
        borrowedAt: Long? = null,
        createdAt: Long = DEFAULT_CREATED_AT,
        updatedAt: Long = DEFAULT_UPDATED_AT
    ) = GameEntity(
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
        lentToPersonName = lentToPersonName,
        lentAt = lentAt,
        borrowedFromPersonName = borrowedFromPersonName,
        borrowedAt = borrowedAt,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    /**
     * Creates a TagBackup with sensible defaults.
     */
    fun aTagBackup(
        id: String = UUID.randomUUID().toString(),
        name: String = "Test Tag",
        color: Long = 0xFF4CAF50, // Material Green
        createdAt: Long = DEFAULT_CREATED_AT
    ) = TagBackup(
        id = id,
        name = name,
        color = color,
        createdAt = createdAt
    )

    /**
     * Creates a TagEntity with sensible defaults.
     */
    fun aTagEntity(
        id: String = UUID.randomUUID().toString(),
        name: String = "Test Tag",
        color: Long = 0xFF4CAF50,
        createdAt: Long = DEFAULT_CREATED_AT
    ) = TagEntity(
        id = id,
        name = name,
        color = color,
        createdAt = createdAt
    )

    /**
     * Creates a GameTagBackup for linking games and tags.
     */
    fun aGameTagBackup(
        gameId: String,
        tagId: String
    ) = GameTagBackup(
        gameId = gameId,
        tagId = tagId
    )

    /**
     * Creates a GameTagCrossRef entity.
     */
    fun aGameTagCrossRef(
        gameId: String,
        tagId: String
    ) = GameTagCrossRef(
        gameId = gameId,
        tagId = tagId
    )

    /**
     * Creates a PlaySessionBackup with sensible defaults.
     */
    fun aPlaySessionBackup(
        id: String = UUID.randomUUID().toString(),
        gameId: String,
        playedAt: Long = DEFAULT_PLAYED_AT,
        playerCount: Int? = 3,
        players: String? = "Alice, Bob, Charlie",
        winner: String? = "Alice",
        notes: String? = null,
        durationMinutes: Int? = 90,
        createdAt: Long = DEFAULT_CREATED_AT
    ) = PlaySessionBackup(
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

    /**
     * Creates a PlaySessionEntity with sensible defaults.
     */
    fun aPlaySessionEntity(
        id: String = UUID.randomUUID().toString(),
        gameId: String,
        playedAt: Long = DEFAULT_PLAYED_AT,
        playerCount: Int? = 3,
        players: String? = "Alice, Bob, Charlie",
        winner: String? = "Alice",
        notes: String? = null,
        durationMinutes: Int? = 90,
        createdAt: Long = DEFAULT_CREATED_AT
    ) = PlaySessionEntity(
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

    /**
     * Creates a LoanBackup with sensible defaults.
     */
    fun aLoanBackup(
        id: String = UUID.randomUUID().toString(),
        gameId: String,
        loanType: String = LoanEntity.LOAN_TYPE_LENT,
        personName: String = "John",
        startedAt: Long = DEFAULT_CREATED_AT,
        returnedAt: Long? = null,
        isActive: Boolean = true,
        notes: String? = null
    ) = LoanBackup(
        id = id,
        gameId = gameId,
        loanType = loanType,
        personName = personName,
        startedAt = startedAt,
        returnedAt = returnedAt,
        isActive = isActive,
        notes = notes
    )

    /**
     * Creates a LoanEntity with sensible defaults.
     */
    fun aLoanEntity(
        id: String = UUID.randomUUID().toString(),
        gameId: String,
        loanType: String = LoanEntity.LOAN_TYPE_LENT,
        personName: String = "John",
        startedAt: Long = DEFAULT_CREATED_AT,
        returnedAt: Long? = null,
        isActive: Boolean = true,
        notes: String? = null
    ) = LoanEntity(
        id = id,
        gameId = gameId,
        loanType = loanType,
        personName = personName,
        startedAt = startedAt,
        returnedAt = returnedAt,
        isActive = isActive,
        notes = notes
    )

    /**
     * Creates a complete BackupData with optional components.
     */
    fun aBackupData(
        version: Int = 3,
        exportedAt: Long = System.currentTimeMillis(),
        games: List<GameBackup> = emptyList(),
        tags: List<TagBackup> = emptyList(),
        gameTags: List<GameTagBackup> = emptyList(),
        playSessions: List<PlaySessionBackup> = emptyList(),
        loans: List<LoanBackup> = emptyList()
    ) = BackupData(
        version = version,
        exportedAt = exportedAt,
        games = games,
        tags = tags,
        gameTags = gameTags,
        playSessions = playSessions,
        loans = loans
    )

    // Pre-built test scenarios

    /**
     * A fully-populated game with all fields set.
     * Use this to test that no fields are lost during backup/restore.
     */
    fun aFullyPopulatedGameBackup(id: String = "full-game-1") = aGameBackup(
        id = id,
        title = "Catan",
        normalizedTitle = "catan",
        bggId = 13,
        bggRating = 7.2,
        minPlayers = 3,
        maxPlayers = 4,
        bestPlayerCount = 4,
        yearPublished = 1995,
        playingTime = 120,
        weight = 2.32,
        description = "Trade, build, and settle the island of Catan in this modern classic.",
        myRating = 8,
        played = true,
        lastPlayedAt = DEFAULT_PLAYED_AT,
        isWishlist = false,
        isSeenElsewhere = false,
        nicePhotoUri = "file:///storage/emulated/0/Pictures/catan.jpg",
        notes = "Great with the seafarers expansion!",
        categoriesJson = "[\"Strategy\", \"Economic\"]",
        mechanicsJson = "[\"Trading\", \"Dice Rolling\", \"Resource Management\"]",
        bggImageUrl = "https://cf.geekdo-images.com/catan.jpg",
        localBggImagePath = "/data/user/0/ch.sbebe.boardgames/files/bgg_images/13.jpg",
        isExpansion = false,
        parentGameId = null,
        parentBggId = null,
        createdAt = DEFAULT_CREATED_AT,
        updatedAt = DEFAULT_UPDATED_AT
    )

    /**
     * An expansion game linked to a parent.
     */
    fun anExpansionGameBackup(
        id: String = "expansion-1",
        parentId: String = "parent-1",
        parentBggId: Int = 13
    ) = aGameBackup(
        id = id,
        title = "Catan: Seafarers",
        normalizedTitle = "catan: seafarers",
        bggId = 325,
        isExpansion = true,
        parentGameId = parentId,
        parentBggId = parentBggId
    )

    /**
     * A game on the wishlist.
     */
    fun aWishlistGameBackup(id: String = "wishlist-1") = aGameBackup(
        id = id,
        title = "Gloomhaven",
        normalizedTitle = "gloomhaven",
        bggId = 174430,
        isWishlist = true,
        played = false
    )

    /**
     * A game that was seen elsewhere (e.g., at a friend's house).
     */
    fun aSeenElsewhereGameBackup(id: String = "elsewhere-1") = aGameBackup(
        id = id,
        title = "Wingspan",
        normalizedTitle = "wingspan",
        bggId = 266192,
        isSeenElsewhere = true,
        played = true,
        lastPlayedAt = DEFAULT_PLAYED_AT
    )

    /**
     * A minimal game with only required fields.
     * Use this to test handling of null optional fields.
     */
    fun aMinimalGameBackup(id: String = "minimal-1") = GameBackup(
        id = id,
        title = "Simple Game",
        normalizedTitle = "simple game",
        createdAt = DEFAULT_CREATED_AT,
        updatedAt = DEFAULT_UPDATED_AT
    )

    /**
     * Creates a comprehensive backup with multiple games, tags, relationships, and loans.
     */
    fun aComprehensiveBackup(): BackupData {
        val game1Id = "game-1"
        val game2Id = "game-2"
        val tag1Id = "tag-1"
        val tag2Id = "tag-2"

        return aBackupData(
            games = listOf(
                aFullyPopulatedGameBackup(id = game1Id),
                aWishlistGameBackup(id = game2Id)
            ),
            tags = listOf(
                aTagBackup(id = tag1Id, name = "Favorites"),
                aTagBackup(id = tag2Id, name = "Party Games", color = 0xFFE91E63)
            ),
            gameTags = listOf(
                aGameTagBackup(gameId = game1Id, tagId = tag1Id),
                aGameTagBackup(gameId = game1Id, tagId = tag2Id)
            ),
            playSessions = listOf(
                aPlaySessionBackup(gameId = game1Id, playerCount = 4, winner = "Alice"),
                aPlaySessionBackup(gameId = game1Id, playerCount = 3, winner = "Bob")
            ),
            loans = listOf(
                aLoanBackup(gameId = game1Id, personName = "Alice", loanType = LoanEntity.LOAN_TYPE_LENT)
            )
        )
    }

    /**
     * A game that is currently lent out.
     */
    fun aLentOutGameBackup(id: String = "lent-1") = aGameBackup(
        id = id,
        title = "Lent Game",
        normalizedTitle = "lent game",
        bggId = 12345,
        lentToPersonName = "Bob",
        lentAt = DEFAULT_CREATED_AT
    )

    /**
     * A game that was borrowed from someone.
     */
    fun aBorrowedGameBackup(id: String = "borrowed-1") = aGameBackup(
        id = id,
        title = "Borrowed Game",
        normalizedTitle = "borrowed game",
        bggId = 54321,
        isSeenElsewhere = true,
        borrowedFromPersonName = "Alice",
        borrowedAt = DEFAULT_CREATED_AT
    )

    /**
     * Creates a PlaySessionImageBackup with sensible defaults.
     */
    fun aPlaySessionImageBackup(
        id: String = UUID.randomUUID().toString(),
        playSessionId: String,
        imageUri: String = "file:///data/user/0/ch.sbebe.boardgames/files/session_photos/$id.jpg",
        createdAt: Long = DEFAULT_CREATED_AT
    ) = PlaySessionImageBackup(
        id = id,
        playSessionId = playSessionId,
        imageUri = imageUri,
        createdAt = createdAt
    )

    /**
     * Creates a comprehensive backup with play session images (version 4).
     */
    fun aComprehensiveBackupWithImages(): BackupData {
        val game1Id = "game-1"
        val session1Id = "session-1"
        val session2Id = "session-2"
        val tag1Id = "tag-1"

        return BackupData(
            version = 4,
            exportedAt = System.currentTimeMillis(),
            games = listOf(aFullyPopulatedGameBackup(id = game1Id)),
            tags = listOf(aTagBackup(id = tag1Id, name = "Favorites")),
            gameTags = listOf(aGameTagBackup(gameId = game1Id, tagId = tag1Id)),
            playSessions = listOf(
                aPlaySessionBackup(id = session1Id, gameId = game1Id, playerCount = 4),
                aPlaySessionBackup(id = session2Id, gameId = game1Id, playerCount = 3)
            ),
            playSessionImages = listOf(
                aPlaySessionImageBackup(id = "img-1", playSessionId = session1Id),
                aPlaySessionImageBackup(id = "img-2", playSessionId = session1Id),
                aPlaySessionImageBackup(id = "img-3", playSessionId = session2Id)
            ),
            loans = emptyList()
        )
    }
}
