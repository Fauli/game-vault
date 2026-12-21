package ch.sbebe.boardgames.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "games",
    indices = [
        Index(value = ["bggId"], unique = true),
        Index(value = ["normalizedTitle"]),
        Index(value = ["parentGameId"]),
        Index(value = ["isWishlist"]),
        Index(value = ["isSeenElsewhere"]),
        Index(value = ["played"]),
        Index(value = ["createdAt"]),
        Index(value = ["lastPlayedAt"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentGameId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class GameEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val normalizedTitle: String,
    val bggId: Int? = null,
    val bggRating: Double? = null,
    val minPlayers: Int? = null,
    val maxPlayers: Int? = null,
    val bestPlayerCount: Int? = null,
    val yearPublished: Int? = null,
    val playingTime: Int? = null,
    val minAge: Int? = null,
    val weight: Double? = null,
    val description: String? = null,
    val myRating: Int? = null,
    val played: Boolean = false,
    val lastPlayedAt: Long? = null,
    val isWishlist: Boolean = false,
    val isSeenElsewhere: Boolean = false,
    val nicePhotoUri: String? = null,
    val shelfLocation: String? = null,
    val notes: String? = null,
    val categoriesJson: String? = null,
    val mechanicsJson: String? = null,
    val bggImageUrl: String? = null,
    val localBggImagePath: String? = null,
    val isExpansion: Boolean = false,
    val parentGameId: String? = null,
    val parentBggId: Int? = null,
    // Loan tracking - for owned games lent to others
    val lentToPersonName: String? = null,
    val lentAt: Long? = null,
    // Loan tracking - for borrowed games (typically seen elsewhere)
    val borrowedFromPersonName: String? = null,
    val borrowedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
