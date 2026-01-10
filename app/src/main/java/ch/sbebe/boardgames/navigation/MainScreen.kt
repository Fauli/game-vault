package ch.sbebe.boardgames.navigation

import androidx.compose.foundation.Image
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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ch.sbebe.boardgames.R
import ch.sbebe.boardgames.ui.inventory.InventoryContent
import ch.sbebe.boardgames.ui.inventory.SortOrder
import ch.sbebe.boardgames.ui.playedelsewhere.PlayedElsewhereContent
import ch.sbebe.boardgames.ui.playedelsewhere.PlayedElsewhereSortOrder
import ch.sbebe.boardgames.ui.stats.StatsContent
import ch.sbebe.boardgames.ui.wishlist.WishlistContent
import ch.sbebe.boardgames.ui.wishlist.WishlistSortOrder

/**
 * Main screen with bottom navigation bar containing 4 tabs:
 * - Collection (Inventory)
 * - Wishlist
 * - Played (Played Elsewhere)
 * - Stats
 *
 * This screen manages:
 * - Tab navigation with state preservation
 * - Dynamic TopAppBar content per tab
 * - Tab-specific FABs
 * - Sort state for each list tab
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onNavigateToSettings: () -> Unit,
    onNavigateToGameDetail: (gameId: String, isWishlist: Boolean, isPlayedElsewhere: Boolean) -> Unit,
    onNavigateToCamera: () -> Unit
) {
    val tabNavController = rememberNavController()
    val navBackStackEntry by tabNavController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Sort menu visibility states
    var showInventorySortMenu by rememberSaveable { mutableStateOf(false) }
    var showWishlistSortMenu by rememberSaveable { mutableStateOf(false) }
    var showPlayedSortMenu by rememberSaveable { mutableStateOf(false) }

    // Sort order state - owned by MainScreen, passed to content composables
    var inventorySortOrder by rememberSaveable { mutableStateOf(SortOrder.ALPHABETICAL) }
    var wishlistSortOrder by rememberSaveable { mutableStateOf(WishlistSortOrder.ALPHABETICAL) }
    var playedSortOrder by rememberSaveable { mutableStateOf(PlayedElsewhereSortOrder.ALPHABETICAL) }

    // Random game suggestion trigger - incrementing this triggers a new random suggestion
    var triggerRandomGame by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            // Determine which TopAppBar to show based on current tab
            // Default to Inventory TopAppBar if route is null (during initial composition)
            when (currentRoute) {
                BottomNavItem.Inventory.route -> {
                    InventoryTopAppBar(
                        showSortMenu = showInventorySortMenu,
                        onShowSortMenuChange = { showInventorySortMenu = it },
                        sortOrder = inventorySortOrder,
                        onSortOrderChange = { inventorySortOrder = it },
                        onRandomGame = { triggerRandomGame++ },
                        onSettings = onNavigateToSettings
                    )
                }
                BottomNavItem.Wishlist.route -> {
                    WishlistTopAppBar(
                        showSortMenu = showWishlistSortMenu,
                        onShowSortMenuChange = { showWishlistSortMenu = it },
                        sortOrder = wishlistSortOrder,
                        onSortOrderChange = { wishlistSortOrder = it }
                    )
                }
                BottomNavItem.PlayedElsewhere.route -> {
                    PlayedElsewhereTopAppBar(
                        showSortMenu = showPlayedSortMenu,
                        onShowSortMenuChange = { showPlayedSortMenu = it },
                        sortOrder = playedSortOrder,
                        onSortOrderChange = { playedSortOrder = it }
                    )
                }
                BottomNavItem.Stats.route -> {
                    TopAppBar(title = { Text("Collection Stats") })
                }
                else -> {
                    // Default/loading state - show inventory bar
                    InventoryTopAppBar(
                        showSortMenu = showInventorySortMenu,
                        onShowSortMenuChange = { showInventorySortMenu = it },
                        sortOrder = inventorySortOrder,
                        onSortOrderChange = { inventorySortOrder = it },
                        onRandomGame = { triggerRandomGame++ },
                        onSettings = onNavigateToSettings
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar {
                BottomNavItem.items.forEach { item ->
                    val isSelected = currentRoute == item.route
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            if (!isSelected) {
                                tabNavController.navigate(item.route) {
                                    // Pop up to the start destination to avoid building up a large stack
                                    popUpTo(tabNavController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    // Avoid multiple copies of the same destination
                                    launchSingleTop = true
                                    // Restore state when navigating back to a previously selected tab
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
                        label = { Text(item.label) }
                    )
                }
            }
        },
        floatingActionButton = {
            when (currentRoute) {
                BottomNavItem.Inventory.route -> {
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
                            onClick = onNavigateToCamera,
                            icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                            text = { Text("Scan") }
                        )
                    }
                }
                BottomNavItem.Wishlist.route -> {
                    FloatingActionButton(
                        onClick = { onNavigateToGameDetail("new", true, false) }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add to wishlist")
                    }
                }
                BottomNavItem.PlayedElsewhere.route -> {
                    FloatingActionButton(
                        onClick = { onNavigateToGameDetail("new", false, true) }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add played game")
                    }
                }
                // No FAB for Stats or other routes
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = tabNavController,
            startDestination = BottomNavItem.Inventory.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(BottomNavItem.Inventory.route) {
                InventoryContent(
                    onGameClick = { gameId -> onNavigateToGameDetail(gameId, false, false) },
                    sortOrder = inventorySortOrder,
                    onSortOrderChanged = { inventorySortOrder = it },
                    triggerRandomGame = triggerRandomGame
                )
            }
            composable(BottomNavItem.Wishlist.route) {
                WishlistContent(
                    onGameClick = { gameId -> onNavigateToGameDetail(gameId, true, false) },
                    sortOrder = wishlistSortOrder,
                    onSortOrderChanged = { wishlistSortOrder = it }
                )
            }
            composable(BottomNavItem.PlayedElsewhere.route) {
                PlayedElsewhereContent(
                    onGameClick = { gameId -> onNavigateToGameDetail(gameId, false, true) },
                    sortOrder = playedSortOrder,
                    onSortOrderChanged = { playedSortOrder = it }
                )
            }
            composable(BottomNavItem.Stats.route) {
                StatsContent()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InventoryTopAppBar(
    showSortMenu: Boolean,
    onShowSortMenuChange: (Boolean) -> Unit,
    sortOrder: SortOrder,
    onSortOrderChange: (SortOrder) -> Unit,
    onRandomGame: () -> Unit,
    onSettings: () -> Unit
) {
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
            // Sort dropdown
            Box {
                IconButton(onClick = { onShowSortMenuChange(true) }) {
                    Icon(Icons.Default.FilterList, contentDescription = "Sort")
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { onShowSortMenuChange(false) }
                ) {
                    SortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(order.label) },
                            onClick = {
                                onSortOrderChange(order)
                                onShowSortMenuChange(false)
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
            // Random game button
            IconButton(onClick = onRandomGame) {
                Icon(Icons.Default.Casino, contentDescription = "Suggest a game")
            }
            // Settings button
            IconButton(onClick = onSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WishlistTopAppBar(
    showSortMenu: Boolean,
    onShowSortMenuChange: (Boolean) -> Unit,
    sortOrder: WishlistSortOrder,
    onSortOrderChange: (WishlistSortOrder) -> Unit
) {
    TopAppBar(
        title = { Text("Wishlist") },
        actions = {
            Box {
                IconButton(onClick = { onShowSortMenuChange(true) }) {
                    Icon(Icons.Default.FilterList, contentDescription = "Sort")
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { onShowSortMenuChange(false) }
                ) {
                    WishlistSortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(order.label) },
                            onClick = {
                                onSortOrderChange(order)
                                onShowSortMenuChange(false)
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayedElsewhereTopAppBar(
    showSortMenu: Boolean,
    onShowSortMenuChange: (Boolean) -> Unit,
    sortOrder: PlayedElsewhereSortOrder,
    onSortOrderChange: (PlayedElsewhereSortOrder) -> Unit
) {
    TopAppBar(
        title = { Text("Played Elsewhere") },
        actions = {
            Box {
                IconButton(onClick = { onShowSortMenuChange(true) }) {
                    Icon(Icons.Default.FilterList, contentDescription = "Sort")
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { onShowSortMenuChange(false) }
                ) {
                    PlayedElsewhereSortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(order.label) },
                            onClick = {
                                onSortOrderChange(order)
                                onShowSortMenuChange(false)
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
}
