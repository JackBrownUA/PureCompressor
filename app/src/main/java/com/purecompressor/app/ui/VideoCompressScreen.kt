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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VideoSettings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecompressor.app.SettingsStore
import com.purecompressor.app.VideoUiState
import com.purecompressor.app.data.VideoCodecOption
import com.purecompressor.app.data.VideoPreset

@Composable
fun VideoCompressScreen(
    palette: GlassPalette,
    state: VideoUiState,
    onVideosPicked: (List<Uri>) -> Unit,
    onFolderPicked: (Uri?) -> Unit,
    onClear: () -> Unit,
    onPresetChange: (VideoPreset) -> Unit,
    onCodecChange: (VideoCodecOption) -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onDismissProgress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25),
    ) { uris ->
        onVideosPicked(uris)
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
            title = "Video Compressor",
            subtitle = "Hardware-accelerated Media3 Transformer. No bulky FFmpeg.",
            selectedCount = state.selectedItems.size,
            selectedTotalBytes = totalBytes,
            itemNoun = "video",
            isScanning = state.isScanningFolder,
            emptyFolderMessage = state.emptyFolderMessage,
            enabled = !state.progress.isRunning,
            pickMediaIcon = Icons.Rounded.VideoLibrary,
            pickMediaLabel = "Select Videos",
            onPickMedia = {
                videoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            },
            onPickFolder = { folderPicker.launch(null) },
            onClear = onClear,
        )

        LiquidGlassCard(palette = palette) {
            Text(
                text = "Quality Preset",
                color = palette.text,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VideoPreset.entries.forEach { option ->
                    val isSelected = state.preset == option
                    TactileGlassPill(
                        onClick = { onPresetChange(option) },
                        palette = palette,
                        accentColor = palette.green,
                        selected = isSelected,
                        enabled = !state.progress.isRunning,
                        cornerRadiusDp = 16,
                        modifier = Modifier
                            .weight(1f)
                            .height(62.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = option.label,
                                color = if (isSelected) palette.text else palette.subtext,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            )
                            Text(
                                text = option.shortSpec,
                                color = if (isSelected) palette.green else palette.subtext.copy(alpha = 0.8f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Hardware Codec",
                    color = palette.subtext,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoCodecOption.entries.forEach { option ->
                        val isSelected = state.codec == option
                        TactileGlassPill(
                            onClick = { onCodecChange(option) },
                            palette = palette,
                            accentColor = palette.blue,
                            selected = isSelected,
                            enabled = !state.progress.isRunning,
                            cornerRadiusDp = 14,
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text(
                                text = option.label,
                                color = if (isSelected) palette.text else palette.subtext,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Target: ${state.preset.shortSpec} • ~${state.preset.targetBitrateBps / 1_000_000f} Mbps • AAC audio",
                color = palette.subtext,
                fontSize = 11.5.sp,
            )
        }

        AppleTactileButton(
            onClick = onStart,
            containerColor = palette.green,
            enabled = state.selectedItems.isNotEmpty() && !state.progress.isRunning,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.VideoSettings,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.selectedItems.isEmpty()) {
                        "Compress Video"
                    } else {
                        "Compress ${state.selectedItems.size} Video${if (state.selectedItems.size == 1) "" else "s"}"
                    },
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        BatchProgressCard(
            progress = state.progress,
            palette = palette,
            outputFolderLabel = SettingsStore.VIDEO_OUTPUT_FOLDER,
            showItemPercent = true,
            onCancel = onCancel,
            onDismiss = onDismissProgress,
        )
    }
}
