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
    val totalItems = listState.layoutInfo.totalItemsCount
    val visibleItems = listState.layoutInfo.visibleItemsInfo.size

    // Don't show scrollbar if all items are visible or no items
    if (totalItems == 0 || totalItems <= visibleItems) return

    val firstVisibleIndex = listState.firstVisibleItemIndex

    // Calculate thumb position (0f to 1f)
    val scrollProgress = if (totalItems <= visibleItems) {
        0f
    } else {
        firstVisibleIndex.toFloat() / (totalItems - visibleItems).toFloat()
    }

    // Calculate thumb height as fraction of track
    val thumbHeightFraction = (visibleItems.toFloat() / totalItems.toFloat()).coerceIn(0.1f, 0.9f)

    val thumbColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)

    Canvas(
        modifier = modifier
            .fillMaxHeight()
            .width(6.dp)
            .padding(end = 2.dp, top = 4.dp, bottom = 4.dp)
    ) {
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
