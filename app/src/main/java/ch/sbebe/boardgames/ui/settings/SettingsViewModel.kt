package ch.sbebe.boardgames.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.data.backup.BackupRepository
import ch.sbebe.boardgames.data.backup.ImportResult
import ch.sbebe.boardgames.data.backup.MergeStrategy
import ch.sbebe.boardgames.data.settings.SettingsRepository
import ch.sbebe.boardgames.data.settings.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    val isSaved: Boolean = false,
    val isExporting: Boolean = false,
    val isImporting: Boolean = false,
    val exportSuccess: Int? = null,
    val importResult: ImportResult? = null,
    val error: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val backupRepository: BackupRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = settingsRepository.themeMode

    init {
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

    fun onApiKeyChange(key: String) {
        _state.update { it.copy(apiKey = key, isSaved = false) }
    }

    fun saveApiKey() {
        val key = _state.value.apiKey
        settingsRepository.setAnthropicApiKey(key.ifBlank { null })
        _state.update {
            it.copy(
                isSaved = true,
                hasExistingKey = key.isNotBlank()
            )
        }
    }

    fun clearApiKey() {
        settingsRepository.setAnthropicApiKey(null)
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
        settingsRepository.setOpenAIApiKey(key.ifBlank { null })
        _state.update {
            it.copy(
                isSaved = true,
                hasExistingOpenAiKey = key.isNotBlank()
            )
        }
    }

    fun clearOpenAiApiKey() {
        settingsRepository.setOpenAIApiKey(null)
        _state.update {
            it.copy(
                openAiApiKey = "",
                hasExistingOpenAiKey = false,
                isSaved = true
            )
        }
    }

    fun onBggTokenChange(token: String) {
        _state.update { it.copy(bggToken = token, isSaved = false) }
    }

    fun saveBggToken() {
        val token = _state.value.bggToken
        settingsRepository.setBggApiToken(token.ifBlank { null })
        _state.update {
            it.copy(
                isSaved = true,
                hasExistingBggToken = token.isNotBlank()
            )
        }
    }

    fun clearBggToken() {
        settingsRepository.setBggApiToken(null)
        _state.update {
            it.copy(
                bggToken = "",
                hasExistingBggToken = false,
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
                        it.copy(isExporting = false, error = "Export failed: ${e.message}")
                    }
                }
            )
        }
    }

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
                        it.copy(isImporting = false, error = "Import failed: ${e.message}")
                    }
                }
            )
        }
    }

    fun clearExportSuccess() {
        _state.update { it.copy(exportSuccess = null) }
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
}
