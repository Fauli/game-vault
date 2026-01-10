package ch.sbebe.boardgames.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.ui.graphics.vector.ImageVector

sealed class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    data object Inventory : BottomNavItem(
        route = "tab/inventory",
        label = "Collection",
        icon = Icons.Outlined.Home,
        selectedIcon = Icons.Filled.Home
    )

    data object Wishlist : BottomNavItem(
        route = "tab/wishlist",
        label = "Wishlist",
        icon = Icons.Outlined.Bookmark,
        selectedIcon = Icons.Filled.Bookmark
    )

    data object PlayedElsewhere : BottomNavItem(
        route = "tab/played",
        label = "Played",
        icon = Icons.Outlined.People,
        selectedIcon = Icons.Filled.People
    )

    data object Stats : BottomNavItem(
        route = "tab/stats",
        label = "Stats",
        icon = Icons.Outlined.BarChart,
        selectedIcon = Icons.Filled.BarChart
    )

    companion object {
        // Use lazy initialization to ensure data objects are fully initialized before access
        val items: List<BottomNavItem> by lazy {
            listOf(Inventory, Wishlist, PlayedElsewhere, Stats)
        }
    }
}
