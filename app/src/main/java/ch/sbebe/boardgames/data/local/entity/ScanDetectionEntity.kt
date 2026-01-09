package ch.sbebe.boardgames.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class MatchType {
    AUTO,
    CONFIRMED,
    REJECTED,
    NEEDS_REVIEW
}

@Entity(
    tableName = "scan_detections",
    foreignKeys = [
        ForeignKey(
            entity = ScanImageEntity::class,
            parentColumns = ["id"],
            childColumns = ["scanImageId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("scanImageId"), Index("matchedGameId")]
)
data class ScanDetectionEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val scanImageId: String,
    val rawTitle: String,
    val confidence: Double,
    val bboxX: Float? = null,
    val bboxY: Float? = null,
    val bboxW: Float? = null,
    val bboxH: Float? = null,
    val matchedGameId: String? = null,
    val matchType: MatchType = MatchType.NEEDS_REVIEW,
    val createdAt: Long = System.currentTimeMillis()
)
