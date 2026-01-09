package ch.sbebe.boardgames.domain.model

import java.time.Instant

data class Game(
    val id: String,
    val title: String,
    val normalizedTitle: String,
    val bggId: Int? = null,
    val bggRating: Double? = null,
    val myRating: Int? = null,
    val played: Boolean = false,
    val nicePhotoUri: String? = null,
    val notes: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant
) {
    companion object {
        fun normalizeTitle(title: String): String {
            return title
                .lowercase()
                .replace(Regex("[^a-z0-9\\s]"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }
}
