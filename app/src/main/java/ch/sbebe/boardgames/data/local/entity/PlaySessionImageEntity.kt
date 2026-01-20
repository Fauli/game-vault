package ch.sbebe.boardgames.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "play_session_images",
    foreignKeys = [
        ForeignKey(
            entity = PlaySessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["playSessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playSessionId")]
)
data class PlaySessionImageEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val playSessionId: String,
    val imageUri: String,
    val createdAt: Long = System.currentTimeMillis()
)
