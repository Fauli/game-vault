package ch.sbebe.boardgames.ui.scan

import ch.sbebe.boardgames.ui.components.ShelfLocationField
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import ch.sbebe.boardgames.ui.components.SectionHeader
import ch.sbebe.boardgames.ui.theme.Mint400
import ch.sbebe.boardgames.ui.theme.Orange400
import coil3.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanResultsScreen(
    targetList: String = "inventory",
    onNavigateBack: () -> Unit,
    onComplete: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onRetakePhoto: () -> Unit,
    viewModel: ScanResultsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.isComplete) {
        if (state.isComplete) {
            onComplete()
        }
    }

    LaunchedEffect(state.error) {
        state.error?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Scan Results") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Captured image
                item {
                    state.imageUri?.let { uri ->
                        AsyncImage(
                            model = uri,
                            contentDescription = "Captured image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                // API Key warning - only show if BOTH keys are missing
                if (state.needsClaudeApiKey && state.needsOpenAiApiKey) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = "Warning",
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "API Key Required",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Configure at least one API key (Claude or OpenAI) to enable AI-powered game detection.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = onNavigateToSettings
                                ) {
                                    Icon(
                                        Icons.Default.Settings,
                                        contentDescription = "Settings",
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                    Text("Go to Settings")
                                }
                            }
                        }
                    }
                }

                // Error with retry option
                if (state.hasAnalysisFailed) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = "Error",
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Analysis Failed",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Something went wrong while analyzing the image. Try a different AI provider.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                // Analyze buttons
                val bothKeysMissing = state.needsClaudeApiKey && state.needsOpenAiApiKey
                item {
                    if (state.detections.isEmpty() && !state.isAnalyzing && !bothKeysMissing) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // AI analyze buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.analyzeWithClaude() },
                                    modifier = Modifier.weight(1f),
                                    enabled = !state.needsClaudeApiKey
                                ) {
                                    Text("Claude")
                                }
                                Button(
                                    onClick = { viewModel.analyzeWithOpenAi() },
                                    modifier = Modifier.weight(1f),
                                    enabled = !state.needsOpenAiApiKey
                                ) {
                                    Text("ChatGPT")
                                }
                            }
                            // Retake button
                            OutlinedButton(
                                onClick = onRetakePhoto,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = "Camera",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Retake Photo")
                            }
                        }
                    }
                }

                // Analyzing indicator
                if (state.isAnalyzing) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Analyzing image...",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Detecting board games",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Fetching BGG indicator
                if (state.isFetchingBgg) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Looking up games on BoardGameGeek...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                // Detection results
                if (state.detections.isNotEmpty()) {
                    val newGames = state.detections.filter { !it.existsInLibrary }
                    val existingGames = state.detections.filter { it.existsInLibrary }

                    if (newGames.isNotEmpty()) {
                        item {
                            SectionHeader(
                                icon = Icons.Default.AutoAwesome,
                                title = "New Games",
                                count = newGames.size,
                                iconTint = Orange400
                            )
                        }

                        if (viewModel.canAssignShelf) {
                            item {
                                ShelfLocationField(
                                    location = state.shelfLocation,
                                    onChange = viewModel::onShelfChange,
                                    loadShelves = viewModel::getShelfLocations,
                                    label = "Shelf for new games (optional)"
                                )
                            }
                        }

                        items(newGames, key = { it.detection.id }) { detectionWithBgg ->
                            DetectionCard(
                                detectionWithBgg = detectionWithBgg,
                                onConfirm = { viewModel.confirmDetection(detectionWithBgg) },
                                onReject = { viewModel.rejectDetection(detectionWithBgg) }
                            )
                        }
                    }

                    if (existingGames.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                            SectionHeader(
                                icon = Icons.AutoMirrored.Filled.LibraryBooks,
                                title = "Already in Library",
                                count = existingGames.size,
                                iconTint = Mint400
                            )
                        }

                        items(existingGames, key = { it.detection.id }) { detectionWithBgg ->
                            DetectionCard(
                                detectionWithBgg = detectionWithBgg,
                                onConfirm = { },
                                onReject = { viewModel.rejectDetection(detectionWithBgg) },
                                isExisting = true
                            )
                        }
                    }

                    // Action buttons
                    if (newGames.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.done() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Skip All")
                                }
                                Button(
                                    onClick = { viewModel.confirmAll() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Add All New")
                                }
                            }
                        }
                    }
                }

                // Completion state - shown after all games have been processed
                if (state.hasAnalyzed && state.detections.isEmpty() && !state.isAnalyzing && !state.isFetchingBgg) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Complete",
                                    modifier = Modifier.size(48.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = if (state.gamesAddedCount > 0) {
                                        "${state.gamesAddedCount} game${if (state.gamesAddedCount > 1) "s" else ""} added!"
                                    } else {
                                        "All done!"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                Button(
                                    onClick = { viewModel.done() },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Back to Inventory")
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onRetakePhoto,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        Icons.Default.CameraAlt,
                                        contentDescription = "Camera",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Scan Another")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetectionCard(
    detectionWithBgg: DetectionWithBgg,
    onConfirm: () -> Unit,
    onReject: () -> Unit,
    isExisting: Boolean = false
) {
    val detection = detectionWithBgg.detection
    val bggMatch = detectionWithBgg.bggMatch

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isExisting) 0.dp else 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isExisting) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                // Show BGG name if matched, otherwise raw title
                Text(
                    text = bggMatch?.searchResult?.name ?: detection.rawTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Show year if available
                bggMatch?.searchResult?.yearPublished?.let { year ->
                    Text(
                        text = "($year)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ConfidenceIndicator(confidence = detection.confidence)

                    // Show BGG match indicator
                    if (bggMatch != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (bggMatch.matchScore >= 0.8) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    }
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "BGG ${(bggMatch.matchScore * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (bggMatch.matchScore >= 0.8) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                }
                            )
                        }
                    }
                }

                if (isExisting) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "In library",
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "In library",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(onClick = onReject) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Reject",
                    tint = MaterialTheme.colorScheme.error
                )
            }

            if (!isExisting) {
                IconButton(onClick = onConfirm) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Confirm",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfidenceIndicator(confidence: Double) {
    val color = when {
        confidence >= 0.8 -> MaterialTheme.colorScheme.primary
        confidence >= 0.6 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        LinearProgressIndicator(
            progress = { confidence.toFloat() },
            modifier = Modifier
                .width(60.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = color,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${(confidence * 100).toInt()}%",
            style = MaterialTheme.typography.bodySmall,
            color = color
        )
    }
}
