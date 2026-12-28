package com.purecompressor.app.engine

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.purecompressor.app.data.BatchProgress
import com.purecompressor.app.data.FailedMediaItem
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
 * with configurable quality for lossy formats, streaming low-RAM decode,
 * EXIF orientation fix, optional EXIF preservation/stripping, and per-file error reporting.
 */
object FormatConverter {

    private const val MAX_DECODE_EDGE = 4096

    fun convertBatch(
        context: Context,
        items: List<SelectedMediaItem>,
        targetFormat: OutputImageFormat,
        quality: Int,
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
                val origBytes = if (item.sizeBytes > 0L) {
                    item.sizeBytes
                } else {
                    PhotoCompressor.queryUriByteSize(context, item.uri)
                }
                val sourceExif = PhotoCompressor.readExifFromUri(context, item.uri)
                val orientation = sourceExif?.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                ) ?: ExifInterface.ORIENTATION_NORMAL

                val decoded = PhotoCompressor.decodeSampledBitmapFromUri(context, item.uri, MAX_DECODE_EDGE)
                    ?: throw IllegalStateException("Cannot decode image")
                val oriented = if (decoded.orientationAlreadyApplied) {
                    decoded.bitmap
                } else {
                    PhotoCompressor.applyExifOrientation(decoded.bitmap, orientation)
                }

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
                    if (!oriented.isRecycled) oriented.recycle()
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
                    customTreeUri = customOutputTreeUri,
                )

                val itemOut = finalBytes.size.toLong()
                originalTotal += origBytes
                outputTotal += itemOut
                if (origBytes > itemOut) {
                    savedBytes += (origBytes - itemOut)
                }
                succeeded++
            } catch (ce: CancellationException) {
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
}
