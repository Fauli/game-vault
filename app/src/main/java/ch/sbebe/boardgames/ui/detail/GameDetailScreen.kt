package ch.sbebe.boardgames.ui.detail

import android.content.Intent
import android.net.Uri
import kotlin.math.roundToInt
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import ch.sbebe.boardgames.bgg.BggMatch
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.ui.components.BorrowGameDialog
import ch.sbebe.boardgames.ui.components.BorrowedBadge
import ch.sbebe.boardgames.ui.components.LendGameDialog
import ch.sbebe.boardgames.ui.components.LentOutBadge
import ch.sbebe.boardgames.ui.components.ReturnBorrowedGameDialog
import ch.sbebe.boardgames.ui.components.SelectableTagChip
import ch.sbebe.boardgames.ui.components.TagChip
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GameDetailScreen(
    onNavigateBack: () -> Unit,
    onNavigateToGame: (String) -> Unit = {},
    isWishlistMode: Boolean = false,
    isSeenElsewhereMode: Boolean = false,
    viewModel: GameDetailViewModel = hiltViewModel()
) {
    // Set mode in viewmodel
    LaunchedEffect(isWishlistMode, isSeenElsewhereMode) {
        viewModel.setWishlistMode(isWishlistMode)
        viewModel.setSeenElsewhereMode(isSeenElsewhereMode)
    }

    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Camera photo capture
    var tempPhotoUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempPhotoUri != null) {
            viewModel.onPhotoSelected(tempPhotoUri!!)
        }
    }

    // Gallery picker
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.onPhotoSelected(it) }
    }

    LaunchedEffect(state.isSaved, state.isDeleted) {
        if (state.isSaved) {
            // Fire-and-forget snackbar, navigate immediately
            launch { snackbarHostState.showSnackbar("Game saved", duration = SnackbarDuration.Short) }
            onNavigateBack()
        } else if (state.isDeleted) {
            onNavigateBack()
        }
    }

    LaunchedEffect(state.error) {
        state.error?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.clearError()
        }
    }

    // Handle share intent when image is ready
    LaunchedEffect(state.shareImageUri) {
        state.shareImageUri?.let { uri ->
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "${state.title} - shared from Board Game Vault")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share ${state.title}"))
            viewModel.clearShareUri()
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Game") },
            text = { Text("Are you sure you want to delete \"${state.title}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.delete()
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // BGG Search Dialog
    if (state.showBggSearchDialog) {
        BggSearchDialog(
            searchResults = state.bggSearchResults,
            isSearching = state.isSearchingBgg,
            initialQuery = state.title,
            onSearch = viewModel::searchBgg,
            onSelect = viewModel::selectBggGame,
            onDismiss = viewModel::hideBggSearch
        )
    }

    // Log Play Dialog
    if (state.showLogPlayDialog) {
        LogPlayDialog(
            gameTitle = state.title,
            onDismiss = viewModel::hideLogPlayDialog,
            onConfirm = { input ->
                viewModel.logPlay(
                    playerCount = input.playerCount,
                    players = input.players,
                    winner = input.winner,
                    notes = input.notes,
                    durationMinutes = input.durationMinutes
                )
            }
        )
    }

    // Lend Game Dialog
    if (state.showLendDialog) {
        LendGameDialog(
            gameTitle = state.title,
            onConfirm = viewModel::lendGame,
            onDismiss = viewModel::hideLendDialog
        )
    }

    // Return Borrowed Game Dialog
    if (state.showReturnBorrowedDialog) {
        state.borrowedFromPersonName?.let { borrowedFrom ->
            ReturnBorrowedGameDialog(
                gameTitle = state.title,
                borrowedFrom = borrowedFrom,
                onKeepAsSeenElsewhere = viewModel::returnBorrowedGameKeepSeenElsewhere,
                onMoveToWishlist = viewModel::returnBorrowedGameMoveToWishlist,
                onMoveToInventory = viewModel::returnBorrowedGameMoveToInventory,
                onDelete = viewModel::returnBorrowedGameAndDelete,
                onDismiss = viewModel::hideReturnBorrowedDialog
            )
        }
    }

    // Borrow Game Dialog
    if (state.showBorrowDialog) {
        BorrowGameDialog(
            gameTitle = state.title,
            onConfirm = viewModel::borrowGame,
            onDismiss = viewModel::hideBorrowDialog
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            state.isNewGame -> "Add Game"
                            state.isEditing -> "Edit Game"
                            else -> state.title.ifEmpty { "Game Details" }
                        }
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.isEditing && !state.isNewGame) {
                                // Cancel edit mode - revert to view mode
                                viewModel.exitEditMode()
                            } else {
                                // Navigate back
                                onNavigateBack()
                            }
                        }
                    ) {
                        Icon(
                            if (state.isEditing && !state.isNewGame) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (state.isEditing && !state.isNewGame) "Cancel" else "Back"
                        )
                    }
                },
                actions = {
                    if (state.isEditing) {
                        // Edit mode: show save button
                        IconButton(
                            onClick = viewModel::save,
                            enabled = state.isValid
                        ) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "Save",
                                tint = if (state.isValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            )
                        }
                    } else {
                        // View mode: show share, edit, and delete buttons
                        if (!state.isNewGame) {
                            // Share button
                            IconButton(
                                onClick = viewModel::shareGame,
                                enabled = !state.isGeneratingShareImage
                            ) {
                                if (state.isGeneratingShareImage) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Default.Share, contentDescription = "Share")
                                }
                            }
                        }
                        IconButton(onClick = viewModel::enterEditMode) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit")
                        }
                        // Delete option in view mode
                        if (!state.isNewGame) {
                            IconButton(onClick = { showDeleteDialog = true }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (state.isEditing) {
            // Edit Mode Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::onTitleChange,
                    label = { Text("Game Title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    isError = state.titleError != null,
                    supportingText = state.titleError?.let { error ->
                        { Text(error, color = MaterialTheme.colorScheme.error) }
                    }
                )

                // Expansion badge
                if (state.isExpansion) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.secondaryContainer,
                                    RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Expansion",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        val parentGame = state.parentGame
                        val parentGameName = state.parentGameName
                        when {
                            parentGame != null -> {
                                Text(
                                    text = "for ${parentGame.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            parentGameName != null -> {
                                Text(
                                    text = "for $parentGameName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "(not in collection)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }

                // BGG Lookup Button
                OutlinedButton(
                    onClick = { viewModel.showBggSearch() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Search",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Search BoardGameGeek")
                }

                // Player count section
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Group,
                                contentDescription = "Player count",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Player Count",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = state.minPlayers?.toString() ?: "",
                                onValueChange = { value ->
                                    viewModel.onMinPlayersChange(value.toIntOrNull())
                                },
                                label = { Text("Min") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next
                                ),
                                isError = state.playerCountError != null
                            )
                            OutlinedTextField(
                                value = state.maxPlayers?.toString() ?: "",
                                onValueChange = { value ->
                                    viewModel.onMaxPlayersChange(value.toIntOrNull())
                                },
                                label = { Text("Max") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next
                                ),
                                isError = state.playerCountError != null
                            )
                        }
                        state.playerCountError?.let { error ->
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                            )
                        }
                        state.playerCountDisplay?.let { display ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = display,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        state.bestPlayerCount?.let { best ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Best at $best players",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Playing time section
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = "Playing time",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Playing Time",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = state.playingTime?.toString() ?: "",
                            onValueChange = { value ->
                                viewModel.onPlayingTimeChange(value.toIntOrNull())
                            },
                            label = { Text("Minutes") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            isError = state.playingTimeError != null,
                            supportingText = state.playingTimeError?.let { error ->
                                { Text(error, color = MaterialTheme.colorScheme.error) }
                            }
                        )
                        state.playingTimeDisplay?.let { display ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = display,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Photo section
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Box Photo",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        if (state.nicePhotoUri != null) {
                            // Show existing photo
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(8.dp))
                            ) {
                                AsyncImage(
                                    model = state.nicePhotoUri,
                                    contentDescription = "Game photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                // Remove button
                                IconButton(
                                    onClick = { viewModel.removePhoto() },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(32.dp)
                                        .background(
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                            shape = CircleShape
                                        )
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove photo",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            // Replace photo buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        val photoFile = viewModel.createPhotoFile()
                                        tempPhotoUri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            photoFile
                                        )
                                        cameraLauncher.launch(tempPhotoUri!!)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.CameraAlt,
                                        contentDescription = "Camera",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Replace")
                                }
                                FilledTonalButton(
                                    onClick = { galleryLauncher.launch("image/*") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.PhotoLibrary,
                                        contentDescription = "Gallery",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Gallery")
                                }
                            }
                        } else if (state.localBggImagePath != null || state.bggImageUrl != null) {
                            // Show BGG image (prefer local, fallback to URL)
                            val bggImageSource = state.localBggImagePath ?: state.bggImageUrl
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(8.dp))
                            ) {
                                AsyncImage(
                                    model = bggImageSource,
                                    contentDescription = "Game box art from BGG",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Image from BoardGameGeek",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            // Option to replace with own photo
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        val photoFile = viewModel.createPhotoFile()
                                        tempPhotoUri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            photoFile
                                        )
                                        cameraLauncher.launch(tempPhotoUri!!)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.CameraAlt,
                                        contentDescription = "Camera",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Take Own")
                                }
                                FilledTonalButton(
                                    onClick = { galleryLauncher.launch("image/*") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.PhotoLibrary,
                                        contentDescription = "Gallery",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Gallery")
                                }
                            }
                        } else if (state.bggId != null) {
                            // Game is linked to BGG but no image - show fetch button
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                if (state.isFetchingImage) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Fetching image...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        OutlinedButton(
                                            onClick = { viewModel.fetchBggImage() }
                                        ) {
                                            Icon(
                                                Icons.Default.PhotoLibrary,
                                                contentDescription = "Fetch image",
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Fetch Image")
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Get box art from BoardGameGeek",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            // Or take own photo
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        val photoFile = viewModel.createPhotoFile()
                                        tempPhotoUri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            photoFile
                                        )
                                        cameraLauncher.launch(tempPhotoUri!!)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.CameraAlt,
                                        contentDescription = "Camera",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Camera")
                                }
                                FilledTonalButton(
                                    onClick = { galleryLauncher.launch("image/*") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.PhotoLibrary,
                                        contentDescription = "Gallery",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Gallery")
                                }
                            }
                        } else {
                            // No photo, no BGG link - show add buttons
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.AddAPhoto,
                                        contentDescription = "Add photo",
                                        modifier = Modifier.size(48.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Add a photo of the game box",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        val photoFile = viewModel.createPhotoFile()
                                        tempPhotoUri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            photoFile
                                        )
                                        cameraLauncher.launch(tempPhotoUri!!)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.CameraAlt,
                                        contentDescription = "Camera",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Camera")
                                }
                                FilledTonalButton(
                                    onClick = { galleryLauncher.launch("image/*") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.PhotoLibrary,
                                        contentDescription = "Gallery",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Gallery")
                                }
                            }
                        }
                    }
                }

                // Tags section
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Label,
                                    contentDescription = "Tags",
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Tags",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            TextButton(onClick = viewModel::showTagPicker) {
                                Text(if (state.selectedTagIds.isEmpty()) "Add Tags" else "Edit")
                            }
                        }

                        if (state.selectedTagIds.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.availableTags
                                    .filter { it.id in state.selectedTagIds }
                                    .forEach { tag ->
                                        TagChip(tag = tag)
                                    }
                            }
                        } else {
                            Text(
                                text = "No tags added",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Tag Picker Dialog
                if (state.showTagPicker) {
                    AlertDialog(
                        onDismissRequest = viewModel::hideTagPicker,
                        title = { Text("Select Tags") },
                        text = {
                            if (state.availableTags.isEmpty()) {
                                Text("No tags available. Create tags in Settings.")
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    state.availableTags.forEach { tag ->
                                        SelectableTagChip(
                                            tag = tag,
                                            isSelected = tag.id in state.selectedTagIds,
                                            onToggle = { viewModel.toggleTag(tag.id) }
                                        )
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = viewModel::hideTagPicker) {
                                Text("Done")
                            }
                        }
                    )
                }

                // Rating section
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "My Rating",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            (1..10).forEach { rating ->
                                val isSelected = state.myRating == rating
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected)
                                                MaterialTheme.colorScheme.primary
                                            else
                                                MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .clickable { viewModel.onRatingChange(rating) }
                                ) {
                                    Text(
                                        text = rating.toString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSelected)
                                            MaterialTheme.colorScheme.onPrimary
                                        else
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (state.myRating != null) {
                            TextButton(
                                onClick = { viewModel.onRatingChange(null) }
                            ) {
                                Text("Clear rating")
                            }
                        }
                    }
                }

                // Played toggle and Log Play
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Played",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Switch(
                                checked = state.played,
                                onCheckedChange = viewModel::onPlayedChange
                            )
                        }
                        if (state.played || state.lastPlayedAt != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Last played: ${state.lastPlayedDisplay}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Log Play button (only for existing games)
                        if (!state.isNewGame) {
                            Spacer(modifier = Modifier.height(12.dp))
                            FilledTonalButton(
                                onClick = viewModel::showLogPlayDialog,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = "Log play",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Log Play")
                            }
                        }
                    }
                }

                // Play History Section (only for existing games)
                if (!state.isNewGame) {
                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PlayHistorySection(
                            playSessions = state.playSessions,
                            totalPlays = state.totalPlayCount,
                            onDeleteSession = viewModel::deletePlaySession,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                // BGG info (read-only) - Enhanced with all data
                if (state.bggId != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "BoardGameGeek Info",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                state.yearPublished?.let { year ->
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "($year)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Stats row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // BGG Rating
                                state.bggRating?.let { rating ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Star,
                                            contentDescription = "BGG rating",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "%.1f".format(rating),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }

                                // Playing time
                                state.playingTimeDisplay?.let { time ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Schedule,
                                            contentDescription = "Play time",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = time,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }

                                // Complexity
                                state.complexityLabel?.let { complexity ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Scale,
                                            contentDescription = "Complexity",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.tertiary
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = complexity,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }

                            // Weight value
                            state.weight?.let { w ->
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Complexity: %.2f / 5".format(w),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "BGG ID: ${state.bggId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Categories & Mechanics section
                if (state.categories.isNotEmpty() || state.mechanics.isNotEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            if (state.categories.isNotEmpty()) {
                                Text(
                                    text = "Categories",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    state.categories.forEach { category ->
                                        androidx.compose.material3.AssistChip(
                                            onClick = { },
                                            label = { Text(category) }
                                        )
                                    }
                                }
                            }

                            if (state.categories.isNotEmpty() && state.mechanics.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(16.dp))
                            }

                            if (state.mechanics.isNotEmpty()) {
                                Text(
                                    text = "Mechanics",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    state.mechanics.forEach { mechanic ->
                                        androidx.compose.material3.AssistChip(
                                            onClick = { },
                                            label = { Text(mechanic) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // About This Game - Description section
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "About This Game",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        when {
                            state.isGeneratingDescription -> {
                                // Loading state
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Generating description...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            !state.description.isNullOrBlank() -> {
                                // Show existing description
                                Text(
                                    text = state.description!!
                                        .replace("&#10;", "\n")
                                        .replace("&quot;", "\"")
                                        .replace("&amp;", "&")
                                        .replace("&lt;", "<")
                                        .replace("&gt;", ">"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                // Option to regenerate
                                if (state.hasAiProvider && state.title.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextButton(
                                        onClick = viewModel::generateDescription
                                    ) {
                                        Icon(
                                            Icons.Default.AutoAwesome,
                                            contentDescription = "Regenerate",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Regenerate")
                                    }
                                }
                            }
                            state.hasAiProvider && state.title.isNotBlank() -> {
                                // No description - show generate button
                                Text(
                                    text = "No description yet",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                FilledTonalButton(
                                    onClick = viewModel::generateDescription,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        Icons.Default.AutoAwesome,
                                        contentDescription = "Generate",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generate Description")
                                }
                            }
                            else -> {
                                // No AI provider or no title
                                Text(
                                    text = if (state.title.isBlank()) {
                                        "Add a game title to generate a description"
                                    } else {
                                        "Add an AI API key in Settings to generate descriptions"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Similar Games - Recommendations section
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "If You Like This Game",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        when {
                            state.isGeneratingRecommendations -> {
                                // Loading state
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Finding similar games...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            state.recommendations.isNotEmpty() -> {
                                // Show recommendations
                                Text(
                                    text = "You might also like:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    state.recommendations.forEach { game ->
                                        Text(
                                            text = "• $game",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                // Option to regenerate
                                if (state.hasAiProvider && state.title.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextButton(
                                        onClick = viewModel::generateRecommendations
                                    ) {
                                        Icon(
                                            Icons.Default.AutoAwesome,
                                            contentDescription = "Find more",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Find More")
                                    }
                                }
                            }
                            state.hasAiProvider && state.title.isNotBlank() -> {
                                // No recommendations - show generate button
                                Text(
                                    text = "Discover similar board games",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                FilledTonalButton(
                                    onClick = viewModel::generateRecommendations,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        Icons.Default.AutoAwesome,
                                        contentDescription = "Find similar",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Find Similar Games")
                                }
                            }
                            else -> {
                                // No AI provider or no title
                                Text(
                                    text = if (state.title.isBlank()) {
                                        "Add a game title to find similar games"
                                    } else {
                                        "Add an AI API key in Settings to get recommendations"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Expansions section (for base games with BGG data)
                if (!state.isExpansion && (state.bggExpansions.isNotEmpty() || state.isLoadingBggExpansions)) {
                    var isExpansionsExpanded by remember { mutableStateOf(false) }
                    val ownedCount = state.bggExpansions.count { it.isOwned }
                    val totalCount = state.bggExpansions.size

                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isExpansionsExpanded = !isExpansionsExpanded },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "Expansions",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    if (!state.isLoadingBggExpansions && totalCount > 0) {
                                        Text(
                                            text = "$ownedCount of $totalCount owned",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (state.isLoadingBggExpansions) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isExpansionsExpanded)
                                            Icons.Default.KeyboardArrowUp
                                        else
                                            Icons.Default.KeyboardArrowDown,
                                        contentDescription = if (isExpansionsExpanded) "Collapse" else "Expand",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (isExpansionsExpanded && state.bggExpansions.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    state.bggExpansions.forEach { expansion ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .let { mod ->
                                                    if (expansion.isOwned && expansion.ownedGameId != null) {
                                                        mod.clickable { onNavigateToGame(expansion.ownedGameId!!) }
                                                    } else {
                                                        mod
                                                    }
                                                },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .background(
                                                        if (expansion.isOwned)
                                                            MaterialTheme.colorScheme.primary
                                                        else
                                                            MaterialTheme.colorScheme.outlineVariant,
                                                        CircleShape
                                                    )
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = expansion.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (expansion.isOwned)
                                                        MaterialTheme.colorScheme.onSurface
                                                    else
                                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                expansion.yearPublished?.let { year ->
                                                    Text(
                                                        text = year.toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.outline
                                                    )
                                                }
                                            }
                                            when {
                                                expansion.isOwned && expansion.ownedGameId != null -> {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = "Go to expansion",
                                                        modifier = Modifier.size(18.dp),
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                !expansion.isOwned -> {
                                                    TextButton(
                                                        onClick = { viewModel.addExpansionToCollection(expansion) },
                                                        enabled = !state.isAddingExpansion
                                                    ) {
                                                        if (state.isAddingExpansion) {
                                                            CircularProgressIndicator(
                                                                modifier = Modifier.size(14.dp),
                                                                strokeWidth = 2.dp
                                                            )
                                                        } else {
                                                            Icon(
                                                                Icons.Default.Add,
                                                                contentDescription = "Add expansion",
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("Add", style = MaterialTheme.typography.labelSmall)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Notes
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = viewModel::onNotesChange,
                    label = { Text("Notes") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    maxLines = 5
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Expansion & Base Game Card
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        // Header
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Extension,
                                contentDescription = "Expansion",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Expansion & Base Game",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Expansion toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "This is an expansion",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = "Mark this game as an expansion/add-on",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.isExpansion,
                                onCheckedChange = viewModel::onIsExpansionChange
                            )
                        }

                        // If expansion: show parent game info
                        if (state.isExpansion) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(12.dp))

                            when {
                                state.parentGame != null -> {
                                    ParentGameRow(
                                        game = state.parentGame!!,
                                        onClick = { onNavigateToGame(state.parentGame!!.id) }
                                    )
                                }
                                state.parentGameName != null -> {
                                    ParentGameNotOwnedRow(name = state.parentGameName!!)
                                }
                                else -> {
                                    Text(
                                        text = "No base game linked",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            TextButton(
                                onClick = viewModel::showParentPicker,
                                modifier = Modifier.align(Alignment.Start)
                            ) {
                                Icon(
                                    if (state.parentGame != null || state.parentGameName != null)
                                        Icons.Default.Search
                                    else
                                        Icons.Default.Add,
                                    contentDescription = if (state.parentGame != null || state.parentGameName != null) "Change" else "Link",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (state.parentGame != null || state.parentGameName != null)
                                        "Change Base Game"
                                    else
                                        "Link to Base Game"
                                )
                            }
                        }

                        // If base game: show owned expansions
                        if (!state.isExpansion && state.expansions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Owned Expansions (${state.expansions.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            state.expansions.forEach { expansion ->
                                OwnedExpansionRow(
                                    expansion = expansion,
                                    onClick = { onNavigateToGame(expansion.id) }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = viewModel::save,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.isNewGame) "Add Game" else "Save Changes")
                }

                if (!state.isNewGame) {
                    Button(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    ) {
                        Text("Delete Game")
                    }
                }
            }
        } else {
            // View Mode Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
            ) {
                // Hero Image
                val imageSource = state.nicePhotoUri ?: state.localBggImagePath ?: state.bggImageUrl
                if (imageSource != null) {
                    AsyncImage(
                        model = imageSource,
                        contentDescription = "Game box art",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                        contentScale = ContentScale.Crop
                    )
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Title
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.headlineMedium
                    )

                    // Expansion badge
                    if (state.isExpansion) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .background(
                                        MaterialTheme.colorScheme.secondaryContainer,
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Expansion",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            val parentGame = state.parentGame
                            val parentGameName = state.parentGameName
                            if (parentGame != null || parentGameName != null) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "for ${parentGame?.title ?: parentGameName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (parentGame != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Player count, Playing time & Age row
                    if (state.playerCountDisplay != null || state.playingTimeDisplay != null || state.minAgeDisplay != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            state.playerCountDisplay?.let { display ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Group,
                                        contentDescription = "Players",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = display,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    state.bestPlayerCount?.let { best ->
                                        Text(
                                            text = " (best: $best)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            state.playingTimeDisplay?.let { display ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Schedule,
                                        contentDescription = "Play time",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = display,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                            state.minAgeDisplay?.let { display ->
                                Text(
                                    text = display,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    // Tags
                    if (state.selectedTagIds.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.availableTags
                                .filter { it.id in state.selectedTagIds }
                                .forEach { tag ->
                                    TagChip(tag = tag)
                                }
                        }
                    }

                    // My Rating (interactive in view mode)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "My Rating",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                (1..10).forEach { rating ->
                                    val isSelected = state.myRating == rating
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected)
                                                    MaterialTheme.colorScheme.primary
                                                else
                                                    MaterialTheme.colorScheme.surfaceVariant
                                            )
                                            .clickable {
                                                viewModel.onRatingChange(rating)
                                                viewModel.saveRatingOnly()
                                            }
                                    ) {
                                        Text(
                                            text = rating.toString(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isSelected)
                                                MaterialTheme.colorScheme.onPrimary
                                            else
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (state.myRating != null) {
                                TextButton(
                                    onClick = {
                                        viewModel.onRatingChange(null)
                                        viewModel.saveRatingOnly()
                                    }
                                ) {
                                    Text("Clear rating")
                                }
                            }
                        }
                    }

                    // Played status
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (state.played) "Played" else "Not played yet",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    if (state.played || state.lastPlayedAt != null) {
                                        Text(
                                            text = "Last: ${state.lastPlayedDisplay}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                // Log Play button in view mode
                                FilledTonalButton(onClick = viewModel::showLogPlayDialog) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = "Log play",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Log Play")
                                }
                            }
                        }
                    }

                    // Play History
                    if (state.playSessions.isNotEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            PlayHistorySection(
                                playSessions = state.playSessions,
                                totalPlays = state.totalPlayCount,
                                onDeleteSession = viewModel::deletePlaySession,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    // BGG Info
                    if (state.bggId != null) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "BoardGameGeek",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    state.yearPublished?.let { year ->
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "($year)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    state.bggRating?.let { rating ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.Star,
                                                contentDescription = "Rating",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(text = "%.1f".format(rating))
                                        }
                                    }
                                    state.complexityLabel?.let { complexity ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.Scale,
                                                contentDescription = "Complexity",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.tertiary
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(text = complexity)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Categories & Mechanics
                    if (state.categories.isNotEmpty() || state.mechanics.isNotEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                if (state.categories.isNotEmpty()) {
                                    Text(
                                        text = "Categories",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        state.categories.forEach { category ->
                                            androidx.compose.material3.AssistChip(
                                                onClick = { },
                                                label = { Text(category) }
                                            )
                                        }
                                    }
                                }
                                if (state.categories.isNotEmpty() && state.mechanics.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                                if (state.mechanics.isNotEmpty()) {
                                    Text(
                                        text = "Mechanics",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        state.mechanics.forEach { mechanic ->
                                            androidx.compose.material3.AssistChip(
                                                onClick = { },
                                                label = { Text(mechanic) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Description
                    if (!state.description.isNullOrBlank()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "About This Game",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = state.description!!
                                        .replace("&#10;", "\n")
                                        .replace("&quot;", "\"")
                                        .replace("&amp;", "&")
                                        .replace("&lt;", "<")
                                        .replace("&gt;", ">"),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    // Recommendations
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "If You Like This Game",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            when {
                                state.isGeneratingRecommendations -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "Finding similar games...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                state.recommendations.isNotEmpty() -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        state.recommendations.forEach { game ->
                                            Text(
                                                text = "• $game",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                    if (state.hasAiProvider) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        TextButton(onClick = viewModel::generateRecommendations) {
                                            Icon(
                                                Icons.Default.AutoAwesome,
                                                contentDescription = "Find more",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Find More")
                                        }
                                    }
                                }
                                state.hasAiProvider && state.title.isNotBlank() -> {
                                    FilledTonalButton(
                                        onClick = viewModel::generateRecommendations,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            Icons.Default.AutoAwesome,
                                            contentDescription = "Find similar",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Find Similar Games")
                                    }
                                }
                                else -> {
                                    Text(
                                        text = "Add an AI API key in Settings to get recommendations",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Expansions (for base games)
                    if (!state.isExpansion && state.expansions.isNotEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Owned Expansions (${state.expansions.size})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                state.expansions.forEach { expansion ->
                                    OwnedExpansionRow(
                                        expansion = expansion,
                                        onClick = { onNavigateToGame(expansion.id) }
                                    )
                                }
                            }
                        }
                    }

                    // Notes
                    if (state.notes.isNotBlank()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Notes",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = state.notes,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    // Loan Tracking Card (only for inventory games in view mode)
                    if (!state.isNewGame && !state.isWishlistMode && !state.isSeenElsewhereMode) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        if (state.isLentOut) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.PersonOff,
                                                    contentDescription = "Lent out",
                                                    modifier = Modifier.size(20.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = "Lent to ${state.lentToPersonName}",
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                            }
                                            state.lentAt?.let { lentAt ->
                                                Text(
                                                    text = "Since ${java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy").format(lentAt.atZone(java.time.ZoneId.systemDefault()))}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "At Home",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = "This game is in your collection",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (state.isLentOut) {
                                        FilledTonalButton(onClick = viewModel::markLentGameReturned) {
                                            Icon(
                                                Icons.Default.SwapHoriz,
                                                contentDescription = "Mark returned",
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Mark Returned")
                                        }
                                    } else {
                                        FilledTonalButton(onClick = viewModel::showLendDialog) {
                                            Icon(
                                                Icons.Default.PersonOff,
                                                contentDescription = "Lend game",
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Lend Game")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Borrow Tracking Card (only for seen elsewhere games in view mode)
                    if (!state.isNewGame && state.isSeenElsewhereMode) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        if (state.isBorrowed) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                BorrowedBadge(personName = state.borrowedFromPersonName ?: "")
                                            }
                                            state.borrowedAt?.let { borrowedAt ->
                                                Text(
                                                    text = "Since ${java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy").format(borrowedAt.atZone(java.time.ZoneId.systemDefault()))}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "Seen Elsewhere",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = "Mark as borrowed to track who has it",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (state.isBorrowed) {
                                        FilledTonalButton(onClick = viewModel::showReturnBorrowedDialog) {
                                            Icon(
                                                Icons.Default.SwapHoriz,
                                                contentDescription = "Return borrowed game",
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Return")
                                        }
                                    } else {
                                        FilledTonalButton(onClick = viewModel::showBorrowDialog) {
                                            Icon(
                                                Icons.Default.SwapHoriz,
                                                contentDescription = "Mark as borrowed",
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Mark as Borrowed")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    // Parent Picker Dialog
    if (state.showParentPickerDialog) {
        ParentGamePickerDialog(
            currentParentId = state.parentGameId,
            games = state.parentPickerResults,
            isSearching = state.isSearchingParent,
            onSearch = viewModel::searchBaseGames,
            onSelect = viewModel::selectParentGame,
            onClear = viewModel::clearParentGame,
            onDismiss = viewModel::hideParentPicker
        )
    }
}

@Composable
private fun ParentGamePickerDialog(
    currentParentId: String?,
    games: List<Game>,
    isSearching: Boolean,
    onSearch: (String) -> Unit,
    onSelect: (Game) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Base Game") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onSearch(it)
                    },
                    label = { Text("Search your collection") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") }
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (isSearching) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                } else if (games.isEmpty()) {
                    Text(
                        text = if (searchQuery.isBlank()) "No base games in collection" else "No matching games found",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(300.dp)) {
                        items(games) { game ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(game) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val imageModel = game.localBggImagePath ?: game.bggImageUrl ?: game.nicePhotoUri
                                    if (imageModel != null) {
                                        AsyncImage(
                                            model = imageModel,
                                            contentDescription = "Game image",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.Extension,
                                            contentDescription = "No image",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = game.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    game.yearPublished?.let {
                                        Text(
                                            text = "($it)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (game.id == currentParentId) {
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = "Currently selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (currentParentId != null) {
                TextButton(onClick = onClear) {
                    Text("Remove Link", color = MaterialTheme.colorScheme.error)
                }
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
private fun ParentGameRow(
    game: Game,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            val imageModel = game.localBggImagePath ?: game.bggImageUrl ?: game.nicePhotoUri
            if (imageModel != null) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = "Box art for ${game.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.Default.Extension,
                    contentDescription = "No image",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Base Game",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = game.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = "Go to base game",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ParentGameNotOwnedRow(
    name: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Extension,
                contentDescription = "Base game not owned",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Base Game",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Not in collection",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun OwnedExpansionRow(
    expansion: Game,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            val imageModel = expansion.localBggImagePath ?: expansion.bggImageUrl ?: expansion.nicePhotoUri
            if (imageModel != null) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = "Box art for ${expansion.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.Default.Extension,
                    contentDescription = "No image",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = expansion.title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = "Go to expansion",
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
