package ch.sbebe.boardgames.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RewriteQueriesToDropUnusedColumns
import androidx.room.Update
import androidx.room.Transaction
import ch.sbebe.boardgames.data.local.entity.BggCacheEntity
import ch.sbebe.boardgames.data.local.entity.GameEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("""
        SELECT shelfLocation FROM games
        WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND shelfLocation IS NOT NULL AND TRIM(shelfLocation) <> ''
        GROUP BY shelfLocation COLLATE NOCASE
        ORDER BY MAX(updatedAt) DESC, shelfLocation COLLATE NOCASE
    """)
    suspend fun getShelfLocations(): List<String>

    @Query("SELECT nicePhotoUri FROM games WHERE nicePhotoUri IS NOT NULL")
    suspend fun getGamePhotoUris(): List<String>

    @Query("SELECT EXISTS(SELECT 1 FROM games WHERE nicePhotoUri = :uri OR localBggImagePath = :uri)")
    suspend fun referencesPhoto(uri: String): Boolean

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

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND (title LIKE '%' || :query || '%' OR normalizedTitle LIKE '%' || :query || '%') ORDER BY title ASC")
    fun searchInventoryGames(query: String): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getGameById(id: String): GameEntity?

    @Query("SELECT * FROM games WHERE bggId = :bggId")
    suspend fun getGameByBggId(bggId: Int): GameEntity?

    @Query("SELECT * FROM games WHERE normalizedTitle = :normalizedTitle")
    suspend fun getGameByNormalizedTitle(normalizedTitle: String): GameEntity?

    // REPLACE deletes the previous edition and cascades to its plays, tags and loans.
    // Edits use updateGame, and a conflicting insert must leave the original intact.
    @Insert(onConflict = OnConflictStrategy.ABORT)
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

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 ORDER BY title ASC")
    fun getInventoryGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 ORDER BY title ASC")
    suspend fun getInventoryGamesOnce(): List<GameEntity>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 1")
    fun getWishlistCount(): Flow<Int>

    // Played elsewhere queries
    @Query("SELECT * FROM games WHERE isSeenElsewhere = 1 ORDER BY CASE WHEN lastPlayedAt IS NULL THEN 1 ELSE 0 END, lastPlayedAt DESC, title ASC")
    fun getSeenElsewhereGames(): Flow<List<GameEntity>>

    @Query("SELECT COUNT(*) FROM games WHERE isSeenElsewhere = 1")
    fun getSeenElsewhereCount(): Flow<Int>

    // Stats queries (inventory only - excludes wishlist and seen elsewhere)
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0")
    fun getTotalGameCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND played = 1")
    fun getPlayedGameCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND played = 0")
    fun getUnplayedGameCount(): Flow<Int>

    @Query("SELECT AVG(bggRating) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND bggRating IS NOT NULL")
    fun getAverageBggRating(): Flow<Double?>

    @Query("SELECT SUM(playingTime) FROM games WHERE playingTime IS NOT NULL")
    fun getTotalPlayingTime(): Flow<Int?>

    @Query("SELECT * FROM games ORDER BY createdAt DESC LIMIT :limit")
    fun getRecentlyAddedGames(limit: Int): Flow<List<GameEntity>>

    // Filter count queries (inventory only, excluding wishlist and seen elsewhere)
    @Query("""
        SELECT COUNT(*) FROM games
        WHERE isWishlist = 0 AND isSeenElsewhere = 0
        AND (minPlayers IS NULL OR minPlayers <= :playerCount)
        AND (maxPlayers IS NULL OR maxPlayers >= :playerCount)
    """)
    fun getCountForPlayerCount(playerCount: Int): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND playingTime IS NOT NULL AND playingTime < 30")
    fun getCountForQuickGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND playingTime IS NOT NULL AND playingTime >= 30 AND playingTime <= 60")
    fun getCountForMediumGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND playingTime IS NOT NULL AND playingTime > 60 AND playingTime <= 120")
    fun getCountForLongGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND playingTime IS NOT NULL AND playingTime > 120")
    fun getCountForEpicGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND weight IS NOT NULL AND weight < 1.5")
    fun getCountForLightGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND weight IS NOT NULL AND weight >= 1.5 AND weight < 2.5")
    fun getCountForMediumLightGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND weight IS NOT NULL AND weight >= 2.5 AND weight < 3.5")
    fun getCountForMediumWeightGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND weight IS NOT NULL AND weight >= 3.5")
    fun getCountForHeavyGames(): Flow<Int>

    // Min age filter count queries
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND minAge IS NOT NULL AND minAge <= 3")
    fun getCountForAge3Games(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND minAge IS NOT NULL AND minAge <= 6")
    fun getCountForAge6Games(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND minAge IS NOT NULL AND minAge <= 8")
    fun getCountForAge8Games(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND minAge IS NOT NULL AND minAge <= 10")
    fun getCountForAge10Games(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND minAge IS NOT NULL AND minAge <= 12")
    fun getCountForAge12Games(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND minAge IS NOT NULL AND minAge <= 14")
    fun getCountForAge14Games(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND played = 1")
    fun getCountForPlayedGames(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND played = 0")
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

    @Query("SELECT bggId FROM games WHERE bggId IS NOT NULL ORDER BY bggId")
    suspend fun getAllBggIds(): List<Int>

    // Read each current row inside the transaction so edits made while BGG was paused survive.
    @Transaction
    suspend fun applyBggDetails(details: List<BggCacheEntity>): Int {
        var updated = 0
        for (item in details) {
            val game = getGameByBggId(item.bggId) ?: continue
            updateGame(game.copy(
                bggRating = item.rating ?: game.bggRating,
                minPlayers = item.minPlayers ?: game.minPlayers,
                maxPlayers = item.maxPlayers ?: game.maxPlayers,
                bestPlayerCount = item.bestPlayerCount ?: game.bestPlayerCount,
                yearPublished = item.yearPublished ?: game.yearPublished,
                playingTime = item.playingTime ?: game.playingTime,
                minAge = item.minAge ?: game.minAge,
                weight = item.weight ?: game.weight,
                description = item.description ?: game.description,
                categoriesJson = item.categoriesJson ?: game.categoriesJson,
                mechanicsJson = item.mechanicsJson ?: game.mechanicsJson,
                bggImageUrl = item.imageUrl ?: game.bggImageUrl,
                isExpansion = item.isExpansion,
                parentBggId = item.parentBggId ?: game.parentBggId,
                updatedAt = System.currentTimeMillis()
            ))
            updated++
        }
        return updated
    }

    // Query for backup - includes ALL games (inventory, wishlist, seen elsewhere)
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

    @Query("SELECT DISTINCT bggId FROM games WHERE bggId IN (:ids) AND isWishlist = 0 AND isSeenElsewhere = 0")
    suspend fun getOwnedBggIds(ids: List<Int>): List<Int>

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
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND minPlayers IS NOT NULL AND minPlayers <= 1")
    fun getSoloPlayableCount(): Flow<Int>

    // My rating analytics
    @Query("SELECT AVG(myRating) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating IS NOT NULL")
    fun getAverageMyRating(): Flow<Double?>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating IS NOT NULL")
    fun getRatedGameCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating = :rating")
    fun getCountByMyRating(rating: Int): Flow<Int>

    // Rating distribution queries for full 1-10 scale
    @Query("SELECT myRating, COUNT(*) as count FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating IS NOT NULL GROUP BY myRating ORDER BY myRating DESC")
    fun getRatingDistribution(): Flow<List<RatingCount>>

    // Expansion/base game stats
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND isExpansion = 1")
    fun getExpansionCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND isExpansion = 0")
    fun getBaseGameCount(): Flow<Int>

    // Oldest unplayed games (shelf of shame)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND played = 0 ORDER BY createdAt ASC LIMIT :limit")
    fun getOldestUnplayedGames(limit: Int): Flow<List<GameEntity>>

    // Dusty games (played but not recently)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND played = 1 AND lastPlayedAt IS NOT NULL AND lastPlayedAt < :cutoffTimestamp ORDER BY lastPlayedAt ASC LIMIT :limit")
    fun getDustyGames(cutoffTimestamp: Long, limit: Int): Flow<List<GameEntity>>

    // Collection growth (games added since timestamp)
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND createdAt >= :timestamp")
    fun getGamesAddedSince(timestamp: Long): Flow<Int>

    // Player count coverage
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND maxPlayers IS NOT NULL AND maxPlayers >= 6")
    fun getPartyGameCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND bestPlayerCount = :count")
    fun getCountForBestPlayerCount(count: Int): Flow<Int>

    // Average playing time
    @Query("SELECT AVG(playingTime) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND playingTime IS NOT NULL")
    fun getAveragePlayingTime(): Flow<Double?>

    // All inventory games for category/mechanic analysis
    @Query("SELECT categoriesJson, mechanicsJson FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND (categoriesJson IS NOT NULL OR mechanicsJson IS NOT NULL)")
    fun getAllCategoriesAndMechanics(): Flow<List<CategoryMechanicPair>>

    // Hidden gems (my rating > BGG rating by at least 0.5 points)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating IS NOT NULL AND bggRating IS NOT NULL AND (myRating - bggRating) >= 0.5 ORDER BY (myRating - bggRating) DESC LIMIT :limit")
    fun getHiddenGems(limit: Int): Flow<List<GameEntity>>

    // Overrated games (BGG rating > my rating by at least 0.5 points)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating IS NOT NULL AND bggRating IS NOT NULL AND (bggRating - myRating) >= 0.5 ORDER BY (bggRating - myRating) DESC LIMIT :limit")
    fun getOverratedGames(limit: Int): Flow<List<GameEntity>>

    // Games with creation dates for growth chart
    @Query("SELECT createdAt FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 ORDER BY createdAt ASC")
    fun getAllGameCreationDates(): Flow<List<Long>>

    // Data quality queries

    // Games missing description
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND (description IS NULL OR description = '')")
    fun getMissingDescriptionCount(): Flow<Int>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND (description IS NULL OR description = '') ORDER BY title ASC")
    fun getGamesMissingDescription(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND (description IS NULL OR description = '') ORDER BY title ASC")
    suspend fun getGamesMissingDescriptionSync(): List<GameEntity>

    // Games missing images (no nice photo, no local BGG image, no BGG image URL)
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND nicePhotoUri IS NULL AND localBggImagePath IS NULL AND bggImageUrl IS NULL")
    fun getMissingImageCount(): Flow<Int>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND nicePhotoUri IS NULL AND localBggImagePath IS NULL AND bggImageUrl IS NULL ORDER BY title ASC")
    fun getGamesMissingImage(): Flow<List<GameEntity>>

    // Games without BGG integration
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND bggId IS NULL")
    fun getMissingBggCount(): Flow<Int>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND bggId IS NULL ORDER BY title ASC")
    fun getGamesMissingBgg(): Flow<List<GameEntity>>

    // Games missing my rating
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating IS NULL")
    fun getMissingRatingCount(): Flow<Int>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating IS NULL ORDER BY title ASC")
    fun getGamesMissingRating(): Flow<List<GameEntity>>

    // ============================================
    // ADVANCED STATS QUERIES (Data Nerd Mode 🤓)
    // ============================================

    // --- Collection Age Analysis ---
    @Query("SELECT AVG(strftime('%Y', 'now') - yearPublished) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND yearPublished IS NOT NULL")
    fun getAverageGameAge(): Flow<Double?>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND yearPublished IS NOT NULL ORDER BY yearPublished ASC LIMIT 1")
    fun getOldestPublishedGame(): Flow<GameEntity?>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND yearPublished IS NOT NULL ORDER BY yearPublished DESC LIMIT 1")
    fun getNewestPublishedGame(): Flow<GameEntity?>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND yearPublished IS NOT NULL AND yearPublished < 2000")
    fun getVintageGameCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND yearPublished IS NOT NULL AND yearPublished >= 2000 AND yearPublished < 2015")
    fun getModernClassicsCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND yearPublished IS NOT NULL AND yearPublished >= 2015")
    fun getRecentGameCount(): Flow<Int>

    // Decade distribution
    @Query("""
        SELECT
            CASE
                WHEN yearPublished < 1980 THEN 'Pre-1980'
                WHEN yearPublished < 1990 THEN '1980s'
                WHEN yearPublished < 2000 THEN '1990s'
                WHEN yearPublished < 2010 THEN '2000s'
                WHEN yearPublished < 2020 THEN '2010s'
                ELSE '2020s'
            END as decade,
            COUNT(*) as count
        FROM games
        WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND yearPublished IS NOT NULL
        GROUP BY decade
        ORDER BY yearPublished ASC
    """)
    fun getDecadeDistribution(): Flow<List<DecadeCount>>

    // --- Sweet Spot Analysis ---
    // Average weight of highly rated games (8+)
    @Query("SELECT AVG(weight) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating >= 8 AND weight IS NOT NULL")
    fun getAverageWeightOfFavorites(): Flow<Double?>

    // Average duration of highly rated games
    @Query("SELECT AVG(playingTime) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating >= 8 AND playingTime IS NOT NULL")
    fun getAverageDurationOfFavorites(): Flow<Double?>

    // Most common best player count for favorites
    @Query("""
        SELECT bestPlayerCount, COUNT(*) as count
        FROM games
        WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating >= 8 AND bestPlayerCount IS NOT NULL
        GROUP BY bestPlayerCount
        ORDER BY count DESC
        LIMIT 1
    """)
    fun getFavoritePlayerCount(): Flow<PlayerCountStat?>

    // Games by rating and weight for correlation
    @Query("SELECT myRating, weight FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating IS NOT NULL AND weight IS NOT NULL")
    fun getRatingWeightPairs(): Flow<List<RatingWeightPair>>

    // --- Best Player Count Intelligence ---
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND bestPlayerCount = :playerCount ORDER BY COALESCE(myRating, bggRating) DESC LIMIT :limit")
    fun getGamesBestAt(playerCount: Int, limit: Int): Flow<List<GameEntity>>

    // Flexible games (works well at multiple player counts - range >= 3)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND minPlayers IS NOT NULL AND maxPlayers IS NOT NULL AND (maxPlayers - minPlayers) >= 3 ORDER BY COALESCE(myRating, bggRating) DESC LIMIT :limit")
    fun getFlexibleGames(limit: Int): Flow<List<GameEntity>>

    // --- Expansion Utilization ---
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND isExpansion = 1 AND played = 1")
    fun getPlayedExpansionCount(): Flow<Int>

    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND isExpansion = 1 AND played = 0 ORDER BY createdAt ASC")
    fun getUnplayedExpansions(): Flow<List<GameEntity>>

    // Orphan expansions (expansion without parent in collection)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND isExpansion = 1 AND parentGameId IS NULL ORDER BY title ASC")
    fun getOrphanExpansions(): Flow<List<GameEntity>>

    // Base games with expansion counts
    @RewriteQueriesToDropUnusedColumns
    @Query("""
        SELECT g.*, COUNT(e.id) as expansionCount
        FROM games g
        LEFT JOIN games e ON e.parentGameId = g.id
        WHERE g.isWishlist = 0 AND g.isSeenElsewhere = 0 AND g.isExpansion = 0
        GROUP BY g.id
        HAVING expansionCount > 0
        ORDER BY expansionCount DESC
        LIMIT :limit
    """)
    fun getBaseGamesWithMostExpansions(limit: Int): Flow<List<GameWithExpansionCount>>

    // --- Quirky Stats ---
    // Longest game name
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 ORDER BY LENGTH(title) DESC LIMIT 1")
    fun getLongestNamedGame(): Flow<GameEntity?>

    // Shortest game name
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 ORDER BY LENGTH(title) ASC LIMIT 1")
    fun getShortestNamedGame(): Flow<GameEntity?>

    // Most contrarian (biggest positive difference: myRating - bggRating)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating IS NOT NULL AND bggRating IS NOT NULL ORDER BY (myRating - bggRating) DESC LIMIT 1")
    fun getMostContrarianPositive(): Flow<GameEntity?>

    // Most contrarian negative (biggest negative difference)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND myRating IS NOT NULL AND bggRating IS NOT NULL ORDER BY (bggRating - myRating) DESC LIMIT 1")
    fun getMostContrarianNegative(): Flow<GameEntity?>

    // Longest in collection (first added)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 ORDER BY createdAt ASC LIMIT 1")
    fun getLongestInCollection(): Flow<GameEntity?>

    // Fastest to table (smallest gap between createdAt and lastPlayedAt)
    @Query("""
        SELECT * FROM games
        WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND lastPlayedAt IS NOT NULL
        ORDER BY (lastPlayedAt - createdAt) ASC
        LIMIT 1
    """)
    fun getFastestToTable(): Flow<GameEntity?>

    // One and done games (played = true but only logged once via play sessions)
    // Note: This needs to be computed in the repository by joining with play_sessions

    // --- Wishlist Analysis ---
    @Query("SELECT AVG(bggRating) FROM games WHERE isWishlist = 1 AND bggRating IS NOT NULL")
    fun getWishlistAverageBggRating(): Flow<Double?>

    @Query("SELECT AVG(weight) FROM games WHERE isWishlist = 1 AND weight IS NOT NULL")
    fun getWishlistAverageWeight(): Flow<Double?>

    // --- Collection Health Metrics ---
    // Games with all metadata filled (for data quality score)
    @Query("""
        SELECT COUNT(*) FROM games
        WHERE isWishlist = 0 AND isSeenElsewhere = 0
        AND bggId IS NOT NULL
        AND description IS NOT NULL AND description != ''
        AND (nicePhotoUri IS NOT NULL OR localBggImagePath IS NOT NULL OR bggImageUrl IS NOT NULL)
    """)
    fun getCompleteDataCount(): Flow<Int>

    // Average rating of played vs unplayed
    @Query("SELECT AVG(bggRating) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND played = 1 AND bggRating IS NOT NULL")
    fun getAverageRatingOfPlayed(): Flow<Double?>

    @Query("SELECT AVG(bggRating) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND played = 0 AND bggRating IS NOT NULL")
    fun getAverageRatingOfUnplayed(): Flow<Double?>

    // Average weight of played vs unplayed
    @Query("SELECT AVG(weight) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND played = 1 AND weight IS NOT NULL")
    fun getAverageWeightOfPlayed(): Flow<Double?>

    @Query("SELECT AVG(weight) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND played = 0 AND weight IS NOT NULL")
    fun getAverageWeightOfUnplayed(): Flow<Double?>

    // ============================================
    // LOAN TRACKING QUERIES
    // ============================================

    // Lent out games (owned games currently lent to someone)
    @Query("SELECT * FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND lentToPersonName IS NOT NULL ORDER BY title ASC")
    fun getLentOutGames(): Flow<List<GameEntity>>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND lentToPersonName IS NOT NULL")
    fun getLentOutCount(): Flow<Int>

    // Borrowed games (typically in seen elsewhere, borrowed from someone)
    @Query("SELECT * FROM games WHERE borrowedFromPersonName IS NOT NULL ORDER BY title ASC")
    fun getBorrowedGames(): Flow<List<GameEntity>>

    @Query("SELECT COUNT(*) FROM games WHERE borrowedFromPersonName IS NOT NULL")
    fun getBorrowedCount(): Flow<Int>

    // At home games (inventory games not lent out)
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0 AND isSeenElsewhere = 0 AND lentToPersonName IS NULL")
    fun getAtHomeCount(): Flow<Int>

    // Update loan status
    @Query("UPDATE games SET lentToPersonName = :personName, lentAt = :lentAt, updatedAt = :updatedAt WHERE id = :gameId")
    suspend fun updateLentStatus(gameId: String, personName: String?, lentAt: Long?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE games SET borrowedFromPersonName = :personName, borrowedAt = :borrowedAt, updatedAt = :updatedAt WHERE id = :gameId")
    suspend fun updateBorrowedStatus(gameId: String, personName: String?, borrowedAt: Long?, updatedAt: Long = System.currentTimeMillis())
}

data class CategoryMechanicPair(
    val categoriesJson: String?,
    val mechanicsJson: String?
)

data class RatingCount(
    val myRating: Int,
    val count: Int
)

// Advanced stats data classes
data class DecadeCount(
    val decade: String,
    val count: Int
)

data class PlayerCountStat(
    val bestPlayerCount: Int,
    val count: Int
)

data class RatingWeightPair(
    val myRating: Int,
    val weight: Double
)

data class GameWithExpansionCount(
    val id: String,
    val title: String,
    val normalizedTitle: String,
    val bggId: Int?,
    val bggRating: Double?,
    val minPlayers: Int?,
    val maxPlayers: Int?,
    val bestPlayerCount: Int?,
    val yearPublished: Int?,
    val playingTime: Int?,
    val minAge: Int?,
    val weight: Double?,
    val description: String?,
    val myRating: Int?,
    val played: Boolean,
    val lastPlayedAt: Long?,
    val isWishlist: Boolean,
    val isSeenElsewhere: Boolean,
    val nicePhotoUri: String?,
    val notes: String?,
    val categoriesJson: String?,
    val mechanicsJson: String?,
    val bggImageUrl: String?,
    val localBggImagePath: String?,
    val isExpansion: Boolean,
    val parentGameId: String?,
    val parentBggId: Int?,
    val createdAt: Long,
    val updatedAt: Long,
    val expansionCount: Int
)
