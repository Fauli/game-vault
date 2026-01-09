package ch.sbebe.boardgames.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ch.sbebe.boardgames.ui.detail.GameDetailScreen
import ch.sbebe.boardgames.ui.inventory.InventoryScreen
import ch.sbebe.boardgames.ui.scan.CameraScreen
import ch.sbebe.boardgames.ui.scan.ScanResultsScreen
import ch.sbebe.boardgames.ui.settings.SettingsScreen
import ch.sbebe.boardgames.ui.stats.StatsScreen
import ch.sbebe.boardgames.ui.wishlist.WishlistScreen

sealed class Screen(val route: String) {
    data object Inventory : Screen("inventory")
    data object GameDetail : Screen("game/{gameId}?isWishlist={isWishlist}") {
        fun createRoute(gameId: String, isWishlist: Boolean = false) = "game/$gameId?isWishlist=$isWishlist"
    }
    data object Camera : Screen("camera")
    data object ScanResults : Screen("scan-results/{sessionId}") {
        fun createRoute(sessionId: String) = "scan-results/$sessionId"
    }
    data object Settings : Screen("settings")
    data object Stats : Screen("stats")
    data object Wishlist : Screen("wishlist")
}

@Composable
fun NavGraph(
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Inventory.route
    ) {
        composable(Screen.Inventory.route) {
            InventoryScreen(
                onGameClick = { gameId ->
                    navController.navigate(Screen.GameDetail.createRoute(gameId))
                },
                onAddClick = {
                    navController.navigate(Screen.GameDetail.createRoute("new"))
                },
                onScanClick = {
                    navController.navigate(Screen.Camera.route)
                },
                onSettingsClick = {
                    navController.navigate(Screen.Settings.route)
                },
                onStatsClick = {
                    navController.navigate(Screen.Stats.route)
                },
                onWishlistClick = {
                    navController.navigate(Screen.Wishlist.route)
                }
            )
        }

        composable(
            route = Screen.GameDetail.route,
            arguments = listOf(
                navArgument("gameId") {
                    type = NavType.StringType
                },
                navArgument("isWishlist") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val isWishlist = backStackEntry.arguments?.getBoolean("isWishlist") ?: false
            GameDetailScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                isWishlistMode = isWishlist
            )
        }

        composable(Screen.Camera.route) {
            CameraScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onCaptureComplete = { sessionId ->
                    navController.navigate(Screen.ScanResults.createRoute(sessionId)) {
                        popUpTo(Screen.Camera.route) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Screen.ScanResults.route,
            arguments = listOf(
                navArgument("sessionId") {
                    type = NavType.StringType
                }
            )
        ) {
            ScanResultsScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onComplete = {
                    navController.navigate(Screen.Inventory.route) {
                        popUpTo(Screen.Inventory.route) { inclusive = true }
                    }
                },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                },
                onRetakePhoto = {
                    navController.navigate(Screen.Camera.route) {
                        popUpTo(Screen.Inventory.route)
                    }
                }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Stats.route) {
            StatsScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Wishlist.route) {
            WishlistScreen(
                onGameClick = { gameId ->
                    navController.navigate(Screen.GameDetail.createRoute(gameId, isWishlist = true))
                },
                onAddClick = {
                    navController.navigate(Screen.GameDetail.createRoute("new", isWishlist = true))
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
