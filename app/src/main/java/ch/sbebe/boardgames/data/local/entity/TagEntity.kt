package ch.sbebe.boardgames.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val color: Long, // ARGB color as Long
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        // Default tag colors (Material Design colors)
        const val COLOR_RED = 0xFFE57373L
        const val COLOR_PINK = 0xFFF06292L
        const val COLOR_PURPLE = 0xFFBA68C8L
        const val COLOR_DEEP_PURPLE = 0xFF9575CDL
        const val COLOR_INDIGO = 0xFF7986CBL
        const val COLOR_BLUE = 0xFF64B5F6L
        const val COLOR_CYAN = 0xFF4DD0E1L
        const val COLOR_TEAL = 0xFF4DB6ACL
        const val COLOR_GREEN = 0xFF81C784L
        const val COLOR_LIME = 0xFFAED581L
        const val COLOR_YELLOW = 0xFFFFD54FL
        const val COLOR_ORANGE = 0xFFFFB74DL

        val DEFAULT_COLORS = listOf(
            COLOR_RED, COLOR_PINK, COLOR_PURPLE, COLOR_DEEP_PURPLE,
            COLOR_INDIGO, COLOR_BLUE, COLOR_CYAN, COLOR_TEAL,
            COLOR_GREEN, COLOR_LIME, COLOR_YELLOW, COLOR_ORANGE
        )

        // Suggested default tags
        val DEFAULT_TAGS = listOf(
            TagEntity(name = "Party", color = COLOR_PINK),
            TagEntity(name = "Strategy", color = COLOR_INDIGO),
            TagEntity(name = "Family", color = COLOR_GREEN),
            TagEntity(name = "2-Player", color = COLOR_PURPLE),
            TagEntity(name = "Quick", color = COLOR_YELLOW),
            TagEntity(name = "Favorite", color = COLOR_RED)
        )
    }
}
