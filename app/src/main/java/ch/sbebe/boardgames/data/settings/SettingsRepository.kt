package ch.sbebe.boardgames.data.settings

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class BggDataSource {
    API,        // Use official BGG XML API (requires token)
    SCRAPER     // Use web scraping (no token required)
}

enum class AiModel(val displayName: String, val description: String) {
    CLAUDE_HAIKU("Claude Haiku", "Fast & affordable"),
    GPT_5("ChatGPT 5.2", "OpenAI")
}

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val encryptedPrefs = createEncryptedPrefs()

    private val _anthropicApiKey = MutableStateFlow(getAnthropicApiKey())
    val anthropicApiKey: StateFlow<String?> = _anthropicApiKey.asStateFlow()

    private val _bggApiToken = MutableStateFlow(getBggApiToken())
    val bggApiToken: StateFlow<String?> = _bggApiToken.asStateFlow()

    private val _openAiApiKey = MutableStateFlow(getOpenAIApiKey())
    val openAiApiKey: StateFlow<String?> = _openAiApiKey.asStateFlow()

    private val _themeMode = MutableStateFlow(getThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _bggDataSource = MutableStateFlow(getBggDataSource())
    val bggDataSource: StateFlow<BggDataSource> = _bggDataSource.asStateFlow()

    private val _backupFolderUri = MutableStateFlow(getBackupFolderUri())
    val backupFolderUri: StateFlow<Uri?> = _backupFolderUri.asStateFlow()

    private val _isAutoBackupEnabled = MutableStateFlow(isAutoBackupEnabled())
    val autoBackupEnabled: StateFlow<Boolean> = _isAutoBackupEnabled.asStateFlow()

    private val _includeBackupPhotos = MutableStateFlow(prefs.getBoolean(KEY_BACKUP_PHOTOS, false))
    val includeBackupPhotos = _includeBackupPhotos.asStateFlow()
    private val _backupFailed = MutableStateFlow(prefs.getBoolean(KEY_BACKUP_FAILED, false))
    val backupFailed = _backupFailed.asStateFlow()

    private val _lastBackupTimestamp = MutableStateFlow(getLastBackupTimestamp())
    val lastBackupTimestamp: StateFlow<Long?> = _lastBackupTimestamp.asStateFlow()

    private val _aiModel = MutableStateFlow(getAiModel())
    val aiModel: StateFlow<AiModel> = _aiModel.asStateFlow()

    fun recentRecommendations(): List<String> =
        prefs.getString(KEY_RECENT_RECOMMENDATIONS, null)?.lines().orEmpty()

    fun rememberRecommendations(titles: List<String>) {
        val recent = (titles + recentRecommendations()).distinct().take(30)
        prefs.edit { putString(KEY_RECENT_RECOMMENDATIONS, recent.joinToString("\n")) }
    }

    fun getAnthropicApiKey(): String? {
        return encryptedPrefs.getString(KEY_ANTHROPIC_API_KEY, null)
    }

    fun setAnthropicApiKey(apiKey: String?) {
        encryptedPrefs.edit().apply {
            if (apiKey.isNullOrBlank()) {
                remove(KEY_ANTHROPIC_API_KEY)
            } else {
                putString(KEY_ANTHROPIC_API_KEY, apiKey.trim())
            }
            apply()
        }
        _anthropicApiKey.value = apiKey?.trim()
    }

    fun hasAnthropicApiKey(): Boolean {
        return !getAnthropicApiKey().isNullOrBlank()
    }

    fun getBggApiToken(): String? {
        return encryptedPrefs.getString(KEY_BGG_API_TOKEN, null)
    }

    fun setBggApiToken(token: String?) {
        encryptedPrefs.edit().apply {
            if (token.isNullOrBlank()) {
                remove(KEY_BGG_API_TOKEN)
            } else {
                putString(KEY_BGG_API_TOKEN, token.trim())
            }
            apply()
        }
        _bggApiToken.value = token?.trim()
    }

    fun hasBggApiToken(): Boolean {
        return !getBggApiToken().isNullOrBlank()
    }

    fun getOpenAIApiKey(): String? {
        return encryptedPrefs.getString(KEY_OPENAI_API_KEY, null)
    }

    fun setOpenAIApiKey(apiKey: String?) {
        encryptedPrefs.edit().apply {
            if (apiKey.isNullOrBlank()) {
                remove(KEY_OPENAI_API_KEY)
            } else {
                putString(KEY_OPENAI_API_KEY, apiKey.trim())
            }
            apply()
        }
        _openAiApiKey.value = apiKey?.trim()
    }

    fun hasOpenAIApiKey(): Boolean {
        return !getOpenAIApiKey().isNullOrBlank()
    }

    fun getThemeMode(): ThemeMode {
        val value = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return try {
            ThemeMode.valueOf(value ?: ThemeMode.SYSTEM.name)
        } catch (e: IllegalArgumentException) {
            ThemeMode.SYSTEM
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun getBggDataSource(): BggDataSource {
        val value = prefs.getString(KEY_BGG_DATA_SOURCE, BggDataSource.SCRAPER.name)
        return try {
            BggDataSource.valueOf(value ?: BggDataSource.SCRAPER.name)
        } catch (e: IllegalArgumentException) {
            BggDataSource.SCRAPER
        }
    }

    fun setBggDataSource(source: BggDataSource) {
        prefs.edit().putString(KEY_BGG_DATA_SOURCE, source.name).apply()
        _bggDataSource.value = source
    }

    // Backup folder settings
    fun getBackupFolderUri(): Uri? {
        val uriString = prefs.getString(KEY_BACKUP_FOLDER_URI, null)
        return uriString?.toUri()
    }

    fun setIncludeBackupPhotos(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_BACKUP_PHOTOS, enabled) }
        _includeBackupPhotos.value = enabled
    }

    fun setBackupFailed(failed: Boolean) {
        prefs.edit { putBoolean(KEY_BACKUP_FAILED, failed) }
        _backupFailed.value = failed
    }

    fun lastFolderDocument(extension: String): Uri? =
        prefs.getString("backup_document_$extension", null)?.toUri()

    fun rememberFolderDocument(extension: String, uri: Uri) {
        prefs.edit { putString("backup_document_$extension", uri.toString()) }
    }

    fun setBackupFolderUri(uri: Uri?) {
        if (uri != getBackupFolderUri()) {
            prefs.edit {
                remove("backup_document_json")
                remove("backup_document_zip")
            }
            setIncludeBackupPhotos(false)
            setAutoBackupEnabled(false)
            setLastBackupTimestamp(null)
            setBackupFailed(false)
        }
        prefs.edit().apply {
            if (uri == null) {
                remove(KEY_BACKUP_FOLDER_URI)
            } else {
                putString(KEY_BACKUP_FOLDER_URI, uri.toString())
            }
            apply()
        }
        _backupFolderUri.value = uri
    }

    fun hasBackupFolder(): Boolean {
        return getBackupFolderUri() != null
    }

    fun isAutoBackupEnabled(): Boolean {
        return prefs.getBoolean(KEY_AUTO_BACKUP_ENABLED, false)
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_BACKUP_ENABLED, enabled).apply()
        _isAutoBackupEnabled.value = enabled
    }

    fun getLastBackupTimestamp(): Long? {
        val timestamp = prefs.getLong(KEY_LAST_BACKUP_TIMESTAMP, -1L)
        return if (timestamp == -1L) null else timestamp
    }

    fun setLastBackupTimestamp(timestamp: Long?) {
        prefs.edit().apply {
            if (timestamp == null) {
                remove(KEY_LAST_BACKUP_TIMESTAMP)
            } else {
                putLong(KEY_LAST_BACKUP_TIMESTAMP, timestamp)
            }
            apply()
        }
        _lastBackupTimestamp.value = timestamp
    }

    fun getAiModel(): AiModel {
        val value = prefs.getString(KEY_AI_MODEL, AiModel.CLAUDE_HAIKU.name)
        return try {
            AiModel.valueOf(value ?: AiModel.CLAUDE_HAIKU.name)
        } catch (e: IllegalArgumentException) {
            AiModel.CLAUDE_HAIKU
        }
    }

    fun setAiModel(model: AiModel) {
        prefs.edit().putString(KEY_AI_MODEL, model.name).apply()
        _aiModel.value = model
    }

    /**
     * Creates encrypted SharedPreferences with error recovery.
     * If the keystore key is corrupted (e.g., after app reinstall),
     * deletes the corrupted preferences file and creates a fresh one.
     */
    private fun createEncryptedPrefs(): android.content.SharedPreferences {
        return try {
            EncryptedSharedPreferences.create(
                context,
                SECURE_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            // Keystore key corrupted - delete the preferences file and retry
            val prefsFile = java.io.File(context.filesDir.parent, "shared_prefs/$SECURE_PREFS_NAME.xml")
            prefsFile.delete()

            EncryptedSharedPreferences.create(
                context,
                SECURE_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }
    }

    companion object {
        private const val SECURE_PREFS_NAME = "secure_settings"
        private const val KEY_ANTHROPIC_API_KEY = "anthropic_api_key"
        private const val KEY_BGG_API_TOKEN = "bgg_api_token"
        private const val KEY_OPENAI_API_KEY = "openai_api_key"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_BGG_DATA_SOURCE = "bgg_data_source"
        private const val KEY_BACKUP_FOLDER_URI = "backup_folder_uri"
        private const val KEY_BACKUP_PHOTOS = "backup_photos"
        private const val KEY_BACKUP_FAILED = "backup_failed"
        private const val KEY_AUTO_BACKUP_ENABLED = "auto_backup_enabled"
        private const val KEY_LAST_BACKUP_TIMESTAMP = "last_backup_timestamp"
        private const val KEY_RECENT_RECOMMENDATIONS = "recent_recommendations"
        private const val KEY_AI_MODEL = "ai_model"
    }
}
