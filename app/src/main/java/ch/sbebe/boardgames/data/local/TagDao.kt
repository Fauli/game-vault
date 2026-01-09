package ch.sbebe.boardgames.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import ch.sbebe.boardgames.data.local.entity.GameTagCrossRef
import ch.sbebe.boardgames.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {
    // Tag CRUD
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun getAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun getTagById(id: String): TagEntity?

    @Query("SELECT * FROM tags WHERE name = :name")
    suspend fun getTagByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTag(tag: TagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTags(tags: List<TagEntity>)

    @Update
    suspend fun updateTag(tag: TagEntity)

    @Delete
    suspend fun deleteTag(tag: TagEntity)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteTagById(id: String)

    // Game-Tag relationships
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTagToGame(crossRef: GameTagCrossRef)

    @Delete
    suspend fun removeTagFromGame(crossRef: GameTagCrossRef)

    @Query("DELETE FROM game_tag_cross_ref WHERE gameId = :gameId")
    suspend fun removeAllTagsFromGame(gameId: String)

    @Query("DELETE FROM game_tag_cross_ref WHERE tagId = :tagId")
    suspend fun removeTagFromAllGames(tagId: String)

    // Get tags for a game
    @Query("""
        SELECT t.* FROM tags t
        INNER JOIN game_tag_cross_ref gt ON t.id = gt.tagId
        WHERE gt.gameId = :gameId
        ORDER BY t.name ASC
    """)
    fun getTagsForGame(gameId: String): Flow<List<TagEntity>>

    @Query("""
        SELECT t.* FROM tags t
        INNER JOIN game_tag_cross_ref gt ON t.id = gt.tagId
        WHERE gt.gameId = :gameId
        ORDER BY t.name ASC
    """)
    suspend fun getTagsForGameOnce(gameId: String): List<TagEntity>

    // Get games with a specific tag
    @Query("""
        SELECT gameId FROM game_tag_cross_ref
        WHERE tagId = :tagId
    """)
    fun getGameIdsWithTag(tagId: String): Flow<List<String>>

    // Count games per tag
    @Query("""
        SELECT COUNT(*) FROM game_tag_cross_ref
        WHERE tagId = :tagId
    """)
    fun getGameCountForTag(tagId: String): Flow<Int>

    // Check if tag exists
    @Query("SELECT COUNT(*) FROM tags")
    suspend fun getTagCount(): Int

    // Get all game-tag mappings for filtering
    @Query("SELECT * FROM game_tag_cross_ref")
    fun getAllGameTagMappings(): Flow<List<GameTagCrossRef>>
}
