package ch.sbebe.boardgames

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.navigation.NavGraph
import ch.sbebe.boardgames.ui.theme.GameVaultTheme
import ch.sbebe.boardgames.ui.theme.ThemeViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val themeViewModel: ThemeViewModel by viewModels()

    @Inject
    lateinit var gameRepository: GameRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Cleanup orphaned photos and download missing BGG images on app start (runs in background)
        lifecycleScope.launch(Dispatchers.IO) {
            gameRepository.cleanupOrphanedPhotos()
            gameRepository.downloadMissingBggImages()
        }

        // Handle widget deep link (boardgamevault://game/{gameId})
        val deepLinkGameId = intent?.data?.lastPathSegment

        setContent {
            val themeMode by themeViewModel.themeMode.collectAsState()
            GameVaultTheme(themeMode = themeMode) {
                NavGraph(deepLinkGameId = deepLinkGameId)
            }
        }
    }
}
