package ch.sbebe.boardgames.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ch.sbebe.boardgames.R
import ch.sbebe.boardgames.ui.discover.DiscoverContent
import ch.sbebe.boardgames.ui.inventory.InventoryContent
import ch.sbebe.boardgames.ui.inventory.InventoryViewModel
import ch.sbebe.boardgames.ui.inventory.SortOrder
import ch.sbebe.boardgames.ui.seenelsewhere.SeenElsewhereContent
import ch.sbebe.boardgames.ui.seenelsewhere.SeenElsewhereSortOrder
import ch.sbebe.boardgames.ui.seenelsewhere.SeenElsewhereViewModel
import ch.sbebe.boardgames.ui.stats.StatsContent
import ch.sbebe.boardgames.ui.wishlist.WishlistContent
import ch.sbebe.boardgames.ui.wishlist.WishlistSortOrder
import ch.sbebe.boardgames.ui.wishlist.WishlistViewModel

/**
 * Main screen with bottom navigation bar containing 5 tabs.
 *
 * Architecture:
 * - ViewModels own all screen state (sort order, filters, etc.)
 * - MainScreen reads from ViewModels to display TopAppBar
 * - No state syncing needed - unidirectional data flow
 * - Each tab's content is a thin wrapper around its ViewModel
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onNavigateToSettings: () -> Unit,
    onNavigateToGameDetail: (gameId: String, isWishlist: Boolean, isSeenElsewhere: Boolean) -> Unit,
    onNavigateToCamera: (targetList: String) -> Unit,
    onNavigateToPlayHistory: () -> Unit = {}
) {
    val tabNavController = rememberNavController()
    val navBackStackEntry by tabNavController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val currentTab = BottomNavItem.fromRoute(currentRoute) ?: BottomNavItem.Inventory

    // Get ViewModels - they own the state, we just read from them for TopAppBar
    // These are scoped to the NavBackStackEntry, so they persist across recompositions
    val inventoryViewModel: InventoryViewModel = hiltViewModel()
    val wishlistViewModel: WishlistViewModel = hiltViewModel()
    val seenElsewhereViewModel: SeenElsewhereViewModel = hiltViewModel()
    // Keep Discover scoped to this screen, but create its network clients only on first use.
    val mainOwner = checkNotNull(LocalViewModelStoreOwner.current)

    // Read state from ViewModels for TopAppBar display
    val inventorySortOrder by inventoryViewModel.sortOrder.collectAsState()
    val wishlistSortOrder by wishlistViewModel.sortOrder.collectAsState()
    val seenElsewhereSortOrder by seenElsewhereViewModel.sortOrder.collectAsState()

    // Local UI state for dropdown menus (transient, doesn't need to survive config changes)
    var showSortMenu by remember { mutableStateOf(false) }
    var showPresets by remember { mutableStateOf(false) }
    if (showPresets) {
        ch.sbebe.boardgames.ui.inventory.SavedFiltersDialog(inventoryViewModel) { showPresets = false }
    }

    Scaffold(
        topBar = {
            when (currentTab) {
                BottomNavItem.Inventory -> {
                    InventoryTopAppBar(
                        sortOrder = inventorySortOrder,
                        showSortMenu = showSortMenu,
                        onShowSortMenuChange = { showSortMenu = it },
                        onSortOrderChange = { inventoryViewModel.onSortOrderChange(it) },
                        onPresets = { showPresets = true },
                        onRandomGame = { inventoryViewModel.openGameNight() },
                        onSettings = onNavigateToSettings
                    )
                }
                BottomNavItem.Wishlist -> {
                    SortableTopAppBar(
                        title = "Wishlist",
                        sortOrder = wishlistSortOrder,
                        sortOptions = WishlistSortOrder.entries,
                        showSortMenu = showSortMenu,
                        onShowSortMenuChange = { showSortMenu = it },
                        onSortOrderChange = { wishlistViewModel.onSortOrderChange(it) },
                        onSettings = onNavigateToSettings
                    )
                }
                BottomNavItem.SeenElsewhere -> {
                    SortableTopAppBar(
                        title = "Seen Elsewhere",
                        sortOrder = seenElsewhereSortOrder,
                        sortOptions = SeenElsewhereSortOrder.entries,
                        showSortMenu = showSortMenu,
                        onShowSortMenuChange = { showSortMenu = it },
                        onSortOrderChange = { seenElsewhereViewModel.onSortOrderChange(it) },
                        onSettings = onNavigateToSettings
                    )
                }
                BottomNavItem.Discover -> {
                    TopAppBar(
                        title = { LogoTitle("Discover") },
                        actions = {
                            IconButton(onClick = onNavigateToSettings) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings")
                            }
                        }
                    )
                }
                BottomNavItem.Stats -> {
                    TopAppBar(
                        title = { LogoTitle("Collection Stats") },
                        actions = {
                            IconButton(onClick = onNavigateToSettings) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings")
                            }
                        }
                    )
                }
            }
        },
        bottomBar = {
            val compact = compactNavigation()
            NavigationBar {
                BottomNavItem.entries.forEach { item ->
                    val isSelected = currentTab == item
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            if (!isSelected) {
                                // Close any open dropdown when switching tabs
                                showSortMenu = false
                                tabNavController.navigate(item.route) {
                                    popUpTo(tabNavController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.icon,
                                contentDescription = item.label
                            )
                        },
                        label = {
                            val label = if (!compact) item.label else when (item) {
                                BottomNavItem.Inventory -> "Games"
                                BottomNavItem.Discover -> "Picks"
                                BottomNavItem.Wishlist -> "Wishes"
                                else -> item.label
                            }
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    )
                }
            }
        },
        floatingActionButton = {
            when (currentTab) {
                BottomNavItem.Inventory -> {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        FloatingActionButton(
                            onClick = { onNavigateToGameDetail("new", false, false) }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add game")
                        }
                        ExtendedFloatingActionButton(
                            onClick = { onNavigateToCamera("inventory") },
                            icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                            text = { Text("Scan") }
                        )
                    }
                }
                BottomNavItem.Wishlist -> {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        FloatingActionButton(
                            onClick = { onNavigateToGameDetail("new", true, false) }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add to wishlist")
                        }
                        ExtendedFloatingActionButton(
                            onClick = { onNavigateToCamera("wishlist") },
                            icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                            text = { Text("Scan") }
                        )
                    }
                }
                BottomNavItem.SeenElsewhere -> {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        FloatingActionButton(
                            onClick = { onNavigateToGameDetail("new", false, true) }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add seen game")
                        }
                        ExtendedFloatingActionButton(
                            onClick = { onNavigateToCamera("seen-elsewhere") },
                            icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                            text = { Text("Scan") }
                        )
                    }
                }
                BottomNavItem.Discover -> {
                    // No FAB for Discover - pull to refresh is used instead
                }
                BottomNavItem.Stats -> {
                    // No FAB for Stats
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = tabNavController,
            startDestination = BottomNavItem.Inventory.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
            predictivePopEnterTransition = { EnterTransition.None },
            predictivePopExitTransition = { edge -> slideBack(edge) }
        ) {
            tab(BottomNavItem.Inventory) {
                InventoryContent(
                    onGameClick = { gameId -> onNavigateToGameDetail(gameId, false, false) },
                    viewModel = inventoryViewModel
                )
            }
            tab(BottomNavItem.Wishlist) {
                WishlistContent(
                    onGameClick = { gameId -> onNavigateToGameDetail(gameId, true, false) },
                    viewModel = wishlistViewModel
                )
            }
            tab(BottomNavItem.SeenElsewhere) {
                SeenElsewhereContent(
                    onGameClick = { gameId -> onNavigateToGameDetail(gameId, false, true) },
                    viewModel = seenElsewhereViewModel
                )
            }
            tab(BottomNavItem.Discover) {
                DiscoverContent(
                    viewModel = hiltViewModel(mainOwner)
                )
            }
            tab(BottomNavItem.Stats) {
                StatsContent(onNavigateToPlayHistory = onNavigateToPlayHistory)
            }
        }
    }
}

// Both tabs are composed during a back swipe. The shared Scaffold paints behind both.
private fun NavGraphBuilder.tab(item: BottomNavItem, content: @Composable () -> Unit) {
    composable(item.route) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            content()
        }
    }
}

/**
 * TopAppBar for the Inventory tab with logo, sort, random game, and settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InventoryTopAppBar(
    sortOrder: SortOrder,
    showSortMenu: Boolean,
    onShowSortMenuChange: (Boolean) -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onPresets: () -> Unit,
    onRandomGame: () -> Unit,
    onSettings: () -> Unit
) {
    TopAppBar(
        title = { LogoTitle("Game Vault") },
        actions = {
            SortDropdown(
                currentSort = sortOrder,
                sortOptions = SortOrder.entries,
                expanded = showSortMenu,
                onExpandedChange = onShowSortMenuChange,
                onPresets = onPresets,
                onSortSelected = onSortOrderChange
            )
            IconButton(onClick = onRandomGame) {
                Icon(Icons.Default.Casino, contentDescription = "Game Night")
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        }
    )
}

/**
 * Generic TopAppBar with sort dropdown for list screens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SortableTopAppBar(
    title: String,
    sortOrder: T,
    sortOptions: List<T>,
    showSortMenu: Boolean,
    onShowSortMenuChange: (Boolean) -> Unit,
    onSortOrderChange: (T) -> Unit,
    onSettings: () -> Unit
) where T : Enum<T>, T : LabeledSortOrder {
    TopAppBar(
        title = { LogoTitle(title) },
        actions = {
            SortDropdown(
                currentSort = sortOrder,
                sortOptions = sortOptions,
                expanded = showSortMenu,
                onExpandedChange = onShowSortMenuChange,
                onSortSelected = onSortOrderChange
            )
            IconButton(onClick = onSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        }
    )
}

/**
 * Reusable title with logo for all top app bars.
 */
@Composable
private fun compactNavigation(): Boolean =
    LocalWindowInfo.current.containerDpSize.width < 340.dp * LocalDensity.current.fontScale

@Composable
private fun LogoTitle(title: String) {
    if (compactNavigation()) {
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.top_left_logo),
            contentDescription = "GameVault logo",
            modifier = Modifier.size(40.dp)
        )
        Text(title)
    }
}

/**
 * Reusable sort dropdown component.
 */
@Composable
private fun <T> SortDropdown(
    currentSort: T,
    sortOptions: List<T>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onPresets: (() -> Unit)? = null,
    onSortSelected: (T) -> Unit
) where T : Enum<T>, T : LabeledSortOrder {
    Box {
        IconButton(onClick = { onExpandedChange(true) }) {
            Icon(Icons.Default.FilterList, contentDescription = "Sort")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) }
        ) {
            if (onPresets != null) {
                DropdownMenuItem(text = { Text("Saved filters") }, onClick = {
                    onExpandedChange(false)
                    onPresets()
                })
            }
            sortOptions.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onSortSelected(option)
                        onExpandedChange(false)
                    },
                    trailingIcon = {
                        if (currentSort == option) {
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

/**
 * Interface for sort order enums that have a display label.
 */
interface LabeledSortOrder {
    val label: String
}
