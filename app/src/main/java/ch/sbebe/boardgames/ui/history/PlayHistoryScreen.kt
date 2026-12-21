package ch.sbebe.boardgames.ui.history

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import ch.sbebe.boardgames.ui.components.FullScreenPhotoViewer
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import ch.sbebe.boardgames.domain.model.PlaySessionWithGameInfo
import ch.sbebe.boardgames.ui.components.EmptyState
import ch.sbebe.boardgames.ui.detail.LogPlayDialog
import ch.sbebe.boardgames.ui.detail.PlaySessionEditData
import ch.sbebe.boardgames.ui.detail.SessionImageData
import coil3.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayHistoryScreen(
    onNavigateBack: () -> Unit,
    onGameClick: (String) -> Unit,
    viewModel: PlayHistoryViewModel = hiltViewModel()
) {
    val sessions by viewModel.sessions.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val sessionToDelete by viewModel.sessionToDelete.collectAsState()
    val sessionToEdit by viewModel.sessionToEdit.collectAsState()
    val sessionToEditImages by viewModel.sessionToEditImages.collectAsState()

    var showGallery by remember { mutableStateOf(false) }
    BackHandler(enabled = showGallery) { showGallery = false }
    val expansionOptions by viewModel.expansionOptions.collectAsState()
    var showSortMenu by remember { mutableStateOf(false) }
    val view = LocalView.current
    val listState = rememberLazyListState()

    // Scroll to top when search or sort changes
    LaunchedEffect(searchQuery, sortOrder) {
        listState.scrollToItem(0)
    }

    val photos by viewModel.photos.collectAsState()
    if (photos.isNotEmpty()) {
        FullScreenPhotoViewer(images = photos, onDismiss = viewModel::dismissPhotos)
    }

    val snackbar = remember { SnackbarHostState() }
    val message by viewModel.message.collectAsState()
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(if (showGallery) "Play Photos" else "Play History") },
                navigationIcon = {
                    IconButton(onClick = { if (showGallery) showGallery = false else onNavigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (!showGallery) {
                        IconButton(onClick = { showGallery = true }) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Photo gallery")
                        }
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Default.FilterList, contentDescription = "Sort")
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            PlayHistorySortOrder.entries.forEach { order ->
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
                                                contentDescription = "Selected",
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
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.onSearchQueryChange(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Game, player, winner or notes…") },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Search",
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
            )

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                showGallery -> {
                    val photos by viewModel.gallery.collectAsState()
                    HistoryGallery(photos)
                }
                sessions.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (searchQuery.isBlank()) {
                            EmptyState(
                                icon = Icons.Default.History,
                                title = "No play sessions yet",
                                subtitle = "Log a play from any game's detail page\nto start tracking your history."
                            )
                        } else {
                            EmptyState(
                                icon = Icons.Default.Search,
                                title = "No results found",
                                subtitle = "No play sessions match \"$searchQuery\"\nTry a different search."
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = sessions,
                            key = { it.id }
                        ) { session ->
                            SwipeablePlaySessionItem(
                                session = session,
                                onClick = { onGameClick(session.gameId) },
                                onPhotos = { viewModel.showPhotos(session.id) },
                                onEditRequest = {
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    viewModel.startEditSession(session)
                                },
                                onDeleteRequest = {
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    viewModel.requestDeleteSession(session)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Delete confirmation dialog
    sessionToDelete?.let { session ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelDeleteSession() },
            title = { Text("Delete Play Session") },
            text = {
                Text("Delete this play session for \"${session.gameTitle}\"? This action cannot be undone.")
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmDeleteSession() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelDeleteSession() }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Edit dialog
    sessionToEdit?.let { session ->
        val editData = PlaySessionEditData(
            id = session.id,
            playerCount = session.playerCount,
            players = session.players,
            winner = session.winner,
            notes = session.notes,
            playedAt = session.playedAt,
            expansionNames = session.expansionNames,
            durationMinutes = session.durationMinutes,
            images = sessionToEditImages
        )
        LogPlayDialog(
            gameTitle = session.gameTitle,
            existingSession = editData,
            expansionOptions = expansionOptions,
            onDismiss = { viewModel.cancelEditSession() },
            onConfirm = { input ->
                viewModel.updatePlaySession(
                    sessionId = input.sessionId,
                    playerCount = input.playerCount,
                    players = input.players,
                    winner = input.winner,
                    notes = input.notes,
                    playedAt = input.playedAt,
                    expansionNames = input.expansionNames,
                    durationMinutes = input.durationMinutes,
                    newImageUris = input.newImageUris,
                    deletedImageIds = input.deletedImageIds
                )
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeablePlaySessionItem(
    session: PlaySessionWithGameInfo,
    onPhotos: () -> Unit,
    onClick: () -> Unit,
    onEditRequest: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { dismissValue ->
            when (dismissValue) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onEditRequest()
                    false // Reset swipe state (dialog handles editing)
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    onDeleteRequest()
                    false // Reset swipe state (dialog handles deletion)
                }
                else -> false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.5f }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = true,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val color by animateColorAsState(
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Color(0xFF2196F3) // Blue for edit
                    SwipeToDismissBoxValue.EndToStart -> Color(0xFFF44336) // Red for delete
                    else -> Color.Transparent
                },
                label = "swipeBackgroundColor"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color, RoundedCornerShape(12.dp))
                    .padding(horizontal = 20.dp),
                contentAlignment = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                    else -> Alignment.CenterEnd
                }
            ) {
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Edit",
                                tint = Color.White
                            )
                            Text(
                                "Edit",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    SwipeToDismissBoxValue.EndToStart -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Delete",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = Color.White
                            )
                        }
                    }
                    else -> {}
                }
            }
        }
    ) {
        PlaySessionListItem(
            session = session,
            onPhotos = onPhotos,
            onClick = onClick
        )
    }
}

@Composable
private fun PlaySessionListItem(
    session: PlaySessionWithGameInfo,
    onPhotos: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Game image - fallback chain: nicePhotoUri → localBggImagePath → bggImageUrl
            val imageModel = when {
                session.gameNicePhotoUri != null -> session.gameNicePhotoUri
                session.gameLocalBggImagePath != null -> session.gameLocalBggImagePath
                session.gameBggImageUrl != null -> session.gameBggImageUrl
                else -> null
            }

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (imageModel != null) {
                    AsyncImage(
                        model = imageModel,
                        contentDescription = session.gameTitle,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.History,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Session info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.gameTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = session.playedAtDisplay,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Meta info row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Player count
                    session.playerCountDisplay?.let { playerCount ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Group,
                                contentDescription = "Players",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = playerCount,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Duration
                    session.durationDisplay?.let { duration ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = "Duration",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = duration,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (session.expansionNames.isNotEmpty()) {
                    Text("With ${session.expansionNames.joinToString()}", style = MaterialTheme.typography.bodySmall)
                }
                // Winner
                session.winner?.let { winner ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.EmojiEvents,
                            contentDescription = "Winner",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Winner: $winner",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            if (session.imageCount > 0) {
                TextButton(onClick = onPhotos) {
                    Icon(
                        Icons.Default.PhotoCamera,
                        contentDescription = "View session photos",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(session.imageCount.toString())
                }
            }
        }
    }
}

@Composable
private fun HistoryGallery(photos: List<GalleryPhoto>) {
    var selected by remember(photos) { mutableStateOf<Int?>(null) }
    selected?.let { index ->
        FullScreenPhotoViewer(
            images = photos.map { it.uri },
            initialIndex = index,
            onDismiss = { selected = null }
        )
    }
    if (photos.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No photos for these plays") }
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(112.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(photos) { index, photo ->
            Column(Modifier.clickable { selected = index }) {
                AsyncImage(
                    model = photo.uri, contentDescription = "Open photo of ${photo.title}",
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    contentScale = ContentScale.Crop
                )
                Text(photo.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                Text(photo.date, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
