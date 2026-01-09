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
    @Query("SELECT * FROM games ORDER BY title ASC")
    fun getAllGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games ORDER BY createdAt DESC")
    fun getAllGamesByRecent(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games ORDER BY CASE WHEN lastPlayedAt IS NULL THEN 1 ELSE 0 END, lastPlayedAt DESC, title ASC")
    fun getAllGamesByLastPlayed(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE played = :played ORDER BY title ASC")
    fun getGamesByPlayedStatus(played: Boolean): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE title LIKE '%' || :query || '%' OR normalizedTitle LIKE '%' || :query || '%' ORDER BY title ASC")
    fun searchGames(query: String): Flow<List<GameEntity>>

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

    @Query("SELECT * FROM games WHERE isWishlist = 0 ORDER BY title ASC")
    fun getInventoryGames(): Flow<List<GameEntity>>

    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 1")
    fun getWishlistCount(): Flow<Int>

    // Stats queries (inventory only)
    @Query("SELECT COUNT(*) FROM games WHERE isWishlist = 0")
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
}
