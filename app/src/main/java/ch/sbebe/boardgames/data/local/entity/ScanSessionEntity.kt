package ch.sbebe.boardgames.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class ScanStatus {
    QUEUED,
    PROCESSING,
    DONE,
    FAILED
}

@Entity(tableName = "scan_sessions")
data class ScanSessionEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val status: ScanStatus = ScanStatus.QUEUED,
    val createdAt: Long = System.currentTimeMillis()
)
