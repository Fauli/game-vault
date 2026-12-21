package ch.sbebe.boardgames.data.backup

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BackupData(
    val version: Int = 5,
    val exportedAt: Long = System.currentTimeMillis(),
    val games: List<GameBackup>,
    val tags: List<TagBackup> = emptyList(),
    val gameTags: List<GameTagBackup> = emptyList(),
    val playSessions: List<PlaySessionBackup> = emptyList(),
    val playSessionImages: List<PlaySessionImageBackup> = emptyList(),
    val loans: List<LoanBackup> = emptyList()
)

@Serializable
data class GameBackup(
    val id: String,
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
    @SerialName("isPlayedElsewhere")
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
    val lentToPersonName: String? = null,
    val lentAt: Long? = null,
    val borrowedFromPersonName: String? = null,
    val borrowedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class TagBackup(
    val id: String,
    val name: String,
    val color: Long,
    val createdAt: Long
)

@Serializable
data class GameTagBackup(
    val gameId: String,
    val tagId: String
)

@Serializable
data class PlaySessionBackup(
    val id: String,
    val gameId: String,
    val playedAt: Long,
    val playerCount: Int? = null,
    val players: String? = null,
    val winner: String? = null,
    val notes: String? = null,
    val expansionNames: List<String> = emptyList(),
    val durationMinutes: Int? = null,
    val createdAt: Long
)

@Serializable
data class PlaySessionImageBackup(
    val id: String,
    val playSessionId: String,
    val imageUri: String,
    val createdAt: Long
)

@Serializable
data class LoanBackup(
    val id: String,
    val gameId: String,
    val loanType: String,
    val personName: String,
    val startedAt: Long,
    val returnedAt: Long? = null,
    val isActive: Boolean = true,
    val notes: String? = null
)
