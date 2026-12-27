package com.purecompressor.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecompressor.app.ConvertUiState
import com.purecompressor.app.R
import com.purecompressor.app.SettingsStore
import com.purecompressor.app.data.OutputImageFormat

@Composable
fun FormatConvertScreen(
    palette: GlassPalette,
    state: ConvertUiState,
    preserveExif: Boolean,
    onPhotosPicked: (List<Uri>) -> Unit,
    onFolderPicked: (Uri?) -> Unit,
    onClear: () -> Unit,
    onFormatChange: (OutputImageFormat) -> Unit,
    onQualityChange: (Float) -> Unit,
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

    val totalBytes = remember(state.selectedItems) { state.selectedItems.sumOf { it.sizeBytes } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MediaSelectionCard(
            palette = palette,
            title = stringResource(R.string.convert_title),
            subtitle = stringResource(R.string.convert_subtitle),
            selectedCount = state.selectedItems.size,
            selectedTotalBytes = totalBytes,
            selectedCountPluralsRes = R.plurals.photos_selected,
            isScanning = state.isScanningFolder,
            emptyFolderMessageRes = state.emptyFolderMessageRes,
            enabled = !state.progress.isRunning,
            pickMediaIcon = Icons.Rounded.Collections,
            pickMediaLabel = stringResource(R.string.convert_pick_media),
            onPickMedia = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickFolder = { folderPicker.launch(null) },
            onClear = onClear,
        )

        LiquidGlassCard(palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.convert_output_format),
                    color = palette.text,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(
                        when {
                            state.targetFormat == OutputImageFormat.PNG -> R.string.exif_stripped_png
                            preserveExif -> R.string.exif_keep
                            else -> R.string.exif_strip
                        },
                    ),
                    color = palette.subtext,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutputImageFormat.entries.forEach { format ->
                    val isSelected = state.targetFormat == format
                    TactileGlassPill(
                        onClick = { onFormatChange(format) },
                        palette = palette,
                        accentColor = palette.blue,
                        selected = isSelected,
                        enabled = !state.progress.isRunning,
                        cornerRadiusDp = 16,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = format.label,
                                color = if (isSelected) palette.text else palette.subtext,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            )
                            Text(
                                text = stringResource(
                                    if (format.isLossy) R.string.format_lossy else R.string.format_lossless
                                ),
                                color = palette.subtext.copy(alpha = 0.8f),
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
            }

            if (state.targetFormat.isLossy) {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.convert_quality_label, state.targetFormat.label),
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
            } else {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.convert_png_hint),
                    color = palette.subtext,
                    fontSize = 12.sp,
                )
            }
        }

        AppleTactileButton(
            onClick = onStart,
            containerColor = palette.blue,
            enabled = state.selectedItems.isNotEmpty() && !state.progress.isRunning,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Transform,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.selectedItems.isEmpty()) {
                        stringResource(R.string.action_convert_to, state.targetFormat.label)
                    } else {
                        stringResource(
                            R.string.action_convert_count_to,
                            state.selectedItems.size,
                            state.targetFormat.label,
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
