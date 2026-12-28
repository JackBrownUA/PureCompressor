package com.purecompressor.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.purecompressor.app.PureCompressorViewModel
import com.purecompressor.app.SettingsStore
import com.purecompressor.app.ThemeMode

@Composable
fun PureCompressorApp(
    settingsStore: SettingsStore,
    viewModel: PureCompressorViewModel,
    onDarkThemeChanged: (Boolean) -> Unit,
    onLanguageChanged: () -> Unit,
) {
    val themeMode by settingsStore.themeMode.collectAsStateWithLifecycle()
    val appLanguage by settingsStore.appLanguage.collectAsStateWithLifecycle()
    val preserveExif by settingsStore.preserveExif.collectAsStateWithLifecycle()
    val photoOutputTreeUri by settingsStore.photoOutputTreeUri.collectAsStateWithLifecycle()
    val videoOutputTreeUri by settingsStore.videoOutputTreeUri.collectAsStateWithLifecycle()

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val photoState by viewModel.photoState.collectAsStateWithLifecycle()
    val videoState by viewModel.videoState.collectAsStateWithLifecycle()
    val convertState by viewModel.convertState.collectAsStateWithLifecycle()

    val photoFolderLabel = remember(photoOutputTreeUri) {
        SettingsStore.formatOutputFolderLabel(photoOutputTreeUri, SettingsStore.PHOTO_OUTPUT_FOLDER)
    }
    val videoFolderLabel = remember(videoOutputTreeUri) {
        SettingsStore.formatOutputFolderLabel(videoOutputTreeUri, SettingsStore.VIDEO_OUTPUT_FOLDER)
    }

    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    LaunchedEffect(isDark) {
        onDarkThemeChanged(isDark)
    }

    val palette = if (isDark) GlassPalettes.Dark else GlassPalettes.Light
    var showSettings by remember { mutableStateOf(false) }

    val backdropBrush = remember(palette) {
        if (palette.isLight) {
            Brush.verticalGradient(
                listOf(
                    palette.bg,
                    palette.bg.copy(alpha = 0.96f),
                    palette.heroBg.copy(alpha = 0.55f),
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    palette.bg,
                    palette.heroBg.copy(alpha = 0.38f),
                    palette.bg,
                ),
            )
        }
    }

    PureCompressorTheme(darkTheme = isDark) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backdropBrush),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                GlassHeader(
                    palette = palette,
                    onSettingsClick = { showSettings = true },
                )

                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp),
                ) {
                    Spacer(Modifier.height(6.dp))
                    Crossfade(
                        targetState = selectedTab,
                        label = "tabContent",
                    ) { tab ->
                        when (tab) {
                            MainTab.PHOTO -> PhotoCompressScreen(
                                palette = palette,
                                state = photoState,
                                preserveExif = preserveExif,
                                outputFolderLabel = photoFolderLabel,
                                onPhotosPicked = viewModel::onPhotosPicked,
                                onFolderPicked = viewModel::onPhotoFolderPicked,
                                onClear = viewModel::clearPhotos,
                                onModeChange = viewModel::setPhotoMode,
                                onQualityChange = viewModel::setPhotoQuality,
                                onTargetSizeIndexChange = viewModel::setPhotoTargetSizeIndex,
                                onStart = { viewModel.startPhotoCompression(preserveExif, photoOutputTreeUri) },
                                onCancel = viewModel::cancelPhotoCompression,
                                onDismissProgress = viewModel::dismissPhotoProgress,
                            )
                            MainTab.VIDEO -> VideoCompressScreen(
                                palette = palette,
                                state = videoState,
                                outputFolderLabel = videoFolderLabel,
                                onVideosPicked = viewModel::onVideosPicked,
                                onFolderPicked = viewModel::onVideoFolderPicked,
                                onClear = viewModel::clearVideos,
                                onPresetChange = viewModel::setVideoPreset,
                                onCodecChange = viewModel::setVideoCodec,
                                onStart = { viewModel.startVideoCompression(videoOutputTreeUri) },
                                onCancel = viewModel::cancelVideoCompression,
                                onDismissProgress = viewModel::dismissVideoProgress,
                            )
                            MainTab.CONVERT -> FormatConvertScreen(
                                palette = palette,
                                state = convertState,
                                preserveExif = preserveExif,
                                outputFolderLabel = photoFolderLabel,
                                onPhotosPicked = viewModel::onConvertPhotosPicked,
                                onFolderPicked = viewModel::onConvertFolderPicked,
                                onClear = viewModel::clearConvertPhotos,
                                onFormatChange = viewModel::setConvertFormat,
                                onQualityChange = viewModel::setConvertQuality,
                                onStart = { viewModel.startFormatConversion(preserveExif, photoOutputTreeUri) },
                                onCancel = viewModel::cancelFormatConversion,
                                onDismissProgress = viewModel::dismissConvertProgress,
                            )
                        }
                    }
                    // Bottom breathing room so content scrolls cleanly behind floating glass nav
                    Spacer(Modifier.height(124.dp))
                }
            }

            LiquidFloatingBottomNav(
                palette = palette,
                selectedTab = selectedTab,
                onSelect = viewModel::selectTab,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            )
        }

        if (showSettings) {
            SettingsSheet(
                palette = palette,
                themeMode = themeMode,
                appLanguage = appLanguage,
                preserveExif = preserveExif,
                photoFolderLabel = photoFolderLabel,
                videoFolderLabel = videoFolderLabel,
                hasCustomPhotoFolder = photoOutputTreeUri != null,
                hasCustomVideoFolder = videoOutputTreeUri != null,
                onThemeModeChange = { settingsStore.setThemeMode(it) },
                onLanguageChange = { lang ->
                    if (lang != appLanguage) {
                        settingsStore.setAppLanguage(lang)
                        onLanguageChanged()
                    }
                },
                onPreserveExifChange = { settingsStore.setPreserveExif(it) },
                onPhotoOutputFolderChange = { settingsStore.setPhotoOutputTreeUri(it) },
                onVideoOutputFolderChange = { settingsStore.setVideoOutputTreeUri(it) },
                onDismiss = { showSettings = false },
            )
        }
    }
}
