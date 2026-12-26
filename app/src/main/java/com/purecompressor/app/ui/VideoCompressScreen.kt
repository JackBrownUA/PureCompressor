package com.purecompressor.app.ui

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecompressor.app.SettingsStore
import com.purecompressor.app.data.BatchProgress
import com.purecompressor.app.data.MediaKind
import com.purecompressor.app.data.SafFolderScanner
import com.purecompressor.app.data.SelectedMediaItem
import com.purecompressor.app.data.VideoCodecOption
import com.purecompressor.app.data.VideoPreset
import com.purecompressor.app.engine.VideoCompressor
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun VideoCompressScreen(
    palette: GlassPalette,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedItems by remember { mutableStateOf<List<SelectedMediaItem>>(emptyList()) }
    var isScanningFolder by remember { mutableStateOf(false) }
    var preset by remember { mutableStateOf(VideoPreset.BALANCED) }
    var codec by remember { mutableStateOf(VideoCodecOption.H264) }
    var progress by remember { mutableStateOf(BatchProgress()) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25),
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val items = SafFolderScanner.resolvePickedUris(context, uris, MediaKind.VIDEO)
                selectedItems = items
                progress = BatchProgress()
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            isScanningFolder = true
            scope.launch {
                val items = SafFolderScanner.scanFolder(context, treeUri, MediaKind.VIDEO)
                selectedItems = items
                isScanningFolder = false
                progress = BatchProgress()
            }
        }
    }

    val totalBytes = remember(selectedItems) { selectedItems.sumOf { it.sizeBytes } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MediaSelectionCard(
            palette = palette,
            title = "Video Compressor",
            subtitle = "Hardware-accelerated Media3 Transformer. No bulky FFmpeg.",
            selectedCount = selectedItems.size,
            selectedTotalBytes = totalBytes,
            itemNoun = "video",
            isScanning = isScanningFolder,
            enabled = !progress.isRunning,
            pickMediaIcon = Icons.Rounded.VideoLibrary,
            pickMediaLabel = "Select Videos",
            onPickMedia = {
                videoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            },
            onPickFolder = { folderPicker.launch(null) },
            onClear = {
                selectedItems = emptyList()
                progress = BatchProgress()
            },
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
                    val isSelected = preset == option
                    TactileGlassPill(
                        onClick = { preset = option },
                        palette = palette,
                        accentColor = palette.green,
                        selected = isSelected,
                        enabled = !progress.isRunning,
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
                        val isSelected = codec == option
                        TactileGlassPill(
                            onClick = { codec = option },
                            palette = palette,
                            accentColor = palette.blue,
                            selected = isSelected,
                            enabled = !progress.isRunning,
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
                text = "Target: ${preset.shortSpec} • ~${preset.targetBitrateBps / 1_000_000f} Mbps • AAC audio",
                color = palette.subtext,
                fontSize = 11.5.sp,
            )
        }

        AppleTactileButton(
            onClick = {
                activeJob?.cancel()
                activeJob = scope.launch {
                    VideoCompressor.compressBatch(
                        context = context,
                        items = selectedItems,
                        preset = preset,
                        codec = codec,
                    ).collect { state ->
                        progress = state
                    }
                }
            },
            containerColor = palette.green,
            enabled = selectedItems.isNotEmpty() && !progress.isRunning,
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
                    text = if (selectedItems.isEmpty()) {
                        "Compress Video"
                    } else {
                        "Compress ${selectedItems.size} Video${if (selectedItems.size == 1) "" else "s"}"
                    },
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        BatchProgressCard(
            progress = progress,
            palette = palette,
            outputFolderLabel = SettingsStore.VIDEO_OUTPUT_FOLDER,
            showItemPercent = true,
            onCancel = { activeJob?.cancel() },
            onDismiss = { progress = BatchProgress() },
        )
    }
}
