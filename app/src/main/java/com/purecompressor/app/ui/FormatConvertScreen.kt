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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.purecompressor.app.data.OutputImageFormat
import com.purecompressor.app.data.SafFolderScanner
import com.purecompressor.app.data.SelectedMediaItem
import com.purecompressor.app.engine.FormatConverter
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun FormatConvertScreen(
    palette: GlassPalette,
    preserveExif: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedItems by remember { mutableStateOf<List<SelectedMediaItem>>(emptyList()) }
    var isScanningFolder by remember { mutableStateOf(false) }
    var targetFormat by remember { mutableStateOf(OutputImageFormat.WEBP) }
    var quality by remember { mutableFloatStateOf(85f) }
    var progress by remember { mutableStateOf(BatchProgress()) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 100),
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val items = SafFolderScanner.resolvePickedUris(context, uris, MediaKind.IMAGE)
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
                val items = SafFolderScanner.scanFolder(context, treeUri, MediaKind.IMAGE)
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
            title = "Format Converter",
            subtitle = "Batch convert photos or an entire folder to JPG, PNG, or WebP.",
            selectedCount = selectedItems.size,
            selectedTotalBytes = totalBytes,
            itemNoun = "photo",
            isScanning = isScanningFolder,
            enabled = !progress.isRunning,
            pickMediaIcon = Icons.Rounded.Collections,
            pickMediaLabel = "Select Photos",
            onPickMedia = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickFolder = { folderPicker.launch(null) },
            onClear = {
                selectedItems = emptyList()
                progress = BatchProgress()
            },
        )

        LiquidGlassCard(palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Output Format",
                    color = palette.text,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (targetFormat == OutputImageFormat.PNG) {
                        "EXIF: Stripped (PNG)"
                    } else if (preserveExif) {
                        "EXIF: Keep"
                    } else {
                        "EXIF: Strip"
                    },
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
                    val isSelected = targetFormat == format
                    TactileGlassPill(
                        onClick = { targetFormat = format },
                        palette = palette,
                        accentColor = palette.blue,
                        selected = isSelected,
                        enabled = !progress.isRunning,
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
                                text = if (format.isLossy) "Lossy" else "Lossless",
                                color = palette.subtext.copy(alpha = 0.8f),
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
            }

            if (targetFormat.isLossy) {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${targetFormat.label} Quality",
                        color = palette.subtext,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "${quality.toInt()}%",
                        color = palette.green,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Slider(
                    value = quality,
                    onValueChange = { quality = it },
                    valueRange = 10f..95f,
                    enabled = !progress.isRunning,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.green,
                        activeTrackColor = palette.green,
                        inactiveTrackColor = palette.track,
                    ),
                )
            } else {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "PNG uses lossless encoding; quality slider is not needed.",
                    color = palette.subtext,
                    fontSize = 12.sp,
                )
            }
        }

        AppleTactileButton(
            onClick = {
                activeJob?.cancel()
                activeJob = scope.launch {
                    FormatConverter.convertBatch(
                        context = context,
                        items = selectedItems,
                        targetFormat = targetFormat,
                        quality = quality.toInt(),
                        preserveExif = preserveExif,
                    ).collect { state ->
                        progress = state
                    }
                }
            },
            containerColor = palette.blue,
            enabled = selectedItems.isNotEmpty() && !progress.isRunning,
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
                    text = if (selectedItems.isEmpty()) {
                        "Convert to ${targetFormat.label}"
                    } else {
                        "Convert ${selectedItems.size} to ${targetFormat.label}"
                    },
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        BatchProgressCard(
            progress = progress,
            palette = palette,
            outputFolderLabel = SettingsStore.PHOTO_OUTPUT_FOLDER,
            onCancel = { activeJob?.cancel() },
            onDismiss = { progress = BatchProgress() },
        )
    }
}
