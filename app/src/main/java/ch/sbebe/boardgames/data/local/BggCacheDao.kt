package ch.sbebe.boardgames.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ch.sbebe.boardgames.data.local.entity.BggCacheEntity
import ch.sbebe.boardgames.data.local.entity.BggSearchCacheEntity

@Dao
interface BggCacheDao {
    // Game details cache
    @Query("SELECT * FROM bgg_cache WHERE bggId = :bggId")
    suspend fun getCachedGameDetails(bggId: Int): BggCacheEntity?

    @Query("SELECT * FROM bgg_cache WHERE bggId IN (:ids)")
    suspend fun getCachedGames(ids: List<Int>): List<BggCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGameCache(entity: BggCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGameCaches(entities: List<BggCacheEntity>)

    @Query("DELETE FROM bgg_cache WHERE bggId = :bggId")
    suspend fun deleteGameCache(bggId: Int)

    @Query("DELETE FROM bgg_cache WHERE cachedAt < :expirationTime")
    suspend fun deleteExpiredGameCache(expirationTime: Long)

    // Search results cache
    @Query("SELECT * FROM bgg_search_cache WHERE normalizedQuery = :normalizedQuery")
    suspend fun getCachedSearchResults(normalizedQuery: String): BggSearchCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearchCache(entity: BggSearchCacheEntity)

    @Query("DELETE FROM bgg_search_cache WHERE normalizedQuery = :normalizedQuery")
    suspend fun deleteSearchCache(normalizedQuery: String)

    @Query("DELETE FROM bgg_search_cache WHERE cachedAt < :expirationTime")
    suspend fun deleteExpiredSearchCache(expirationTime: Long)

    // Cleanup
    @Query("DELETE FROM bgg_cache")
    suspend fun clearAllGameCache()

    @Query("DELETE FROM bgg_search_cache")
    suspend fun clearAllSearchCache()
}
