package com.purecompressor.app.engine

import android.content.Context
import androidx.exifinterface.media.ExifInterface
import com.purecompressor.app.data.BatchProgress
import com.purecompressor.app.data.MediaStoreSaver
import com.purecompressor.app.data.OutputImageFormat
import com.purecompressor.app.data.SelectedMediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/**
 * Batch image format converter supporting JPG, PNG, and WebP
 * with configurable quality for lossy formats, EXIF orientation fix,
 * and optional EXIF preservation/stripping.
 */
object FormatConverter {

    private const val MAX_DECODE_EDGE = 4096

    fun convertBatch(
        context: Context,
        items: List<SelectedMediaItem>,
        targetFormat: OutputImageFormat,
        quality: Int,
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
                val rawBytes = PhotoCompressor.readUriBytes(context, item.uri)
                val sourceExif = PhotoCompressor.readExifFromBytes(rawBytes)
                val orientation = sourceExif?.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                ) ?: ExifInterface.ORIENTATION_NORMAL

                val decoded = PhotoCompressor.decodeSampledBitmap(rawBytes, MAX_DECODE_EDGE)
                    ?: throw IllegalStateException("Cannot decode ${item.displayName}")
                val oriented = PhotoCompressor.applyExifOrientation(decoded, orientation)

                val encoded = try {
                    PhotoCompressor.encodeBitmap(
                        bitmap = oriented,
                        format = targetFormat,
                        quality = quality.coerceIn(
                            PhotoCompressionMath.MIN_QUALITY,
                            PhotoCompressionMath.MAX_QUALITY,
                        ),
                    )
                } finally {
                    oriented.recycle()
                }

                val finalBytes = if (preserveExif && sourceExif != null && targetFormat != OutputImageFormat.PNG) {
                    PhotoCompressor.applyExifMetadata(context, encoded, sourceExif, targetFormat)
                } else {
                    encoded
                }

                val outName = PhotoCompressionMath.buildOutputFileName(
                    originalName = item.displayName,
                    suffix = "converted",
                    extension = targetFormat.extension,
                )

                MediaStoreSaver.savePhotoBytes(
                    context = context,
                    bytes = finalBytes,
                    displayName = outName,
                    mimeType = targetFormat.mimeType,
                )

                val itemOrig = if (item.sizeBytes > 0L) item.sizeBytes else rawBytes.size.toLong()
                val itemOut = finalBytes.size.toLong()
                originalTotal += itemOrig
                outputTotal += itemOut
                if (itemOrig > itemOut) {
                    savedBytes += (itemOrig - itemOut)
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
}
