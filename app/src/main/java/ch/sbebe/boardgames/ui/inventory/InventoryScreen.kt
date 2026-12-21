package ch.sbebe.boardgames.ui.inventory

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.compose.foundation.Image
import ch.sbebe.boardgames.R
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.ui.components.PreviewableGameCard
import ch.sbebe.boardgames.domain.model.Tag
import ch.sbebe.boardgames.ui.components.GameSuggestionDialog
import ch.sbebe.boardgames.ui.components.InventoryEmptyState
import ch.sbebe.boardgames.ui.components.LazyColumnScrollbar
import ch.sbebe.boardgames.ui.components.LendGameDialog
import ch.sbebe.boardgames.ui.theme.CategoryTeal
import ch.sbebe.boardgames.ui.components.OfflineBanner
import ch.sbebe.boardgames.ui.components.PlayCountBadge
import ch.sbebe.boardgames.ui.components.PlayedBadge
import ch.sbebe.boardgames.ui.components.SearchEmptyState
import ch.sbebe.boardgames.ui.components.StarRating
import ch.sbebe.boardgames.ui.components.TagChip
import coil3.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InventoryScreen(
    onGameClick: (String) -> Unit,
    onAddClick: () -> Unit,
    onScanClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onStatsClick: () -> Unit,
    onWishlistClick: () -> Unit,
    onSeenElsewhereClick: () -> Unit,
    viewModel: InventoryViewModel = hiltViewModel()
) {
    val games by viewModel.games.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val suggestedGame by viewModel.suggestedGame.collectAsState()
    val isOffline by viewModel.isOffline.collectAsState()
    val filterCounts by viewModel.filterOptions.collectAsState()
    val inventoryTags by viewModel.tags.collectAsState()
    val allTags = inventoryTags.all
    val allCategories = filterCounts.categories
    val allMechanics = filterCounts.mechanics
    val playCounts by viewModel.playCounts.collectAsState()

    var showSortMenu by remember { mutableStateOf(false) }
    var showPlayerCountMenu by remember { mutableStateOf(false) }
    var showPlayingTimeMenu by remember { mutableStateOf(false) }
    var showComplexityMenu by remember { mutableStateOf(false) }
    var showMinAgeMenu by remember { mutableStateOf(false) }
    var showPlayedMenu by remember { mutableStateOf(false) }
    var showTagMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showMechanicMenu by remember { mutableStateOf(false) }
    var showLentOutMenu by remember { mutableStateOf(false) }
    var gameToDelete by remember { mutableStateOf<Game?>(null) }
    var gameToToggle by remember { mutableStateOf<Game?>(null) }
    var gameToLend by remember { mutableStateOf<Game?>(null) }
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Scroll to top when filters, search query, or sort order change
    LaunchedEffect(filters, searchQuery, sortOrder) {
        if (listState.canScrollBackward) listState.scrollToItem(0)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.top_left_logo),
                            contentDescription = "GameVault logo",
                            modifier = Modifier.size(32.dp)
                        )
                        Text("Game Vault")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Default.FilterList, contentDescription = "Sort")
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortOrder.entries.forEach { order ->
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
                    IconButton(
                        onClick = { viewModel.suggestRandomGame() },
                        enabled = games.isNotEmpty()
                    ) {
                        Icon(Icons.Default.Casino, contentDescription = "Suggest a game")
                    }
                    IconButton(onClick = onWishlistClick) {
                        Icon(Icons.Default.ShoppingCart, contentDescription = "Wishlist")
                    }
                    IconButton(onClick = onSeenElsewhereClick) {
                        Icon(Icons.Default.PlayCircle, contentDescription = "Seen Elsewhere")
                    }
                    IconButton(onClick = onStatsClick) {
                        Icon(Icons.Default.BarChart, contentDescription = "Stats")
                    }
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FloatingActionButton(
                    onClick = onAddClick,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add game manually")
                }
                ExtendedFloatingActionButton(
                    onClick = onScanClick,
                    icon = { Icon(Icons.Default.CameraAlt, contentDescription = "Scan") },
                    text = { Text("Scan") }
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            OfflineBanner(isOffline = isOffline)

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = { Text("Search games...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Player count filter
                item {
                    Box {
                        FilterChip(
                            selected = filters.playerCount != null,
                            onClick = { showPlayerCountMenu = true },
                            label = {
                                Text(
                                    when {
                                        filters.playerCount != null && filters.bestPlayerCountOnly ->
                                            "Best at ${filters.playerCount}"
                                        filters.playerCount != null ->
                                            "${filters.playerCount} players"
                                        else -> "Players"
                                    }
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Group,
                                    contentDescription = "Players",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (filters.playerCount != null) {
                                {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear filter",
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { viewModel.clearPlayerCountFilter() }
                                    )
                                }
                            } else null
                        )
                        DropdownMenu(
                            expanded = showPlayerCountMenu,
                            onDismissRequest = { showPlayerCountMenu = false }
                        ) {
                            // Best only toggle (only show when a player count is selected)
                            if (filters.playerCount != null) {
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Best at ${filters.playerCount} only")
                                            Switch(
                                                checked = filters.bestPlayerCountOnly,
                                                onCheckedChange = { viewModel.onBestPlayerCountOnlyChange(it) },
                                                modifier = Modifier.padding(start = 8.dp)
                                            )
                                        }
                                    },
                                    onClick = { viewModel.onBestPlayerCountOnlyChange(!filters.bestPlayerCountOnly) }
                                )
                                HorizontalDivider()
                            }
                            (1..10).forEach { count ->
                                val gameCount = filterCounts.playerCounts[count] ?: 0
                                DropdownMenuItem(
                                    text = { Text("$count player${if (count > 1) "s" else ""} ($gameCount)") },
                                    onClick = {
                                        viewModel.onPlayerCountFilterChange(count)
                                        showPlayerCountMenu = false
                                    },
                                    trailingIcon = {
                                        if (filters.playerCount == count) {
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

                // Playing time filter
                item {
                    Box {
                        FilterChip(
                            selected = filters.playingTime != PlayingTimeFilter.ANY,
                            onClick = { showPlayingTimeMenu = true },
                            label = {
                                Text(
                                    if (filters.playingTime != PlayingTimeFilter.ANY)
                                        filters.playingTime.label
                                    else
                                        "Duration"
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Schedule,
                                    contentDescription = "Duration",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (filters.playingTime != PlayingTimeFilter.ANY) {
                                {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear filter",
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { viewModel.onPlayingTimeFilterChange(PlayingTimeFilter.ANY) }
                                    )
                                }
                            } else null
                        )
                        DropdownMenu(
                            expanded = showPlayingTimeMenu,
                            onDismissRequest = { showPlayingTimeMenu = false }
                        ) {
                            PlayingTimeFilter.entries.filter { it != PlayingTimeFilter.ANY }.forEach { filter ->
                                val gameCount = filterCounts.playingTimeCounts[filter] ?: 0
                                DropdownMenuItem(
                                    text = { Text("${filter.label} ($gameCount)") },
                                    onClick = {
                                        viewModel.onPlayingTimeFilterChange(filter)
                                        showPlayingTimeMenu = false
                                    },
                                    trailingIcon = {
                                        if (filters.playingTime == filter) {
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

                // Complexity filter
                item {
                    Box {
                        FilterChip(
                            selected = filters.complexity != ComplexityFilter.ANY,
                            onClick = { showComplexityMenu = true },
                            label = {
                                Text(
                                    if (filters.complexity != ComplexityFilter.ANY)
                                        filters.complexity.label
                                    else
                                        "Complexity"
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Scale,
                                    contentDescription = "Complexity",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (filters.complexity != ComplexityFilter.ANY) {
                                {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear filter",
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { viewModel.onComplexityFilterChange(ComplexityFilter.ANY) }
                                    )
                                }
                            } else null
                        )
                        DropdownMenu(
                            expanded = showComplexityMenu,
                            onDismissRequest = { showComplexityMenu = false }
                        ) {
                            ComplexityFilter.entries.filter { it != ComplexityFilter.ANY }.forEach { filter ->
                                val gameCount = filterCounts.complexityCounts[filter] ?: 0
                                DropdownMenuItem(
                                    text = { Text("${filter.label} ($gameCount)") },
                                    onClick = {
                                        viewModel.onComplexityFilterChange(filter)
                                        showComplexityMenu = false
                                    },
                                    trailingIcon = {
                                        if (filters.complexity == filter) {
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

                // Min Age filter
                item {
                    Box {
                        FilterChip(
                            selected = filters.minAge != MinAgeFilter.ANY,
                            onClick = { showMinAgeMenu = true },
                            label = {
                                Text(
                                    if (filters.minAge != MinAgeFilter.ANY)
                                        "Ages ${filters.minAge.label}"
                                    else
                                        "Age"
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Face,
                                    contentDescription = "Age",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (filters.minAge != MinAgeFilter.ANY) {
                                {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear filter",
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { viewModel.onMinAgeFilterChange(MinAgeFilter.ANY) }
                                    )
                                }
                            } else null
                        )
                        DropdownMenu(
                            expanded = showMinAgeMenu,
                            onDismissRequest = { showMinAgeMenu = false }
                        ) {
                            MinAgeFilter.entries.filter { it != MinAgeFilter.ANY }.forEach { filter ->
                                val gameCount = filterCounts.minAgeCounts[filter] ?: 0
                                DropdownMenuItem(
                                    text = { Text("${filter.label} ($gameCount)") },
                                    onClick = {
                                        viewModel.onMinAgeFilterChange(filter)
                                        showMinAgeMenu = false
                                    },
                                    trailingIcon = {
                                        if (filters.minAge == filter) {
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

                // Played/Unplayed filter
                item {
                    Box {
                        FilterChip(
                            selected = filters.played != PlayedFilter.ALL,
                            onClick = { showPlayedMenu = true },
                            label = {
                                Text(
                                    if (filters.played != PlayedFilter.ALL)
                                        filters.played.label
                                    else
                                        "Status"
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Visibility,
                                    contentDescription = "Status",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (filters.played != PlayedFilter.ALL) {
                                {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear filter",
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { viewModel.onPlayedFilterChange(PlayedFilter.ALL) }
                                    )
                                }
                            } else null
                        )
                        DropdownMenu(
                            expanded = showPlayedMenu,
                            onDismissRequest = { showPlayedMenu = false }
                        ) {
                            PlayedFilter.entries.filter { it != PlayedFilter.ALL }.forEach { filter ->
                                val gameCount = when (filter) {
                                    PlayedFilter.PLAYED -> filterCounts.playedCount
                                    PlayedFilter.UNPLAYED -> filterCounts.unplayedCount
                                    else -> 0
                                }
                                DropdownMenuItem(
                                    text = { Text("${filter.label} ($gameCount)") },
                                    onClick = {
                                        viewModel.onPlayedFilterChange(filter)
                                        showPlayedMenu = false
                                    },
                                    trailingIcon = {
                                        if (filters.played == filter) {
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

                // Lent Out filter (only show if there are lent out games)
                if (filterCounts.lentOutCount > 0) {
                    item {
                        Box {
                            FilterChip(
                                selected = filters.lentOut != LentOutFilter.ALL,
                                onClick = { showLentOutMenu = true },
                                label = {
                                    Text(
                                        if (filters.lentOut != LentOutFilter.ALL)
                                            filters.lentOut.label
                                        else
                                            "Lent Out"
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.PersonOff,
                                        contentDescription = "Lent Out",
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = if (filters.lentOut != LentOutFilter.ALL) {
                                    {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Clear filter",
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { viewModel.onLentOutFilterChange(LentOutFilter.ALL) }
                                        )
                                    }
                                } else null
                            )
                            DropdownMenu(
                                expanded = showLentOutMenu,
                                onDismissRequest = { showLentOutMenu = false }
                            ) {
                                LentOutFilter.entries.filter { it != LentOutFilter.ALL }.forEach { filter ->
                                    val gameCount = when (filter) {
                                        LentOutFilter.LENT_OUT -> filterCounts.lentOutCount
                                        LentOutFilter.NOT_LENT -> filterCounts.atHomeCount
                                        else -> 0
                                    }
                                    DropdownMenuItem(
                                        text = { Text("${filter.label} ($gameCount)") },
                                        onClick = {
                                            viewModel.onLentOutFilterChange(filter)
                                            showLentOutMenu = false
                                        },
                                        trailingIcon = {
                                            if (filters.lentOut == filter) {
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
                }

                // Tag filter
                if (allTags.isNotEmpty()) {
                    item {
                        Box {
                            FilterChip(
                                selected = filters.selectedTagIds.isNotEmpty(),
                                onClick = { showTagMenu = true },
                                label = {
                                    Text(
                                        when {
                                            filters.selectedTagIds.isEmpty() -> "Tags"
                                            filters.selectedTagIds.size == 1 -> {
                                                allTags.find { it.id in filters.selectedTagIds }?.name ?: "Tags"
                                            }
                                            else -> "${filters.selectedTagIds.size} tags"
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Label,
                                        contentDescription = "Tags",
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = if (filters.selectedTagIds.isNotEmpty()) {
                                    {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Clear filter",
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { viewModel.clearTagFilter() }
                                        )
                                    }
                                } else null
                            )
                            DropdownMenu(
                                expanded = showTagMenu,
                                onDismissRequest = { showTagMenu = false }
                            ) {
                                allTags.forEach { tag ->
                                    DropdownMenuItem(
                                        text = { Text(tag.name) },
                                        onClick = {
                                            viewModel.onTagFilterToggle(tag.id)
                                        },
                                        trailingIcon = {
                                            if (tag.id in filters.selectedTagIds) {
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

                    // Category filter
                    if (allCategories.isNotEmpty()) {
                        item {
                            Box {
                                FilterChip(
                                    selected = filters.selectedCategories.isNotEmpty(),
                                    onClick = { showCategoryMenu = true },
                                    label = {
                                        Text(
                                            when {
                                                filters.selectedCategories.isEmpty() -> "Category"
                                                filters.selectedCategories.size == 1 -> filters.selectedCategories.first()
                                                else -> "${filters.selectedCategories.size} categories"
                                            }
                                        )
                                    },
                                    trailingIcon = if (filters.selectedCategories.isNotEmpty()) {
                                        {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Clear filter",
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clickable { viewModel.clearCategoryFilter() }
                                            )
                                        }
                                    } else null
                                )
                                DropdownMenu(
                                    expanded = showCategoryMenu,
                                    onDismissRequest = { showCategoryMenu = false }
                                ) {
                                    allCategories.forEach { category ->
                                        DropdownMenuItem(
                                            text = { Text(category) },
                                            onClick = {
                                                viewModel.onCategoryFilterToggle(category)
                                            },
                                            trailingIcon = {
                                                if (category in filters.selectedCategories) {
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
                    }

                    // Mechanic filter
                    if (allMechanics.isNotEmpty()) {
                        item {
                            Box {
                                FilterChip(
                                    selected = filters.selectedMechanics.isNotEmpty(),
                                    onClick = { showMechanicMenu = true },
                                    label = {
                                        Text(
                                            when {
                                                filters.selectedMechanics.isEmpty() -> "Mechanic"
                                                filters.selectedMechanics.size == 1 -> filters.selectedMechanics.first()
                                                else -> "${filters.selectedMechanics.size} mechanics"
                                            }
                                        )
                                    },
                                    trailingIcon = if (filters.selectedMechanics.isNotEmpty()) {
                                        {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Clear filter",
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clickable { viewModel.clearMechanicFilter() }
                                            )
                                        }
                                    } else null
                                )
                                DropdownMenu(
                                    expanded = showMechanicMenu,
                                    onDismissRequest = { showMechanicMenu = false }
                                ) {
                                    allMechanics.forEach { mechanic ->
                                        DropdownMenuItem(
                                            text = { Text(mechanic) },
                                            onClick = {
                                                viewModel.onMechanicFilterToggle(mechanic)
                                            },
                                            trailingIcon = {
                                                if (mechanic in filters.selectedMechanics) {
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
                    }
                }

                // Expansions filter (show/hide expansions)
                if (filterCounts.expansionCount > 0) {
                    item {
                        FilterChip(
                            selected = filters.showExpansions,
                            onClick = { viewModel.onShowExpansionsChange(!filters.showExpansions) },
                            label = {
                                Text(
                                    if (filters.showExpansions)
                                        "Expansions (${filterCounts.expansionCount})"
                                    else
                                        "Expansions"
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Extension,
                                    contentDescription = "Expansions",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (filters.showExpansions) {
                                {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Hide expansions",
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { viewModel.onShowExpansionsChange(false) }
                                    )
                                }
                            } else null
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (games.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (searchQuery.isBlank()) {
                        InventoryEmptyState(onScanClick = onScanClick)
                    } else {
                        SearchEmptyState(query = searchQuery)
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = games,
                            key = { it.id },
                            contentType = { "game_item" }  // Helps with item recycling for large lists
                        ) { game ->
                            val tags = inventoryTags.byGame[game.id].orEmpty()
                            SwipeableGameListItem(
                                game = game,
                                tags = tags,
                                playCount = playCounts[game.id] ?: 0,
                                onClick = { onGameClick(game.id) },
                                onTogglePlayed = {
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    gameToToggle = game
                                },
                                onDeleteRequest = {
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    gameToDelete = game
                                },
                                activePlayerCountFilter = filters.playerCount
                            )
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

    // Toggle played confirmation dialog
    gameToToggle?.let { game ->
        AlertDialog(
            onDismissRequest = { gameToToggle = null },
            title = { Text(if (game.played) "Mark as Unplayed" else "Mark as Played") },
            text = { Text("${if (game.played) "Mark" else "Mark"} \"${game.title}\" as ${if (game.played) "unplayed" else "played"}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.togglePlayedStatus(game)
                        gameToToggle = null
                    }
                ) {
                    Text(if (game.played) "Mark Unplayed" else "Mark Played")
                }
            },
            dismissButton = {
                TextButton(onClick = { gameToToggle = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Game suggestion dialog
    suggestedGame?.let { game ->
        GameSuggestionDialog(
            game = game,
            onDismiss = { viewModel.clearSuggestion() },
            onTryAnother = { viewModel.suggestRandomGame() },
            onLetsPlay = {
                viewModel.clearSuggestion()
                onGameClick(game.id)
            }
        )
    }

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

    // Lend game dialog
    gameToLend?.let { game ->
        LendGameDialog(
            gameTitle = game.title,
            onConfirm = { personName ->
                viewModel.lendGame(game.id, personName)
                gameToLend = null
            },
            onDismiss = { gameToLend = null }
        )
    }
}

/**
 * Content composable for use in bottom navigation (no Scaffold wrapper).
 * ViewModel owns all state - no syncing needed.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InventoryContent(
    onGameClick: (String) -> Unit,
    viewModel: InventoryViewModel = hiltViewModel()
) {
    val games by viewModel.games.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val suggestedGame by viewModel.suggestedGame.collectAsState()
    val isOffline by viewModel.isOffline.collectAsState()
    val filterCounts by viewModel.filterOptions.collectAsState()
    val inventoryTags by viewModel.tags.collectAsState()
    val allTags = inventoryTags.all
    val allCategories = filterCounts.categories
    val allMechanics = filterCounts.mechanics
    val playCounts by viewModel.playCounts.collectAsState()

    var showPlayerCountMenu by remember { mutableStateOf(false) }
    var showPlayingTimeMenu by remember { mutableStateOf(false) }
    var showComplexityMenu by remember { mutableStateOf(false) }
    var showMinAgeMenu by remember { mutableStateOf(false) }
    var showPlayedMenu by remember { mutableStateOf(false) }
    var showTagMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showMechanicMenu by remember { mutableStateOf(false) }
    var showLentOutMenu by remember { mutableStateOf(false) }
    var gameToDelete by remember { mutableStateOf<Game?>(null) }
    var gameToToggle by remember { mutableStateOf<Game?>(null) }
    var gameToLend by remember { mutableStateOf<Game?>(null) }
    val view = LocalView.current
    val listState = rememberLazyListState()

    // Scroll to top when filters, search query, or sort order change
    LaunchedEffect(filters, searchQuery, sortOrder) {
        if (listState.canScrollBackward) listState.scrollToItem(0)
    }

    // Lend game dialog
    gameToLend?.let { game ->
        LendGameDialog(
            gameTitle = game.title,
            onConfirm = { personName ->
                viewModel.lendGame(game.id, personName)
                gameToLend = null
            },
            onDismiss = { gameToLend = null }
        )
    }

    // Toggle played confirmation dialog
    gameToToggle?.let { game ->
        AlertDialog(
            onDismissRequest = { gameToToggle = null },
            title = { Text(if (game.played) "Mark as Unplayed" else "Mark as Played") },
            text = { Text("Mark \"${game.title}\" as ${if (game.played) "unplayed" else "played"}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.togglePlayedStatus(game)
                        gameToToggle = null
                    }
                ) {
                    Text(if (game.played) "Mark Unplayed" else "Mark Played")
                }
            },
            dismissButton = {
                TextButton(onClick = { gameToToggle = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        OfflineBanner(isOffline = isOffline)

        OutlinedTextField(
            value = searchQuery,
            onValueChange = viewModel::onSearchQueryChange,
            placeholder = { Text("Search games...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Player count filter
            item {
                Box {
                    FilterChip(
                        selected = filters.playerCount != null,
                        onClick = { showPlayerCountMenu = true },
                        label = {
                            Text(
                                when {
                                    filters.playerCount != null && filters.bestPlayerCountOnly ->
                                        "Best at ${filters.playerCount}"
                                    filters.playerCount != null ->
                                        "${filters.playerCount} players"
                                    else -> "Players"
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Group,
                                contentDescription = "Players",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (filters.playerCount != null) {
                            {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear filter",
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { viewModel.clearPlayerCountFilter() }
                                )
                            }
                        } else null
                    )
                    DropdownMenu(
                        expanded = showPlayerCountMenu,
                        onDismissRequest = { showPlayerCountMenu = false }
                    ) {
                        // Best only toggle (only show when a player count is selected)
                        if (filters.playerCount != null) {
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Best at ${filters.playerCount} only")
                                        Switch(
                                            checked = filters.bestPlayerCountOnly,
                                            onCheckedChange = { viewModel.onBestPlayerCountOnlyChange(it) },
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }
                                },
                                onClick = { viewModel.onBestPlayerCountOnlyChange(!filters.bestPlayerCountOnly) }
                            )
                            HorizontalDivider()
                        }
                        (1..10).forEach { count ->
                            val gameCount = filterCounts.playerCounts[count] ?: 0
                            DropdownMenuItem(
                                text = { Text("$count player${if (count > 1) "s" else ""} ($gameCount)") },
                                onClick = {
                                    viewModel.onPlayerCountFilterChange(count)
                                    showPlayerCountMenu = false
                                },
                                trailingIcon = {
                                    if (filters.playerCount == count) {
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

            // Playing time filter
            item {
                Box {
                    FilterChip(
                        selected = filters.playingTime != PlayingTimeFilter.ANY,
                        onClick = { showPlayingTimeMenu = true },
                        label = {
                            Text(
                                if (filters.playingTime != PlayingTimeFilter.ANY)
                                    filters.playingTime.label
                                else
                                    "Duration"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = "Duration",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (filters.playingTime != PlayingTimeFilter.ANY) {
                            {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear filter",
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { viewModel.onPlayingTimeFilterChange(PlayingTimeFilter.ANY) }
                                )
                            }
                        } else null
                    )
                    DropdownMenu(
                        expanded = showPlayingTimeMenu,
                        onDismissRequest = { showPlayingTimeMenu = false }
                    ) {
                        PlayingTimeFilter.entries.filter { it != PlayingTimeFilter.ANY }.forEach { filter ->
                            val gameCount = filterCounts.playingTimeCounts[filter] ?: 0
                            DropdownMenuItem(
                                text = { Text("${filter.label} ($gameCount)") },
                                onClick = {
                                    viewModel.onPlayingTimeFilterChange(filter)
                                    showPlayingTimeMenu = false
                                },
                                trailingIcon = {
                                    if (filters.playingTime == filter) {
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

            // Complexity filter
            item {
                Box {
                    FilterChip(
                        selected = filters.complexity != ComplexityFilter.ANY,
                        onClick = { showComplexityMenu = true },
                        label = {
                            Text(
                                if (filters.complexity != ComplexityFilter.ANY)
                                    filters.complexity.label
                                else
                                    "Complexity"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Scale,
                                contentDescription = "Complexity",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (filters.complexity != ComplexityFilter.ANY) {
                            {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear filter",
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { viewModel.onComplexityFilterChange(ComplexityFilter.ANY) }
                                )
                            }
                        } else null
                    )
                    DropdownMenu(
                        expanded = showComplexityMenu,
                        onDismissRequest = { showComplexityMenu = false }
                    ) {
                        ComplexityFilter.entries.filter { it != ComplexityFilter.ANY }.forEach { filter ->
                            val gameCount = filterCounts.complexityCounts[filter] ?: 0
                            DropdownMenuItem(
                                text = { Text("${filter.label} ($gameCount)") },
                                onClick = {
                                    viewModel.onComplexityFilterChange(filter)
                                    showComplexityMenu = false
                                },
                                trailingIcon = {
                                    if (filters.complexity == filter) {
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

            // Min Age filter
            item {
                Box {
                    FilterChip(
                        selected = filters.minAge != MinAgeFilter.ANY,
                        onClick = { showMinAgeMenu = true },
                        label = {
                            Text(
                                if (filters.minAge != MinAgeFilter.ANY)
                                    "Ages ${filters.minAge.label}"
                                else
                                    "Age"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Face,
                                contentDescription = "Age",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (filters.minAge != MinAgeFilter.ANY) {
                            {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear filter",
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { viewModel.onMinAgeFilterChange(MinAgeFilter.ANY) }
                                )
                            }
                        } else null
                    )
                    DropdownMenu(
                        expanded = showMinAgeMenu,
                        onDismissRequest = { showMinAgeMenu = false }
                    ) {
                        MinAgeFilter.entries.filter { it != MinAgeFilter.ANY }.forEach { filter ->
                            val gameCount = filterCounts.minAgeCounts[filter] ?: 0
                            DropdownMenuItem(
                                text = { Text("${filter.label} ($gameCount)") },
                                onClick = {
                                    viewModel.onMinAgeFilterChange(filter)
                                    showMinAgeMenu = false
                                },
                                trailingIcon = {
                                    if (filters.minAge == filter) {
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

            // Played/Unplayed filter
            item {
                Box {
                    FilterChip(
                        selected = filters.played != PlayedFilter.ALL,
                        onClick = { showPlayedMenu = true },
                        label = {
                            Text(
                                if (filters.played != PlayedFilter.ALL)
                                    filters.played.label
                                else
                                    "Status"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Visibility,
                                contentDescription = "Status",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (filters.played != PlayedFilter.ALL) {
                            {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear filter",
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { viewModel.onPlayedFilterChange(PlayedFilter.ALL) }
                                )
                            }
                        } else null
                    )
                    DropdownMenu(
                        expanded = showPlayedMenu,
                        onDismissRequest = { showPlayedMenu = false }
                    ) {
                        PlayedFilter.entries.filter { it != PlayedFilter.ALL }.forEach { filter ->
                            val gameCount = when (filter) {
                                PlayedFilter.PLAYED -> filterCounts.playedCount
                                PlayedFilter.UNPLAYED -> filterCounts.unplayedCount
                                else -> 0
                            }
                            DropdownMenuItem(
                                text = { Text("${filter.label} ($gameCount)") },
                                onClick = {
                                    viewModel.onPlayedFilterChange(filter)
                                    showPlayedMenu = false
                                },
                                trailingIcon = {
                                    if (filters.played == filter) {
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

            // Lent Out filter (only show if there are lent out games)
            if (filterCounts.lentOutCount > 0) {
                item {
                    Box {
                        FilterChip(
                            selected = filters.lentOut != LentOutFilter.ALL,
                            onClick = { showLentOutMenu = true },
                            label = {
                                Text(
                                    if (filters.lentOut != LentOutFilter.ALL)
                                        filters.lentOut.label
                                    else
                                        "Lent Out"
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.PersonOff,
                                    contentDescription = "Lent Out",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (filters.lentOut != LentOutFilter.ALL) {
                                {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear filter",
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { viewModel.onLentOutFilterChange(LentOutFilter.ALL) }
                                    )
                                }
                            } else null
                        )
                        DropdownMenu(
                            expanded = showLentOutMenu,
                            onDismissRequest = { showLentOutMenu = false }
                        ) {
                            LentOutFilter.entries.filter { it != LentOutFilter.ALL }.forEach { filter ->
                                val gameCount = when (filter) {
                                    LentOutFilter.LENT_OUT -> filterCounts.lentOutCount
                                    LentOutFilter.NOT_LENT -> filterCounts.atHomeCount
                                    else -> 0
                                }
                                DropdownMenuItem(
                                    text = { Text("${filter.label} ($gameCount)") },
                                    onClick = {
                                        viewModel.onLentOutFilterChange(filter)
                                        showLentOutMenu = false
                                    },
                                    trailingIcon = {
                                        if (filters.lentOut == filter) {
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
            }

            // Tag filter
            if (allTags.isNotEmpty()) {
                item {
                    Box {
                        FilterChip(
                            selected = filters.selectedTagIds.isNotEmpty(),
                            onClick = { showTagMenu = true },
                            label = {
                                Text(
                                    when {
                                        filters.selectedTagIds.isEmpty() -> "Tags"
                                        filters.selectedTagIds.size == 1 -> {
                                            allTags.find { it.id in filters.selectedTagIds }?.name ?: "Tags"
                                        }
                                        else -> "${filters.selectedTagIds.size} tags"
                                    }
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.AutoMirrored.Filled.Label,
                                    contentDescription = "Tags",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (filters.selectedTagIds.isNotEmpty()) {
                                {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear filter",
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { viewModel.clearTagFilter() }
                                    )
                                }
                            } else null
                        )
                        DropdownMenu(
                            expanded = showTagMenu,
                            onDismissRequest = { showTagMenu = false }
                        ) {
                            allTags.forEach { tag ->
                                DropdownMenuItem(
                                    text = { Text(tag.name) },
                                    onClick = {
                                        viewModel.onTagFilterToggle(tag.id)
                                    },
                                    trailingIcon = {
                                        if (tag.id in filters.selectedTagIds) {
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

                // Category filter
                if (allCategories.isNotEmpty()) {
                    item {
                        Box {
                            FilterChip(
                                selected = filters.selectedCategories.isNotEmpty(),
                                onClick = { showCategoryMenu = true },
                                label = {
                                    Text(
                                        when {
                                            filters.selectedCategories.isEmpty() -> "Category"
                                            filters.selectedCategories.size == 1 -> filters.selectedCategories.first()
                                            else -> "${filters.selectedCategories.size} categories"
                                        }
                                    )
                                },
                                trailingIcon = if (filters.selectedCategories.isNotEmpty()) {
                                    {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Clear filter",
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { viewModel.clearCategoryFilter() }
                                        )
                                    }
                                } else null
                            )
                            DropdownMenu(
                                expanded = showCategoryMenu,
                                onDismissRequest = { showCategoryMenu = false }
                            ) {
                                allCategories.forEach { category ->
                                    DropdownMenuItem(
                                        text = { Text(category) },
                                        onClick = {
                                            viewModel.onCategoryFilterToggle(category)
                                        },
                                        trailingIcon = {
                                            if (category in filters.selectedCategories) {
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
                }

                // Mechanic filter
                if (allMechanics.isNotEmpty()) {
                    item {
                        Box {
                            FilterChip(
                                selected = filters.selectedMechanics.isNotEmpty(),
                                onClick = { showMechanicMenu = true },
                                label = {
                                    Text(
                                        when {
                                            filters.selectedMechanics.isEmpty() -> "Mechanic"
                                            filters.selectedMechanics.size == 1 -> filters.selectedMechanics.first()
                                            else -> "${filters.selectedMechanics.size} mechanics"
                                        }
                                    )
                                },
                                trailingIcon = if (filters.selectedMechanics.isNotEmpty()) {
                                    {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Clear filter",
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { viewModel.clearMechanicFilter() }
                                        )
                                    }
                                } else null
                            )
                            DropdownMenu(
                                expanded = showMechanicMenu,
                                onDismissRequest = { showMechanicMenu = false }
                            ) {
                                allMechanics.forEach { mechanic ->
                                    DropdownMenuItem(
                                        text = { Text(mechanic) },
                                        onClick = {
                                            viewModel.onMechanicFilterToggle(mechanic)
                                        },
                                        trailingIcon = {
                                            if (mechanic in filters.selectedMechanics) {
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
                }
            }

            // Expansions filter (show/hide expansions)
            if (filterCounts.expansionCount > 0) {
                item {
                    FilterChip(
                        selected = filters.showExpansions,
                        onClick = { viewModel.onShowExpansionsChange(!filters.showExpansions) },
                        label = {
                            Text(
                                if (filters.showExpansions)
                                    "Expansions (${filterCounts.expansionCount})"
                                else
                                    "Expansions"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Extension,
                                contentDescription = "Expansions",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (filters.showExpansions) {
                            {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Hide expansions",
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { viewModel.onShowExpansionsChange(false) }
                                )
                            }
                        } else null
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (games.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (searchQuery.isBlank()) {
                    InventoryEmptyState(onScanClick = {})
                } else {
                    SearchEmptyState(query = searchQuery)
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = games,
                        key = { it.id },
                        contentType = { "game_item" }
                    ) { game ->
                        val tags = inventoryTags.byGame[game.id].orEmpty()
                        SwipeableGameListItem(
                            game = game,
                            tags = tags,
                            playCount = playCounts[game.id] ?: 0,
                            onClick = { onGameClick(game.id) },
                            onTogglePlayed = {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                gameToToggle = game
                            },
                            onDeleteRequest = {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                gameToDelete = game
                            },
                            activePlayerCountFilter = filters.playerCount
                        )
                    }
                }
                LazyColumnScrollbar(
                    listState = listState,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }

    // Game suggestion dialog
    suggestedGame?.let { game ->
        GameSuggestionDialog(
            game = game,
            onDismiss = { viewModel.clearSuggestion() },
            onTryAnother = { viewModel.suggestRandomGame() },
            onLetsPlay = {
                viewModel.clearSuggestion()
                onGameClick(game.id)
            }
        )
    }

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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableGameListItem(
    game: Game,
    tags: List<Tag>,
    playCount: Int = 0,
    onClick: () -> Unit,
    onTogglePlayed: () -> Unit,
    onDeleteRequest: () -> Unit,
    activePlayerCountFilter: Int? = null
) {
    val togglePlayed by rememberUpdatedState(onTogglePlayed)
    val requestDelete by rememberUpdatedState(onDeleteRequest)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { dismissValue ->
            when (dismissValue) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    // Swipe right -> toggle played
                    togglePlayed()
                    false // Reset the swipe state
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    // Swipe left -> delete
                    requestDelete()
                    false // Reset the swipe state (dialog will handle deletion)
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.5f }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = background@{
            val direction = dismissState.dismissDirection
            if (direction == SwipeToDismissBoxValue.Settled) return@background
            // Show visual feedback based on swipe direction (immediately visible)
            // Action only triggers when threshold is crossed
            val color by animateColorAsState(
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> if (game.played) Color(0xFFFF9800) else Color(0xFF4CAF50) // Orange for unmark, Green for mark played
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
                    SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                    else -> Alignment.Center
                }
            ) {
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                if (game.played) Icons.Default.RadioButtonUnchecked else Icons.Default.CheckCircle,
                                contentDescription = if (game.played) "Mark as unplayed" else "Mark as played",
                                tint = Color.White
                            )
                            Text(
                                if (game.played) "Unplayed" else "Played",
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
                    SwipeToDismissBoxValue.Settled -> { /* Nothing to show */ }
                }
            }
        },
        content = {
            GameListItem(
                game = game,
                tags = tags,
                playCount = playCount,
                onClick = onClick,
                activePlayerCountFilter = activePlayerCountFilter
            )
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameListItem(
    game: Game,
    tags: List<Tag>,
    playCount: Int = 0,
    onClick: () -> Unit,
    activePlayerCountFilter: Int? = null
) {
    // Highlight if this game is "best" for the filtered player count:
    // - bestPlayerCount matches the filter, OR
    // - game only supports exactly that player count (e.g., a 2-player-only game when filtering for 2)
    val isBestForFilter = activePlayerCountFilter != null && (
        game.bestPlayerCount == activePlayerCountFilter ||
        (game.minPlayers == activePlayerCountFilter && game.maxPlayers == activePlayerCountFilter)
    )

    PreviewableGameCard(
        game = game,
        onClick = onClick,
        colors = if (isBestForFilter) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
            )
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Enhanced Thumbnail - larger with gradient overlay possibility
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(16.dp))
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
                            modifier = Modifier.size(36.dp),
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

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (game.isExpansion) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.secondaryContainer,
                                    RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "EXP",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Star rating row + lent out info
                if (game.myRating != null || game.lentToPersonName != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Rating
                        game.myRating?.let { rating ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StarRating(
                                    rating = rating,
                                    starSize = 14.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "$rating/10",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Lent out info (right after rating)
                        game.lentToPersonName?.let { personName ->
                            Text(
                                text = "@ $personName",
                                style = MaterialTheme.typography.bodySmall,
                                color = CategoryTeal
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                // Player count and badges row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    game.playerCountDisplay?.let { playerCount ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Group,
                                contentDescription = "Players",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = playerCount,
                                style = MaterialTheme.typography.labelSmall,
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
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = time,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (game.played) {
                        PlayedBadge(
                            lastPlayedDisplay = if (game.lastPlayedAt != null) game.lastPlayedDisplay else null
                        )
                    }
                    game.bggRating?.let { rating ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = "BGG Rating",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${"%.1f".format(rating)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Tags row
                if (tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        tags.take(3).forEach { tag ->
                            TagChip(tag = tag)
                        }
                        if (tags.size > 3) {
                            Text(
                                text = "+${tags.size - 3}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
