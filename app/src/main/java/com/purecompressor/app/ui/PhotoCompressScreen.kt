package com.purecompressor.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecompressor.app.PhotoUiState
import com.purecompressor.app.R
import com.purecompressor.app.SettingsStore
import com.purecompressor.app.data.PhotoCompressMode
import com.purecompressor.app.data.SizeUnit
import com.purecompressor.app.engine.PhotoCompressionMath

@Composable
fun PhotoCompressScreen(
    palette: GlassPalette,
    state: PhotoUiState,
    preserveExif: Boolean,
    onPhotosPicked: (List<Uri>) -> Unit,
    onFolderPicked: (Uri?) -> Unit,
    onClear: () -> Unit,
    onModeChange: (PhotoCompressMode) -> Unit,
    onQualityChange: (Float) -> Unit,
    onTargetInputChange: (String) -> Unit,
    onTargetUnitChange: (SizeUnit) -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onDismissProgress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 100),
    ) { uris ->
        onPhotosPicked(uris)
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        onFolderPicked(treeUri)
    }

    val targetBytes = remember(state.targetInput, state.targetUnit) {
        PhotoCompressionMath.parseTargetSizeBytes(state.targetInput, state.targetUnit)
    }
    val totalSelectedBytes = remember(state.selectedItems) { state.selectedItems.sumOf { it.sizeBytes } }
    val canStart = state.selectedItems.isNotEmpty() && !state.progress.isRunning &&
        (state.mode == PhotoCompressMode.QUALITY || targetBytes != null)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MediaSelectionCard(
            palette = palette,
            title = stringResource(R.string.photo_title),
            subtitle = stringResource(R.string.photo_subtitle),
            selectedCount = state.selectedItems.size,
            selectedTotalBytes = totalSelectedBytes,
            selectedCountPluralsRes = R.plurals.photos_selected,
            isScanning = state.isScanningFolder,
            emptyFolderMessageRes = state.emptyFolderMessageRes,
            enabled = !state.progress.isRunning,
            onPickMedia = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickFolder = { folderPicker.launch(null) },
            onClear = onClear,
            pickMediaIcon = Icons.Rounded.Collections,
            pickMediaLabel = stringResource(R.string.photo_pick_media),
        )

        LiquidGlassCard(palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.photo_mode_title),
                    color = palette.text,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(if (preserveExif) R.string.exif_keep else R.string.exif_strip),
                    color = if (preserveExif) palette.green else palette.amber,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PhotoCompressMode.entries.forEach { option ->
                    val isSelected = state.mode == option
                    TactileGlassPill(
                        onClick = { onModeChange(option) },
                        palette = palette,
                        accentColor = palette.blue,
                        selected = isSelected,
                        enabled = !state.progress.isRunning,
                        cornerRadiusDp = 16,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                    ) {
                        Text(
                            text = stringResource(option.labelRes),
                            color = if (isSelected) palette.text else palette.subtext,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            if (state.mode == PhotoCompressMode.QUALITY) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.photo_quality_label),
                        color = palette.subtext,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "${state.quality.toInt()}%",
                        color = palette.green,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Slider(
                    value = state.quality,
                    onValueChange = onQualityChange,
                    valueRange = 10f..95f,
                    enabled = !state.progress.isRunning,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.green,
                        activeTrackColor = palette.green,
                        inactiveTrackColor = palette.track,
                    ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.photo_quality_min), color = palette.subtext, fontSize = 11.sp)
                    Text(stringResource(R.string.photo_quality_max), color = palette.subtext, fontSize = 11.sp)
                }
            } else {
                Text(
                    text = stringResource(R.string.photo_target_hint),
                    color = palette.subtext,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = state.targetInput,
                        onValueChange = { input ->
                            if (input.length <= 7 && input.all { it.isDigit() || it == '.' || it == ',' }) {
                                onTargetInputChange(input)
                            }
                        },
                        singleLine = true,
                        enabled = !state.progress.isRunning,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        isError = targetBytes == null,
                        placeholder = { Text("500") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.green,
                            unfocusedBorderColor = palette.cardBorder,
                            focusedTextColor = palette.text,
                            unfocusedTextColor = palette.text,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    SizeUnit.entries.forEach { unit ->
                        val selected = state.targetUnit == unit
                        TactileGlassPill(
                            onClick = { onTargetUnitChange(unit) },
                            palette = palette,
                            accentColor = palette.green,
                            selected = selected,
                            enabled = !state.progress.isRunning,
                            cornerRadiusDp = 14,
                            modifier = Modifier
                                .width(58.dp)
                                .height(50.dp),
                        ) {
                            Text(
                                text = stringResource(unit.labelRes),
                                color = if (selected) palette.text else palette.subtext,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val quickPresets = listOf(
                        Triple(R.string.preset_200kb, "200", SizeUnit.KB),
                        Triple(R.string.preset_500kb, "500", SizeUnit.KB),
                        Triple(R.string.preset_1mb, "1", SizeUnit.MB),
                        Triple(R.string.preset_2mb, "2", SizeUnit.MB),
                    )
                    quickPresets.forEach { (labelRes, value, unit) ->
                        val isMatch = state.targetInput == value && state.targetUnit == unit
                        TactileGlassPill(
                            onClick = {
                                onTargetInputChange(value)
                                onTargetUnitChange(unit)
                            },
                            palette = palette,
                            accentColor = palette.blue,
                            selected = isMatch,
                            enabled = !state.progress.isRunning,
                            cornerRadiusDp = 12,
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp),
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                color = if (isMatch) palette.text else palette.subtext,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        AppleTactileButton(
            onClick = onStart,
            containerColor = palette.green,
            enabled = canStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Compress,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.selectedItems.isEmpty()) {
                        stringResource(R.string.action_compress_photos)
                    } else {
                        pluralStringResource(
                            R.plurals.action_compress_photos_count,
                            state.selectedItems.size,
                            state.selectedItems.size,
                        )
                    },
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        BatchProgressCard(
            progress = state.progress,
            palette = palette,
            outputFolderLabel = SettingsStore.PHOTO_OUTPUT_FOLDER,
            onCancel = onCancel,
            onDismiss = onDismissProgress,
        )
    }
}

@Composable
internal fun MediaSelectionCard(
    palette: GlassPalette,
    title: String,
    subtitle: String,
    selectedCount: Int,
    selectedTotalBytes: Long,
    @PluralsRes selectedCountPluralsRes: Int,
    isScanning: Boolean,
    @StringRes emptyFolderMessageRes: Int?,
    enabled: Boolean,
    pickMediaIcon: androidx.compose.ui.graphics.vector.ImageVector,
    pickMediaLabel: String,
    onPickMedia: () -> Unit,
    onPickFolder: () -> Unit,
    onClear: () -> Unit,
) {
    LiquidGlassCard(palette = palette) {
        Text(
            text = title,
            color = palette.text,
            fontSize = 16.5.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = subtitle,
            color = palette.subtext,
            fontSize = 12.5.sp,
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TactileGlassPill(
                onClick = onPickMedia,
                palette = palette,
                accentColor = palette.blue,
                selected = false,
                enabled = enabled && !isScanning,
                cornerRadiusDp = 16,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = pickMediaIcon,
                        contentDescription = null,
                        tint = palette.blue,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = pickMediaLabel,
                        color = palette.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            TactileGlassPill(
                onClick = onPickFolder,
                palette = palette,
                accentColor = palette.amber,
                selected = false,
                enabled = enabled && !isScanning,
                cornerRadiusDp = 16,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = palette.amber,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = stringResource(R.string.action_pick_folder),
                        color = palette.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        if (isScanning || selectedCount > 0) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val summary = if (isScanning) {
                    stringResource(R.string.scanning_folder)
                } else {
                    val countText = pluralStringResource(
                        selectedCountPluralsRes,
                        selectedCount,
                        selectedCount,
                    )
                    if (selectedTotalBytes > 0L) {
                        stringResource(
                            R.string.selection_with_size,
                            countText,
                            PhotoCompressionMath.formatBytes(selectedTotalBytes),
                        )
                    } else {
                        countText
                    }
                }
                Text(
                    text = summary,
                    color = if (isScanning) palette.amber else palette.green,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!isScanning && enabled) {
                    TactileGlassPill(
                        onClick = onClear,
                        palette = palette,
                        cornerRadiusDp = 10,
                        modifier = Modifier.height(26.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_clear),
                            color = palette.subtext,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp),
                        )
                    }
                }
            }
        } else if (emptyFolderMessageRes != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(emptyFolderMessageRes),
                color = palette.amber,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
