package ch.sbebe.boardgames.data.settings

import android.content.Context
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

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val encryptedPrefs = EncryptedSharedPreferences.create(
        context,
        "secure_settings",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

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

    companion object {
        private const val KEY_ANTHROPIC_API_KEY = "anthropic_api_key"
        private const val KEY_BGG_API_TOKEN = "bgg_api_token"
        private const val KEY_OPENAI_API_KEY = "openai_api_key"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_BGG_DATA_SOURCE = "bgg_data_source"
    }
}
