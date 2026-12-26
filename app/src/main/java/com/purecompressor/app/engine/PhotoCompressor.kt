package com.purecompressor.app.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import com.purecompressor.app.data.BatchProgress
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
 * - Target File Size mode (binary search on quality + iterative smart downscaling)
 * - Proper EXIF orientation normalization (no sideways outputs)
 * - Optional EXIF metadata preservation or stripping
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
    ): Flow<BatchProgress> = flow {
        val total = items.size
        var savedBytes = 0L
        var originalTotal = 0L
        var outputTotal = 0L
        var succeeded = 0
        var failed = 0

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
                    isRunning = true,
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
                )
                val itemOrig = if (item.sizeBytes > 0L) item.sizeBytes else result.originalBytes
                originalTotal += itemOrig
                outputTotal += result.outputBytes
                if (itemOrig > result.outputBytes) {
                    savedBytes += (itemOrig - result.outputBytes)
                }
                succeeded++
            } catch (ce: CancellationException) {
                emit(
                    BatchProgress(
                        current = index,
                        total = total,
                        savedBytes = savedBytes,
                        originalTotalBytes = originalTotal,
                        outputTotalBytes = outputTotal,
                        succeeded = succeeded,
                        failed = failed,
                        cancelled = true,
                        isRunning = false,
                        isFinished = true,
                    )
                )
                throw ce
            } catch (_: Throwable) {
                failed++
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
                isRunning = false,
                isFinished = true,
            )
        )
    }.flowOn(Dispatchers.Default)

    private data class SingleResult(
        val originalBytes: Long,
        val outputBytes: Long,
    )

    private suspend fun compressSingle(
        context: Context,
        item: SelectedMediaItem,
        mode: PhotoCompressMode,
        quality: Int,
        targetSizeBytes: Long?,
        preserveExif: Boolean,
    ): SingleResult {
        val rawBytes = readUriBytes(context, item.uri)
        val sourceExif = readExifFromBytes(rawBytes)
        val orientation = sourceExif?.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        ) ?: ExifInterface.ORIENTATION_NORMAL

        val decoded = decodeSampledBitmap(rawBytes, MAX_INITIAL_EDGE)
            ?: throw IllegalStateException("Cannot decode image: ${item.displayName}")
        val oriented = applyExifOrientation(decoded, orientation)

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

        val encodedBytes = try {
            if (mode == PhotoCompressMode.TARGET_SIZE && targetSizeBytes != null && targetSizeBytes > 0L) {
                compressToTargetSize(oriented, outputFormat, targetSizeBytes)
            } else {
                encodeBitmap(oriented, outputFormat, quality)
            }
        } finally {
            oriented.recycle()
        }

        val finalBytes = if (preserveExif && sourceExif != null && outputFormat != OutputImageFormat.PNG) {
            applyExifMetadata(context, encodedBytes, sourceExif, outputFormat)
        } else {
            encodedBytes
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
        )

        return SingleResult(
            originalBytes = rawBytes.size.toLong(),
            outputBytes = finalBytes.size.toLong(),
        )
    }

    private suspend fun compressToTargetSize(
        source: Bitmap,
        format: OutputImageFormat,
        targetBytes: Long,
    ): ByteArray {
        val cache = HashMap<Int, ByteArray>()
        var currentBitmap = source
        var ownedBitmap = false
        var bestBytes: ByteArray? = null
        var scaleFactor = 1.0

        try {
            // Up to 6 downscale passes: try full resolution binary search first, then scale down
            repeat(6) { pass ->
                currentCoroutineContext().ensureActive()
                cache.clear()
                val search = PhotoCompressionMath.findBestQualityForTarget(
                    targetBytes = targetBytes,
                    minQuality = PhotoCompressionMath.MIN_QUALITY,
                    maxQuality = PhotoCompressionMath.MAX_QUALITY,
                ) { q ->
                    val bytes = cache.getOrPut(q) { encodeBitmap(currentBitmap, format, q) }
                    bytes.size
                }

                val candidate = cache[search.quality] ?: encodeBitmap(currentBitmap, format, search.quality)
                bestBytes = candidate

                if (search.metTarget) {
                    return candidate
                }

                // Downscale by 0.78 per pass to hit target cleanly without crushing sharpness
                scaleFactor *= 0.78
                val nextDims = PhotoCompressionMath.computeScaledDimensions(
                    width = source.width,
                    height = source.height,
                    scaleFactor = scaleFactor,
                )
                if (nextDims.width == currentBitmap.width && nextDims.height == currentBitmap.height) {
                    return candidate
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
            return bestBytes ?: encodeBitmap(source, format, PhotoCompressionMath.MIN_QUALITY)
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
        val clamped = quality.coerceIn(PhotoCompressionMath.MIN_QUALITY, PhotoCompressionMath.MAX_QUALITY)
        val out = ByteArrayOutputStream()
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
        return out.toByteArray()
    }

    internal fun readUriBytes(context: Context, uri: Uri): ByteArray {
        return context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Cannot read input URI: $uri")
    }

    internal fun readExifFromBytes(bytes: ByteArray): ExifInterface? {
        return runCatching { ExifInterface(bytes.inputStream()) }.getOrNull()
    }

    internal fun decodeSampledBitmap(bytes: ByteArray, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxEdge || bounds.outHeight / sampleSize > maxEdge) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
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
