package ch.sbebe.boardgames.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigationevent.NavigationEvent
import ch.sbebe.boardgames.ui.detail.GameDetailScreen
import ch.sbebe.boardgames.ui.inventory.InventoryScreen
import ch.sbebe.boardgames.ui.scan.CameraScreen
import ch.sbebe.boardgames.ui.scan.ScanResultsScreen
import ch.sbebe.boardgames.ui.history.PlayHistoryScreen
import ch.sbebe.boardgames.ui.settings.DataQualityScreen
import ch.sbebe.boardgames.ui.settings.SettingsScreen
import ch.sbebe.boardgames.ui.stats.StatsScreen
import ch.sbebe.boardgames.ui.seenelsewhere.SeenElsewhereScreen
import ch.sbebe.boardgames.ui.wishlist.WishlistScreen

sealed class Screen(val route: String) {
    data object Main : Screen("main")
    data object Inventory : Screen("inventory")
    data object GameDetail : Screen("game/{gameId}?isWishlist={isWishlist}&isSeenElsewhere={isSeenElsewhere}") {
        fun createRoute(gameId: String, isWishlist: Boolean = false, isSeenElsewhere: Boolean = false) =
            "game/$gameId?isWishlist=$isWishlist&isSeenElsewhere=$isSeenElsewhere"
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
    data object PlayHistory : Screen("play-history")
    data object Wishlist : Screen("wishlist")
    data object SeenElsewhere : Screen("seen-elsewhere")
}

private const val SCREEN_SLIDE_MS = 220

// The gesture provides the progress, so keep the slide linear and follow the physical edge.
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.slideBack(edge: Int): ExitTransition {
    val direction = when (edge) {
        NavigationEvent.EDGE_LEFT -> SlideDirection.Right
        NavigationEvent.EDGE_RIGHT -> SlideDirection.Left
        else -> SlideDirection.End
    }
    return slideOutOfContainer(direction, tween(SCREEN_SLIDE_MS, easing = LinearEasing))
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
        startDestination = Screen.Main.route,
        // Only the top screen moves. Keep the previous screen visible underneath.
        enterTransition = { slideIntoContainer(SlideDirection.Start, tween(SCREEN_SLIDE_MS)) },
        exitTransition = { ExitTransition.KeepUntilTransitionsFinished },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { slideOutOfContainer(SlideDirection.End, tween(SCREEN_SLIDE_MS)) },
        predictivePopEnterTransition = { EnterTransition.None },
        predictivePopExitTransition = { edge -> slideBack(edge) }
    ) {
        // Main screen with bottom navigation
        composable(Screen.Main.route) {
            MainScreen(
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                },
                onNavigateToGameDetail = { gameId, isWishlist, isSeenElsewhere ->
                    navController.navigate(Screen.GameDetail.createRoute(gameId, isWishlist, isSeenElsewhere))
                },
                onNavigateToCamera = { targetList ->
                    navController.navigate(Screen.Camera.createRoute(targetList))
                },
                onNavigateToPlayHistory = {
                    navController.navigate(Screen.PlayHistory.route)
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
                onSeenElsewhereClick = {
                    navController.navigate(Screen.SeenElsewhere.route)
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
                navArgument("isSeenElsewhere") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val isWishlist = backStackEntry.arguments?.getBoolean("isWishlist") ?: false
            val isSeenElsewhere = backStackEntry.arguments?.getBoolean("isSeenElsewhere") ?: false
            GameDetailScreen(
                onBggSettings = { navController.navigate(Screen.Settings.route) },
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToGame = { gameId ->
                    navController.navigate(Screen.GameDetail.createRoute(gameId))
                },
                onNavigateToPlayHistory = {
                    if (navController.previousBackStackEntry?.destination?.route == Screen.PlayHistory.route) {
                        navController.popBackStack()
                    } else {
                        navController.navigate(Screen.PlayHistory.route)
                    }
                },
                isWishlistMode = isWishlist,
                isSeenElsewhereMode = isSeenElsewhere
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
                },
                onNavigateToPlayHistory = {
                    navController.navigate(Screen.PlayHistory.route)
                }
            )
        }

        composable(Screen.PlayHistory.route) {
            PlayHistoryScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onGameClick = { gameId ->
                    navController.navigate(Screen.GameDetail.createRoute(gameId))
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

        composable(Screen.SeenElsewhere.route) {
            SeenElsewhereScreen(
                onGameClick = { gameId ->
                    navController.navigate(Screen.GameDetail.createRoute(gameId, isSeenElsewhere = true))
                },
                onAddClick = {
                    navController.navigate(Screen.GameDetail.createRoute("new", isSeenElsewhere = true))
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
