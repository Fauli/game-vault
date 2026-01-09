package ch.sbebe.boardgames.data.repository

import ch.sbebe.boardgames.data.local.ScanDao
import ch.sbebe.boardgames.data.local.entity.ScanDetectionEntity
import ch.sbebe.boardgames.data.local.entity.ScanImageEntity
import ch.sbebe.boardgames.data.local.entity.ScanSessionEntity
import ch.sbebe.boardgames.domain.model.BoundingBox
import ch.sbebe.boardgames.domain.model.MatchType
import ch.sbebe.boardgames.domain.model.ScanDetection
import ch.sbebe.boardgames.domain.model.ScanImage
import ch.sbebe.boardgames.domain.model.ScanSession
import ch.sbebe.boardgames.domain.model.ScanStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import ch.sbebe.boardgames.data.local.entity.MatchType as EntityMatchType
import ch.sbebe.boardgames.data.local.entity.ScanStatus as EntityScanStatus

@Singleton
class ScanRepository @Inject constructor(
    private val scanDao: ScanDao
) {
    suspend fun createSession(): ScanSession {
        val entity = ScanSessionEntity(
            id = UUID.randomUUID().toString(),
            status = EntityScanStatus.QUEUED,
            createdAt = System.currentTimeMillis()
        )
        scanDao.insertSession(entity)
        return entity.toDomain()
    }

    suspend fun getSession(id: String): ScanSession? {
        return scanDao.getSessionById(id)?.toDomain()
    }

    fun getAllSessions(): Flow<List<ScanSession>> {
        return scanDao.getAllSessions().map { sessions ->
            sessions.map { it.toDomain() }
        }
    }

    suspend fun updateSessionStatus(sessionId: String, status: ScanStatus) {
        scanDao.updateSessionStatus(sessionId, status.toEntity())
    }

    suspend fun addImageToSession(sessionId: String, imageUri: String): ScanImage {
        val entity = ScanImageEntity(
            id = UUID.randomUUID().toString(),
            scanSessionId = sessionId,
            imageUri = imageUri,
            createdAt = System.currentTimeMillis()
        )
        scanDao.insertImage(entity)
        return entity.toDomain()
    }

    suspend fun getImagesForSession(sessionId: String): List<ScanImage> {
        return scanDao.getImagesForSession(sessionId).map { it.toDomain() }
    }

    suspend fun addDetection(
        imageId: String,
        title: String,
        confidence: Double,
        boundingBox: BoundingBox? = null
    ): ScanDetection {
        val entity = ScanDetectionEntity(
            id = UUID.randomUUID().toString(),
            scanImageId = imageId,
            rawTitle = title,
            confidence = confidence,
            bboxX = boundingBox?.x,
            bboxY = boundingBox?.y,
            bboxW = boundingBox?.width,
            bboxH = boundingBox?.height,
            matchType = EntityMatchType.NEEDS_REVIEW
        )
        scanDao.insertDetection(entity)
        return entity.toDomain()
    }

    suspend fun addDetections(detections: List<ScanDetectionEntity>) {
        scanDao.insertDetections(detections)
    }

    fun getDetectionsForImage(imageId: String): Flow<List<ScanDetection>> {
        return scanDao.getDetectionsForImage(imageId).map { detections ->
            detections.map { it.toDomain() }
        }
    }

    suspend fun confirmDetection(detectionId: String, gameId: String) {
        scanDao.updateDetectionMatch(detectionId, EntityMatchType.CONFIRMED, gameId)
    }

    suspend fun rejectDetection(detectionId: String) {
        scanDao.updateDetectionMatch(detectionId, EntityMatchType.REJECTED, null)
    }

    suspend fun deleteSession(id: String) {
        scanDao.deleteSession(id)
    }

    // Entity to Domain mappings
    private fun ScanSessionEntity.toDomain(): ScanSession {
        return ScanSession(
            id = id,
            status = status.toDomain(),
            createdAt = Instant.ofEpochMilli(createdAt)
        )
    }

    private fun ScanImageEntity.toDomain(): ScanImage {
        return ScanImage(
            id = id,
            sessionId = scanSessionId,
            imageUri = imageUri,
            createdAt = Instant.ofEpochMilli(createdAt)
        )
    }

    private fun ScanDetectionEntity.toDomain(): ScanDetection {
        return ScanDetection(
            id = id,
            imageId = scanImageId,
            rawTitle = rawTitle,
            confidence = confidence,
            boundingBox = if (bboxX != null && bboxY != null && bboxW != null && bboxH != null) {
                BoundingBox(bboxX, bboxY, bboxW, bboxH)
            } else null,
            matchedGameId = matchedGameId,
            matchType = matchType.toDomain()
        )
    }

    private fun EntityScanStatus.toDomain(): ScanStatus {
        return when (this) {
            EntityScanStatus.QUEUED -> ScanStatus.QUEUED
            EntityScanStatus.PROCESSING -> ScanStatus.PROCESSING
            EntityScanStatus.DONE -> ScanStatus.DONE
            EntityScanStatus.FAILED -> ScanStatus.FAILED
        }
    }

    private fun ScanStatus.toEntity(): EntityScanStatus {
        return when (this) {
            ScanStatus.QUEUED -> EntityScanStatus.QUEUED
            ScanStatus.PROCESSING -> EntityScanStatus.PROCESSING
            ScanStatus.DONE -> EntityScanStatus.DONE
            ScanStatus.FAILED -> EntityScanStatus.FAILED
        }
    }

    private fun EntityMatchType.toDomain(): MatchType {
        return when (this) {
            EntityMatchType.AUTO -> MatchType.AUTO
            EntityMatchType.CONFIRMED -> MatchType.CONFIRMED
            EntityMatchType.REJECTED -> MatchType.REJECTED
            EntityMatchType.NEEDS_REVIEW -> MatchType.NEEDS_REVIEW
        }
    }
}
