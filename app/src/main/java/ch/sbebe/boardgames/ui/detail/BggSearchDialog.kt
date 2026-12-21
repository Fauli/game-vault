package ch.sbebe.boardgames.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ch.sbebe.boardgames.R
import ch.sbebe.boardgames.bgg.BggEnrichedMatch
import coil3.compose.AsyncImage

@Composable
fun BggSearchDialog(
    searchResults: List<BggSearchResultWithOwnership>,
    isSearching: Boolean,
    initialQuery: String,
    onSearch: (String) -> Unit,
    onSelect: (BggEnrichedMatch) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf(initialQuery) }

    // Auto-search when dialog opens with existing text
    LaunchedEffect(Unit) {
        if (initialQuery.isNotBlank()) {
            onSearch(initialQuery)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search BoardGameGeek") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Game name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = { onSearch(searchQuery) },
                            enabled = searchQuery.isNotBlank() && !isSearching
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { onSearch(searchQuery) }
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
                        Text(
                            text = "Search for a game to see results",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                    ) {
                        items(searchResults) { result ->
                            BggSearchResultItem(
                                result = result,
                                onClick = { onSelect(result.match) }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSearch(searchQuery) }, enabled = !isSearching) {
                Text("Search")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun BggSearchResultItem(
    result: BggSearchResultWithOwnership,
    onClick: () -> Unit
) {
    val match = result.match
    val enriched = match.enrichedResult

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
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
                    painter = painterResource(R.drawable.game_vault_icon),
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

            // Year
            enriched.yearPublished?.let { year ->
                Text(
                    text = "($year)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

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
