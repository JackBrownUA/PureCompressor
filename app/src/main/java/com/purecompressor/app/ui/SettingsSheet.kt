package com.purecompressor.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.purecompressor.app.AppLanguage
import com.purecompressor.app.BuildConfig
import com.purecompressor.app.R
import com.purecompressor.app.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    palette: GlassPalette,
    themeMode: ThemeMode,
    appLanguage: AppLanguage,
    preserveExif: Boolean,
    photoFolderLabel: String,
    videoFolderLabel: String,
    hasCustomPhotoFolder: Boolean,
    hasCustomVideoFolder: Boolean,
    onThemeModeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onPreserveExifChange: (Boolean) -> Unit,
    onPhotoOutputFolderChange: (Uri?) -> Unit,
    onVideoOutputFolderChange: (Uri?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showLanguageDialog by remember { mutableStateOf(false) }

    val photoFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) onPhotoOutputFolderChange(uri)
    }

    val videoFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) onVideoOutputFolderChange(uri)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.sheetBg,
        contentColor = palette.text,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                color = palette.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )

            // Theme selector
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = palette.sheetCard,
                border = BorderStroke(1.dp, palette.sheetBorder),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = stringResource(R.string.settings_appearance),
                        color = palette.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val isSelected = themeMode == mode
                            TactileGlassPill(
                                onClick = { onThemeModeChange(mode) },
                                palette = palette,
                                accentColor = palette.blue,
                                selected = isSelected,
                                cornerRadiusDp = 14,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                            ) {
                                Text(
                                    text = stringResource(mode.labelRes),
                                    color = if (isSelected) palette.text else palette.subtext,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            // AirShare PC-style single Language button -> pops up all 6 languages + System
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = palette.sheetCard,
                border = BorderStroke(1.dp, palette.sheetBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = palette.blue,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = stringResource(R.string.settings_language),
                            color = palette.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    TactileGlassPill(
                        onClick = { showLanguageDialog = true },
                        palette = palette,
                        accentColor = palette.blue,
                        selected = true,
                        cornerRadiusDp = 14,
                        modifier = Modifier.height(36.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(appLanguage.labelRes),
                                color = palette.text,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = palette.subtext,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // EXIF toggle
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = palette.sheetCard,
                border = BorderStroke(1.dp, palette.sheetBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_preserve_exif_title),
                            color = palette.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.settings_preserve_exif_desc),
                            color = palette.subtext,
                            fontSize = 11.5.sp,
                        )
                    }
                    Switch(
                        checked = preserveExif,
                        onCheckedChange = onPreserveExifChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.text,
                            checkedTrackColor = palette.green,
                            uncheckedTrackColor = palette.track,
                        ),
                    )
                }
            }

            // Output folders (zero-permission SAF custom folder selection + Reset)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = palette.sheetCard,
                border = BorderStroke(1.dp, palette.sheetBorder),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = palette.amber,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.settings_output_folders),
                            color = palette.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    OutputFolderRow(
                        palette = palette,
                        text = stringResource(R.string.settings_folder_photos, photoFolderLabel),
                        hasCustom = hasCustomPhotoFolder,
                        onChangeClick = { photoFolderPicker.launch(null) },
                        onResetClick = { onPhotoOutputFolderChange(null) },
                    )

                    OutputFolderRow(
                        palette = palette,
                        text = stringResource(R.string.settings_folder_videos, videoFolderLabel),
                        hasCustom = hasCustomVideoFolder,
                        onChangeClick = { videoFolderPicker.launch(null) },
                        onResetClick = { onVideoOutputFolderChange(null) },
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = palette.green,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.settings_no_permissions),
                            color = palette.green,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // About footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(
                        R.string.about_version,
                        stringResource(R.string.app_name),
                        BuildConfig.VERSION_NAME,
                        BuildConfig.VERSION_CODE,
                    ),
                    color = palette.subtext,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = stringResource(R.string.about_footer),
                    color = palette.subtext.copy(alpha = 0.85f),
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            palette = palette,
            current = appLanguage,
            onSelect = { selected ->
                showLanguageDialog = false
                onLanguageChange(selected)
            },
            onDismiss = { showLanguageDialog = false },
        )
    }
}

@Composable
private fun OutputFolderRow(
    palette: GlassPalette,
    text: String,
    hasCustom: Boolean,
    onChangeClick: () -> Unit,
    onResetClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = palette.subtext,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (hasCustom) {
                TactileGlassPill(
                    onClick = onResetClick,
                    palette = palette,
                    cornerRadiusDp = 10,
                    modifier = Modifier.height(28.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_folder_reset),
                        color = palette.subtext,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            }
            TactileGlassPill(
                onClick = onChangeClick,
                palette = palette,
                accentColor = palette.amber,
                cornerRadiusDp = 10,
                modifier = Modifier.height(28.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_folder_change),
                    color = palette.text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun LanguagePickerDialog(
    palette: GlassPalette,
    current: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(palette = palette, cornerRadiusDp = 24) {
            Text(
                text = stringResource(R.string.language_picker_title),
                color = palette.text,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    val isSelected = lang == current
                    TactileGlassPill(
                        onClick = { onSelect(lang) },
                        palette = palette,
                        accentColor = if (isSelected) palette.blue else null,
                        selected = isSelected,
                        cornerRadiusDp = 14,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(lang.labelRes),
                                color = if (isSelected) palette.text else palette.subtext,
                                fontSize = 13.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (lang.isPendingTranslation) {
                                    Text(
                                        text = stringResource(R.string.language_pending_badge),
                                        color = palette.amber,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (isSelected) Spacer(Modifier.width(8.dp))
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = palette.blue,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
