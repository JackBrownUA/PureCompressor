package com.purecompressor.app.data

import android.net.Uri
import androidx.annotation.StringRes
import com.purecompressor.app.R

enum class MediaKind { IMAGE, VIDEO }

data class SelectedMediaItem(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String,
    val kind: MediaKind,
)

enum class OutputImageFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val isLossy: Boolean,
) {
    JPG(label = "JPG", extension = "jpg", mimeType = "image/jpeg", isLossy = true),
    PNG(label = "PNG", extension = "png", mimeType = "image/png", isLossy = false),
    WEBP(label = "WebP", extension = "webp", mimeType = "image/webp", isLossy = true),
}

enum class PhotoCompressMode(@StringRes val labelRes: Int) {
    QUALITY(R.string.mode_quality),
    TARGET_SIZE(R.string.mode_target_size),
}

enum class SizeUnit(@StringRes val labelRes: Int, val multiplierBytes: Long) {
    KB(R.string.unit_kb, 1024L),
    MB(R.string.unit_mb, 1024L * 1024L),
}

/**
 * Clean non-linear steps for the Target Size slider:
 * 50 KB .. 950 KB (step 50 KB, 19 stops) + 1.0 MB .. 5.0 MB (step 0.25 MB, 17 stops) = 36 stops.
 */
object TargetSizeScale {
    val stopsKb: List<Int> = buildList {
        var kb = 50
        while (kb <= 950) {
            add(kb)
            kb += 50
        }
        var quarterMb = 4 // 1.0 MB = 1024 KB
        while (quarterMb <= 20) { // 5.0 MB = 5120 KB
            add(quarterMb * 256)
            quarterMb++
        }
    }

    val defaultIndex: Int = stopsKb.indexOf(500).coerceAtLeast(0)
    val maxIndex: Int = stopsKb.lastIndex

    fun bytesAt(index: Int): Long = stopsKb[index.coerceIn(0, maxIndex)] * 1024L

    fun kbAt(index: Int): Int = stopsKb[index.coerceIn(0, maxIndex)]

    fun nearestIndexForKb(targetKb: Int): Int {
        return stopsKb.indices.minByOrNull { kotlin.math.abs(stopsKb[it] - targetKb) } ?: defaultIndex
    }
}

enum class VideoCodecOption(val label: String, val mimeType: String) {
    H264("H.264", "video/avc"),
    H265("H.265", "video/hevc"),
}

enum class VideoPreset(
    val key: String,
    @StringRes val labelRes: Int,
    val shortSpec: String,
    val targetShortEdge: Int,
    val targetBitrateBps: Int,
) {
    LIGHT(
        key = "light",
        labelRes = R.string.video_preset_light,
        shortSpec = "1080p",
        targetShortEdge = 1080,
        targetBitrateBps = 6_000_000,
    ),
    BALANCED(
        key = "balanced",
        labelRes = R.string.video_preset_balanced,
        shortSpec = "720p",
        targetShortEdge = 720,
        targetBitrateBps = 2_800_000,
    ),
    MESSENGER(
        key = "messenger",
        labelRes = R.string.video_preset_messenger,
        shortSpec = "480p",
        targetShortEdge = 480,
        targetBitrateBps = 1_100_000,
    ),
}

data class FailedMediaItem(
    val displayName: String,
    val reason: String,
)

data class BatchProgress(
    val current: Int = 0,
    val total: Int = 0,
    val currentName: String = "",
    val savedBytes: Long = 0L,
    val originalTotalBytes: Long = 0L,
    val outputTotalBytes: Long = 0L,
    val currentItemPercent: Int = 0,
    val succeeded: Int = 0,
    val failed: Int = 0,
    val failedItems: List<FailedMediaItem> = emptyList(),
    val cancelled: Boolean = false,
    val isRunning: Boolean = false,
    val isFinished: Boolean = false,
    val errorMessage: String? = null,
)
