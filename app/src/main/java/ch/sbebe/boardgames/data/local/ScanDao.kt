package ch.sbebe.boardgames.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import ch.sbebe.boardgames.data.local.entity.MatchType
import ch.sbebe.boardgames.data.local.entity.ScanDetectionEntity
import ch.sbebe.boardgames.data.local.entity.ScanImageEntity
import ch.sbebe.boardgames.data.local.entity.ScanSessionEntity
import ch.sbebe.boardgames.data.local.entity.ScanStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanDao {
    // ScanSession operations
    @Insert
    suspend fun insertSession(session: ScanSessionEntity)

    @Update
    suspend fun updateSession(session: ScanSessionEntity)

    @Query("SELECT * FROM scan_sessions WHERE id = :id")
    suspend fun getSessionById(id: String): ScanSessionEntity?

    @Query("SELECT * FROM scan_sessions ORDER BY createdAt DESC")
    fun getAllSessions(): Flow<List<ScanSessionEntity>>

    @Query("UPDATE scan_sessions SET status = :status WHERE id = :sessionId")
    suspend fun updateSessionStatus(sessionId: String, status: ScanStatus)

    @Query("DELETE FROM scan_sessions WHERE id = :id")
    suspend fun deleteSession(id: String)

    // ScanImage operations
    @Insert
    suspend fun insertImage(image: ScanImageEntity)

    @Query("SELECT * FROM scan_images WHERE scanSessionId = :sessionId")
    suspend fun getImagesForSession(sessionId: String): List<ScanImageEntity>

    @Query("SELECT * FROM scan_images WHERE id = :id")
    suspend fun getImageById(id: String): ScanImageEntity?

    // ScanDetection operations
    @Insert
    suspend fun insertDetection(detection: ScanDetectionEntity)

    @Insert
    suspend fun insertDetections(detections: List<ScanDetectionEntity>)

    @Update
    suspend fun updateDetection(detection: ScanDetectionEntity)

    @Query("SELECT * FROM scan_detections WHERE scanImageId = :imageId")
    fun getDetectionsForImage(imageId: String): Flow<List<ScanDetectionEntity>>

    @Query("SELECT * FROM scan_detections WHERE id = :id")
    suspend fun getDetectionById(id: String): ScanDetectionEntity?

    @Query("UPDATE scan_detections SET matchType = :matchType, matchedGameId = :gameId WHERE id = :detectionId")
    suspend fun updateDetectionMatch(detectionId: String, matchType: MatchType, gameId: String?)

    @Query("DELETE FROM scan_detections WHERE id = :id")
    suspend fun deleteDetection(id: String)

    // Combined queries
    @Transaction
    @Query("SELECT * FROM scan_sessions WHERE id = :sessionId")
    suspend fun getSessionWithImages(sessionId: String): ScanSessionWithImages?
}

data class ScanSessionWithImages(
    @Embedded val session: ScanSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "scanSessionId"
    )
    val images: List<ScanImageEntity>
)
