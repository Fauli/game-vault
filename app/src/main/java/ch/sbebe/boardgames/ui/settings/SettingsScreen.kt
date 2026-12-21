package ch.sbebe.boardgames.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import ch.sbebe.boardgames.BuildConfig
import ch.sbebe.boardgames.R
import ch.sbebe.boardgames.data.backup.ImportResult
import ch.sbebe.boardgames.data.settings.ThemeMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import ch.sbebe.boardgames.data.local.entity.TagEntity
import ch.sbebe.boardgames.data.settings.AiModel
import ch.sbebe.boardgames.data.settings.BggDataSource
import ch.sbebe.boardgames.ui.components.SectionHeader
import ch.sbebe.boardgames.ui.components.TagChip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToDataQuality: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val bggDataSource by viewModel.bggDataSource.collectAsState()
    val aiModel by viewModel.aiModel.collectAsState()
    val tags by viewModel.tags.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showApiKey by remember { mutableStateOf(false) }
    var showOpenAiApiKey by remember { mutableStateOf(false) }
    var showBggToken by remember { mutableStateOf(false) }
    var showAddTagDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showHowToUseDialog by remember { mutableStateOf(false) }
    var newTagName by remember { mutableStateOf("") }
    var newTagColor by remember { androidx.compose.runtime.mutableLongStateOf(TagEntity.COLOR_BLUE) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportToFile(it) }
    }

    val zipExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        uri?.let { viewModel.exportToZip(it) }
    }

    val backupTypes = arrayOf("application/json", "application/zip", "application/x-zip-compressed", "application/octet-stream")
    val verifyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::verifyBackup)
    }
    state.verification?.let { check ->
        AlertDialog(
            onDismissRequest = viewModel::dismissVerification,
            title = { Text("Backup check") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val type = if (check.photoArchive) "ZIP" else "JSON"
                    Text("$type · ${java.text.DateFormat.getDateTimeInstance().format(Date(check.exportedAt))}")
                    Text("Games  ${check.games}   ·   Plays  ${check.plays}   ·   Images  ${check.photos}")
                    when {
                        check.missing > 0 -> Text("Missing or unreadable personal photos · ${check.missing}",
                            color = MaterialTheme.colorScheme.error)
                        !check.photoArchive -> Text("JSON contains records only. Use ZIP for photos.")
                        else -> Text("Archive and record links checked. All referenced personal photos have readable image headers.")
                    }
                    Text("No changes were made to your collection.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = viewModel::dismissVerification) { Text("Done") } }
        )
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importFromFile(it) }
    }

    // Auto-backup folder picker
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let { folderUri ->
            // Take persistent permission so we can access the folder later
            val takeFlags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                context.contentResolver.takePersistableUriPermission(folderUri, takeFlags)
                viewModel.setBackupFolderUri(folderUri)
            } catch (e: Exception) {
                // Handle permission error
            }
        }
    }

    // Auto-backup state
    val backupFolderUri by viewModel.backupFolderUri.collectAsState()
    val includeBackupPhotos by viewModel.includeBackupPhotos.collectAsState()
    val backupFailed by viewModel.backupFailed.collectAsState()
    val isAutoBackupEnabled by viewModel.isAutoBackupEnabled.collectAsState()
    val lastBackupTimestamp by viewModel.lastBackupTimestamp.collectAsState()

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) {
            snackbarHostState.showSnackbar("Settings saved")
        }
    }

    LaunchedEffect(state.exportSuccess) {
        state.exportSuccess?.let { count ->
            snackbarHostState.showSnackbar("Exported $count games")
            viewModel.clearExportSuccess()
        }
    }

    LaunchedEffect(state.zipExportSuccess) {
        state.zipExportSuccess?.let { count ->
            snackbarHostState.showSnackbar("Exported $count games with photos")
            viewModel.clearZipExportSuccess()
        }
    }

    // Load backup size info when screen is shown
    LaunchedEffect(Unit) {
        viewModel.loadBackupWithImagesSize()
    }

    LaunchedEffect(state.importResult) {
        state.importResult?.let { result ->
            viewModel.loadBackupWithImagesSize()
            snackbarHostState.showSnackbar(result.summary())
            viewModel.clearImportResult()
        }
    }

    LaunchedEffect(state.error) {
        state.error?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.clearError()
        }
    }

    LaunchedEffect(state.backupSuccess) {
        state.backupSuccess?.let { count ->
            snackbarHostState.showSnackbar("Backed up $count games")
            viewModel.clearBackupSuccess()
        }
    }

    LaunchedEffect(state.restoreResult) {
        state.restoreResult?.let { result ->
            viewModel.loadBackupWithImagesSize()
            snackbarHostState.showSnackbar(result.summary())
            viewModel.clearRestoreResult()
        }
    }

    LaunchedEffect(state.bggRefreshResult) {
        state.bggRefreshResult?.let { result ->
            val message = buildString {
                append(if (result.reason == null) "BGG refresh complete. " else "BGG refresh paused. ")
                append("${result.updated} updated")
                if (result.failed > 0) {
                    append(", ${result.failed} failed")
                }
                if (result.skipped > 0) append(", ${result.skipped} skipped")
                result.reason?.let { append(". $it") }
            }
            snackbarHostState.showSnackbar(
                message,
                duration = if (result.reason == null) androidx.compose.material3.SnackbarDuration.Short
                    else androidx.compose.material3.SnackbarDuration.Long
            )
            viewModel.clearBggRefreshResult()
        }
    }

    // Launch share intent when report is generated
    LaunchedEffect(state.reportUri) {
        state.reportUri?.let { uri ->
            val mimeType = when (state.reportFormat) {
                ch.sbebe.boardgames.data.report.ReportFormat.PDF -> "application/pdf"
                else -> "image/png"
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Collection Report"))
            viewModel.clearReportUri()
        }
    }

    // Report options dialog
    if (state.showReportDialog) {
        ReportOptionsDialog(
            inventoryCount = state.inventoryCount,
            wishlistCount = state.wishlistCount,
            onGenerate = { options -> viewModel.generateReport(options) },
            onDismiss = { viewModel.dismissReportDialog() }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Appearance section
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    SectionHeader(
                        icon = Icons.Default.Palette,
                        title = "Appearance"
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Choose your preferred theme",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ThemeMode.entries.size
                                )
                            ) {
                                Text(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> "System"
                                        ThemeMode.LIGHT -> "Light"
                                        ThemeMode.DARK -> "Dark"
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // AI Provider section
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    SectionHeader(
                        icon = Icons.Default.SmartToy,
                        title = "AI Providers"
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Configure at least one API key to enable AI-powered game detection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    // Claude section
                    Text(
                        text = "Claude (Anthropic)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = state.apiKey,
                        onValueChange = viewModel::onApiKeyChange,
                        label = { Text("Anthropic API Key") },
                        placeholder = { Text("sk-ant-...") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showApiKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showApiKey) "Hide" else "Show"
                                )
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Get your API key at console.anthropic.com",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = viewModel::saveApiKey,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save")
                        }
                        if (state.hasExistingKey) {
                            OutlinedButton(
                                onClick = viewModel::clearApiKey,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Clear")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // OpenAI section
                    Text(
                        text = "ChatGPT (OpenAI)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = state.openAiApiKey,
                        onValueChange = viewModel::onOpenAiApiKeyChange,
                        label = { Text("OpenAI API Key") },
                        placeholder = { Text("sk-...") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showOpenAiApiKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showOpenAiApiKey = !showOpenAiApiKey }) {
                                Icon(
                                    if (showOpenAiApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showOpenAiApiKey) "Hide" else "Show"
                                )
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Get your API key at platform.openai.com",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = viewModel::saveOpenAiApiKey,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save")
                        }
                        if (state.hasExistingOpenAiKey) {
                            OutlinedButton(
                                onClick = viewModel::clearOpenAiApiKey,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Clear")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(16.dp))

                    // AI Model selection
                    Text(
                        text = "AI Model for Descriptions",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Choose which AI model to use for generating game descriptions and recommendations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SegmentedButton(
                            selected = aiModel == AiModel.CLAUDE_HAIKU,
                            onClick = { viewModel.setAiModel(AiModel.CLAUDE_HAIKU) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) {
                            Text("Claude Haiku")
                        }
                        SegmentedButton(
                            selected = aiModel == AiModel.GPT_5,
                            onClick = { viewModel.setAiModel(AiModel.GPT_5) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) {
                            Text("ChatGPT 5.2")
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (aiModel == AiModel.CLAUDE_HAIKU) {
                            "Fast and affordable. Requires Claude API key."
                        } else {
                            "Requires an OpenAI API key."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // BoardGameGeek section
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    SectionHeader(
                        icon = Icons.Default.Extension,
                        title = "BoardGameGeek"
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Choose how to fetch game data from BoardGameGeek.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Data Source",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SegmentedButton(
                            selected = bggDataSource == BggDataSource.SCRAPER,
                            onClick = { viewModel.setBggDataSource(BggDataSource.SCRAPER) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) {
                            Text("Web Scraper")
                        }
                        SegmentedButton(
                            selected = bggDataSource == BggDataSource.API,
                            onClick = { viewModel.setBggDataSource(BggDataSource.API) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) {
                            Text("API (Token)")
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (bggDataSource == BggDataSource.SCRAPER) {
                            "Web access works without registration. If BGG declines a detail page, Game Vault can use a saved API token."
                        } else {
                            "Use your own BoardGameGeek token. It stays on this device and is excluded from backups."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Only show token field when API is selected
                    if (bggDataSource == BggDataSource.API) {
                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = state.bggToken,
                            enabled = !state.testingToken,
                            onValueChange = viewModel::onBggTokenChange,
                            label = { Text("BGG API Token") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            visualTransformation = if (showBggToken) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { showBggToken = !showBggToken }) {
                                    Icon(
                                        if (showBggToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (showBggToken) "Hide" else "Show"
                                    )
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Get a token at boardgamegeek.com/using_the_xml_api. Save it here before testing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = viewModel::saveBggToken,
                            enabled = state.bggToken.isNotBlank() && !state.testingToken,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save BGG Token")
                        }

                        if (state.hasExistingBggToken) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = viewModel::testBggToken,
                                enabled = !state.testingToken && !state.bggTokenEdited,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (state.testingToken) "Checking BGG…" else "Test saved token") }
                            TextButton(
                                onClick = viewModel::clearBggToken,
                                enabled = !state.testingToken,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Clear BGG Token")
                            }
                        }
                        state.tokenMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(16.dp))

                    // Refresh BGG Data section
                    Text(
                        text = "Refresh BGG Data",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Update ratings, player counts, playing time and other details. If BoardGameGeek limits requests, the refresh will wait and retry. You can pause and resume later.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    if (state.isRefreshingBgg) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp
                            )
                            val progress = "${state.bggRefreshProgress}/${state.bggRefreshTotal} games"
                            Text(
                                text = when {
                                    state.bggRetrySeconds > 0 ->
                                        "BGG paused at $progress. Retrying in ${state.bggRetrySeconds}s."
                                    state.bggRefreshTotal == 0 -> "Preparing refresh…"
                                    else -> "Refreshing $progress…"
                                },
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            TextButton(onClick = viewModel::pauseBggRefresh) { Text("Pause") }
                        }
                    } else {
                        FilledTonalButton(
                            onClick = { viewModel.refreshBggDataForAllGames() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Refresh",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (state.canResumeBgg) "Resume BGG Refresh" else "Refresh All BGG Data")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Your API keys are stored securely on this device using encrypted storage.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    SectionHeader(
                        icon = Icons.Default.CloudDownload,
                        title = "Data & Backup"
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "JSON saves games and play history. Choose ZIP to include photos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
                                    .format(Date())
                                exportLauncher.launch("boardgames_backup_$timestamp.json")
                            },
                            enabled = !state.isExporting && !state.isImporting && !state.isExportingZip,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (state.isExporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.Default.Upload,
                                    contentDescription = "Export",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Export JSON")
                        }

                        FilledTonalButton(
                            onClick = {
                                importLauncher.launch(backupTypes)
                            },
                            enabled = !state.isExporting && !state.isImporting && !state.isExportingZip,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (state.isImporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = "Import",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Import")
                        }
                    }

                    // Export with Photos button
                    if (state.backupWithImagesCount > 0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val sizeDisplay = when {
                            state.backupWithImagesSizeBytes < 1024 -> "${state.backupWithImagesSizeBytes} B"
                            state.backupWithImagesSizeBytes < 1024 * 1024 -> "${state.backupWithImagesSizeBytes / 1024} KB"
                            else -> String.format(locale, "%.1f MB", state.backupWithImagesSizeBytes / (1024.0 * 1024.0))
                        }
                        FilledTonalButton(
                            onClick = {
                                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
                                    .format(Date())
                                zipExportLauncher.launch("boardgames_backup_$timestamp.zip")
                            },
                            enabled = !state.isExporting && !state.isImporting && !state.isExportingZip,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (state.isExportingZip) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.Default.Upload,
                                    contentDescription = "Export with Photos",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Export ZIP with photos (~$sizeDisplay)")
                        }
                    }
                    TextButton(
                        onClick = { verifyLauncher.launch(backupTypes) },
                        enabled = !state.isVerifying && !state.isImporting && !state.isRestoring,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (state.isVerifying) "Checking backup…" else "Verify backup file") }
                    UpgradeBackupButton()
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Import accepts ZIP and JSON. Existing games keep their details and gain any missing plays and photos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Auto-Backup section
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    SectionHeader(
                        icon = Icons.Default.CloudSync,
                        title = "Auto-Backup"
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Choose a folder for backups and restore. Anyone with access to that folder can read your backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    // Backup folder selection
                    Text(
                        text = "Backup Folder",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (backupFolderUri != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Folder,
                                contentDescription = "Backup folder",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = backupFolderUri?.lastPathSegment?.replace("primary:", "") ?: "Selected folder",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    } else {
                        Text(
                            text = "No folder selected",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { folderPickerLauncher.launch(null) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.FolderOpen,
                                contentDescription = "Choose folder",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (backupFolderUri != null) "Change" else "Choose Folder")
                        }
                        if (backupFolderUri != null) {
                            OutlinedButton(
                                onClick = { viewModel.clearBackupFolder() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Clear")
                            }
                        }
                    }

                    if (backupFolderUri != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(16.dp))

                        // Auto-backup toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-backup on changes",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Save changes to games, plays and tags",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isAutoBackupEnabled,
                                onCheckedChange = { viewModel.setAutoBackupEnabled(it) }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Include photos", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (includeBackupPhotos) "Save game and session photos in a ZIP"
                                    else "JSON only. Photos stay on this device.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = includeBackupPhotos, onCheckedChange = viewModel::setIncludeBackupPhotos)
                        }
                        if (backupFailed) {
                            Text(
                                "Backup failed. Use Backup Now to retry and see details.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        // Last backup timestamp
                        lastBackupTimestamp?.let { timestamp ->
                            Spacer(modifier = Modifier.height(8.dp))
                            val dateFormat = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", locale)
                            Text(
                                text = "Last backup: ${dateFormat.format(Date(timestamp))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Manual backup/restore buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.backupNow() },
                                enabled = !state.isBackingUp && !state.isRestoring,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (state.isBackingUp) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Upload,
                                        contentDescription = "Backup",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Backup Now")
                            }
                            OutlinedButton(
                                onClick = { viewModel.restoreFromBackup() },
                                enabled = !state.isBackingUp && !state.isRestoring,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (state.isRestoring) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Download,
                                        contentDescription = "Restore",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Restore")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Tag Management section
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    @Suppress("DEPRECATION")
                    SectionHeader(
                        icon = Icons.Default.Label,
                        title = "Tags"
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Manage tags for organizing your game collection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    if (tags.isEmpty()) {
                        Text(
                            text = "No tags created yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            tags.forEach { tag ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TagChip(tag = tag)
                                    IconButton(
                                        onClick = { viewModel.deleteTag(tag.id) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Delete ${tag.name}",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showAddTagDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = "Add tag",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Tag")
                        }
                        OutlinedButton(
                            onClick = { viewModel.resetDefaultTags() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Reset tags",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Reset")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // How to Use section
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showHowToUseDialog = true }
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "How to Use",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "How to Use",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Data Quality section
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToDataQuality() }
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.HealthAndSafety,
                            contentDescription = "Data Quality",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Data Quality",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Check for missing data and fix issues",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Share Collection section
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = "Share",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Share Collection",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Generate a shareable image of your games",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    FilledTonalButton(
                        onClick = { viewModel.showReportDialog() },
                        enabled = !state.isGeneratingReport,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isGeneratingReport) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generating...")
                        } else {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = "Generate report",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate Fancy Report")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // About section
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAboutDialog = true }
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = "About",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "About",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // About Dialog
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("Close")
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.top_left_logo),
                        contentDescription = "Game Vault logo",
                        modifier = Modifier.size(240.dp)
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Made with love by Fauli",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Built ${SimpleDateFormat("MMM d, yyyy HH:mm", locale).format(Date(BuildConfig.BUILD_TIME))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }

    // How to Use Dialog
    if (showHowToUseDialog) {
        AlertDialog(
            onDismissRequest = { showHowToUseDialog = false },
            confirmButton = {
                TextButton(onClick = { showHowToUseDialog = false }) {
                    Text("Got it")
                }
            },
            title = { Text("How to Use Game Vault") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HowToUseSection(
                        title = "Inventory",
                        description = "Add games with + or scan your shelf. Search by title or shelf location. Long-press for a preview. Open the sort menu to save your filters."
                    )
                    HowToUseSection(
                        title = "Game Night",
                        description = "Tap the dice in Collection. Choose your group size, time limit and complexity. Tap a pick to open it. Roll again moves to the next group."
                    )
                    HowToUseSection(
                        title = "Scanning Games",
                        description = "Tap \"Scan\" to photograph your game shelf. AI matches games with BoardGameGeek. Choose one shelf for the new games before adding them. Requires an API key (Claude or OpenAI) configured in Settings."
                    )
                    HowToUseSection(
                        title = "Wishlist",
                        description = "Track games you want to buy. They won't appear in your inventory until you move them."
                    )
                    HowToUseSection(
                        title = "Seen Elsewhere",
                        description = "Log games you've seen at friends' houses or game cafes - great for tracking what you want to try without owning it."
                    )
                    HowToUseSection(
                        title = "Play History",
                        description = "Open a game and tap Log Play. Choose a date, reuse the previous group, select expansions and add up to five photos. In Stats → Play History, search by player, winner, game or notes. Tap the gallery icon to browse matching photos."
                    )
                    HowToUseSection(
                        title = "Backups",
                        description = "Before a database upgrade, Game Vault checks and keeps a local ZIP. Tap Save pre-upgrade ZIP in Data & Backup to keep a separate copy. Use Import to recover missing games and plays."
                    )
                    HowToUseSection(
                        title = "Photo backups",
                        description = "In Settings, choose Export ZIP with photos to save your library and pictures together. Use Verify backup file to check a ZIP or JSON before importing. For automatic photo backups, choose a folder and switch on Include photos and Auto-backup on changes."
                    )
                }
            }
        )
    }

    // Add Tag Dialog
    if (showAddTagDialog) {
        AlertDialog(
            onDismissRequest = {
                showAddTagDialog = false
                newTagName = ""
                newTagColor = TagEntity.COLOR_BLUE
            },
            title = { Text("Add New Tag") },
            text = {
                Column {
                    OutlinedTextField(
                        value = newTagName,
                        onValueChange = { newTagName = it },
                        label = { Text("Tag Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Color",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingsViewModel.TAG_COLORS.forEach { color ->
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(color))
                                    .then(
                                        if (newTagColor == color) {
                                            Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { newTagColor = color },
                                contentAlignment = Alignment.Center
                            ) {
                                if (newTagColor == color) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = if (Color(color).luminance() > 0.5f) Color.Black else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createTag(newTagName, newTagColor)
                        showAddTagDialog = false
                        newTagName = ""
                        newTagColor = TagEntity.COLOR_BLUE
                    },
                    enabled = newTagName.isNotBlank()
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddTagDialog = false
                        newTagName = ""
                        newTagColor = TagEntity.COLOR_BLUE
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HowToUseSection(
    title: String,
    description: String
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun ImportResult.summary() = buildString {
    fun count(n: Int, label: String) = "$n $label" + if (n == 1) "" else "s"
    append("${count(imported, "game")} added · $updated updated")
    append(" · ${count(playSessionsImported, "play")} added")
    append(" · ${count(photosRestored, "photo")} restored")
    if (photosMissing > 0) append(". ${count(photosMissing, "photo")} unavailable. Try a ZIP with photos.")
}
