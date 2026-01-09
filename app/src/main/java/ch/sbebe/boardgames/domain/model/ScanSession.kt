package ch.sbebe.boardgames.domain.model

import java.time.Instant

enum class ScanStatus {
    QUEUED,
    PROCESSING,
    DONE,
    FAILED
}

data class ScanSession(
    val id: String,
    val status: ScanStatus,
    val createdAt: Instant,
    val images: List<ScanImage> = emptyList()
)

data class ScanImage(
    val id: String,
    val sessionId: String,
    val imageUri: String,
    val createdAt: Instant
)
