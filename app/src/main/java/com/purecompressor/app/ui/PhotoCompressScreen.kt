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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecompressor.app.PhotoUiState
import com.purecompressor.app.R
import com.purecompressor.app.data.PhotoCompressMode
import com.purecompressor.app.data.TargetSizeScale
import com.purecompressor.app.engine.PhotoCompressionMath
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PhotoCompressScreen(
    palette: GlassPalette,
    state: PhotoUiState,
    preserveExif: Boolean,
    outputFolderLabel: String,
    onPhotosPicked: (List<Uri>) -> Unit,
    onFolderPicked: (Uri?) -> Unit,
    onClear: () -> Unit,
    onModeChange: (PhotoCompressMode) -> Unit,
    onQualityChange: (Float) -> Unit,
    onTargetSizeIndexChange: (Int) -> Unit,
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

    val totalSelectedBytes = remember(state.selectedItems) { state.selectedItems.sumOf { it.sizeBytes } }
    val canStart = state.selectedItems.isNotEmpty() && !state.progress.isRunning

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
                LiquidExpandingSlider(
                    value = state.quality,
                    onValueChange = onQualityChange,
                    valueRange = 10f..95f,
                    palette = palette,
                    accentColor = palette.green,
                    enabled = !state.progress.isRunning,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.photo_quality_min), color = palette.subtext, fontSize = 11.sp)
                    Text(stringResource(R.string.photo_quality_max), color = palette.subtext, fontSize = 11.sp)
                }
            } else {
                val targetKb = TargetSizeScale.kbAt(state.targetSizeIndex)
                val targetDisplay = formatTargetKb(
                    kb = targetKb,
                    kbUnit = stringResource(R.string.unit_kb),
                    mbUnit = stringResource(R.string.unit_mb),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.photo_target_hint),
                        color = palette.subtext,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = targetDisplay,
                        color = palette.green,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                LiquidExpandingSlider(
                    value = state.targetSizeIndex.toFloat(),
                    onValueChange = { onTargetSizeIndexChange(it.roundToInt()) },
                    valueRange = 0f..TargetSizeScale.maxIndex.toFloat(),
                    steps = TargetSizeScale.maxIndex - 1,
                    palette = palette,
                    accentColor = palette.green,
                    enabled = !state.progress.isRunning,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.photo_target_min), color = palette.subtext, fontSize = 11.sp)
                    Text(stringResource(R.string.photo_target_max), color = palette.subtext, fontSize = 11.sp)
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val quickPresets = listOf(
                        R.string.preset_200kb to 200,
                        R.string.preset_500kb to 500,
                        R.string.preset_1mb to 1024,
                        R.string.preset_2mb to 2048,
                    )
                    quickPresets.forEach { (labelRes, presetKb) ->
                        val presetIdx = TargetSizeScale.nearestIndexForKb(presetKb)
                        val isMatch = state.targetSizeIndex == presetIdx
                        TactileGlassPill(
                            onClick = { onTargetSizeIndexChange(presetIdx) },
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
            outputFolderLabel = outputFolderLabel,
            onCancel = onCancel,
            onDismiss = onDismissProgress,
        )
    }
}

private fun formatTargetKb(kb: Int, kbUnit: String, mbUnit: String): String {
    if (kb < 1024) return "$kb $kbUnit"
    val mb = kb / 1024.0
    val formatted = if (kb % 1024 == 0) {
        "${kb / 1024}"
    } else if (kb % 512 == 0) {
        String.format(Locale.US, "%.1f", mb)
    } else {
        String.format(Locale.US, "%.2f", mb)
    }
    return "$formatted $mbUnit"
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
