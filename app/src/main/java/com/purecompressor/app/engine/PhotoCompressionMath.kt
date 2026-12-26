package com.purecompressor.app.engine

import com.purecompressor.app.data.OutputImageFormat
import com.purecompressor.app.data.SizeUnit
import com.purecompressor.app.data.VideoPreset
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure JVM math & naming helpers for PhotoCompressor, FormatConverter, and VideoCompressor.
 * Isolated from Android framework APIs so unit tests run fast and deterministically.
 */
object PhotoCompressionMath {

    const val MIN_QUALITY = 10
    const val MAX_QUALITY = 95
    const val MIN_DIMENSION_PX = 240
    const val DEFAULT_EXIF_RESERVE_BYTES = 24L * 1024L
    const val EXIF_RETRY_SAFETY_PAD_BYTES = 2L * 1024L

    /**
     * Reserves headroom for EXIF metadata so Target File Size outputs don't overshoot
     * after metadata tags are written back into the encoded file.
     * Caps the reserve at 20% of [targetBytes] so small targets remain achievable.
     */
    fun computeTargetBudgetWithExifReserve(
        targetBytes: Long,
        preserveExif: Boolean,
        estimatedExifOverheadBytes: Long = DEFAULT_EXIF_RESERVE_BYTES,
    ): Long {
        val safeTarget = targetBytes.coerceAtLeast(1L)
        if (!preserveExif) return safeTarget
        val maxReserve = (safeTarget * 0.20).toLong()
        val reserve = min(estimatedExifOverheadBytes.coerceAtLeast(0L), maxReserve)
        return (safeTarget - reserve).coerceAtLeast(1L)
    }

    /**
     * Computes a tightened target budget after measuring actual EXIF overhead
     * when the first EXIF-preserved output exceeded [targetBytes].
     */
    fun computeAdjustedBudgetAfterExif(
        targetBytes: Long,
        actualExifOverheadBytes: Long,
    ): Long {
        val safeTarget = targetBytes.coerceAtLeast(1L)
        val overhead = actualExifOverheadBytes.coerceAtLeast(0L)
        val subtracted = safeTarget - overhead - EXIF_RETRY_SAFETY_PAD_BYTES
        return subtracted.coerceAtLeast((safeTarget / 2L).coerceAtLeast(1L))
    }

    data class QualitySearchResult(
        val quality: Int,
        val byteSize: Int,
        val metTarget: Boolean,
    )

    data class Dimensions(val width: Int, val height: Int)

    data class ExifTransform(
        val rotationDegrees: Float,
        val flipHorizontal: Boolean,
        val flipVertical: Boolean,
    ) {
        val isIdentity: Boolean
            get() = rotationDegrees == 0f && !flipHorizontal && !flipVertical
    }

    /**
     * Binary searches quality in [minQuality..maxQuality] to find the highest quality
     * whose encoded byte size fits within [targetBytes].
     *
     * @param measure Encodes at the given quality and returns encoded byte count.
     */
    fun findBestQualityForTarget(
        targetBytes: Long,
        minQuality: Int = MIN_QUALITY,
        maxQuality: Int = MAX_QUALITY,
        measure: (quality: Int) -> Int,
    ): QualitySearchResult {
        val clampedMin = minQuality.coerceIn(1, 100)
        val clampedMax = maxQuality.coerceIn(clampedMin, 100)
        val safeTarget = targetBytes.coerceAtLeast(1L)

        // Fast check at max quality
        val maxSize = measure(clampedMax)
        if (maxSize <= safeTarget) {
            return QualitySearchResult(quality = clampedMax, byteSize = maxSize, metTarget = true)
        }

        // Fast check at min quality
        val minSize = measure(clampedMin)
        if (minSize > safeTarget) {
            return QualitySearchResult(quality = clampedMin, byteSize = minSize, metTarget = false)
        }

        var low = clampedMin
        var high = clampedMax
        var bestQuality = clampedMin
        var bestSize = minSize

        while (low <= high) {
            val mid = (low + high) ushr 1
            if (mid == clampedMin || mid == clampedMax) {
                // Already measured endpoints
                if (mid == clampedMin) {
                    low = mid + 1
                } else {
                    high = mid - 1
                }
                continue
            }
            val size = measure(mid)
            if (size <= safeTarget) {
                bestQuality = mid
                bestSize = size
                low = mid + 1
            } else {
                high = mid - 1
            }
        }

        return QualitySearchResult(
            quality = bestQuality,
            byteSize = bestSize,
            metTarget = bestSize <= safeTarget,
        )
    }

    /**
     * Computes scaled dimensions preserving aspect ratio, ensuring even numbers
     * and never upscaling or shrinking below [minDimension] (unless input is smaller).
     */
    fun computeScaledDimensions(
        width: Int,
        height: Int,
        scaleFactor: Double,
        minDimension: Int = MIN_DIMENSION_PX,
    ): Dimensions {
        if (width <= 0 || height <= 0) return Dimensions(max(1, width), max(1, height))
        val clampedScale = scaleFactor.coerceIn(0.05, 1.0)
        if (clampedScale >= 0.999) return Dimensions(width, height)

        val longest = max(width, height)
        val shortest = min(width, height)
        val floorScale = if (shortest <= minDimension) 1.0 else minDimension.toDouble() / shortest.toDouble()
        val effectiveScale = max(clampedScale, floorScale)

        val newW = makeEven((width * effectiveScale).roundToInt().coerceIn(1, width))
        val newH = makeEven((height * effectiveScale).roundToInt().coerceIn(1, height))
        return Dimensions(
            width = max(1, min(newW, longest)),
            height = max(1, min(newH, longest)),
        )
    }

    private fun makeEven(value: Int): Int {
        if (value <= 2) return value
        return if (value % 2 == 0) value else value - 1
    }

    /**
     * Parses a user-entered target size string (supporting comma or dot decimal) into bytes.
     * Returns null if input is blank, non-numeric, or <= 0.
     */
    fun parseTargetSizeBytes(rawInput: String, unit: SizeUnit): Long? {
        val normalized = rawInput.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val parsed = normalized.toDoubleOrNull() ?: return null
        if (!parsed.isFinite() || parsed <= 0.0) return null
        val bytes = (parsed * unit.multiplierBytes.toDouble()).toLong()
        return bytes.takeIf { it > 0L }
    }

    /**
     * Maps EXIF orientation tag values (ExifInterface.ORIENTATION_*) to rotation/flip transforms.
     */
    fun exifOrientationToTransform(exifOrientation: Int): ExifTransform = when (exifOrientation) {
        2 -> ExifTransform(0f, flipHorizontal = true, flipVertical = false)   // FLIP_HORIZONTAL
        3 -> ExifTransform(180f, flipHorizontal = false, flipVertical = false) // ROTATE_180
        4 -> ExifTransform(0f, flipHorizontal = false, flipVertical = true)   // FLIP_VERTICAL
        5 -> ExifTransform(90f, flipHorizontal = true, flipVertical = false)  // TRANSPOSE
        6 -> ExifTransform(90f, flipHorizontal = false, flipVertical = false) // ROTATE_90
        7 -> ExifTransform(270f, flipHorizontal = true, flipVertical = false) // TRANSVERSE
        8 -> ExifTransform(270f, flipHorizontal = false, flipVertical = false) // ROTATE_270
        else -> ExifTransform(0f, flipHorizontal = false, flipVertical = false)
    }

    /**
     * Resolves an [OutputImageFormat] from a MIME type or filename extension.
     */
    fun resolveImageFormatFromMimeOrName(mimeType: String?, fileName: String): OutputImageFormat {
        val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        return when {
            mime == "image/png" -> OutputImageFormat.PNG
            mime == "image/webp" -> OutputImageFormat.WEBP
            mime == "image/jpeg" || mime == "image/jpg" -> OutputImageFormat.JPG
            fileName.endsWith(".png", ignoreCase = true) -> OutputImageFormat.PNG
            fileName.endsWith(".webp", ignoreCase = true) -> OutputImageFormat.WEBP
            else -> OutputImageFormat.JPG
        }
    }

    /**
     * Builds a safe output filename without overwriting originals or producing double extensions.
     */
    fun buildOutputFileName(
        originalName: String,
        suffix: String,
        extension: String,
    ): String {
        val base = originalName
            .substringBeforeLast('.')
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|]+"), "_")
            .ifEmpty { "media" }
        val cleanExt = extension.trim().trimStart('.').lowercase(Locale.ROOT).ifEmpty { "jpg" }
        return "${base}_${suffix}.${cleanExt}"
    }

    /**
     * Computes a safe hardware video encoder bitrate clamped below source bitrate if known.
     */
    fun effectiveVideoBitrate(preset: VideoPreset, sourceBitrateBps: Int?): Int {
        val presetRate = preset.targetBitrateBps
        if (sourceBitrateBps == null || sourceBitrateBps <= 0) return presetRate
        // Target at most 85% of source bitrate when source is already lower than preset
        val capped = (sourceBitrateBps * 0.85).roundToInt().coerceAtLeast(300_000)
        return min(presetRate, capped)
    }

    /**
     * Human-readable byte formatter (B / KB / MB / GB).
     */
    fun formatBytes(bytes: Long): String {
        val absBytes = max(0L, bytes)
        return when {
            absBytes >= 1024L * 1024L * 1024L ->
                String.format(Locale.US, "%.2f GB", absBytes / (1024.0 * 1024.0 * 1024.0))
            absBytes >= 1024L * 1024L ->
                String.format(Locale.US, "%.2f MB", absBytes / (1024.0 * 1024.0))
            absBytes >= 1024L ->
                String.format(Locale.US, "%.1f KB", absBytes / 1024.0)
            else -> "$absBytes B"
        }
    }

    /**
     * Returns saved percentage clamped to [0..99] when output is smaller than original.
     */
    fun savedPercent(originalBytes: Long, outputBytes: Long): Int {
        if (originalBytes <= 0L || outputBytes >= originalBytes) return 0
        val saved = originalBytes - outputBytes
        return ((saved.toDouble() / originalBytes.toDouble()) * 100.0).roundToInt().coerceIn(0, 99)
    }
}
