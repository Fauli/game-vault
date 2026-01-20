package ch.sbebe.boardgames.domain.model

import java.time.Instant

data class PlaySessionImage(
    val id: String,
    val playSessionId: String,
    val imageUri: String,
    val createdAt: Instant
)
