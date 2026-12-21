package ch.sbebe.boardgames.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.bgg.BggRepository
import ch.sbebe.boardgames.bgg.BggError
import ch.sbebe.boardgames.bgg.cleanBggToken
import ch.sbebe.boardgames.bgg.validBggToken
import ch.sbebe.boardgames.bgg.bggMessage
import kotlinx.coroutines.CancellationException
import ch.sbebe.boardgames.data.backup.BackupRepository
import ch.sbebe.boardgames.data.backup.ImportResult
import ch.sbebe.boardgames.data.backup.MergeStrategy
import ch.sbebe.boardgames.data.local.entity.TagEntity
import ch.sbebe.boardgames.data.report.ReportFormat
import ch.sbebe.boardgames.data.report.ReportOptions
import ch.sbebe.boardgames.data.report.ReportRepository
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.TagRepository
import ch.sbebe.boardgames.data.settings.AiModel
import ch.sbebe.boardgames.data.settings.BggDataSource
import ch.sbebe.boardgames.data.settings.SettingsRepository
import ch.sbebe.boardgames.data.settings.ThemeMode
import ch.sbebe.boardgames.domain.model.Tag
import kotlinx.coroutines.delay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsState(
    val apiKey: String = "",
    val hasExistingKey: Boolean = false,
    val openAiApiKey: String = "",
    val hasExistingOpenAiKey: Boolean = false,
    val bggToken: String = "",
    val hasExistingBggToken: Boolean = false,
    val bggTokenEdited: Boolean = false,
    val testingToken: Boolean = false,
    val tokenMessage: String? = null,
    val isSaved: Boolean = false,
    val isExporting: Boolean = false,
    val isExportingZip: Boolean = false,
    val isVerifying: Boolean = false,
    val verification: ch.sbebe.boardgames.data.backup.BackupCheck? = null,
    val isImporting: Boolean = false,
    val exportSuccess: Int? = null,
    val zipExportSuccess: Int? = null,
    val importResult: ImportResult? = null,
    val error: String? = null,
    // Backup size info
    val backupWithImagesSizeBytes: Long = 0,
    val backupWithImagesCount: Int = 0,
    // Auto-backup state
    val isBackingUp: Boolean = false,
    val isRestoring: Boolean = false,
    val backupSuccess: Int? = null,
    val restoreResult: ImportResult? = null,
    // Report generation state
    val showReportDialog: Boolean = false,
    val isGeneratingReport: Boolean = false,
    val reportUri: Uri? = null,
    val reportFormat: ReportFormat? = null,
    val inventoryCount: Int = 0,
    val wishlistCount: Int = 0,
    // BGG refresh state
    val isRefreshingBgg: Boolean = false,
    val bggRefreshProgress: Int = 0,
    val bggRefreshTotal: Int = 0,
    val bggRefreshResult: BggRefreshResult? = null
)

data class BggRefreshResult(
    val updated: Int,
    val failed: Int,
    val reason: String? = null,
    val skipped: Int = 0
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val backupRepository: BackupRepository,
    private val tagRepository: TagRepository,
    private val reportRepository: ReportRepository,
    private val gameRepository: GameRepository,
    private val bggRepository: BggRepository
) : ViewModel() {
    // Backup folder state
    val backupFolderUri = settingsRepository.backupFolderUri
    val isAutoBackupEnabled = settingsRepository.autoBackupEnabled
    val includeBackupPhotos = settingsRepository.includeBackupPhotos
    val backupFailed = settingsRepository.backupFailed
    val lastBackupTimestamp = settingsRepository.lastBackupTimestamp

    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = settingsRepository.themeMode

    val bggDataSource: StateFlow<BggDataSource> = settingsRepository.bggDataSource

    val aiModel: StateFlow<AiModel> = settingsRepository.aiModel

    val tags: StateFlow<List<Tag>> = tagRepository.getAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        if (settingsRepository.credentialsUnavailable) {
            _state.update { it.copy(error = BggError.CredentialsUnavailable.message) }
        }
        val existingKey = settingsRepository.getAnthropicApiKey()
        val existingOpenAiKey = settingsRepository.getOpenAIApiKey()
        val existingBggToken = settingsRepository.getBggApiToken()
        _state.update {
            it.copy(
                apiKey = existingKey ?: "",
                hasExistingKey = !existingKey.isNullOrBlank(),
                openAiApiKey = existingOpenAiKey ?: "",
                hasExistingOpenAiKey = !existingOpenAiKey.isNullOrBlank(),
                bggToken = existingBggToken ?: "",
                hasExistingBggToken = !existingBggToken.isNullOrBlank()
            )
        }
    }

    private fun credentialError() {
        _state.update { it.copy(error = "Could not save credentials. Unlock the device and try again.") }
    }

    fun onApiKeyChange(key: String) {
        _state.update { it.copy(apiKey = key, isSaved = false) }
    }

    fun saveApiKey() {
        val key = _state.value.apiKey
        if (!settingsRepository.setAnthropicApiKey(key.ifBlank { null })) return credentialError()
        _state.update {
            it.copy(
                isSaved = true,
                hasExistingKey = key.isNotBlank()
            )
        }
    }

    fun clearApiKey() {
        if (!settingsRepository.setAnthropicApiKey(null)) return credentialError()
        _state.update {
            it.copy(
                apiKey = "",
                hasExistingKey = false,
                isSaved = true
            )
        }
    }

    fun onOpenAiApiKeyChange(key: String) {
        _state.update { it.copy(openAiApiKey = key, isSaved = false) }
    }

    fun saveOpenAiApiKey() {
        val key = _state.value.openAiApiKey
        if (!settingsRepository.setOpenAIApiKey(key.ifBlank { null })) return credentialError()
        _state.update {
            it.copy(
                isSaved = true,
                hasExistingOpenAiKey = key.isNotBlank()
            )
        }
    }

    fun clearOpenAiApiKey() {
        if (!settingsRepository.setOpenAIApiKey(null)) return credentialError()
        _state.update {
            it.copy(
                openAiApiKey = "",
                hasExistingOpenAiKey = false,
                isSaved = true
            )
        }
    }

    fun onBggTokenChange(token: String) {
        _state.update { it.copy(bggToken = token, isSaved = false, bggTokenEdited = true, tokenMessage = null) }
    }

    fun saveBggToken() {
        val token = cleanBggToken(_state.value.bggToken)
        if (!validBggToken(token)) {
            _state.update { it.copy(tokenMessage = BggError.InvalidFormat.message) }
            return
        }
        if (!settingsRepository.setBggApiToken(token)) return credentialError()
        _state.update {
            it.copy(
                isSaved = true,
                bggToken = token,
                bggTokenEdited = false,
                tokenMessage = null,
                hasExistingBggToken = true
            )
        }
    }

    fun testBggToken() {
        val state = _state.value
        if (state.testingToken || state.bggTokenEdited || !state.hasExistingBggToken) return
        _state.update { it.copy(testingToken = true, tokenMessage = null) }
        viewModelScope.launch {
            val result = bggRepository.testSavedToken()
            _state.update {
                it.copy(
                    testingToken = false,
                    tokenMessage = result.exceptionOrNull()?.bggMessage()
                        ?: "BGG returned game details using the saved token on this device."
                )
            }
        }
    }

    fun clearBggToken() {
        if (!settingsRepository.setBggApiToken(null)) return credentialError()
        _state.update {
            it.copy(
                bggToken = "",
                hasExistingBggToken = false,
                bggTokenEdited = false,
                tokenMessage = null,
                isSaved = true
            )
        }
    }

    fun exportToFile(uri: Uri) {
        _state.update { it.copy(isExporting = true, error = null) }
        viewModelScope.launch {
            val result = backupRepository.exportToUri(uri)
            result.fold(
                onSuccess = { count ->
                    _state.update {
                        it.copy(isExporting = false, exportSuccess = count)
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(isExporting = false, error = "Export failed. ${e.backupMessage()}")
                    }
                }
            )
        }
    }

    fun verifyBackup(uri: Uri) {
        _state.update { it.copy(isVerifying = true, verification = null) }
        viewModelScope.launch {
            val result = backupRepository.verify(uri)
            _state.update {
                it.copy(
                    isVerifying = false, verification = result.getOrNull(),
                    error = result.exceptionOrNull()?.let { "Backup check failed. ${it.backupMessage()}" }
                )
            }
        }
    }

    fun dismissVerification() = _state.update { it.copy(verification = null) }

    fun importFromFile(uri: Uri, mergeStrategy: MergeStrategy = MergeStrategy.SKIP_EXISTING) {
        _state.update { it.copy(isImporting = true, error = null) }
        viewModelScope.launch {
            val result = backupRepository.importFromUri(uri, mergeStrategy)
            result.fold(
                onSuccess = { importResult ->
                    _state.update {
                        it.copy(isImporting = false, importResult = importResult)
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(isImporting = false, error = "Import failed. ${e.backupMessage()}")
                    }
                }
            )
        }
    }

    fun clearExportSuccess() {
        _state.update { it.copy(exportSuccess = null) }
    }

    fun clearZipExportSuccess() {
        _state.update { it.copy(zipExportSuccess = null) }
    }

    fun loadBackupWithImagesSize() {
        viewModelScope.launch {
            val (size, count) = backupRepository.getBackupWithImagesSize()
            _state.update { it.copy(backupWithImagesSizeBytes = size, backupWithImagesCount = count) }
        }
    }

    fun exportToZip(uri: Uri) {
        _state.update { it.copy(isExportingZip = true, error = null) }
        viewModelScope.launch {
            val result = backupRepository.exportToZip(uri)
            result.fold(
                onSuccess = { count ->
                    _state.update {
                        it.copy(isExportingZip = false, zipExportSuccess = count)
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(isExportingZip = false, error = "ZIP export failed. ${e.backupMessage()}")
                    }
                }
            )
        }
    }

    fun clearImportResult() {
        _state.update { it.copy(importResult = null) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun setThemeMode(mode: ThemeMode) {
        settingsRepository.setThemeMode(mode)
    }

    fun setBggDataSource(source: BggDataSource) {
        settingsRepository.setBggDataSource(source)
    }

    fun setAiModel(model: AiModel) {
        settingsRepository.setAiModel(model)
    }

    fun createTag(name: String, color: Long) {
        if (name.isBlank()) return
        viewModelScope.launch {
            tagRepository.createTag(name.trim(), color)
        }
    }

    fun deleteTag(tagId: String) {
        viewModelScope.launch {
            tagRepository.deleteTag(tagId)
        }
    }

    fun resetDefaultTags() {
        viewModelScope.launch {
            // Copy list to avoid ConcurrentModificationException
            // (tags.value is a live StateFlow that changes as we delete)
            val currentTags = tags.value.toList()
            currentTags.forEach { tag ->
                tagRepository.deleteTag(tag.id)
            }
            tagRepository.initializeDefaultTags()
        }
    }

    // Auto-backup methods
    fun setBackupFolderUri(uri: android.net.Uri) {
        settingsRepository.setBackupFolderUri(uri)
    }

    fun clearBackupFolder() {
        settingsRepository.setBackupFolderUri(null)
        settingsRepository.setAutoBackupEnabled(false)
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        settingsRepository.setAutoBackupEnabled(enabled)
    }

    fun setIncludeBackupPhotos(enabled: Boolean) {
        settingsRepository.setIncludeBackupPhotos(enabled)
    }

    fun backupNow() {
        _state.update { it.copy(isBackingUp = true, error = null) }
        viewModelScope.launch {
            val result = backupRepository.autoBackupToFolder()
            result.fold(
                onSuccess = { count ->
                    _state.update {
                        it.copy(isBackingUp = false, backupSuccess = count)
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(isBackingUp = false, error = "Backup failed. ${e.backupMessage()}")
                    }
                }
            )
        }
    }

    fun restoreFromBackup() {
        _state.update { it.copy(isRestoring = true, error = null) }
        viewModelScope.launch {
            val result = backupRepository.restoreFromFolder()
            result.fold(
                onSuccess = { importResult ->
                    _state.update {
                        it.copy(isRestoring = false, restoreResult = importResult)
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(isRestoring = false, error = "Restore failed. ${e.backupMessage()}")
                    }
                }
            )
        }
    }

    fun clearBackupSuccess() {
        _state.update { it.copy(backupSuccess = null) }
    }

    fun clearRestoreResult() {
        _state.update { it.copy(restoreResult = null) }
    }

    // Report generation methods
    fun showReportDialog() {
        viewModelScope.launch {
            val inventoryCount = gameRepository.getTotalGameCount().first()
            val wishlistCount = gameRepository.getWishlistCount().first()
            _state.update {
                it.copy(
                    showReportDialog = true,
                    inventoryCount = inventoryCount,
                    wishlistCount = wishlistCount
                )
            }
        }
    }

    fun dismissReportDialog() {
        _state.update { it.copy(showReportDialog = false) }
    }

    fun generateReport(options: ReportOptions) {
        _state.update { it.copy(showReportDialog = false, isGeneratingReport = true, error = null) }
        viewModelScope.launch {
            val result = reportRepository.generateReport(options)
            result.fold(
                onSuccess = { uri ->
                    _state.update {
                        it.copy(isGeneratingReport = false, reportUri = uri, reportFormat = options.format)
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(isGeneratingReport = false, error = "Couldn’t create the report. Check storage and try another folder.")
                    }
                }
            )
        }
    }

    fun clearReportUri() {
        _state.update { it.copy(reportUri = null, reportFormat = null) }
    }

    // BGG refresh methods
    fun refreshBggDataForAllGames() {
        viewModelScope.launch {
            _state.update { it.copy(isRefreshingBgg = true, bggRefreshProgress = 0, error = null) }

            val gamesWithBggId = gameRepository.getAllGamesWithBggId()
            val total = gamesWithBggId.size
            _state.update { it.copy(bggRefreshTotal = total) }

            var updated = 0
            var failed = 0
            var reason: String? = null

            for ((index, game) in gamesWithBggId.withIndex()) {
                val bggId = game.bggId ?: continue

                try {
                    val detailsResult = bggRepository.getGameDetails(bggId, forceRefresh = true)
                    val problem = detailsResult.exceptionOrNull() as? BggError
                    if (problem?.stopsRefresh == true) {
                        reason = problem.message
                        failed++
                        break
                    }
                    detailsResult.onSuccess { details ->
                        val updatedGame = game.copy(
                            bggRating = details.rating ?: game.bggRating,
                            minPlayers = details.minPlayers ?: game.minPlayers,
                            maxPlayers = details.maxPlayers ?: game.maxPlayers,
                            bestPlayerCount = details.bestPlayerCount ?: game.bestPlayerCount,
                            yearPublished = details.yearPublished ?: game.yearPublished,
                            playingTime = details.playingTime ?: game.playingTime,
                            minAge = details.minAge ?: game.minAge,
                            weight = details.weight ?: game.weight,
                            description = details.description ?: game.description,
                            categories = details.categories.ifEmpty { game.categories },
                            mechanics = details.mechanics.ifEmpty { game.mechanics },
                            bggImageUrl = details.imageUrl ?: game.bggImageUrl,
                            isExpansion = details.isExpansion,
                            parentBggId = details.parentBggId ?: game.parentBggId
                        )
                        gameRepository.updateGame(updatedGame)
                        updated++
                    }.onFailure {
                        failed++
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    failed++
                }

                _state.update { it.copy(bggRefreshProgress = index + 1) }

                // Rate limiting: wait 500ms between requests to avoid hammering BGG
                if (index < total - 1) {
                    delay(500)
                }
            }

            _state.update {
                it.copy(
                    isRefreshingBgg = false,
                    bggRefreshResult = BggRefreshResult(updated, failed, reason, total - updated - failed)
                )
            }
        }
    }

    fun clearBggRefreshResult() {
        _state.update { it.copy(bggRefreshResult = null) }
    }

    companion object {
        val TAG_COLORS = listOf(
            TagEntity.COLOR_RED,
            TagEntity.COLOR_PINK,
            TagEntity.COLOR_PURPLE,
            TagEntity.COLOR_DEEP_PURPLE,
            TagEntity.COLOR_INDIGO,
            TagEntity.COLOR_BLUE,
            TagEntity.COLOR_TEAL,
            TagEntity.COLOR_GREEN,
            TagEntity.COLOR_YELLOW,
            TagEntity.COLOR_ORANGE
        )
    }
}


// Raw provider paths and JSON parse exceptions can contain personal library data.
internal fun Throwable.backupMessage(): String = when {
    this is SecurityException || this is java.io.FileNotFoundException ->
        "Choose the file or folder again and allow Game Vault to access it."
    this is kotlinx.serialization.SerializationException || this is java.util.zip.ZipException ->
        "Choose a complete Game Vault ZIP or JSON backup."
    message == "Unsupported backup version" -> "Check for a newer version of Game Vault before importing this backup."
    message == "No backup found in this folder" -> "Choose the folder containing your automatic backups."
    message == "Choose a backup folder first" -> "Choose a backup folder in Settings first."
    message == "Photo backup exceeds the 2 GB limit" || message == "Photo is too large to back up" ->
        "The photos exceed the backup size limit. Export JSON to save the library without photos."
    message == "A photo is missing. Remove its link or export JSON without photos." ->
        "A photo is missing. Replace it or export JSON without photos."
    message == "Invalid backup size or insufficient space" ->
        "Check free storage and try again with a complete backup."
    this is IllegalArgumentException ->
        "The backup has invalid or conflicting records. Check the file or try an earlier copy."
    else -> "Check free storage and access to the selected folder, then try again."
}
