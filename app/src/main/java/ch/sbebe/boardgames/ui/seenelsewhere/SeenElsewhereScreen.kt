package ch.sbebe.boardgames.ui.seenelsewhere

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.ui.components.BggRatingStars
import ch.sbebe.boardgames.ui.components.BorrowedBadge
import ch.sbebe.boardgames.ui.components.LazyColumnScrollbar
import ch.sbebe.boardgames.ui.components.PlayCountBadge
import ch.sbebe.boardgames.ui.components.StarRating
import ch.sbebe.boardgames.ui.components.OfflineBanner
import coil3.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeenElsewhereScreen(
    onGameClick: (String) -> Unit,
    onAddClick: () -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: SeenElsewhereViewModel = hiltViewModel()
) {
    val seenElsewhereGames by viewModel.seenElsewhereGames.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val borrowedFilter by viewModel.borrowedFilter.collectAsState()
    val hasBorrowedGames by viewModel.hasBorrowedGames.collectAsState()
    val playCounts by viewModel.playCounts.collectAsState()
    var gameToDelete by remember { mutableStateOf<Game?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showBorrowedFilterMenu by remember { mutableStateOf(false) }

    // Delete confirmation dialog
    gameToDelete?.let { game ->
        AlertDialog(
            onDismissRequest = { gameToDelete = null },
            title = { Text("Delete Game") },
            text = { Text("Are you sure you want to delete \"${game.title}\"? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteGame(game.id)
                        gameToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { gameToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Seen Elsewhere") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Borrowed filter dropdown (only show if there are borrowed games)
                    if (hasBorrowedGames) {
                        Box {
                            IconButton(onClick = { showBorrowedFilterMenu = true }) {
                                Icon(
                                    Icons.Default.SwapHoriz,
                                    contentDescription = "Filter by borrowed status",
                                    tint = if (borrowedFilter != BorrowedFilter.ALL)
                                        MaterialTheme.colorScheme.primary
                                    else
                                        MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = showBorrowedFilterMenu,
                                onDismissRequest = { showBorrowedFilterMenu = false }
                            ) {
                                BorrowedFilter.entries.forEach { filter ->
                                    DropdownMenuItem(
                                        text = { Text(filter.label) },
                                        onClick = {
                                            viewModel.onBorrowedFilterChange(filter)
                                            showBorrowedFilterMenu = false
                                        },
                                        trailingIcon = {
                                            if (borrowedFilter == filter) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    // Sort dropdown
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Default.FilterList, contentDescription = "Sort")
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SeenElsewhereSortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.label) },
                                    onClick = {
                                        viewModel.onSortOrderChange(order)
                                        showSortMenu = false
                                    },
                                    trailingIcon = {
                                        if (sortOrder == order) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Default.Add, contentDescription = "Add seen game")
            }
        }
    ) { paddingValues ->
        SeenElsewhereContentInternal(
            seenElsewhereGames = seenElsewhereGames,
            searchQuery = searchQuery,
            playCounts = playCounts,
            onSearchQueryChange = viewModel::onSearchQueryChange,
            onGameClick = onGameClick,
            onMoveToInventory = viewModel::moveToInventory,
            onMoveToWishlist = viewModel::moveToWishlist,
            onDeleteGame = viewModel::deleteGame,
            modifier = Modifier.padding(paddingValues)
        )
    }
}

/**
 * Content composable for use in bottom navigation (no Scaffold wrapper).
 * ViewModel owns all state - no syncing needed.
 */
@Composable
fun SeenElsewhereContent(
    onGameClick: (String) -> Unit,
    viewModel: SeenElsewhereViewModel = hiltViewModel()
) {
    val seenElsewhereGames by viewModel.seenElsewhereGames.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val borrowedFilter by viewModel.borrowedFilter.collectAsState()
    val hasBorrowedGames by viewModel.hasBorrowedGames.collectAsState()
    val isOffline by viewModel.isOffline.collectAsState()
    val playCounts by viewModel.playCounts.collectAsState()

    SeenElsewhereContentInternal(
        seenElsewhereGames = seenElsewhereGames,
        searchQuery = searchQuery,
        playCounts = playCounts,
        borrowedFilter = borrowedFilter,
        hasBorrowedGames = hasBorrowedGames,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onBorrowedFilterChange = viewModel::onBorrowedFilterChange,
        onGameClick = onGameClick,
        onMoveToInventory = viewModel::moveToInventory,
        onMoveToWishlist = viewModel::moveToWishlist,
        onDeleteGame = viewModel::deleteGame,
        isOffline = isOffline
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeenElsewhereContentInternal(
    seenElsewhereGames: List<Game>,
    searchQuery: String,
    playCounts: Map<String, Int> = emptyMap(),
    borrowedFilter: BorrowedFilter = BorrowedFilter.ALL,
    hasBorrowedGames: Boolean = false,
    onSearchQueryChange: (String) -> Unit,
    onBorrowedFilterChange: (BorrowedFilter) -> Unit = {},
    onGameClick: (String) -> Unit,
    onMoveToInventory: (String) -> Unit,
    onMoveToWishlist: (String) -> Unit,
    onDeleteGame: (String) -> Unit,
    isOffline: Boolean = false,
    modifier: Modifier = Modifier
) {
    var gameToDelete by remember { mutableStateOf<Game?>(null) }
    var gameToMoveToWishlist by remember { mutableStateOf<Game?>(null) }
    var showBorrowedFilterMenu by remember { mutableStateOf(false) }

    // Delete confirmation dialog
    gameToDelete?.let { game ->
        AlertDialog(
            onDismissRequest = { gameToDelete = null },
            title = { Text("Delete Game") },
            text = { Text("Are you sure you want to delete \"${game.title}\"? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGame(game.id)
                        gameToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { gameToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Move to wishlist confirmation dialog
    gameToMoveToWishlist?.let { game ->
        AlertDialog(
            onDismissRequest = { gameToMoveToWishlist = null },
            title = { Text("Move to Wishlist") },
            text = { Text("Move \"${game.title}\" to your wishlist?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onMoveToWishlist(game.id)
                        gameToMoveToWishlist = null
                    }
                ) {
                    Text("Move")
                }
            },
            dismissButton = {
                TextButton(onClick = { gameToMoveToWishlist = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        // Offline banner
        OfflineBanner(isOffline = isOffline)

        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Search seen games...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true
        )

        // Borrowed filter chip (only show if there are borrowed games)
        if (hasBorrowedGames) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    FilledTonalButton(
                        onClick = { showBorrowedFilterMenu = true },
                        colors = if (borrowedFilter != BorrowedFilter.ALL)
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        else
                            ButtonDefaults.filledTonalButtonColors()
                    ) {
                        Icon(
                            Icons.Default.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(borrowedFilter.label)
                    }
                    DropdownMenu(
                        expanded = showBorrowedFilterMenu,
                        onDismissRequest = { showBorrowedFilterMenu = false }
                    ) {
                        BorrowedFilter.entries.forEach { filter ->
                            DropdownMenuItem(
                                text = { Text(filter.label) },
                                onClick = {
                                    onBorrowedFilterChange(filter)
                                    showBorrowedFilterMenu = false
                                },
                                trailingIcon = {
                                    if (borrowedFilter == filter) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (seenElsewhereGames.isEmpty()) {
            // Empty state
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Default.PlayCircle,
                        contentDescription = "No games seen elsewhere",
                        modifier = Modifier.size(80.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (searchQuery.isNotEmpty()) "No games found" else "No games seen elsewhere",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (searchQuery.isNotEmpty()) "Try a different search term" else "Log games you've seen at a friend's place or cafe!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        } else {
            val listState = rememberLazyListState()
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(seenElsewhereGames, key = { it.id }) { game ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { dismissValue ->
                                when (dismissValue) {
                                    SwipeToDismissBoxValue.StartToEnd -> {
                                        gameToMoveToWishlist = game
                                        false // Don't dismiss, show dialog instead
                                    }
                                    SwipeToDismissBoxValue.EndToStart -> {
                                        gameToDelete = game
                                        false // Don't dismiss, show dialog instead
                                    }
                                    else -> false
                                }
                            },
                            positionalThreshold = { totalDistance -> totalDistance * 0.5f }
                        )

                        SwipeToDismissBox(
                            state = dismissState,
                            backgroundContent = {
                                val alignment = when (dismissState.dismissDirection) {
                                    SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                                    SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                                    else -> Alignment.Center
                                }
                                val color = when (dismissState.dismissDirection) {
                                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.tertiary
                                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                val icon = when (dismissState.dismissDirection) {
                                    SwipeToDismissBoxValue.StartToEnd -> Icons.Default.ShoppingCart
                                    SwipeToDismissBoxValue.EndToStart -> Icons.Default.Delete
                                    else -> Icons.Default.ShoppingCart
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(color)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = alignment
                                ) {
                                    Icon(
                                        icon,
                                        contentDescription = when (dismissState.dismissDirection) {
                                            SwipeToDismissBoxValue.StartToEnd -> "Move to wishlist"
                                            SwipeToDismissBoxValue.EndToStart -> "Delete"
                                            else -> null
                                        },
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        ) {
                            SeenElsewhereGameItem(
                                game = game,
                                playCount = playCounts[game.id] ?: 0,
                                onClick = { onGameClick(game.id) },
                                onMoveToInventory = { onMoveToInventory(game.id) }
                            )
                        }
                    }
                }
                LazyColumnScrollbar(
                    listState = listState,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@Composable
private fun SeenElsewhereGameItem(
    game: Game,
    playCount: Int = 0,
    onClick: () -> Unit,
    onMoveToInventory: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Game image
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                when {
                    game.nicePhotoUri != null -> {
                        AsyncImage(
                            model = game.nicePhotoUri,
                            contentDescription = "Box art for ${game.title}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    game.localBggImagePath != null || game.bggImageUrl != null -> {
                        AsyncImage(
                            model = game.localBggImagePath ?: game.bggImageUrl,
                            contentDescription = "Box art for ${game.title}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    else -> {
                        Icon(
                            Icons.Default.SportsEsports,
                            contentDescription = "No image for ${game.title}",
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                // Play count badge overlay
                PlayCountBadge(
                    count = playCount,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(2.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Game info
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Last played info
                Text(
                    text = "Last played: ${game.lastPlayedDisplay}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    game.playerCountDisplay?.let { players ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Group,
                                contentDescription = "Players",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = players,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    game.playingTimeDisplay?.let { time ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = "Play time",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = time,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Show borrowed badge if game is borrowed from someone
                    game.borrowedFromPersonName?.let { personName ->
                        BorrowedBadge(personName = personName)
                    }
                }

                // Ratings row - BGG and user rating on same line
                if (game.bggRating != null || game.myRating != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        game.bggRating?.let { rating ->
                            BggRatingStars(rating = rating, starSize = 12.dp)
                        }
                        game.myRating?.let { rating ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StarRating(rating = rating, starSize = 12.dp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$rating/10",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Move to inventory button
            IconButton(onClick = onMoveToInventory) {
                Icon(
                    Icons.Default.MoveToInbox,
                    contentDescription = "Move to inventory",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
