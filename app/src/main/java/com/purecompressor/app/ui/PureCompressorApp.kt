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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.purecompressor.app.SettingsStore
import com.purecompressor.app.ThemeMode

@Composable
fun PureCompressorApp(
    settingsStore: SettingsStore,
    onDarkThemeChanged: (Boolean) -> Unit,
) {
    val themeMode by settingsStore.themeMode.collectAsState()
    val preserveExif by settingsStore.preserveExif.collectAsState()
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
    var selectedTab by remember { mutableStateOf(MainTab.PHOTO) }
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
                                preserveExif = preserveExif,
                            )
                            MainTab.VIDEO -> VideoCompressScreen(palette = palette)
                            MainTab.CONVERT -> FormatConvertScreen(
                                palette = palette,
                                preserveExif = preserveExif,
                            )
                        }
                    }
                    // Bottom breathing room so content scrolls cleanly behind floating glass nav
                    Spacer(Modifier.height(104.dp))
                }
            }

            LiquidFloatingBottomNav(
                palette = palette,
                selectedTab = selectedTab,
                onSelect = { selectedTab = it },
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
                preserveExif = preserveExif,
                onThemeModeChange = { settingsStore.setThemeMode(it) },
                onPreserveExifChange = { settingsStore.setPreserveExif(it) },
                onDismiss = { showSettings = false },
            )
        }
    }
}
