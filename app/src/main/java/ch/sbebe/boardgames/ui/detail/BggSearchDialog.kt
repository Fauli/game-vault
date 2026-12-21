package ch.sbebe.boardgames.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ch.sbebe.boardgames.R
import ch.sbebe.boardgames.bgg.BggError
import ch.sbebe.boardgames.bgg.bggMessage
import ch.sbebe.boardgames.bgg.BggEnrichedMatch
import ch.sbebe.boardgames.bgg.BggGameDetails
import ch.sbebe.boardgames.ui.components.GamePreviewDialog
import coil3.compose.AsyncImage

@Composable
fun BggSearchDialog(
    searchResults: List<BggSearchResultWithOwnership>,
    isSearching: Boolean,
    searchQuery: String,
    searchMessage: String?,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onBggSettings: () -> Unit,
    showSettings: Boolean,
    onPreview: suspend (Int) -> Result<BggGameDetails>,
    onSelect: (BggEnrichedMatch) -> Unit,
    onDismiss: () -> Unit
) {
    var preview by remember(searchQuery) { mutableStateOf<BggEnrichedMatch?>(null) }
    val canSearch = searchQuery.isNotBlank() && !isSearching

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search BoardGameGeek") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                val focus = LocalFocusManager.current
                val submit = {
                    focus.clearFocus()
                    onSearch()
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onQueryChange,
                    label = { Text("Game name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = submit,
                            enabled = canSearch
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { if (canSearch) submit() }
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (isSearching) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (searchResults.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column {
                            Text(
                                text = searchMessage ?: "Search for a game to see results",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (showSettings) {
                                TextButton(onClick = onBggSettings) { Text("Check BGG settings") }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Tap to select · Hold for a quick preview",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                    ) {
                        items(searchResults, key = { it.match.enrichedResult.id }) { result ->
                            BggSearchResultItem(
                                result = result,
                                onClick = { onSelect(result.match) },
                                onLongClick = { preview = result.match }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSearch, enabled = canSearch) {
                Text("Search")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    preview?.let { match ->
        val game = match.enrichedResult
        var result by remember(game.id) { mutableStateOf<Result<BggGameDetails>?>(null) }
        LaunchedEffect(game.id) { result = onPreview(game.id) }
        val full = result?.getOrNull()
        val error = result?.exceptionOrNull()
        GamePreviewDialog(
            title = full?.name ?: game.name,
            bggId = game.id,
            year = full?.yearPublished ?: game.yearPublished,
            isExpansion = full?.isExpansion ?: game.isExpansion,
            cover = full?.imageUrl ?: full?.thumbnailUrl ?: game.thumbnailUrl,
            stats = buildList {
                val min = full?.minPlayers ?: game.minPlayers
                val max = full?.maxPlayers ?: game.maxPlayers
                when {
                    min != null && max != null && min != max -> add("$min–$max players")
                    min != null && min == max -> add(if (min == 1) "1 player" else "$min players")
                    min != null -> add("$min+ players")
                    max != null -> add("Up to $max players")
                }
                (full?.playingTime ?: game.playingTime)?.let { add("$it min") }
                full?.minAge?.let { add("Ages $it+") }
                (full?.rating ?: game.rating)?.takeIf { it > 0 }?.let { add("BGG %.1f".format(it)) }
                full?.weight?.takeIf { it > 0 }?.let { add("Weight %.1f/5".format(it)) }
            },
            tags = full?.let { it.categories + it.mechanics }.orEmpty(),
            description = full?.description,
            isLoading = result == null,
            unavailableMessage = error?.bggMessage(),
            onBggSettings = onBggSettings.takeIf { (error as? BggError)?.suggestSettings == true },
            actionLabel = "Use this game",
            onAction = {
                preview = null
                onSelect(match)
            },
            onDismiss = { preview = null }
        )
    }
}

@Composable
private fun BggSearchResultItem(
    result: BggSearchResultWithOwnership,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val match = result.match
    val enriched = match.enrichedResult

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClickLabel = "Quick preview", onLongClick = onLongClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .alpha(if (result.existsInLibrary) 0.6f else 1f),
        verticalAlignment = Alignment.Top
    ) {
        // Thumbnail image
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (enriched.thumbnailUrl != null) {
                AsyncImage(
                    model = enriched.thumbnailUrl,
                    contentDescription = enriched.name,
                    modifier = Modifier.size(64.dp),
                    contentScale = ContentScale.Crop,
                    error = painterResource(R.drawable.game_vault_icon),
                    placeholder = painterResource(R.drawable.game_vault_icon)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.SportsEsports,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Game info
        Column(modifier = Modifier.weight(1f)) {
            // Title row with "In collection" badge
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = enriched.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (result.existsInLibrary) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(10.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "Owned",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Text(
                text = listOfNotNull(
                    enriched.yearPublished?.toString(),
                    if (enriched.isExpansion) "Expansion" else null,
                    "BGG #${enriched.id}"
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Metadata row: players, time, rating
            val metadataParts = buildList {
                // Player count
                if (enriched.minPlayers != null || enriched.maxPlayers != null) {
                    val playerText = when {
                        enriched.minPlayers == enriched.maxPlayers -> "${enriched.minPlayers}P"
                        enriched.maxPlayers == null -> "${enriched.minPlayers}+P"
                        enriched.minPlayers == null -> "1-${enriched.maxPlayers}P"
                        else -> "${enriched.minPlayers}-${enriched.maxPlayers}P"
                    }
                    add(playerText)
                }

                // Playing time
                enriched.playingTime?.let { time ->
                    val timeText = when {
                        time < 60 -> "${time}min"
                        time == 60 -> "1h"
                        time % 60 == 0 -> "${time / 60}h"
                        else -> "${time / 60}h${time % 60}m"
                    }
                    add(timeText)
                }

                // BGG rating
                enriched.rating?.let { rating ->
                    if (rating > 0) {
                        add("★ ${"%.1f".format(rating)}")
                    }
                }
            }

            if (metadataParts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = metadataParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Match score
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${(match.matchScore * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = if (match.matchScore >= 0.7) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}
