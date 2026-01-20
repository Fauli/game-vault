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

    @Query("DELETE FROM play_session_images WHERE id = :id")
    suspend fun deleteImage(id: String)

    @Query("DELETE FROM play_session_images WHERE playSessionId = :playSessionId")
    suspend fun deleteImagesForSession(playSessionId: String)

    @Query("SELECT * FROM play_session_images ORDER BY createdAt ASC")
    suspend fun getAllImages(): List<PlaySessionImageEntity>
}
