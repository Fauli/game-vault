package ch.sbebe.boardgames.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

@Composable
fun LazyColumnScrollbar(
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val thumbColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)

    Canvas(
        modifier = modifier
            .fillMaxHeight()
            .width(6.dp)
            .padding(end = 2.dp, top = 4.dp, bottom = 4.dp)
    ) {
        // Observe scrolling in the draw phase so it doesn't trigger composition every frame.
        val layout = listState.layoutInfo
        val totalItems = layout.totalItemsCount
        val visibleItems = layout.visibleItemsInfo.size
        if (visibleItems == 0 || totalItems <= visibleItems) return@Canvas
        val scrollProgress = (listState.firstVisibleItemIndex.toFloat() / (totalItems - visibleItems))
            .coerceIn(0f, 1f)
        val thumbHeightFraction = (visibleItems.toFloat() / totalItems).coerceIn(0.1f, 0.9f)
        val trackHeight = size.height
        val thumbHeight = trackHeight * thumbHeightFraction
        val maxOffset = trackHeight - thumbHeight
        val thumbOffset = maxOffset * scrollProgress

        drawRoundRect(
            color = thumbColor,
            topLeft = Offset(0f, thumbOffset),
            size = Size(size.width, thumbHeight),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
    }
}
