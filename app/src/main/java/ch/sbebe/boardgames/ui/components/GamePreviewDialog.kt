package ch.sbebe.boardgames.ui.components

import android.text.Html
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import ch.sbebe.boardgames.domain.model.Game
import coil3.compose.AsyncImage

@Composable
fun PreviewableGameCard(
    game: Game,
    onClick: () -> Unit,
    colors: CardColors = CardDefaults.cardColors(),
    content: @Composable ColumnScope.() -> Unit
) {
    var preview by remember(game.id) { mutableStateOf(false) }
    if (preview) {
        GamePreviewDialog(
            title = game.title,
            bggId = game.bggId,
            year = game.yearPublished,
            isExpansion = game.isExpansion,
            cover = game.nicePhotoUri ?: game.localBggImagePath ?: game.bggImageUrl,
            stats = listOfNotNull(
                game.shelfLocation?.let { "Shelf · $it" },
                game.playerCountDisplay, game.playingTimeDisplay, game.minAgeDisplay,
                game.complexityLabel, game.bggRating?.let { "BGG %.1f".format(it) },
                game.myRating?.let { "Your rating $it/10" },
                if (game.played) "Played" else "Unplayed"
            ),
            tags = game.categories + game.mechanics,
            description = game.description ?: game.notes,
            actionLabel = "Open game",
            onAction = {
                preview = false
                onClick()
            },
            onDismiss = { preview = false }
        )
    }
    Card(
        modifier = Modifier.fillMaxWidth().combinedClickable(
            onClick = onClick,
            onLongClickLabel = "Quick preview",
            onLongClick = { preview = true }
        ),
        colors = colors,
        content = content
    )
}

@Composable
fun GamePreviewDialog(
    title: String,
    bggId: Int?,
    year: Int?,
    isExpansion: Boolean,
    cover: String?,
    stats: List<String>,
    tags: List<String>,
    description: String?,
    actionLabel: String,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    isLoading: Boolean = false,
    onBggSettings: (() -> Unit)? = null,
    unavailable: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick preview", style = MaterialTheme.typography.labelLarge) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                val edition = listOfNotNull(
                    year?.takeIf { it > 0 }?.toString(),
                    if (isExpansion) "Expansion" else null,
                    bggId?.let { "BGG #$it" }
                )
                if (edition.isNotEmpty()) {
                    Text(edition.joinToString("  •  "), color = MaterialTheme.colorScheme.primary)
                }
                if (isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (cover != null) {
                    AsyncImage(
                        model = cover,
                        contentDescription = "Cover of $title",
                        modifier = Modifier.fillMaxWidth().height(156.dp).align(Alignment.CenterHorizontally),
                        contentScale = ContentScale.Fit
                    )
                }
                if (stats.isNotEmpty()) Text(stats.joinToString("  •  "))
                if (tags.isNotEmpty()) {
                    Text(tags.distinct().take(5).joinToString(" · "), style = MaterialTheme.typography.labelLarge)
                }
                if (!description.isNullOrBlank()) {
                    Text(remember(description) {
                        Html.fromHtml(description.replace("\n", "<br>"), Html.FROM_HTML_MODE_COMPACT)
                            .toString().trim()
                    })
                }
                if (unavailable) {
                    Text("More details are unavailable right now.")
                    if (onBggSettings != null) {
                        TextButton(onClick = onBggSettings) { Text("Check BGG API settings") }
                    }
                    if (bggId != null) {
                        val uriHandler = LocalUriHandler.current
                        TextButton(onClick = {
                            uriHandler.openUri("https://boardgamegeek.com/boardgame/$bggId")
                        }) {
                            Text("View this edition on BGG")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAction, enabled = !isLoading) { Text(actionLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
