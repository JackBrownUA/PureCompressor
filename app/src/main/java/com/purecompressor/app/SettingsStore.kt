package com.purecompressor.app

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.LocaleList
import android.provider.DocumentsContract
import androidx.annotation.StringRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class ThemeMode(val key: String, @StringRes val labelRes: Int) {
    SYSTEM("system", R.string.theme_system),
    DARK("dark", R.string.theme_dark),
    LIGHT("light", R.string.theme_light),
    ;

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AppLanguage(
    val tag: String,
    @StringRes val labelRes: Int,
    val isPendingTranslation: Boolean = false,
) {
    SYSTEM("", R.string.language_system, false),
    ENGLISH("en", R.string.language_english, false),
    RUSSIAN("ru", R.string.language_russian, false),
    UKRAINIAN("uk", R.string.language_ukrainian, true),
    GERMAN("de", R.string.language_german, true),
    SPANISH("es", R.string.language_spanish, true),
    LITHUANIAN("lt", R.string.language_lithuanian, true),
    ;

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag == tag } ?: SYSTEM
    }
}

class SettingsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        ThemeMode.fromKey(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.key))
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _appLanguage = MutableStateFlow(
        AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE, AppLanguage.SYSTEM.tag))
    )
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    private val _preserveExif = MutableStateFlow(
        prefs.getBoolean(KEY_PRESERVE_EXIF, true)
    )
    val preserveExif: StateFlow<Boolean> = _preserveExif.asStateFlow()

    private val _photoOutputTreeUri = MutableStateFlow(
        prefs.getString(KEY_PHOTO_OUTPUT_URI, null)?.takeIf { it.isNotBlank() }?.let(Uri::parse)
    )
    val photoOutputTreeUri: StateFlow<Uri?> = _photoOutputTreeUri.asStateFlow()

    private val _videoOutputTreeUri = MutableStateFlow(
        prefs.getString(KEY_VIDEO_OUTPUT_URI, null)?.takeIf { it.isNotBlank() }?.let(Uri::parse)
    )
    val videoOutputTreeUri: StateFlow<Uri?> = _videoOutputTreeUri.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.key).apply()
        _themeMode.value = mode
    }

    fun setAppLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.tag).apply()
        _appLanguage.value = language
    }

    fun setPreserveExif(preserve: Boolean) {
        prefs.edit().putBoolean(KEY_PRESERVE_EXIF, preserve).apply()
        _preserveExif.value = preserve
    }

    fun setPhotoOutputTreeUri(uri: Uri?) {
        if (uri != null) {
            takePersistableTreePermission(uri)
            prefs.edit().putString(KEY_PHOTO_OUTPUT_URI, uri.toString()).apply()
        } else {
            prefs.edit().remove(KEY_PHOTO_OUTPUT_URI).apply()
        }
        _photoOutputTreeUri.value = uri
    }

    fun setVideoOutputTreeUri(uri: Uri?) {
        if (uri != null) {
            takePersistableTreePermission(uri)
            prefs.edit().putString(KEY_VIDEO_OUTPUT_URI, uri.toString()).apply()
        } else {
            prefs.edit().remove(KEY_VIDEO_OUTPUT_URI).apply()
        }
        _videoOutputTreeUri.value = uri
    }

    private fun takePersistableTreePermission(uri: Uri) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            appContext.contentResolver.takePersistableUriPermission(uri, flags)
        }
    }

    companion object {
        private const val PREFS_NAME = "purecompressor_prefs"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_PRESERVE_EXIF = "preserve_exif"
        private const val KEY_PHOTO_OUTPUT_URI = "photo_output_tree_uri"
        private const val KEY_VIDEO_OUTPUT_URI = "video_output_tree_uri"
        const val PHOTO_OUTPUT_FOLDER = "Pictures/PureCompressor"
        const val VIDEO_OUTPUT_FOLDER = "Movies/PureCompressor"

        fun wrapContext(base: Context): Context {
            val prefs = base.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val tag = prefs.getString(KEY_LANGUAGE, AppLanguage.SYSTEM.tag).orEmpty()
            if (tag.isEmpty()) return base
            val locale = Locale.forLanguageTag(tag)
            val config = Configuration(base.resources.configuration)
            config.setLocale(locale)
            config.setLocales(LocaleList(locale))
            return base.createConfigurationContext(config)
        }

        fun formatOutputFolderLabel(treeUri: Uri?, defaultFolder: String): String {
            if (treeUri == null) return defaultFolder
            return runCatching {
                val docId = DocumentsContract.getTreeDocumentId(treeUri)
                val cleanPath = docId.substringAfter(':', docId).trim('/')
                cleanPath.ifBlank { defaultFolder }
            }.getOrDefault(defaultFolder)
        }
    }
}
