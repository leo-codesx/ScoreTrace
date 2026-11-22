package com.fenji.scoretrace.ui.screen.mine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fenji.scoretrace.data.local.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ThemeSettingsUiState(
    val themeStyle: String = "system",
    val colorMode: String = "system",
    val dynamicColor: Boolean = true,
    val enableBlur: Boolean = true,
    val enableLiquidGlass: Boolean = true,
    val enablePredictiveBack: Boolean = true,
)

@HiltViewModel
class ThemeSettingsViewModel @Inject constructor(
    private val userPreferences: UserPreferences,
) : ViewModel() {

    private val appearance = combine(
        userPreferences.themeStyle,
        userPreferences.colorMode,
        userPreferences.dynamicColorEnabled,
    ) { style, mode, dynamic -> Triple(style, mode, dynamic) }

    private val toggles = combine(
        userPreferences.enableBlur,
        userPreferences.enableLiquidGlass,
        userPreferences.enablePredictiveBack,
    ) { blur, liquid, predictive -> Triple(blur, liquid, predictive) }

    val state: StateFlow<ThemeSettingsUiState> = combine(appearance, toggles) { appearance, toggles ->
        ThemeSettingsUiState(
            themeStyle = appearance.first,
            colorMode = appearance.second,
            dynamicColor = appearance.third,
            enableBlur = toggles.first,
            enableLiquidGlass = toggles.second,
            enablePredictiveBack = toggles.third,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThemeSettingsUiState(),
    )

    fun setThemeStyle(style: String) {
        viewModelScope.launch { userPreferences.setThemeStyle(style) }
    }

    fun setColorMode(mode: String) {
        viewModelScope.launch { userPreferences.setColorMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setDynamicColorEnabled(enabled) }
    }

    fun setEnableBlur(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setEnableBlur(enabled) }
    }

    fun setEnableLiquidGlass(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setEnableLiquidGlass(enabled) }
    }

    fun setEnablePredictiveBack(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setEnablePredictiveBack(enabled) }
    }
}
