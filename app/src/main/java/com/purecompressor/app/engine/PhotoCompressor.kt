package com.purecompressor.app.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import com.purecompressor.app.data.BatchProgress
import com.purecompressor.app.data.FailedMediaItem
import com.purecompressor.app.data.MediaStoreSaver
import com.purecompressor.app.data.OutputImageFormat
import com.purecompressor.app.data.PhotoCompressMode
import com.purecompressor.app.data.SelectedMediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * Batch on-device photo compressor supporting:
 * - Quality slider mode (10–95%)
 * - Target File Size mode (binary search on quality + iterative smart downscaling + EXIF reserve & overshoot guard)
 * - Streaming URI decode & EXIF read (low peak RAM even on 48–200 MP camera photos)
 * - ImageDecoder fallback on API 28+ for HEIC/HEIF/AVIF/UltraHDR
 * - Proper EXIF orientation normalization (no sideways outputs)
 * - Optional EXIF metadata preservation or stripping
 * - Resilient batch processing: per-file errors never abort the rest of the album
 */
object PhotoCompressor {

    private val PRESERVED_EXIF_TAGS = arrayOf(
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_F_NUMBER,
        ExifInterface.TAG_EXPOSURE_TIME,
        ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
        ExifInterface.TAG_FOCAL_LENGTH,
        ExifInterface.TAG_WHITE_BALANCE,
        ExifInterface.TAG_FLASH,
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_SOFTWARE,
        ExifInterface.TAG_ARTIST,
        ExifInterface.TAG_COPYRIGHT,
    )

    private const val MAX_INITIAL_EDGE = 4096

    fun compressBatch(
        context: Context,
        items: List<SelectedMediaItem>,
        mode: PhotoCompressMode,
        quality: Int,
        targetSizeBytes: Long?,
        preserveExif: Boolean,
        customOutputTreeUri: Uri? = null,
    ): Flow<BatchProgress> = flow {
        val total = items.size
        var savedBytes = 0L
        var originalTotal = 0L
        var outputTotal = 0L
        var succeeded = 0
        var failed = 0
        val failedItems = mutableListOf<FailedMediaItem>()
        var lastError: String? = null

        emit(BatchProgress(current = 0, total = total, isRunning = true))

        for ((index, item) in items.withIndex()) {
            currentCoroutineContext().ensureActive()
            emit(
                BatchProgress(
                    current = index,
                    total = total,
                    currentName = item.displayName,
                    savedBytes = savedBytes,
                    originalTotalBytes = originalTotal,
                    outputTotalBytes = outputTotal,
                    succeeded = succeeded,
                    failed = failed,
                    failedItems = failedItems.toList(),
                    isRunning = true,
                    errorMessage = lastError,
                )
            )

            try {
                val result = compressSingle(
                    context = context,
                    item = item,
                    mode = mode,
                    quality = quality.coerceIn(PhotoCompressionMath.MIN_QUALITY, PhotoCompressionMath.MAX_QUALITY),
                    targetSizeBytes = targetSizeBytes,
                    preserveExif = preserveExif,
                    customOutputTreeUri = customOutputTreeUri,
                )
                val itemOrig = if (item.sizeBytes > 0L) item.sizeBytes else result.originalBytes
                originalTotal += itemOrig
                outputTotal += result.outputBytes
                if (itemOrig > result.outputBytes) {
                    savedBytes += (itemOrig - result.outputBytes)
                }
                succeeded++
            } catch (ce: CancellationException) {
                // Cancellation state is handled deterministically by the caller/ViewModel.
                throw ce
            } catch (t: Throwable) {
                failed++
                val reason = t.localizedMessage?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
                lastError = reason
                failedItems.add(FailedMediaItem(displayName = item.displayName, reason = reason))
            }
        }

        emit(
            BatchProgress(
                current = total,
                total = total,
                savedBytes = savedBytes,
                originalTotalBytes = originalTotal,
                outputTotalBytes = outputTotal,
                succeeded = succeeded,
                failed = failed,
                failedItems = failedItems.toList(),
                isRunning = false,
                isFinished = true,
                errorMessage = lastError,
            )
        )
    }.flowOn(Dispatchers.Default)

    private data class SingleResult(
        val originalBytes: Long,
        val outputBytes: Long,
    )

    internal data class DecodedBitmapResult(
        val bitmap: Bitmap,
        val orientationAlreadyApplied: Boolean,
    )

    private suspend fun compressSingle(
        context: Context,
        item: SelectedMediaItem,
        mode: PhotoCompressMode,
        quality: Int,
        targetSizeBytes: Long?,
        preserveExif: Boolean,
        customOutputTreeUri: Uri?,
    ): SingleResult {
        val originalBytes = if (item.sizeBytes > 0L) {
            item.sizeBytes
        } else {
            queryUriByteSize(context, item.uri)
        }
        val sourceExif = readExifFromUri(context, item.uri)
        val orientation = sourceExif?.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        ) ?: ExifInterface.ORIENTATION_NORMAL

        val decoded = decodeSampledBitmapFromUri(context, item.uri, MAX_INITIAL_EDGE)
            ?: throw IllegalStateException("Cannot decode image")
        val oriented = if (decoded.orientationAlreadyApplied) {
            decoded.bitmap
        } else {
            applyExifOrientation(decoded.bitmap, orientation)
        }

        val resolvedFormat = PhotoCompressionMath.resolveImageFormatFromMimeOrName(
            item.mimeType,
            item.displayName,
        )
        // PNG is lossless, so Target Size mode encodes as JPEG to hit exact byte limits reliably
        val outputFormat = if (mode == PhotoCompressMode.TARGET_SIZE && !resolvedFormat.isLossy) {
            OutputImageFormat.JPG
        } else {
            resolvedFormat
        }
        val shouldWriteExif = preserveExif && sourceExif != null && outputFormat != OutputImageFormat.PNG

        val finalBytes = try {
            if (mode == PhotoCompressMode.TARGET_SIZE && targetSizeBytes != null && targetSizeBytes > 0L) {
                val initialBudget = PhotoCompressionMath.computeTargetBudgetWithExifReserve(
                    targetBytes = targetSizeBytes,
                    preserveExif = shouldWriteExif,
                )
                val encoded = compressToTargetSize(oriented, outputFormat, initialBudget)
                val withExif = if (shouldWriteExif) {
                    applyExifMetadata(context, encoded, sourceExif!!, outputFormat)
                } else {
                    encoded
                }

                // If actual EXIF tags exceeded our reserve and pushed the output over targetBytes,
                // tighten the budget using the exact measured EXIF overhead and re-encode once.
                if (shouldWriteExif && withExif.size > targetSizeBytes) {
                    val actualOverhead = (withExif.size - encoded.size).toLong().coerceAtLeast(0L)
                    val retryBudget = PhotoCompressionMath.computeAdjustedBudgetAfterExif(
                        targetBytes = targetSizeBytes,
                        actualExifOverheadBytes = actualOverhead,
                    )
                    val retryEncoded = compressToTargetSize(oriented, outputFormat, retryBudget)
                    applyExifMetadata(context, retryEncoded, sourceExif!!, outputFormat)
                } else {
                    withExif
                }
            } else {
                val encoded = encodeBitmap(oriented, outputFormat, quality)
                if (shouldWriteExif) {
                    applyExifMetadata(context, encoded, sourceExif!!, outputFormat)
                } else {
                    encoded
                }
            }
        } finally {
            if (!oriented.isRecycled) oriented.recycle()
        }

        val outName = PhotoCompressionMath.buildOutputFileName(
            originalName = item.displayName,
            suffix = "compressed",
            extension = outputFormat.extension,
        )

        MediaStoreSaver.savePhotoBytes(
            context = context,
            bytes = finalBytes,
            displayName = outName,
            mimeType = outputFormat.mimeType,
            customTreeUri = customOutputTreeUri,
        )

        return SingleResult(
            originalBytes = originalBytes,
            outputBytes = finalBytes.size.toLong(),
        )
    }

    /**
     * Memory-safe Target File Size encoder: reuses a single ByteArrayOutputStream and stores
     * only the single best encoded candidate instead of caching every binary-search step.
     */
    private suspend fun compressToTargetSize(
        source: Bitmap,
        format: OutputImageFormat,
        targetBytes: Long,
    ): ByteArray {
        val reusableOut = ByteArrayOutputStream(64 * 1024)
        var currentBitmap = source
        var ownedBitmap = false
        var bestUnderTarget: ByteArray? = null
        var bestUnderQuality = -1
        var smallestAttempt: ByteArray? = null
        var scaleFactor = 1.0

        fun encodeIntoBuffer(bitmap: Bitmap, quality: Int): Int {
            reusableOut.reset()
            writeBitmapToStream(bitmap, format, quality, reusableOut)
            return reusableOut.size()
        }

        try {
            // Up to 6 downscale passes: try full resolution binary search first, then scale down
            repeat(6) { pass ->
                currentCoroutineContext().ensureActive()
                bestUnderTarget = null
                bestUnderQuality = -1
                smallestAttempt = null

                val search = PhotoCompressionMath.findBestQualityForTarget(
                    targetBytes = targetBytes,
                    minQuality = PhotoCompressionMath.MIN_QUALITY,
                    maxQuality = PhotoCompressionMath.MAX_QUALITY,
                ) { q ->
                    val size = encodeIntoBuffer(currentBitmap, q)
                    if (size <= targetBytes && q >= bestUnderQuality) {
                        bestUnderQuality = q
                        bestUnderTarget = reusableOut.toByteArray()
                    }
                    if (smallestAttempt == null || size < smallestAttempt!!.size) {
                        smallestAttempt = reusableOut.toByteArray()
                    }
                    size
                }

                if (search.metTarget) {
                    return bestUnderTarget ?: encodeBitmap(currentBitmap, format, search.quality)
                }

                // Downscale by 0.78 per pass to hit target cleanly without crushing sharpness
                scaleFactor *= 0.78
                val nextDims = PhotoCompressionMath.computeScaledDimensions(
                    width = source.width,
                    height = source.height,
                    scaleFactor = scaleFactor,
                )
                if (nextDims.width == currentBitmap.width && nextDims.height == currentBitmap.height) {
                    return smallestAttempt ?: encodeBitmap(currentBitmap, format, PhotoCompressionMath.MIN_QUALITY)
                }

                val scaled = Bitmap.createScaledBitmap(source, nextDims.width, nextDims.height, true)
                if (ownedBitmap && currentBitmap != source) {
                    currentBitmap.recycle()
                }
                currentBitmap = scaled
                ownedBitmap = true

                // Safety check on last pass
                if (pass == 5) {
                    return encodeBitmap(currentBitmap, format, PhotoCompressionMath.MIN_QUALITY)
                }
            }
            return bestUnderTarget
                ?: smallestAttempt
                ?: encodeBitmap(source, format, PhotoCompressionMath.MIN_QUALITY)
        } finally {
            if (ownedBitmap && currentBitmap != source && !currentBitmap.isRecycled) {
                currentBitmap.recycle()
            }
        }
    }

    internal fun encodeBitmap(
        bitmap: Bitmap,
        format: OutputImageFormat,
        quality: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        writeBitmapToStream(bitmap, format, quality, out)
        return out.toByteArray()
    }

    private fun writeBitmapToStream(
        bitmap: Bitmap,
        format: OutputImageFormat,
        quality: Int,
        out: ByteArrayOutputStream,
    ) {
        val clamped = quality.coerceIn(PhotoCompressionMath.MIN_QUALITY, PhotoCompressionMath.MAX_QUALITY)
        val compressFormat = when (format) {
            OutputImageFormat.JPG -> Bitmap.CompressFormat.JPEG
            OutputImageFormat.PNG -> Bitmap.CompressFormat.PNG
            OutputImageFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
        }
        val effectiveQuality = if (format == OutputImageFormat.PNG) 100 else clamped
        bitmap.compress(compressFormat, effectiveQuality, out)
    }

    internal fun queryUriByteSize(context: Context, uri: Uri): Long {
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length >= 0L) afd.length else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    internal fun readExifFromUri(context: Context, uri: Uri): ExifInterface? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream)
            }
        }.getOrNull()
    }

    /**
     * Decodes a URI into a downsampled ARGB_8888 Bitmap.
     * Uses BitmapFactory first (bounds pass WITHOUT erroneously failing on null return from
     * inJustDecodeBounds=true), then falls back to ImageDecoder on API 28+ (which natively
     * handles HEIC, HEIF, AVIF, and UltraHDR and automatically applies EXIF orientation).
     */
    internal fun decodeSampledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxEdge: Int,
    ): DecodedBitmapResult? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val openedBounds = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
                true
            } ?: false
        }.getOrDefault(false)

        if (openedBounds && bounds.outWidth > 0 && bounds.outHeight > 0) {
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxEdge || bounds.outHeight / sampleSize > maxEdge) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bmp = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }.getOrNull()
            if (bmp != null) {
                return DecodedBitmapResult(bitmap = bmp, orientationAlreadyApplied = false)
            }
        }

        // Fallback to ImageDecoder (API 28+) for HEIC / AVIF / UltraHDR / non-standard streams
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val bmp = runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longest = maxOf(w, h)
                    if (longest > maxEdge && longest > 0) {
                        val scale = maxEdge.toDouble() / longest.toDouble()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1),
                        )
                    }
                }
            }.getOrNull()
            if (bmp != null) {
                // ImageDecoder automatically applies EXIF orientation
                return DecodedBitmapResult(bitmap = bmp, orientationAlreadyApplied = true)
            }
        }

        return null
    }

    internal fun applyExifOrientation(bitmap: Bitmap, exifOrientation: Int): Bitmap {
        val transform = PhotoCompressionMath.exifOrientationToTransform(exifOrientation)
        if (transform.isIdentity) return bitmap
        val matrix = Matrix().apply {
            if (transform.flipHorizontal) preScale(-1f, 1f)
            if (transform.flipVertical) preScale(1f, -1f)
            if (transform.rotationDegrees != 0f) postRotate(transform.rotationDegrees)
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated != bitmap) {
            bitmap.recycle()
        }
        return rotated
    }

    internal fun applyExifMetadata(
        context: Context,
        encodedBytes: ByteArray,
        sourceExif: ExifInterface,
        format: OutputImageFormat,
    ): ByteArray {
        val tmpFile = File.createTempFile("exif_", ".${format.extension}", context.cacheDir)
        return try {
            FileOutputStream(tmpFile).use { it.write(encodedBytes) }
            val dstExif = ExifInterface(tmpFile.absolutePath)
            var copiedAny = false
            for (tag in PRESERVED_EXIF_TAGS) {
                val value = sourceExif.getAttribute(tag)
                if (!value.isNullOrEmpty()) {
                    dstExif.setAttribute(tag, value)
                    copiedAny = true
                }
            }
            // Pixels are already rotated upright
            dstExif.setAttribute(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL.toString(),
            )
            if (copiedAny) {
                dstExif.saveAttributes()
            }
            tmpFile.readBytes()
        } catch (_: Throwable) {
            encodedBytes
        } finally {
            tmpFile.delete()
        }
    }
}
