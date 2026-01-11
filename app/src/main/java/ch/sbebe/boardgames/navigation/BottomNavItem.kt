package ch.sbebe.boardgames.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Enum defining the bottom navigation tabs.
 *
 * Using enum instead of sealed class avoids initialization order issues
 * that can occur with `data object` members in sealed classes.
 */
enum class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    Inventory(
        route = "tab/inventory",
        label = "Collection",
        icon = Icons.Outlined.Home,
        selectedIcon = Icons.Filled.Home
    ),
    Wishlist(
        route = "tab/wishlist",
        label = "Wishlist",
        icon = Icons.Outlined.Bookmark,
        selectedIcon = Icons.Filled.Bookmark
    ),
    PlayedElsewhere(
        route = "tab/played",
        label = "Played",
        icon = Icons.Outlined.People,
        selectedIcon = Icons.Filled.People
    ),
    Discover(
        route = "tab/discover",
        label = "Discover",
        icon = Icons.Outlined.Explore,
        selectedIcon = Icons.Filled.Explore
    ),
    Stats(
        route = "tab/stats",
        label = "Stats",
        icon = Icons.Outlined.BarChart,
        selectedIcon = Icons.Filled.BarChart
    );

    companion object {
        /**
         * Find a BottomNavItem by its route string.
         * Returns null if no match found.
         */
        fun fromRoute(route: String?): BottomNavItem? {
            return entries.find { it.route == route }
        }
    }
}
