package ch.sbebe.boardgames.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StarHalf
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ch.sbebe.boardgames.ui.theme.Orange400

@Composable
fun StarRating(
    rating: Int,
    modifier: Modifier = Modifier,
    maxRating: Int = 10,
    starCount: Int = 5,
    starSize: Dp = 16.dp,
    filledColor: Color = Orange400,
    emptyColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
) {
    // Convert rating (e.g., 8 out of 10) to stars (e.g., 4 out of 5)
    val starsToShow = (rating.toFloat() / maxRating * starCount)
    val fullStars = starsToShow.toInt()
    val hasHalfStar = (starsToShow - fullStars) >= 0.5f

    Row(modifier = modifier) {
        repeat(starCount) { index ->
            val icon = when {
                index < fullStars -> Icons.Filled.Star
                index == fullStars && hasHalfStar -> Icons.AutoMirrored.Filled.StarHalf
                else -> Icons.Filled.StarBorder
            }
            val tint = when {
                index < fullStars -> filledColor
                index == fullStars && hasHalfStar -> filledColor
                else -> emptyColor
            }
            Icon(
                imageVector = icon,
                contentDescription = if (index == 0) "Rating $rating out of $maxRating" else null,
                tint = tint,
                modifier = Modifier.size(starSize)
            )
        }
    }
}

@Composable
fun BggRatingStars(
    rating: Double,
    modifier: Modifier = Modifier,
    starCount: Int = 5,
    starSize: Dp = 14.dp,
    filledColor: Color = MaterialTheme.colorScheme.tertiary,
    emptyColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
) {
    // BGG ratings are out of 10, convert to stars
    val starsToShow = (rating / 10.0 * starCount).toFloat()
    val fullStars = starsToShow.toInt()
    val hasHalfStar = (starsToShow - fullStars) >= 0.5f

    Row(modifier = modifier) {
        repeat(starCount) { index ->
            val icon = when {
                index < fullStars -> Icons.Filled.Star
                index == fullStars && hasHalfStar -> Icons.AutoMirrored.Filled.StarHalf
                else -> Icons.Filled.StarBorder
            }
            val tint = when {
                index < fullStars -> filledColor
                index == fullStars && hasHalfStar -> filledColor
                else -> emptyColor
            }
            Icon(
                imageVector = icon,
                contentDescription = if (index == 0) "BGG rating ${String.format(LocalConfiguration.current.locales[0], "%.1f", rating)}" else null,
                tint = tint,
                modifier = Modifier.size(starSize)
            )
        }
    }
}
