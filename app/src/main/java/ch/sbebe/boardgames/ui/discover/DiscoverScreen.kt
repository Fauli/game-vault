package ch.sbebe.boardgames.ui.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import ch.sbebe.boardgames.ai.CollectionPick
import ch.sbebe.boardgames.bgg.BggGameDetails
import ch.sbebe.boardgames.bgg.BggHotGame
import ch.sbebe.boardgames.ui.components.BggRatingStars
import ch.sbebe.boardgames.ui.components.OfflineBanner
import coil3.compose.AsyncImage

/**
 * Content composable for use in bottom navigation.
 * ViewModel owns all state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverContent(
    viewModel: DiscoverViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val isOffline by viewModel.isOffline.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    DisposableEffect(viewModel) {
        viewModel.onDiscoverOpened()
        onDispose { viewModel.onDiscoverClosed() }
    }

    // Bottom sheet for game details
    if (state.selectedGame != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.dismissGameDetails() },
            sheetState = sheetState
        ) {
            GameDetailsBottomSheet(
                game = state.selectedGame!!,
                details = state.selectedGameDetails,
                failure = state.error,
                isLoading = state.isLoadingDetails,
                isOwned = state.selectedGame!!.bggId in state.ownedBggIds,
                isOnWishlist = state.selectedGame!!.bggId in state.wishlistBggIds,
                isAddingToWishlist = state.isAddingToWishlist,
                onAddToWishlist = { viewModel.addSelectedToWishlist() }
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OfflineBanner(isOffline = isOffline)

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "recommendations") {
                RecommendationsSection(
                    state = state,
                    onNext = viewModel::nextPicks,
                    onGenerateClick = viewModel::generateRecommendations,
                    onRecommendationClick = viewModel::selectRecommendation
                )
            }
            item { HorizontalDivider() }

            if (state.hotGames.isEmpty()) {
                item {
                    if (state.isLoadingHot) {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        Text(state.chartError ?: "Couldn’t load the BGG chart.")
                        TextButton(onClick = viewModel::refresh) { Text("Try again") }
                    }
                }
            } else {
                state.chartError?.let { message ->
                    item { Text(message, style = MaterialTheme.typography.bodySmall) }
                }
                // Section header
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = "Top rated",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Top Rated on BGG",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Highest rated games on BoardGameGeek",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Player count filter chips
                item {
                    PlayerCountFilterChips(
                        selectedPlayerCount = state.selectedPlayerCount,
                        onPlayerCountSelected = { viewModel.setPlayerCountFilter(it) },
                        isLoading = state.isLoadingGameDetails,
                        loadProgress = state.gameDetailsLoadProgress,
                        totalGames = state.hotGames.size
                    )
                }

                // Get filtered games
                val filteredGames = viewModel.getFilteredHotGames()

                // Show first 10 or all games based on state
                val displayedGames = if (state.showAllGames) {
                    filteredGames
                } else {
                    filteredGames.take(10)
                }

                items(displayedGames, key = { it.bggId }) { game ->
                    val isOwned = game.bggId in state.ownedBggIds
                    val isOnWishlist = game.bggId in state.wishlistBggIds

                    HotGameCard(
                        game = game,
                        isOwned = isOwned,
                        isOnWishlist = isOnWishlist,
                        onClick = { viewModel.selectGame(game) },
                        onAddToWishlist = { viewModel.addToWishlist(game) }
                    )
                }

                // Show more/less button
                if (filteredGames.size > 10) {
                    item {
                        Button(
                            onClick = { viewModel.toggleShowAllGames() },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        ) {
                            Text(
                                if (state.showAllGames) "Show less" else "Show all ${filteredGames.size} games"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameDetailsBottomSheet(
    game: BggHotGame,
    details: BggGameDetails?,
    failure: String?,
    isLoading: Boolean,
    isOwned: Boolean,
    isOnWishlist: Boolean,
    isAddingToWishlist: Boolean,
    onAddToWishlist: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Header with image and title
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Game image
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val imageUrl = details?.imageUrl ?: game.thumbnail
                if (imageUrl != null) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = "Cover for ${game.name}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.SportsEsports,
                        contentDescription = "No image for ${game.name}",
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                if (game.yearPublished != null) {
                    Text(
                        text = "(${game.yearPublished})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Rating
                if (details?.rating != null) {
                    BggRatingStars(rating = details.rating, starSize = 16.dp)
                }

                // Status badge
                if (isOwned || isOnWishlist) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            if (isOwned) Icons.Default.CheckCircle else Icons.Default.Bookmark,
                            contentDescription = if (isOwned) "In collection" else "On wishlist",
                            modifier = Modifier.size(16.dp),
                            tint = if (isOwned) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = if (isOwned) "In Collection" else "On Wishlist",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isOwned) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (details != null) {
            // Game stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // Players
                if (details.minPlayers != null || details.maxPlayers != null) {
                    StatItem(
                        icon = Icons.Default.Group,
                        label = "Players",
                        value = when {
                            details.minPlayers == details.maxPlayers -> "${details.minPlayers}"
                            details.minPlayers != null && details.maxPlayers != null -> "${details.minPlayers}-${details.maxPlayers}"
                            details.minPlayers != null -> "${details.minPlayers}+"
                            else -> "${details.maxPlayers}"
                        }
                    )
                }

                // Play time
                if (details.playingTime != null) {
                    StatItem(
                        icon = Icons.Default.Schedule,
                        label = "Time",
                        value = "${details.playingTime} min"
                    )
                }

                // Weight
                if (details.weight != null) {
                    StatItem(
                        icon = Icons.Default.Star,
                        label = "Weight",
                        value = "%.1f".format(details.weight)
                    )
                }
            }

            // Categories
            if (details.categories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Categories",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = details.categories.take(5).joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            // Mechanics
            if (details.mechanics.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Mechanics",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = details.mechanics.take(5).joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            // Description (truncated)
            if (!details.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = details.description
                        .replace(Regex("<[^>]*>"), "") // Remove HTML tags
                        .replace("&quot;", "\"")
                        .replace("&amp;", "&")
                        .replace("&#10;", "\n")
                        .take(300) + if (details.description.length > 300) "..." else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Text(failure ?: "Couldn’t load game details from BoardGameGeek.")
        }

        // Add to wishlist button
        if (!isOwned && !isOnWishlist) {
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onAddToWishlist,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isAddingToWishlist && details != null
            ) {
                if (isAddingToWishlist) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Icon(Icons.Default.Add, contentDescription = "Add")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add to Wishlist")
            }
        }

        // A recommendation may still be waiting for a BGG match.
        if (game.bggId <= 0) return@Column
        val uriHandler = LocalUriHandler.current
        Spacer(modifier = Modifier.height(12.dp))
        TextButton(
            onClick = {
                uriHandler.openUri("https://boardgamegeek.com/boardgame/${game.bggId}")
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Open in BoardGameGeek")
        }
    }
}

@Composable
private fun StatItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            contentDescription = label,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HotGameCard(
    game: BggHotGame,
    isOwned: Boolean,
    isOnWishlist: Boolean,
    onClick: () -> Unit,
    onAddToWishlist: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = when {
            isOwned -> CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            )
            isOnWishlist -> CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
            )
            else -> CardDefaults.cardColors()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rank badge
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(8.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#${game.rank}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Thumbnail
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (game.thumbnail != null) {
                    AsyncImage(
                        model = game.thumbnail,
                        contentDescription = "Thumbnail for ${game.name}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.SportsEsports,
                        contentDescription = "No image",
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Game info
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = game.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (game.yearPublished != null) {
                    Text(
                        text = "(${game.yearPublished})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Status indicator
                if (isOwned || isOnWishlist) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            if (isOwned) Icons.Default.CheckCircle else Icons.Default.Bookmark,
                            contentDescription = if (isOwned) "Owned" else "On wishlist",
                            modifier = Modifier.size(14.dp),
                            tint = if (isOwned)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = if (isOwned) "In Collection" else "On Wishlist",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOwned)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // Add to wishlist button (only if not owned and not on wishlist)
            if (!isOwned && !isOnWishlist) {
                IconButton(
                    onClick = onAddToWishlist
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Add to wishlist",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun RecommendationsSection(
    state: DiscoverState,
    onNext: () -> Unit,
    onGenerateClick: () -> Unit,
    onRecommendationClick: (CollectionPick) -> Unit
) {
    val canGenerate = state.hasAiProvider && state.ownedGameTitles.isNotEmpty()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
            Text(
                text = "Recommended for You",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        val subtitle = when {
            state.inspiredBy.isNotEmpty() -> "Inspired by ${state.inspiredBy.joinToString(", ")}"
            state.isLoadingRecommendations -> "Finding games for your collection…"
            state.recommendations.isNotEmpty() -> "From the BGG chart, beyond your collection and wishlist"
            !state.hasAiProvider -> "Add an AI key in Settings for personalized picks."
            state.ownedGameTitles.isEmpty() -> "Add a game to your collection for personalized picks."
            else -> "Find new games based on your collection."
        }
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        state.recommendations.take(PICKS_PER_PAGE).forEach { pick ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onRecommendationClick(pick) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    state.hotGames.firstOrNull { it.bggId == pick.bggId }?.thumbnail?.let { url ->
                        AsyncImage(
                            model = url,
                            contentDescription = null,
                            modifier = Modifier.size(50.dp).clip(RoundedCornerShape(6.dp)),
                            contentScale = ContentScale.Fit
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(pick.title, style = MaterialTheme.typography.titleMedium)
                        if (pick.reason.isNotBlank()) {
                            Text(pick.reason, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        state.recommendationMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (state.isLoadingRecommendations) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (state.recommendations.size > PICKS_PER_PAGE) {
                    TextButton(onClick = onNext) {
                        Icon(Icons.Default.Shuffle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("More picks")
                    }
                }
                if (canGenerate) {
                    TextButton(onClick = onGenerateClick) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("New AI picks")
                    }
                }
            }
            if (!state.hasAiProvider && state.recommendations.isNotEmpty()) {
                Text(
                    "Add an AI key in Settings for personalized picks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PlayerCountFilterChips(
    selectedPlayerCount: Int?,
    onPlayerCountSelected: (Int?) -> Unit,
    isLoading: Boolean,
    loadProgress: Int = 0,
    totalGames: Int = 0
) {
    val playerCounts = listOf(
        null to "All",
        1 to "1P",
        2 to "2P",
        3 to "3P",
        4 to "4P",
        5 to "5P",
        6 to "6P+"
    )

    Column {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Players:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(playerCounts) { (count, label) ->
                    FilterChip(
                        selected = selectedPlayerCount == count,
                        onClick = { onPlayerCountSelected(count) },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Show loading progress when fetching filter data
        if (isLoading && totalGames > 0) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 2.dp
                )
                Text(
                    text = "Loading filter data ($loadProgress/$totalGames)...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}
