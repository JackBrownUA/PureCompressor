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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecompressor.app.SettingsStore
import com.purecompressor.app.data.BatchProgress
import com.purecompressor.app.data.MediaKind
import com.purecompressor.app.data.PhotoCompressMode
import com.purecompressor.app.data.SafFolderScanner
import com.purecompressor.app.data.SelectedMediaItem
import com.purecompressor.app.data.SizeUnit
import com.purecompressor.app.engine.PhotoCompressionMath
import com.purecompressor.app.engine.PhotoCompressor
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun PhotoCompressScreen(
    palette: GlassPalette,
    preserveExif: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedItems by remember { mutableStateOf<List<SelectedMediaItem>>(emptyList()) }
    var isScanningFolder by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(PhotoCompressMode.QUALITY) }
    var quality by remember { mutableFloatStateOf(80f) }
    var targetInput by remember { mutableStateOf("500") }
    var targetUnit by remember { mutableStateOf(SizeUnit.KB) }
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

    val targetBytes = remember(targetInput, targetUnit) {
        PhotoCompressionMath.parseTargetSizeBytes(targetInput, targetUnit)
    }
    val totalSelectedBytes = remember(selectedItems) { selectedItems.sumOf { it.sizeBytes } }
    val canStart = selectedItems.isNotEmpty() && !progress.isRunning &&
        (mode == PhotoCompressMode.QUALITY || targetBytes != null)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Source picker card
        MediaSelectionCard(
            palette = palette,
            title = "Photo Compressor",
            subtitle = "Pick photos or an entire album folder. Originals stay untouched.",
            selectedCount = selectedItems.size,
            selectedTotalBytes = totalSelectedBytes,
            itemNoun = "photo",
            isScanning = isScanningFolder,
            enabled = !progress.isRunning,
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
            pickMediaIcon = Icons.Rounded.Collections,
            pickMediaLabel = "Select Photos",
        )

        // Mode & settings card
        LiquidGlassCard(palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Compression Mode",
                    color = palette.text,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (preserveExif) "EXIF: Keep" else "EXIF: Strip",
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
                    val isSelected = mode == option
                    TactileGlassPill(
                        onClick = { mode = option },
                        palette = palette,
                        accentColor = palette.blue,
                        selected = isSelected,
                        enabled = !progress.isRunning,
                        cornerRadiusDp = 16,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                    ) {
                        Text(
                            text = option.label,
                            color = if (isSelected) palette.text else palette.subtext,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            if (mode == PhotoCompressMode.QUALITY) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Quality",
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("10% (Smallest)", color = palette.subtext, fontSize = 11.sp)
                    Text("95% (Sharpest)", color = palette.subtext, fontSize = 11.sp)
                }
            } else {
                Text(
                    text = "Max output file size per photo",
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
                        value = targetInput,
                        onValueChange = { input ->
                            if (input.length <= 7 && input.all { it.isDigit() || it == '.' || it == ',' }) {
                                targetInput = input
                            }
                        },
                        singleLine = true,
                        enabled = !progress.isRunning,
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
                        val selected = targetUnit == unit
                        TactileGlassPill(
                            onClick = { targetUnit = unit },
                            palette = palette,
                            accentColor = palette.green,
                            selected = selected,
                            enabled = !progress.isRunning,
                            cornerRadiusDp = 14,
                            modifier = Modifier
                                .width(58.dp)
                                .height(50.dp),
                        ) {
                            Text(
                                text = unit.label,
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
                        Triple("200 KB", "200", SizeUnit.KB),
                        Triple("500 KB", "500", SizeUnit.KB),
                        Triple("1 MB", "1", SizeUnit.MB),
                        Triple("2 MB", "2", SizeUnit.MB),
                    )
                    quickPresets.forEach { (label, value, unit) ->
                        val isMatch = targetInput == value && targetUnit == unit
                        TactileGlassPill(
                            onClick = {
                                targetInput = value
                                targetUnit = unit
                            },
                            palette = palette,
                            accentColor = palette.blue,
                            selected = isMatch,
                            enabled = !progress.isRunning,
                            cornerRadiusDp = 12,
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp),
                        ) {
                            Text(
                                text = label,
                                color = if (isMatch) palette.text else palette.subtext,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        // Action button
        AppleTactileButton(
            onClick = {
                activeJob?.cancel()
                activeJob = scope.launch {
                    PhotoCompressor.compressBatch(
                        context = context,
                        items = selectedItems,
                        mode = mode,
                        quality = quality.toInt(),
                        targetSizeBytes = targetBytes,
                        preserveExif = preserveExif,
                    ).collect { state ->
                        progress = state
                    }
                }
            },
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
                    text = if (selectedItems.isEmpty()) {
                        "Compress Photos"
                    } else {
                        "Compress ${selectedItems.size} Photo${if (selectedItems.size == 1) "" else "s"}"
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

@Composable
internal fun MediaSelectionCard(
    palette: GlassPalette,
    title: String,
    subtitle: String,
    selectedCount: Int,
    selectedTotalBytes: Long,
    itemNoun: String,
    isScanning: Boolean,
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
                        text = "Pick Folder",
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
                    "Scanning folder..."
                } else {
                    val plural = if (selectedCount == 1) itemNoun else "${itemNoun}s"
                    val sizePart = if (selectedTotalBytes > 0L) {
                        " • ${PhotoCompressionMath.formatBytes(selectedTotalBytes)}"
                    } else ""
                    "$selectedCount $plural selected$sizePart"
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
                            text = "Clear",
                            color = palette.subtext,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp),
                        )
                    }
                }
            }
        }
    }
}
