package ch.sbebe.boardgames.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.sbebe.boardgames.ui.theme.Mint400
import ch.sbebe.boardgames.ui.theme.Orange400
import ch.sbebe.boardgames.ui.theme.Purple400
import ch.sbebe.boardgames.ui.theme.CategoryTeal

@Composable
fun GameBadge(
    text: String,
    backgroundColor: Color,
    contentColor: Color = Color.White,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = contentColor,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PlayedBadge(
    lastPlayedDisplay: String? = null,
    modifier: Modifier = Modifier
) {
    GameBadge(
        text = lastPlayedDisplay ?: "Played",
        backgroundColor = Mint400,
        contentColor = Color.White,
        icon = Icons.Default.Check,
        modifier = modifier
    )
}

@Composable
fun NewBadge(modifier: Modifier = Modifier) {
    GameBadge(
        text = "New",
        backgroundColor = Orange400,
        contentColor = Color.White,
        icon = Icons.Default.NewReleases,
        modifier = modifier
    )
}

@Composable
fun FavoriteBadge(modifier: Modifier = Modifier) {
    GameBadge(
        text = "Favorite",
        backgroundColor = MaterialTheme.colorScheme.primary,
        contentColor = Color.White,
        icon = Icons.Default.Star,
        modifier = modifier
    )
}

/**
 * Badge shown for games that are currently lent out to someone.
 * @param personName The name of the person the game is lent to
 */
@Composable
fun LentOutBadge(
    personName: String,
    modifier: Modifier = Modifier
) {
    GameBadge(
        text = "@ $personName",
        backgroundColor = CategoryTeal,
        contentColor = Color.White,
        icon = Icons.Default.PersonOff,
        modifier = modifier
    )
}

/**
 * Badge shown for games that are borrowed from someone.
 * @param personName The name of the person the game is borrowed from
 */
@Composable
fun BorrowedBadge(
    personName: String,
    modifier: Modifier = Modifier
) {
    GameBadge(
        text = "From $personName",
        backgroundColor = Purple400,
        contentColor = Color.White,
        icon = Icons.Default.PersonPin,
        modifier = modifier
    )
}

/**
 * Small badge overlay for game thumbnails showing play session count.
 * Only visible when count > 0.
 * @param count The number of play sessions for this game
 */
@Composable
fun PlayCountBadge(
    count: Int,
    modifier: Modifier = Modifier
) {
    if (count > 0) {
        Box(
            modifier = modifier
                .background(
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(4.dp)
                )
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                text = "$count\u00D7",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontSize = 10.sp
            )
        }
    }
}
