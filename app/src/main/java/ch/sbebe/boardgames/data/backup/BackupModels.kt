package ch.sbebe.boardgames.data.backup

import kotlinx.serialization.Serializable

@Serializable
data class BackupData(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val games: List<GameBackup>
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
    val myRating: Int? = null,
    val played: Boolean = false,
    val notes: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)
