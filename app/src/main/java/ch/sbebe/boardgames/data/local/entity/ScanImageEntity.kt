package ch.sbebe.boardgames.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "scan_images",
    foreignKeys = [
        ForeignKey(
            entity = ScanSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["scanSessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("scanSessionId")]
)
data class ScanImageEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val scanSessionId: String,
    val imageUri: String,
    val createdAt: Long = System.currentTimeMillis()
)
