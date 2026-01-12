package ch.sbebe.boardgames.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Cache for BGG game details.
 * We cache individual game details by their BGG ID.
 */
@Entity(
    tableName = "bgg_cache",
    indices = [Index(value = ["bggId"], unique = true)]
)
data class BggCacheEntity(
    @PrimaryKey
    val bggId: Int,
    val name: String,
    val yearPublished: Int?,
    val rating: Double?,
    val weight: Double?,
    val minPlayers: Int?,
    val maxPlayers: Int?,
    val bestPlayerCount: Int?,
    val playingTime: Int?,
    val minAge: Int?,
    val thumbnailUrl: String?,
    val imageUrl: String?,
    val description: String?,
    val categoriesJson: String? = null,
    val mechanicsJson: String? = null,
    val isExpansion: Boolean = false,
    val parentBggId: Int? = null,
    val cachedAt: Long = System.currentTimeMillis()
) {
    companion object {
        // Cache TTL: 7 days in milliseconds
        const val CACHE_TTL_MS = 7 * 24 * 60 * 60 * 1000L
    }

    fun isExpired(): Boolean {
        return System.currentTimeMillis() - cachedAt > CACHE_TTL_MS
    }
}

/**
 * Cache for BGG search results.
 * We cache search queries and their results.
 */
@Entity(
    tableName = "bgg_search_cache",
    indices = [Index(value = ["normalizedQuery"], unique = true)]
)
data class BggSearchCacheEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val normalizedQuery: String,
    val resultsJson: String,  // JSON array of search results
    val cachedAt: Long = System.currentTimeMillis()
) {
    companion object {
        // Search cache TTL: 1 day in milliseconds
        const val CACHE_TTL_MS = 24 * 60 * 60 * 1000L
    }

    fun isExpired(): Boolean {
        return System.currentTimeMillis() - cachedAt > CACHE_TTL_MS
    }
}
