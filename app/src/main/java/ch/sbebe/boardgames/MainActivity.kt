package ch.sbebe.boardgames

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ch.sbebe.boardgames.data.backup.UpgradeBackupException
import ch.sbebe.boardgames.data.local.AppDatabase
import ch.sbebe.boardgames.ui.settings.UpgradeBackupButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.navigation.NavGraph
import ch.sbebe.boardgames.ui.theme.GameVaultTheme
import ch.sbebe.boardgames.ui.theme.ThemeViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val themeViewModel: ThemeViewModel by viewModels()

    @Inject
    lateinit var gameRepository: GameRepository

    @Inject
    lateinit var database: AppDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Handle widget deep link (boardgamevault://game/{gameId})
        val deepLinkGameId = intent?.data?.lastPathSegment

        setContent {
            val themeMode by themeViewModel.themeMode.collectAsState()
            GameVaultTheme(themeMode = themeMode) {
                var attempt by remember { mutableIntStateOf(0) }
                var ready by remember { mutableStateOf(false) }
                var failure by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(attempt) {
                    try {
                        withContext(Dispatchers.IO) { database.openHelper.writableDatabase }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        val backupFailed = generateSequence<Throwable>(error) { it.cause }
                            .any { it is UpgradeBackupException }
                        failure = if (backupFailed) {
                            "Couldn’t save and verify a backup. The database upgrade was stopped. Check free storage and try again."
                        } else {
                            "Couldn’t open your library. Try again. If this continues, save any available backup and contact support."
                        }
                        return@LaunchedEffect
                    }
                    ready = true
                    withContext(Dispatchers.IO) {
                        gameRepository.cleanupOrphanedPhotos()
                        gameRepository.downloadMissingBggImages()
                    }
                }
                if (ready) {
                    NavGraph(deepLinkGameId = deepLinkGameId)
                } else Surface {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (failure == null) {
                            CircularProgressIndicator()
                            Text("Opening your library…")
                            var showHint by remember { mutableStateOf(false) }
                            LaunchedEffect(Unit) {
                                delay(800)
                                showHint = true
                            }
                            if (showHint) {
                                Text("Before a database upgrade, Game Vault saves and checks a backup. Large photo libraries can take a moment.")
                            }
                        } else {
                            Text(failure.orEmpty())
                            Text("Keep Game Vault installed and don’t clear its storage.")
                            Button(onClick = { failure = null; attempt++ }) { Text("Try again") }
                            UpgradeBackupButton()
                        }
                    }
                }
            }
        }
    }
}
