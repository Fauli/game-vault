package ch.sbebe.boardgames.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "play_sessions",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["gameId"]),
        Index(value = ["playedAt"])
    ]
)
data class PlaySessionEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val gameId: String,
    val playedAt: Long = System.currentTimeMillis(),
    val playerCount: Int? = null,
    val players: String? = null,  // Comma-separated player names
    val winner: String? = null,
    val notes: String? = null,
    val expansionNames: List<String>? = null,
    val durationMinutes: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)
