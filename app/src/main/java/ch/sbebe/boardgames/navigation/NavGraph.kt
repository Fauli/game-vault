package ch.sbebe.boardgames.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import ch.sbebe.boardgames.ui.settings.DataQualityScreen
import ch.sbebe.boardgames.ui.settings.SettingsScreen
import ch.sbebe.boardgames.ui.stats.StatsScreen
import ch.sbebe.boardgames.ui.playedelsewhere.PlayedElsewhereScreen
import ch.sbebe.boardgames.ui.wishlist.WishlistScreen

sealed class Screen(val route: String) {
    data object Main : Screen("main")
    data object Inventory : Screen("inventory")
    data object GameDetail : Screen("game/{gameId}?isWishlist={isWishlist}&isPlayedElsewhere={isPlayedElsewhere}") {
        fun createRoute(gameId: String, isWishlist: Boolean = false, isPlayedElsewhere: Boolean = false) =
            "game/$gameId?isWishlist=$isWishlist&isPlayedElsewhere=$isPlayedElsewhere"
    }
    data object Camera : Screen("camera?targetList={targetList}") {
        fun createRoute(targetList: String = "inventory") = "camera?targetList=$targetList"
    }
    data object ScanResults : Screen("scan-results/{sessionId}?targetList={targetList}") {
        fun createRoute(sessionId: String, targetList: String = "inventory") = "scan-results/$sessionId?targetList=$targetList"
    }
    data object Settings : Screen("settings")
    data object DataQuality : Screen("data-quality")
    data object Stats : Screen("stats")
    data object Wishlist : Screen("wishlist")
    data object PlayedElsewhere : Screen("played-elsewhere")
}

@Composable
fun NavGraph(
    navController: NavHostController = rememberNavController(),
    deepLinkGameId: String? = null
) {
    // Handle deep link from widget
    LaunchedEffect(deepLinkGameId) {
        deepLinkGameId?.let { gameId ->
            if (gameId.isNotBlank()) {
                navController.navigate(Screen.GameDetail.createRoute(gameId))
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Screen.Main.route
    ) {
        // Main screen with bottom navigation
        composable(Screen.Main.route) {
            MainScreen(
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                },
                onNavigateToGameDetail = { gameId, isWishlist, isPlayedElsewhere ->
                    navController.navigate(Screen.GameDetail.createRoute(gameId, isWishlist, isPlayedElsewhere))
                },
                onNavigateToCamera = { targetList ->
                    navController.navigate(Screen.Camera.createRoute(targetList))
                }
            )
        }

        // Legacy Inventory route (for backward compatibility with scan flow)
        composable(Screen.Inventory.route) {
            InventoryScreen(
                onGameClick = { gameId ->
                    navController.navigate(Screen.GameDetail.createRoute(gameId))
                },
                onAddClick = {
                    navController.navigate(Screen.GameDetail.createRoute("new"))
                },
                onScanClick = {
                    navController.navigate(Screen.Camera.createRoute("inventory"))
                },
                onSettingsClick = {
                    navController.navigate(Screen.Settings.route)
                },
                onStatsClick = {
                    navController.navigate(Screen.Stats.route)
                },
                onWishlistClick = {
                    navController.navigate(Screen.Wishlist.route)
                },
                onPlayedElsewhereClick = {
                    navController.navigate(Screen.PlayedElsewhere.route)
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
                },
                navArgument("isPlayedElsewhere") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val isWishlist = backStackEntry.arguments?.getBoolean("isWishlist") ?: false
            val isPlayedElsewhere = backStackEntry.arguments?.getBoolean("isPlayedElsewhere") ?: false
            GameDetailScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToGame = { gameId ->
                    navController.navigate(Screen.GameDetail.createRoute(gameId))
                },
                isWishlistMode = isWishlist,
                isPlayedElsewhereMode = isPlayedElsewhere
            )
        }

        composable(
            route = Screen.Camera.route,
            arguments = listOf(
                navArgument("targetList") {
                    type = NavType.StringType
                    defaultValue = "inventory"
                }
            )
        ) { backStackEntry ->
            val targetList = backStackEntry.arguments?.getString("targetList") ?: "inventory"
            CameraScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onCaptureComplete = { sessionId ->
                    navController.navigate(Screen.ScanResults.createRoute(sessionId, targetList)) {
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
                },
                navArgument("targetList") {
                    type = NavType.StringType
                    defaultValue = "inventory"
                }
            )
        ) { backStackEntry ->
            val targetList = backStackEntry.arguments?.getString("targetList") ?: "inventory"
            ScanResultsScreen(
                targetList = targetList,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onComplete = {
                    // Navigate back to main screen after scan completion
                    navController.navigate(Screen.Main.route) {
                        popUpTo(Screen.Main.route) { inclusive = true }
                    }
                },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                },
                onRetakePhoto = {
                    navController.navigate(Screen.Camera.createRoute(targetList)) {
                        popUpTo(Screen.Main.route)
                    }
                }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToDataQuality = {
                    navController.navigate(Screen.DataQuality.route)
                }
            )
        }

        composable(Screen.DataQuality.route) {
            DataQualityScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onGameClick = { gameId ->
                    navController.navigate(Screen.GameDetail.createRoute(gameId))
                }
            )
        }

        // Legacy routes for backward compatibility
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

        composable(Screen.PlayedElsewhere.route) {
            PlayedElsewhereScreen(
                onGameClick = { gameId ->
                    navController.navigate(Screen.GameDetail.createRoute(gameId, isPlayedElsewhere = true))
                },
                onAddClick = {
                    navController.navigate(Screen.GameDetail.createRoute("new", isPlayedElsewhere = true))
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
