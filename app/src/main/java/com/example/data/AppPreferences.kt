package com.example.data

import android.content.Context
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val vibrateOnScan: Boolean = true,
    val beepOnScan: Boolean = true,
    val autoSaveHistory: Boolean = true,
    val preventDuplicates: Boolean = true,
    val batchMode: Boolean = false,
)

class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    private fun readSettings(): UserSettings {
        val themeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.SYSTEM
        return UserSettings(
            themeMode = themeMode,
            dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false),
            vibrateOnScan = prefs.getBoolean(KEY_VIBRATE, true),
            beepOnScan = prefs.getBoolean(KEY_BEEP, true),
            autoSaveHistory = prefs.getBoolean(KEY_AUTO_SAVE, true),
            preventDuplicates = prefs.getBoolean(KEY_PREVENT_DUP, true),
            batchMode = prefs.getBoolean(KEY_BATCH_MODE, false),
        )
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
        _settings.value = _settings.value.copy(dynamicColor = enabled)
    }

    fun setVibrateOnScan(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VIBRATE, enabled).apply()
        _settings.value = _settings.value.copy(vibrateOnScan = enabled)
    }

    fun setBeepOnScan(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BEEP, enabled).apply()
        _settings.value = _settings.value.copy(beepOnScan = enabled)
    }

    fun setAutoSaveHistory(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SAVE, enabled).apply()
        _settings.value = _settings.value.copy(autoSaveHistory = enabled)
    }

    fun setPreventDuplicates(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PREVENT_DUP, enabled).apply()
        _settings.value = _settings.value.copy(preventDuplicates = enabled)
    }

    fun setBatchMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BATCH_MODE, enabled).apply()
        _settings.value = _settings.value.copy(batchMode = enabled)
    }

    companion object {
        private const val PREFS_NAME = "pindai_kilat_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_VIBRATE = "vibrate_on_scan"
        private const val KEY_BEEP = "beep_on_scan"
        private const val KEY_AUTO_SAVE = "auto_save_history"
        private const val KEY_PREVENT_DUP = "prevent_duplicates"
        private const val KEY_BATCH_MODE = "batch_mode"
    }
}
