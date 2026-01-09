package ch.sbebe.boardgames.domain.model

import androidx.compose.ui.graphics.Color

data class Tag(
    val id: String,
    val name: String,
    val color: Long
) {
    val composeColor: Color
        get() = Color(color)
}
