package ch.sbebe.boardgames.ui.stats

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
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.ui.components.BarChartItem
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
            modifier = Modifier.padding(paddingValues)
        )
    }
}

/**
 * Content composable for use in bottom navigation (no Scaffold wrapper).
 */
@Composable
fun StatsContent(
    viewModel: StatsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    StatsContentInternal(state = state)
}

@Composable
private fun StatsContentInternal(
    state: StatsState,
    modifier: Modifier = Modifier
) {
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
                            value = state.playedElsewhereCount.toString()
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
