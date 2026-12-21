package ch.sbebe.boardgames.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import ch.sbebe.boardgames.data.backup.BackupCheck
import ch.sbebe.boardgames.data.backup.UpgradeBackup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
internal fun UpgradeBackupButton() {
    val context = LocalContext.current.applicationContext
    val backup = remember(context) { UpgradeBackup(context) }
    val info by produceState<BackupCheck?>(null, backup) {
        try {
            value = backup.info()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Keep normal backups available even if a local recovery file was damaged.
        }
    }
    val snapshot = info ?: return
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            saving = true
            message = try {
                backup.saveTo(uri)
                "Copy verified. Use Import in Settings to recover missing games and plays."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                "Couldn’t verify the copy. Check free space or choose another folder. The local backup is still here."
            } finally {
                saving = false
            }
        }
    }
    val date = DateFormat.getDateInstance().format(Date(snapshot.exportedAt))
    HorizontalDivider()
    Text("Before upgrade · $date", style = MaterialTheme.typography.titleSmall)
    Text(
        "${snapshot.games} games · ${snapshot.plays} plays · ${snapshot.photos} images. " +
            "This copy stays on this device until the next database upgrade or uninstall.",
        style = MaterialTheme.typography.bodySmall
    )
    if (snapshot.missing > 0) {
        Text("Personal photos missing from this copy: ${snapshot.missing}", color = MaterialTheme.colorScheme.error)
    }
    OutlinedButton(
        onClick = { save.launch("Game-Vault-before-upgrade-${snapshot.exportedAt}.zip") },
        enabled = !saving,
        modifier = Modifier.fillMaxWidth()
    ) { Text(if (saving) "Saving and checking…" else "Save pre-upgrade ZIP") }
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}
