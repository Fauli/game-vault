package ch.sbebe.boardgames.domain.model

enum class MatchType {
    AUTO,
    CONFIRMED,
    REJECTED,
    NEEDS_REVIEW
}

data class BoundingBox(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

data class ScanDetection(
    val id: String,
    val imageId: String,
    val rawTitle: String,
    val confidence: Double,
    val boundingBox: BoundingBox? = null,
    val matchedGameId: String? = null,
    val matchType: MatchType = MatchType.NEEDS_REVIEW
)
