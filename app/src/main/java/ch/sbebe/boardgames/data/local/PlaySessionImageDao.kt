package ch.sbebe.boardgames.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ch.sbebe.boardgames.data.local.entity.PlaySessionImageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaySessionImageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImage(image: PlaySessionImageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImages(images: List<PlaySessionImageEntity>)

    @Query("SELECT * FROM play_session_images WHERE playSessionId = :playSessionId ORDER BY createdAt ASC")
    fun getImagesForSession(playSessionId: String): Flow<List<PlaySessionImageEntity>>

    @Query("SELECT * FROM play_session_images WHERE playSessionId = :playSessionId ORDER BY createdAt ASC")
    suspend fun getImagesForSessionOnce(playSessionId: String): List<PlaySessionImageEntity>

    @Query("SELECT COUNT(*) FROM play_session_images WHERE playSessionId = :playSessionId")
    suspend fun getImageCountForSession(playSessionId: String): Int

    @Query("SELECT * FROM play_session_images WHERE id = :id")
    suspend fun getImageById(id: String): PlaySessionImageEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM play_session_images WHERE imageUri = :uri)")
    suspend fun referencesImage(uri: String): Boolean

    @Query("""
        SELECT i.* FROM play_session_images i JOIN play_sessions s ON s.id = i.playSessionId
        WHERE s.gameId = :gameId ORDER BY i.createdAt ASC
    """)
    fun getImagesForGame(gameId: String): Flow<List<PlaySessionImageEntity>>

    @Query("DELETE FROM play_session_images WHERE id = :id")
    suspend fun deleteImage(id: String)

    @Query("DELETE FROM play_session_images WHERE playSessionId = :playSessionId")
    suspend fun deleteImagesForSession(playSessionId: String)

    @Query("SELECT * FROM play_session_images ORDER BY createdAt ASC")
    suspend fun getAllImages(): List<PlaySessionImageEntity>

    @Query("SELECT * FROM play_session_images ORDER BY createdAt ASC")
    fun observeAllImages(): Flow<List<PlaySessionImageEntity>>
}
