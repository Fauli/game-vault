package ch.sbebe.boardgames.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import ch.sbebe.boardgames.domain.model.Game

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataQualityScreen(
    onNavigateBack: () -> Unit,
    onGameClick: (String) -> Unit,
    viewModel: DataQualityViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    LaunchedEffect(state.successMessage) {
        state.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSuccessMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (state.selectedCategory != null) {
                            getCategoryTitle(state.selectedCategory!!)
                        } else {
                            "Data Quality"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.selectedCategory != null) {
                                viewModel.clearSelection()
                            } else {
                                onNavigateBack()
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (state.selectedCategory != null) {
                // Show list of games for selected category
                GameListContent(
                    games = state.selectedGames,
                    category = state.selectedCategory!!,
                    onGameClick = onGameClick,
                    onGenerateDescriptions = { viewModel.generateAllDescriptions() },
                    onFetchImages = { viewModel.fetchMissingImages() },
                    isGenerating = state.isGeneratingDescriptions,
                    generationProgress = state.generationProgress,
                    generationTotal = state.generationTotal,
                    isFetchingImages = state.isFetchingImages,
                    imageProgress = state.imageProgress,
                    imageTotal = state.imageTotal
                )
            } else {
                // Show overview
                DataQualityOverview(
                    state = state,
                    onCategoryClick = { viewModel.selectCategory(it) },
                    onRedownloadImages = { viewModel.redownloadAllBggImages() }
                )
            }
        }
    }
}

@Composable
private fun DataQualityOverview(
    state: DataQualityState,
    onCategoryClick: (DataQualityCategory) -> Unit,
    onRedownloadImages: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            // Health score card
            val totalIssues = state.missingDescriptionCount + state.missingImageCount + state.missingRatingCount
            val healthScore = if (state.totalGames > 0) {
                ((state.totalGames * 3 - totalIssues).toFloat() / (state.totalGames * 3) * 100).toInt()
            } else 100

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        healthScore >= 80 -> MaterialTheme.colorScheme.primaryContainer
                        healthScore >= 50 -> MaterialTheme.colorScheme.tertiaryContainer
                        else -> MaterialTheme.colorScheme.errorContainer
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        if (healthScore >= 80) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = if (healthScore >= 80) "Good health" else "Needs attention",
                        modifier = Modifier.size(48.dp),
                        tint = when {
                            healthScore >= 80 -> MaterialTheme.colorScheme.primary
                            healthScore >= 50 -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.error
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "$healthScore%",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Data Health Score",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${state.totalGames} games in collection",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Data Issues",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            DataQualityCard(
                icon = Icons.Default.Description,
                title = "Missing Descriptions",
                count = state.missingDescriptionCount,
                total = state.totalGames,
                description = "Games without AI-generated descriptions",
                onClick = { onCategoryClick(DataQualityCategory.MISSING_DESCRIPTION) }
            )
        }

        item {
            DataQualityCard(
                icon = Icons.Default.Image,
                title = "Missing Images",
                count = state.missingImageCount,
                total = state.totalGames,
                description = "Games without box art or photos",
                onClick = { onCategoryClick(DataQualityCategory.MISSING_IMAGE) }
            )
        }

        item {
            DataQualityCard(
                icon = Icons.Default.Link,
                title = "No BGG Integration",
                count = state.missingBggCount,
                total = state.totalGames,
                description = "Manually added games not linked to BGG",
                onClick = { onCategoryClick(DataQualityCategory.MISSING_BGG) }
            )
        }

        item {
            DataQualityCard(
                icon = Icons.Default.Star,
                title = "Missing Ratings",
                count = state.missingRatingCount,
                total = state.totalGames,
                description = "Games you haven't rated yet",
                onClick = { onCategoryClick(DataQualityCategory.MISSING_RATING) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Repair Tools",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Download,
                                contentDescription = "Re-download images",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Re-download BGG Images",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Download missing images after restore",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (state.isRedownloadingImages) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Downloading images...",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (state.redownloadTotal > 0) {
                                    Text(
                                        text = "${state.redownloadProgress} of ${state.redownloadTotal}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = {
                                if (state.redownloadTotal > 0)
                                    state.redownloadProgress.toFloat() / state.redownloadTotal
                                else 0f
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Button(
                            onClick = onRedownloadImages,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Re-download All BGG Images")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DataQualityCard(
    icon: ImageVector,
    title: String,
    count: Int,
    total: Int,
    description: String,
    onClick: () -> Unit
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
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (count == 0) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = title,
                    tint = if (count == 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (count == 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error
                )
                if (total > 0) {
                    Text(
                        text = "of $total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun GameListContent(
    games: List<Game>,
    category: DataQualityCategory,
    onGameClick: (String) -> Unit,
    onGenerateDescriptions: () -> Unit,
    onFetchImages: () -> Unit,
    isGenerating: Boolean,
    generationProgress: Int,
    generationTotal: Int,
    isFetchingImages: Boolean,
    imageProgress: Int,
    imageTotal: Int
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Action bar
        AnimatedVisibility(
            visible = games.isNotEmpty() && (category == DataQualityCategory.MISSING_DESCRIPTION || category == DataQualityCategory.MISSING_IMAGE)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    when (category) {
                        DataQualityCategory.MISSING_DESCRIPTION -> {
                            if (isGenerating) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Generating descriptions...",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = if (generationTotal > 0) "$generationProgress of $generationTotal" else "Starting...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Continues in background",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { if (generationTotal > 0) generationProgress.toFloat() / generationTotal else 0f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Button(
                                    onClick = onGenerateDescriptions,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        Icons.Default.AutoFixHigh,
                                        contentDescription = "Generate descriptions",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generate All Descriptions")
                                }
                            }
                        }
                        DataQualityCategory.MISSING_IMAGE -> {
                            val gamesWithBgg = games.count { it.bggId != null }
                            if (isFetchingImages) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Downloading images...",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = "$imageProgress of $imageTotal",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { if (imageTotal > 0) imageProgress.toFloat() / imageTotal else 0f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else if (gamesWithBgg > 0) {
                                Button(
                                    onClick = onFetchImages,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        Icons.Default.Download,
                                        contentDescription = "Download images",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Fetch Images from BGG ($gamesWithBgg)")
                                }
                            } else {
                                Text(
                                    text = "No games with BGG integration to fetch images for",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        else -> {}
                    }
                }
            }
        }

        if (games.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "No issues found",
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "All good!",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "No issues in this category",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(games, key = { it.id }) { game ->
                    GameIssueCard(
                        game = game,
                        category = category,
                        onClick = { onGameClick(game.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GameIssueCard(
    game: Game,
    category: DataQualityCategory,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when (category) {
                        DataQualityCategory.MISSING_DESCRIPTION -> "No description"
                        DataQualityCategory.MISSING_IMAGE -> if (game.bggId != null) "Has BGG link - can fetch" else "No image source"
                        DataQualityCategory.MISSING_BGG -> "Not linked to BoardGameGeek"
                        DataQualityCategory.MISSING_RATING -> "Not rated"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun getCategoryTitle(category: DataQualityCategory): String {
    return when (category) {
        DataQualityCategory.MISSING_DESCRIPTION -> "Missing Descriptions"
        DataQualityCategory.MISSING_IMAGE -> "Missing Images"
        DataQualityCategory.MISSING_BGG -> "No BGG Integration"
        DataQualityCategory.MISSING_RATING -> "Missing Ratings"
    }
}
