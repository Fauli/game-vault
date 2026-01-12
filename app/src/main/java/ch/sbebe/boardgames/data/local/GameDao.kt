package ch.sbebe.boardgames.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import ch.sbebe.boardgames.data.local.entity.GameEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM games WHERE isWishlist = 0 ORDER BY title ASC")
    fun getAllGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE isWishlist = 0 ORDER BY createdAt DESC")
    fun getAllGamesByRecent(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE isWishlist = 0 ORDER BY CASE WHEN lastPlayedAt IS NULL THEN 1 ELSE 0 END, lastPlayedAt DESC, title ASC")
    fun getAllGamesByLastPlayed(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND played = :played ORDER BY title ASC")
    fun getGamesByPlayedStatus(played: Boolean): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND (title LIKE '%' || :query || '%' OR normalizedTitle LIKE '%' || :query || '%') ORDER BY title ASC")
    fun searchGames(query: String): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND (title LIKE '%' || :query || '%' OR normalizedTitle LIKE '%' || :query || '%') ORDER BY title ASC")
    fun searchInventoryGames(query: String): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getGameById(id: String): GameEntity?

    @Query("SELECT * FROM games WHERE bggId = :bggId")
    suspend fun getGameByBggId(bggId: Int): GameEntity?

    @Query("SELECT * FROM games WHERE normalizedTitle = :normalizedTitle")
    suspend fun getGameByNormalizedTitle(normalizedTitle: String): GameEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGame(game: GameEntity)

    @Update
    suspend fun updateGame(game: GameEntity)

    @Delete
    suspend fun deleteGame(game: GameEntity)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun deleteGameById(id: String)

    // Wishlist queries
    @Query("SELECT * FROM games WHERE isWishlist = 1 ORDER BY title ASC")
    fun getWishlistGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 ORDER BY title ASC")
    fun getInventoryGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 ORDER BY title ASC")
    suspend fun getInventoryGamesOnce(): List<GameEntity>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 1")
    fun getWishlistCount(): Flow<Int>

    // Played elsewhere queries
    @Query("SELECT * FROM games WHERE isPlayedElsewhere = 1 ORDER BY CASE WHEN lastPlayedAt IS NULL THEN 1 ELSE 0 END, lastPlayedAt DESC, title ASC")
    fun getPlayedElsewhereGames(): Flow<List<GameEntity>>

    @Query("SELECT COUNT(*) FROM games WHERE isPlayedElsewhere = 1")
    fun getPlayedElsewhereCount(): Flow<Int>

    // Stats queries (inventory only - excludes wishlist and played elsewhere)
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0")
    fun getTotalGameCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE played = 1")
    fun getPlayedGameCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE played = 0")
    fun getUnplayedGameCount(): Flow<Int>

    @Query("SELECT AVG(bggRating) FROM games WHERE bggRating IS NOT NULL")
    fun getAverageBggRating(): Flow<Double?>

    @Query("SELECT SUM(playingTime) FROM games WHERE playingTime IS NOT NULL")
    fun getTotalPlayingTime(): Flow<Int?>

    @Query("SELECT * FROM games ORDER BY createdAt DESC LIMIT :limit")
    fun getRecentlyAddedGames(limit: Int): Flow<List<GameEntity>>

    // Filter count queries (inventory only, excluding wishlist and played elsewhere)
    @Query("""
        SELECT COUNT(*) FROM games
        WHERE isWishlist = 0 AND isPlayedElsewhere = 0
        AND (minPlayers IS NULL OR minPlayers <= :playerCount)
        AND (maxPlayers IS NULL OR maxPlayers >= :playerCount)
    """)
    fun getCountForPlayerCount(playerCount: Int): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND playingTime IS NOT NULL AND playingTime < 30")
    fun getCountForQuickGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND playingTime IS NOT NULL AND playingTime >= 30 AND playingTime <= 60")
    fun getCountForMediumGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND playingTime IS NOT NULL AND playingTime > 60 AND playingTime <= 120")
    fun getCountForLongGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND playingTime IS NOT NULL AND playingTime > 120")
    fun getCountForEpicGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND weight IS NOT NULL AND weight < 1.5")
    fun getCountForLightGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND weight IS NOT NULL AND weight >= 1.5 AND weight < 2.5")
    fun getCountForMediumLightGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND weight IS NOT NULL AND weight >= 2.5 AND weight < 3.5")
    fun getCountForMediumWeightGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND weight IS NOT NULL AND weight >= 3.5")
    fun getCountForHeavyGames(): Flow<Int>

    // Min age filter count queries
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND minAge IS NOT NULL AND minAge <= 3")
    fun getCountForAge3Games(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND minAge IS NOT NULL AND minAge <= 6")
    fun getCountForAge6Games(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND minAge IS NOT NULL AND minAge <= 8")
    fun getCountForAge8Games(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND minAge IS NOT NULL AND minAge <= 10")
    fun getCountForAge10Games(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND minAge IS NOT NULL AND minAge <= 12")
    fun getCountForAge12Games(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND minAge IS NOT NULL AND minAge <= 14")
    fun getCountForAge14Games(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND played = 1")
    fun getCountForPlayedGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND played = 0")
    fun getCountForUnplayedGames(): Flow<Int>

    @Query("UPDATE games SET description = :description, updatedAt = :updatedAt WHERE id = :gameId")
    suspend fun updateDescription(gameId: String, description: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE games SET bggImageUrl = :imageUrl, updatedAt = :updatedAt WHERE id = :gameId")
    suspend fun updateBggImageUrl(gameId: String, imageUrl: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE games SET localBggImagePath = :localPath, updatedAt = :updatedAt WHERE id = :gameId")
    suspend fun updateLocalBggImagePath(gameId: String, localPath: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM games WHERE bggImageUrl IS NOT NULL AND localBggImagePath IS NULL")
    suspend fun getGamesWithMissingLocalBggImage(): List<GameEntity>

    @Query("SELECT * FROM games WHERE bggImageUrl IS NOT NULL")
    suspend fun getGamesWithBggImageUrl(): List<GameEntity>

    @Query("SELECT * FROM games WHERE bggId IS NOT NULL AND bggImageUrl IS NULL AND nicePhotoUri IS NULL")
    suspend fun getGamesWithBggIdButNoImageUrl(): List<GameEntity>

    @Query("SELECT * FROM games WHERE bggId IS NOT NULL")
    suspend fun getAllGamesWithBggId(): List<GameEntity>

    // Query for backup - includes ALL games (inventory, wishlist, played elsewhere)
    @Query("SELECT * FROM games ORDER BY title ASC")
    fun getAllGamesForBackup(): Flow<List<GameEntity>>

    // Categories and mechanics queries
    @Query("UPDATE games SET categoriesJson = :categoriesJson, mechanicsJson = :mechanicsJson, updatedAt = :updatedAt WHERE id = :gameId")
    suspend fun updateCategoriesAndMechanics(gameId: String, categoriesJson: String?, mechanicsJson: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM games WHERE bggId IS NOT NULL AND isWishlist = 0 AND (categoriesJson IS NULL OR bestPlayerCount IS NULL)")
    suspend fun getGamesNeedingEnrichment(): List<GameEntity>

    @Query("UPDATE games SET bestPlayerCount = :bestPlayerCount, updatedAt = :updatedAt WHERE id = :gameId")
    suspend fun updateBestPlayerCount(gameId: String, bestPlayerCount: Int?, updatedAt: Long = System.currentTimeMillis())

    // Expansion queries
    @Query("SELECT * FROM games WHERE parentGameId = :gameId ORDER BY title ASC")
    fun getExpansionsForGame(gameId: String): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE bggId = :bggId LIMIT 1")
    suspend fun findByBggId(bggId: Int): GameEntity?

    @Query("UPDATE games SET parentGameId = :parentId, updatedAt = :updatedAt WHERE id = :gameId")
    suspend fun setParentGame(gameId: String, parentId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE games SET isExpansion = :isExpansion, parentBggId = :parentBggId, updatedAt = :updatedAt WHERE id = :gameId")
    suspend fun updateExpansionInfo(gameId: String, isExpansion: Boolean, parentBggId: Int?, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM games WHERE parentBggId = :bggId AND parentGameId IS NULL")
    suspend fun getOrphanExpansionsForBggId(bggId: Int): List<GameEntity>

    // Enhanced stats queries

    // Solo playable games (minPlayers <= 1)
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND minPlayers IS NOT NULL AND minPlayers <= 1")
    fun getSoloPlayableCount(): Flow<Int>

    // My rating analytics
    @Query("SELECT AVG(myRating) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND myRating IS NOT NULL")
    fun getAverageMyRating(): Flow<Double?>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND myRating = :rating")
    fun getCountByMyRating(rating: Int): Flow<Int>

    // Rating distribution queries for full 1-10 scale
    @Query("SELECT myRating, COUNT(*) as count FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND myRating IS NOT NULL GROUP BY myRating ORDER BY myRating DESC")
    fun getRatingDistribution(): Flow<List<RatingCount>>

    // Expansion/base game stats
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND isExpansion = 1")
    fun getExpansionCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND isExpansion = 0")
    fun getBaseGameCount(): Flow<Int>

    // Oldest unplayed games (shelf of shame)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND played = 0 ORDER BY createdAt ASC LIMIT :limit")
    fun getOldestUnplayedGames(limit: Int): Flow<List<GameEntity>>

    // Dusty games (played but not recently)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND played = 1 AND lastPlayedAt IS NOT NULL AND lastPlayedAt < :cutoffTimestamp ORDER BY lastPlayedAt ASC LIMIT :limit")
    fun getDustyGames(cutoffTimestamp: Long, limit: Int): Flow<List<GameEntity>>

    // Collection growth (games added since timestamp)
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND createdAt >= :timestamp")
    fun getGamesAddedSince(timestamp: Long): Flow<Int>

    // Player count coverage
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND maxPlayers IS NOT NULL AND maxPlayers >= 6")
    fun getPartyGameCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND bestPlayerCount = :count")
    fun getCountForBestPlayerCount(count: Int): Flow<Int>

    // Average playing time
    @Query("SELECT AVG(playingTime) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND playingTime IS NOT NULL")
    fun getAveragePlayingTime(): Flow<Double?>

    // All inventory games for category/mechanic analysis
    @Query("SELECT categoriesJson, mechanicsJson FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND (categoriesJson IS NOT NULL OR mechanicsJson IS NOT NULL)")
    fun getAllCategoriesAndMechanics(): Flow<List<CategoryMechanicPair>>

    // Hidden gems (my rating > BGG rating by at least 0.5 points)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND myRating IS NOT NULL AND bggRating IS NOT NULL AND (myRating - bggRating) >= 0.5 ORDER BY (myRating - bggRating) DESC LIMIT :limit")
    fun getHiddenGems(limit: Int): Flow<List<GameEntity>>

    // Overrated games (BGG rating > my rating by at least 0.5 points)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND myRating IS NOT NULL AND bggRating IS NOT NULL AND (bggRating - myRating) >= 0.5 ORDER BY (bggRating - myRating) DESC LIMIT :limit")
    fun getOverratedGames(limit: Int): Flow<List<GameEntity>>

    // Games with creation dates for growth chart
    @Query("SELECT createdAt FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 ORDER BY createdAt ASC")
    fun getAllGameCreationDates(): Flow<List<Long>>

    // Data quality queries

    // Games missing description
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND (description IS NULL OR description = '')")
    fun getMissingDescriptionCount(): Flow<Int>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND (description IS NULL OR description = '') ORDER BY title ASC")
    fun getGamesMissingDescription(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND (description IS NULL OR description = '') ORDER BY title ASC")
    suspend fun getGamesMissingDescriptionSync(): List<GameEntity>

    // Games missing images (no nice photo, no local BGG image, no BGG image URL)
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND nicePhotoUri IS NULL AND localBggImagePath IS NULL AND bggImageUrl IS NULL")
    fun getMissingImageCount(): Flow<Int>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND nicePhotoUri IS NULL AND localBggImagePath IS NULL AND bggImageUrl IS NULL ORDER BY title ASC")
    fun getGamesMissingImage(): Flow<List<GameEntity>>

    // Games without BGG integration
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND bggId IS NULL")
    fun getMissingBggCount(): Flow<Int>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND bggId IS NULL ORDER BY title ASC")
    fun getGamesMissingBgg(): Flow<List<GameEntity>>

    // Games missing my rating
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND myRating IS NULL")
    fun getMissingRatingCount(): Flow<Int>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isPlayedElsewhere = 0 AND myRating IS NULL ORDER BY title ASC")
    fun getGamesMissingRating(): Flow<List<GameEntity>>
}

data class CategoryMechanicPair(
    val categoriesJson: String?,
    val mechanicsJson: String?
)

data class RatingCount(
    val myRating: Int,
    val count: Int
)
