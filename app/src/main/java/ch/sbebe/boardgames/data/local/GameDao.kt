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
}
