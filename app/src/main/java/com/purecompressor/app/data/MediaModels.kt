package com.purecompressor.app.data

import android.net.Uri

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

enum class PhotoCompressMode(val label: String) {
    QUALITY("Quality"),
    TARGET_SIZE("Target Size"),
}

enum class SizeUnit(val label: String, val multiplierBytes: Long) {
    KB("KB", 1024L),
    MB("MB", 1024L * 1024L),
}

enum class VideoCodecOption(val label: String, val mimeType: String) {
    H264("H.264", "video/avc"),
    H265("H.265", "video/hevc"),
}

enum class VideoPreset(
    val key: String,
    val label: String,
    val shortSpec: String,
    val targetShortEdge: Int,
    val targetBitrateBps: Int,
) {
    LIGHT(
        key = "light",
        label = "Light",
        shortSpec = "1080p",
        targetShortEdge = 1080,
        targetBitrateBps = 6_000_000,
    ),
    BALANCED(
        key = "balanced",
        label = "Balanced",
        shortSpec = "720p",
        targetShortEdge = 720,
        targetBitrateBps = 2_800_000,
    ),
    MESSENGER(
        key = "messenger",
        label = "Messenger",
        shortSpec = "480p",
        targetShortEdge = 480,
        targetBitrateBps = 1_100_000,
    ),
}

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
    val cancelled: Boolean = false,
    val isRunning: Boolean = false,
    val isFinished: Boolean = false,
    val errorMessage: String? = null,
)
