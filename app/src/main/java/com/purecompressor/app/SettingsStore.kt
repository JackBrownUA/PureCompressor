package com.purecompressor.app

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    ;

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        ThemeMode.fromKey(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.key))
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _preserveExif = MutableStateFlow(
        prefs.getBoolean(KEY_PRESERVE_EXIF, true)
    )
    val preserveExif: StateFlow<Boolean> = _preserveExif.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.key).apply()
        _themeMode.value = mode
    }

    fun setPreserveExif(preserve: Boolean) {
        prefs.edit().putBoolean(KEY_PRESERVE_EXIF, preserve).apply()
        _preserveExif.value = preserve
    }

    companion object {
        private const val PREFS_NAME = "purecompressor_prefs"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_PRESERVE_EXIF = "preserve_exif"
        const val PHOTO_OUTPUT_FOLDER = "Pictures/PureCompressor"
        const val VIDEO_OUTPUT_FOLDER = "Movies/PureCompressor"
    }
}
