package ch.sbebe.boardgames.ui.theme

import androidx.lifecycle.ViewModel
import ch.sbebe.boardgames.data.settings.SettingsRepository
import ch.sbebe.boardgames.data.settings.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class ThemeViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = settingsRepository.themeMode

    fun setThemeMode(mode: ThemeMode) {
        settingsRepository.setThemeMode(mode)
    }
}
