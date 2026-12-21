package ch.sbebe.boardgames.ui.stats

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.ui.components.BarChartItem
import ch.sbebe.boardgames.ui.stats.BadgeTier
import ch.sbebe.boardgames.ui.components.CompactStatCard
import ch.sbebe.boardgames.ui.components.PieChartSegment
import ch.sbebe.boardgames.ui.components.PieChartWithLegend
import ch.sbebe.boardgames.ui.components.SimpleHorizontalBarChart
import ch.sbebe.boardgames.ui.components.SimpleLineChart
import ch.sbebe.boardgames.ui.components.SimpleVerticalBarChart
import ch.sbebe.boardgames.ui.components.StatCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPlayHistory: () -> Unit = {},
    viewModel: StatsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Collection Stats") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        StatsContentInternal(
            state = state,
            onNavigateToPlayHistory = onNavigateToPlayHistory,
            modifier = Modifier.padding(paddingValues)
        )
    }
}

/**
 * Content composable for use in bottom navigation (no Scaffold wrapper).
 */
@Composable
fun StatsContent(
    onNavigateToPlayHistory: () -> Unit = {},
    viewModel: StatsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    StatsContentInternal(state = state, onNavigateToPlayHistory = onNavigateToPlayHistory)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatsContentInternal(
    state: StatsState,
    onNavigateToPlayHistory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // State for badge detail dialog
    var selectedBadge by remember { mutableStateOf<AchievementBadge?>(null) }

    // Badge detail dialog
    selectedBadge?.let { badge ->
        BadgeDetailDialog(
            badge = badge,
            onDismiss = { selectedBadge = null }
        )
    }

    if (state.isLoading) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
                // ==================== SECTION 1: Collection Overview ====================
                SectionHeader(title = "Collection Overview", icon = Icons.Default.Extension)

                // Main counts row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        StatCard(
                            title = "Total Games",
                            value = state.totalGames.toString()
                        )
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        StatCard(
                            title = "Wishlist",
                            value = state.wishlistCount.toString()
                        )
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        StatCard(
                            title = "Elsewhere",
                            value = state.seenElsewhereCount.toString()
                        )
                    }
                }

                // Base vs Expansions pie chart
                if (state.baseGameCount > 0 || state.expansionCount > 0) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Base Games vs Expansions",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            PieChartWithLegend(
                                segments = listOf(
                                    PieChartSegment(
                                        value = state.baseGameCount.toFloat(),
                                        color = MaterialTheme.colorScheme.primary,
                                        label = "Base Games"
                                    ),
                                    PieChartSegment(
                                        value = state.expansionCount.toFloat(),
                                        color = MaterialTheme.colorScheme.tertiary,
                                        label = "Expansions"
                                    )
                                )
                            )
                        }
                    }
                }

                // Collection Growth chart
                if (state.collectionGrowthPoints.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Collection Growth (Last 12 Months)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            SimpleLineChart(
                                points = state.collectionGrowthPoints,
                                lineColor = MaterialTheme.colorScheme.primary,
                                height = 100.dp
                            )
                        }
                    }
                }

                // ==================== SECTION 2: Rating Analytics ====================
                SectionHeader(title = "Rating Analytics", icon = Icons.Default.Star)

                // Rating comparison row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        StatCard(
                            title = "Avg BGG Rating",
                            value = state.averageBggRating?.let { "%.1f".format(it) } ?: "N/A"
                        )
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        StatCard(
                            title = "My Avg Rating",
                            value = state.averageMyRating?.let { "%.1f".format(it) } ?: "N/A"
                        )
                    }
                }

                // My Rating Distribution (1-10 scale) - vertical bar chart
                val ratingDist = state.ratingDistribution
                val hasRatings = ratingDist.counts.values.sum() > 0
                if (hasRatings) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "My Rating Distribution",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            // Color gradient from red (1) to green (10)
                            val ratingColors = listOf(
                                MaterialTheme.colorScheme.error,              // 1
                                MaterialTheme.colorScheme.error.copy(alpha = 0.8f),  // 2
                                MaterialTheme.colorScheme.error.copy(alpha = 0.6f),  // 3
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f), // 4
                                MaterialTheme.colorScheme.tertiary,          // 5
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f), // 6
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f), // 7
                                MaterialTheme.colorScheme.secondary,         // 8
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.85f), // 9
                                MaterialTheme.colorScheme.primary            // 10
                            )
                            SimpleVerticalBarChart(
                                items = (1..10).map { rating ->
                                    BarChartItem(
                                        value = (ratingDist.counts[rating] ?: 0).toFloat(),
                                        label = rating.toString(),
                                        color = ratingColors[rating - 1]
                                    )
                                },
                                height = 100.dp
                            )
                        }
                    }
                }

                // Hidden Gems
                if (state.hiddenGems.isNotEmpty()) {
                    GameListCard(
                        title = "Hidden Gems",
                        subtitle = "Games I rate higher than BGG consensus",
                        icon = Icons.Default.Lightbulb,
                        games = state.hiddenGems,
                        showRating = true
                    )
                }

                // Overrated Games
                if (state.overratedGames.isNotEmpty()) {
                    GameListCard(
                        title = "Overrated",
                        subtitle = "Games I rate lower than BGG consensus",
                        icon = Icons.Default.StarOutline,
                        games = state.overratedGames,
                        showRating = true
                    )
                }

                // ==================== SECTION 3: Player Count Analytics ====================
                SectionHeader(title = "Player Count Analytics", icon = Icons.Default.Group)

                // Quick stats row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        CompactStatCard(title = "Solo Games", value = state.soloPlayableCount.toString())
                    }
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        CompactStatCard(title = "Party (6+)", value = state.partyGameCount.toString())
                    }
                }

                // Player count coverage chart
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Player Count Coverage",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        val coverage = state.playerCountCoverage
                        SimpleHorizontalBarChart(
                            items = listOf(
                                BarChartItem(coverage.one.toFloat(), "1 Player", MaterialTheme.colorScheme.primary),
                                BarChartItem(coverage.two.toFloat(), "2 Players", MaterialTheme.colorScheme.secondary),
                                BarChartItem(coverage.three.toFloat(), "3 Players", MaterialTheme.colorScheme.tertiary),
                                BarChartItem(coverage.four.toFloat(), "4 Players", MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                                BarChartItem(coverage.five.toFloat(), "5 Players", MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)),
                                BarChartItem(coverage.sixPlus.toFloat(), "6+ Players", MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f))
                            ),
                            barHeight = 16.dp
                        )
                    }
                }

                // ==================== SECTION 4: Duration Analytics ====================
                SectionHeader(title = "Duration Analytics", icon = Icons.Default.Schedule)

                // Average playtime & total shelf time
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        StatCard(
                            title = "Avg Game Length",
                            value = state.averagePlayingTime?.let { "${it.toInt()} min" } ?: "N/A"
                        )
                    }
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        val hours = state.totalShelfTime / 60
                        StatCard(
                            title = "Total Shelf Time",
                            value = if (hours > 0) "${hours}h" else "${state.totalShelfTime}m"
                        )
                    }
                }

                // Duration breakdown
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Games by Duration",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        val duration = state.durationBreakdown
                        SimpleHorizontalBarChart(
                            items = listOf(
                                BarChartItem(duration.quick.toFloat(), "Quick (<30 min)", MaterialTheme.colorScheme.primary),
                                BarChartItem(duration.medium.toFloat(), "Medium (30-60)", MaterialTheme.colorScheme.secondary),
                                BarChartItem(duration.long.toFloat(), "Long (60-120)", MaterialTheme.colorScheme.tertiary),
                                BarChartItem(duration.epic.toFloat(), "Epic (120+)", MaterialTheme.colorScheme.error)
                            ),
                            barHeight = 20.dp
                        )
                    }
                }

                // ==================== SECTION 5: Play Activity ====================
                SectionHeader(title = "Play Activity", icon = Icons.Default.PlayCircle)

                // Play session stats
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        CompactStatCard(title = "Total Sessions", value = state.totalPlaySessions.toString())
                    }
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        CompactStatCard(title = "This Month", value = state.playsThisMonth.toString())
                    }
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        CompactStatCard(
                            title = "Avg Players",
                            value = state.averagePlayersPerGame?.let { "%.1f".format(it) } ?: "N/A"
                        )
                    }
                }

                // View All Play History button
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(onClick = onNavigateToPlayHistory),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = "View All Play History",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = buildString {
                                        append("${state.totalPlaySessions} sessions")
                                        if (state.playsThisMonth > 0) {
                                            append(" · ${state.playsThisMonth} this month")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Go to play history",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Play trend chart
                if (state.playTrendPoints.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Play Activity (Last 12 Months)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            SimpleLineChart(
                                points = state.playTrendPoints,
                                lineColor = MaterialTheme.colorScheme.secondary,
                                height = 100.dp
                            )
                        }
                    }
                }

                // Most played games
                if (state.mostPlayedGames.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.EmojiEvents,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Most Played Games",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))

                            state.mostPlayedGames.forEachIndexed { index, mostPlayed ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}.",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.width(28.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mostPlayed.game.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${mostPlayed.playCount} plays",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // ==================== SECTION 6: Shelf of Shame ====================
                SectionHeader(title = "Shelf of Shame", icon = Icons.Default.Warning)

                // Played vs Unplayed
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Played vs Unplayed",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "%.0f%% unplayed".format(state.unplayedPercentage),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (state.unplayedPercentage > 50) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))

                        PieChartWithLegend(
                            segments = listOf(
                                PieChartSegment(
                                    value = state.playedGames.toFloat(),
                                    color = MaterialTheme.colorScheme.primary,
                                    label = "Played"
                                ),
                                PieChartSegment(
                                    value = state.unplayedGames.toFloat(),
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                    label = "Unplayed"
                                )
                            )
                        )
                    }
                }

                // Oldest unplayed
                if (state.oldestUnplayedGames.isNotEmpty()) {
                    GameListCard(
                        title = "Oldest Unplayed",
                        subtitle = "Games waiting the longest to hit the table",
                        icon = Icons.Default.Schedule,
                        games = state.oldestUnplayedGames,
                        showDate = true
                    )
                }

                // Dusty games
                if (state.dustyGames.isNotEmpty()) {
                    GameListCard(
                        title = "Dusty Games",
                        subtitle = "Haven't played in 6+ months",
                        icon = Icons.Default.Warning,
                        games = state.dustyGames,
                        showLastPlayed = true
                    )
                }

                // ==================== SECTION 7: Categories & Mechanics ====================
                if (state.topCategories.isNotEmpty() || state.topMechanics.isNotEmpty()) {
                    SectionHeader(title = "Categories & Mechanics", icon = Icons.Default.Category)

                    // Top Categories
                    if (state.topCategories.isNotEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Top Categories",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                SimpleHorizontalBarChart(
                                    items = state.topCategories.mapIndexed { index, (name, count) ->
                                        val colors = listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary,
                                            MaterialTheme.colorScheme.tertiary,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                                        )
                                        BarChartItem(count.toFloat(), name, colors[index % colors.size])
                                    },
                                    barHeight = 16.dp
                                )
                            }
                        }
                    }

                    // Top Mechanics
                    if (state.topMechanics.isNotEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Top Mechanics",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                SimpleHorizontalBarChart(
                                    items = state.topMechanics.mapIndexed { index, (name, count) ->
                                        val colors = listOf(
                                            MaterialTheme.colorScheme.secondary,
                                            MaterialTheme.colorScheme.tertiary,
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f),
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                                        )
                                        BarChartItem(count.toFloat(), name, colors[index % colors.size])
                                    },
                                    barHeight = 16.dp
                                )
                            }
                        }
                    }
                }

                // ==================== SECTION 8: Complexity ====================
                SectionHeader(title = "Complexity", icon = Icons.Default.Person)

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Games by Complexity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        SimpleHorizontalBarChart(
                            items = listOf(
                                BarChartItem(
                                    value = state.complexityBreakdown.light.toFloat(),
                                    label = "Light",
                                    color = MaterialTheme.colorScheme.primary
                                ),
                                BarChartItem(
                                    value = state.complexityBreakdown.mediumLight.toFloat(),
                                    label = "Medium Light",
                                    color = MaterialTheme.colorScheme.secondary
                                ),
                                BarChartItem(
                                    value = state.complexityBreakdown.medium.toFloat(),
                                    label = "Medium",
                                    color = MaterialTheme.colorScheme.tertiary
                                ),
                                BarChartItem(
                                    value = state.complexityBreakdown.heavy.toFloat(),
                                    label = "Heavy",
                                    color = MaterialTheme.colorScheme.error
                                )
                            ),
                            barHeight = 20.dp
                        )
                    }
                }

                // Recently added
                if (state.recentlyAddedGames.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Recently Added",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))

                            state.recentlyAddedGames.forEach { game ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = game.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    game.bggRating?.let { rating ->
                                        Text(
                                            text = "%.1f".format(rating),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ==================== SECTION 9: Data Nerd Mode ====================
                SectionHeader(title = "Data Nerd Mode", icon = Icons.Default.Lightbulb)

                // Collection Health Score
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            state.collectionHealth.healthScore >= 70 -> MaterialTheme.colorScheme.primaryContainer
                            state.collectionHealth.healthScore >= 40 -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.errorContainer
                        }
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Collection Health Score",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${state.collectionHealth.healthScore}/100",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "%.0f%% played • %.0f%% complete data".format(
                                state.collectionHealth.playedPercentage,
                                state.collectionHealth.completeDataPercentage
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // Play Streaks
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Current Streak", style = MaterialTheme.typography.labelMedium)
                            Text(
                                "${state.playStreaks.currentStreak} days",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Longest Streak", style = MaterialTheme.typography.labelMedium)
                            Text(
                                "${state.playStreaks.longestStreak} days",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Sweet Spot Analysis
                if (state.sweetSpotAnalysis.preferredWeight != null || state.sweetSpotAnalysis.preferredDuration != null) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Your Sweet Spot",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Based on games you rated 8+",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            state.sweetSpotAnalysis.preferredWeight?.let { weight ->
                                Text(
                                    text = "Preferred complexity: %.1f".format(weight),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            state.sweetSpotAnalysis.preferredDuration?.let { duration ->
                                Text(
                                    text = "Preferred duration: ${duration.toInt()} min",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            state.sweetSpotAnalysis.preferredPlayerCount?.let { count ->
                                Text(
                                    text = "Best at: $count players",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            state.sweetSpotAnalysis.ratingWeightCorrelation?.let { corr ->
                                val description = when {
                                    corr > 0.5 -> "You prefer heavier games"
                                    corr < -0.5 -> "You prefer lighter games"
                                    else -> "Complexity doesn't affect your ratings"
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Day of Week patterns
                if (state.temporalPatterns.playsByDayOfWeek.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "When Do You Play?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            SimpleVerticalBarChart(
                                items = state.temporalPatterns.playsByDayOfWeek.map { (day, count) ->
                                    BarChartItem(
                                        value = count.toFloat(),
                                        label = day,
                                        color = if (day == state.temporalPatterns.favoriteDay)
                                            MaterialTheme.colorScheme.primary
                                        else
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                                    )
                                },
                                height = 80.dp
                            )
                            state.temporalPatterns.favoriteDay?.let { day ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Most plays on ${day}s",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Collection Age
                val ageStats = state.collectionAgeStats
                if (ageStats.averageAge != null) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Collection Age",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Average game age: %.1f years".format(ageStats.averageAge),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Column {
                                    Text("Vintage (<2000)", style = MaterialTheme.typography.labelSmall)
                                    Text("${ageStats.vintageCount}", fontWeight = FontWeight.Bold)
                                }
                                Column {
                                    Text("Modern (2000-14)", style = MaterialTheme.typography.labelSmall)
                                    Text("${ageStats.modernClassicsCount}", fontWeight = FontWeight.Bold)
                                }
                                Column {
                                    Text("Recent (2015+)", style = MaterialTheme.typography.labelSmall)
                                    Text("${ageStats.recentCount}", fontWeight = FontWeight.Bold)
                                }
                            }
                            ageStats.oldestGame?.let { game ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Oldest: ${game.title} (${game.yearPublished})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Quirky Stats
                val quirky = state.quirkyStats
                if (quirky.mostContrarianPositive != null || quirky.longestNamedGame != null) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Fun Facts",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            quirky.mostContrarianPositive?.let { game ->
                                val diff = (game.myRating ?: 0) - (game.bggRating ?: 0.0)
                                Text(
                                    text = "Most contrarian: ${game.title}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "You: ${game.myRating} vs BGG: ${"%.1f".format(game.bggRating)} (+${"%.1f".format(diff)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            quirky.longestNamedGame?.let { game ->
                                Text(
                                    text = "Longest name: ${game.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            quirky.fastestToTable?.let { game ->
                                Text(
                                    text = "Fastest to table: ${game.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (quirky.totalMinutesToPlayAll > 0) {
                                val hours = quirky.totalMinutesToPlayAll / 60
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "To play everything once: ${hours}h",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Expansion Utilization
                val expansion = state.expansionUtilization
                if (expansion.expansionsOwned > 0) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Expansion Utilization",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "${expansion.expansionsPlayed}/${expansion.expansionsOwned} expansions played",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            val playRate = if (expansion.expansionsOwned > 0) {
                                (expansion.expansionsPlayed.toFloat() / expansion.expansionsOwned * 100).toInt()
                            } else 0
                            Text(
                                text = "$playRate% utilization rate",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (playRate < 50) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                            if (expansion.unplayedExpansions.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Unplayed: ${expansion.unplayedExpansions.take(3).joinToString { it.title }}${if (expansion.unplayedExpansions.size > 3) "..." else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Play Efficiency
                val efficiency = state.playEfficiency
                if (efficiency.uniqueGamesPlayed > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("One & Done", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "${efficiency.oneAndDoneCount}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Repeat Plays", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "${efficiency.repeatPlayCount}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // H-Index Stats
                val hIndex = state.hIndexStats
                if (hIndex.hIndex > 0 || hIndex.gamesAtHIndex > 0) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "H-Index",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${hIndex.hIndex}",
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "${hIndex.gamesAtHIndex} games played ${hIndex.hIndex}+ times",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (hIndex.playsNeededForNext > 0) {
                                Text(
                                    text = "${hIndex.playsNeededForNext} more plays to reach H-${hIndex.hIndex + 1}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Diversity Score
                val diversity = state.diversityScore
                if (diversity.uniqueCategories > 0) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Collection Diversity",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${diversity.diversityScore}/100",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        diversity.diversityScore >= 70 -> MaterialTheme.colorScheme.primary
                                        diversity.diversityScore >= 40 -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.error
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Column {
                                    Text("Categories", style = MaterialTheme.typography.labelSmall)
                                    Text("${diversity.uniqueCategories}", fontWeight = FontWeight.Bold)
                                }
                                Column {
                                    Text("Mechanics", style = MaterialTheme.typography.labelSmall)
                                    Text("${diversity.uniqueMechanics}", fontWeight = FontWeight.Bold)
                                }
                            }
                            if (diversity.missingCommonCategories.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Missing: ${diversity.missingCommonCategories.take(3).joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Player Analytics
                val players = state.playerAnalytics
                if (players.topPlayers.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Your Gaming Crew",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${players.uniquePlayerCount} unique players",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            players.topPlayers.take(5).forEachIndexed { index, (name, count) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${index + 1}. $name",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "$count plays",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Seasonal Trends
                val seasonal = state.seasonalTrends
                if (seasonal.seasonalPlays.isNotEmpty() && seasonal.seasonalPlays.values.sum() > 0) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Seasonal Trends",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            val seasonOrder = listOf("Winter", "Spring", "Summer", "Fall")
                            val seasonEmojis = mapOf(
                                "Winter" to "❄️",
                                "Spring" to "🌸",
                                "Summer" to "☀️",
                                "Fall" to "🍂"
                            )
                            SimpleVerticalBarChart(
                                items = seasonOrder.map { season ->
                                    BarChartItem(
                                        value = (seasonal.seasonalPlays[season] ?: 0).toFloat(),
                                        label = "${seasonEmojis[season]} $season",
                                        color = if (season == seasonal.bestSeason)
                                            MaterialTheme.colorScheme.primary
                                        else
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                                    )
                                },
                                height = 80.dp
                            )
                            seasonal.bestSeason?.let { best ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "You play most in $best!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Best at X Players
                if (state.gamesBestAt2.isNotEmpty() || state.gamesBestAt3.isNotEmpty() || state.gamesBestAt4.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Best At Player Count",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Games rated best at specific counts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            if (state.gamesBestAt2.isNotEmpty()) {
                                Text("Best at 2:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = state.gamesBestAt2.take(3).joinToString(", ") { it.title },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            if (state.gamesBestAt3.isNotEmpty()) {
                                Text("Best at 3:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = state.gamesBestAt3.take(3).joinToString(", ") { it.title },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            if (state.gamesBestAt4.isNotEmpty()) {
                                Text("Best at 4:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = state.gamesBestAt4.take(3).joinToString(", ") { it.title },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (state.flexibleGames.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Flexible (works at many counts):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = state.flexibleGames.take(3).joinToString(", ") { it.title },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Achievement Badges
                val achievements = state.achievements
                if (achievements.badges.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.EmojiEvents,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Achievements",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${achievements.unlockedCount}/${achievements.totalCount}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))

                            // Show badges in a grid-like row layout
                            Text(
                                text = "Tap a badge for details",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            achievements.badges.chunked(4).forEach { rowBadges ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowBadges.forEach { badge ->
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .combinedClickable(
                                                    onClick = { selectedBadge = badge },
                                                    onLongClick = { }
                                                ),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            val alpha = if (badge.isUnlocked) 1f else 0.3f
                                            Text(
                                                text = badge.icon,
                                                style = MaterialTheme.typography.headlineMedium,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
                                            )
                                            Text(
                                                text = badge.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                                                maxLines = 1
                                            )
                                            // Tier indicator
                                            val tierColor = when (badge.tier) {
                                                BadgeTier.PLATINUM -> MaterialTheme.colorScheme.primary
                                                BadgeTier.GOLD -> MaterialTheme.colorScheme.tertiary
                                                BadgeTier.SILVER -> MaterialTheme.colorScheme.secondary
                                                BadgeTier.BRONZE -> MaterialTheme.colorScheme.outline
                                            }
                                            if (badge.isUnlocked) {
                                                Text(
                                                    text = badge.tier.name.lowercase().replaceFirstChar { it.uppercase() },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tierColor,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    // Fill remaining space if row is not full
                                    repeat(4 - rowBadges.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

@Composable
private fun SectionHeader(
    title: String,
    icon: ImageVector
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun GameListCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    games: List<Game>,
    showRating: Boolean = false,
    showDate: Boolean = false,
    showLastPlayed: Boolean = false
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            games.forEach { game ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    when {
                        showRating && game.myRating != null -> {
                            Text(
                                text = "${game.myRating} / ${game.bggRating?.let { "%.1f".format(it) } ?: "?"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        showDate -> {
                            Text(
                                text = game.createdAt.toString().take(10),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        showLastPlayed && game.lastPlayedAt != null -> {
                            Text(
                                text = game.lastPlayedAt.toString().take(10),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeDetailDialog(
    badge: AchievementBadge,
    onDismiss: () -> Unit
) {
    val tierColor = when (badge.tier) {
        BadgeTier.PLATINUM -> MaterialTheme.colorScheme.primary
        BadgeTier.GOLD -> MaterialTheme.colorScheme.tertiary
        BadgeTier.SILVER -> MaterialTheme.colorScheme.secondary
        BadgeTier.BRONZE -> MaterialTheme.colorScheme.outline
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = badge.icon,
                    style = MaterialTheme.typography.displaySmall
                )
                Column {
                    Text(
                        text = badge.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (badge.isUnlocked) {
                        Text(
                            text = badge.tier.name.lowercase().replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelMedium,
                            color = tierColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Status
                Text(
                    text = if (badge.isUnlocked) "Unlocked!" else "Locked",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (badge.isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )

                // Description / How to unlock
                Text(
                    text = badge.description,
                    style = MaterialTheme.typography.bodyLarge
                )

                // Progress bar
                Column {
                    Text(
                        text = "Progress: ${(badge.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { badge.progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = tierColor
                    )
                }

                // Tier progression info
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Tiers:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                val tierInfo = when (badge.id) {
                    "collector" -> listOf("Bronze: 10+ games", "Silver: 50+ games", "Gold: 100+ games", "Platinum: 200+ games")
                    "player" -> listOf("Bronze: 10+ plays", "Silver: 50+ plays", "Gold: 200+ plays", "Platinum: 500+ plays")
                    "streak" -> listOf("Bronze: 3+ day streak", "Silver: 7+ day streak", "Gold: 14+ day streak", "Platinum: 30+ day streak")
                    "diverse" -> listOf("Bronze: 5+ categories", "Silver: 10+ categories", "Gold: 15+ categories", "Platinum: 20+ categories")
                    "explorer" -> listOf("Bronze: 25%+ played", "Silver: 50%+ played", "Gold: 75%+ played", "Platinum: 90%+ played")
                    "social" -> listOf("Bronze: 5+ players", "Silver: 10+ players", "Gold: 25+ players", "Platinum: 50+ players")
                    "hindex" -> listOf("Bronze: H-Index 3", "Silver: H-Index 5", "Gold: H-Index 7", "Platinum: H-Index 10")
                    "rater" -> listOf("Bronze: 25%+ rated", "Silver: 50%+ rated", "Gold: 75%+ rated", "Platinum: 90%+ rated")
                    else -> emptyList()
                }
                tierInfo.forEach { info ->
                    val isCurrentTier = info.lowercase().contains(badge.tier.name.lowercase())
                    Text(
                        text = if (isCurrentTier) "$info  <--" else info,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isCurrentTier) tierColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isCurrentTier) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
