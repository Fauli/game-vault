package ch.sbebe.boardgames.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "games",
    indices = [
        Index(value = ["bggId"], unique = true),
        Index(value = ["normalizedTitle"])
    ]
)
data class GameEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val normalizedTitle: String,
    val bggId: Int? = null,
    val bggRating: Double? = null,
    val myRating: Int? = null,
    val played: Boolean = false,
    val nicePhotoUri: String? = null,
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
