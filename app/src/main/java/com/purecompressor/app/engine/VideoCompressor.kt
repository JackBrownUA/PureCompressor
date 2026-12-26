package com.purecompressor.app.engine

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.purecompressor.app.data.BatchProgress
import com.purecompressor.app.data.MediaStoreSaver
import com.purecompressor.app.data.SelectedMediaItem
import com.purecompressor.app.data.VideoCodecOption
import com.purecompressor.app.data.VideoPreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Native hardware-accelerated video compressor built on AndroidX Media3 Transformer.
 * Supports H.264 / H.265 presets (1080p, 720p, 480p), live progress percentage, and cancellation.
 * Zero FFmpeg bloat.
 */
@OptIn(UnstableApi::class)
object VideoCompressor {

    private data class VideoMetadata(
        val width: Int,
        val height: Int,
        val rotation: Int,
        val bitrateBps: Int?,
    )

    fun compressBatch(
        context: Context,
        items: List<SelectedMediaItem>,
        preset: VideoPreset,
        codec: VideoCodecOption,
    ): Flow<BatchProgress> = callbackFlow {
        val total = items.size
        var savedBytes = 0L
        var originalTotal = 0L
        var outputTotal = 0L
        var succeeded = 0
        var failed = 0
        var activeTransformer: Transformer? = null
        val mainHandler = Handler(Looper.getMainLooper())

        trySend(BatchProgress(current = 0, total = total, isRunning = true))

        try {
            for ((index, item) in items.withIndex()) {
                currentCoroutineContext().ensureActive()
                trySend(
                    BatchProgress(
                        current = index,
                        total = total,
                        currentName = item.displayName,
                        savedBytes = savedBytes,
                        originalTotalBytes = originalTotal,
                        outputTotalBytes = outputTotal,
                        currentItemPercent = 0,
                        succeeded = succeeded,
                        failed = failed,
                        isRunning = true,
                    )
                )

                val meta = withContext(Dispatchers.IO) { readVideoMetadata(context, item.uri) }
                val tmpOutput = File.createTempFile("pc_vid_", ".mp4", context.cacheDir)

                try {
                    transformSingle(
                        context = context,
                        mainHandler = mainHandler,
                        inputUri = item.uri,
                        outputFile = tmpOutput,
                        meta = meta,
                        preset = preset,
                        codec = codec,
                        onTransformerCreated = { activeTransformer = it },
                        onProgress = { pct ->
                            trySend(
                                BatchProgress(
                                    current = index,
                                    total = total,
                                    currentName = item.displayName,
                                    savedBytes = savedBytes,
                                    originalTotalBytes = originalTotal,
                                    outputTotalBytes = outputTotal,
                                    currentItemPercent = pct,
                                    succeeded = succeeded,
                                    failed = failed,
                                    isRunning = true,
                                )
                            )
                        },
                    )

                    val outName = PhotoCompressionMath.buildOutputFileName(
                        originalName = item.displayName,
                        suffix = preset.shortSpec,
                        extension = "mp4",
                    )
                    val saved = withContext(Dispatchers.IO) {
                        MediaStoreSaver.saveVideoFile(
                            context = context,
                            sourceFile = tmpOutput,
                            displayName = outName,
                            mimeType = "video/mp4",
                        )
                    }

                    val itemOrig = item.sizeBytes
                    val itemOut = saved.byteCount
                    if (itemOrig > 0L) originalTotal += itemOrig
                    outputTotal += itemOut
                    if (itemOrig > itemOut) savedBytes += (itemOrig - itemOut)
                    succeeded++
                } catch (ce: CancellationException) {
                    tmpOutput.delete()
                    trySend(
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
                    close()
                    return@callbackFlow
                } catch (t: Throwable) {
                    failed++
                    trySend(
                        BatchProgress(
                            current = index + 1,
                            total = total,
                            currentName = item.displayName,
                            savedBytes = savedBytes,
                            originalTotalBytes = originalTotal,
                            outputTotalBytes = outputTotal,
                            succeeded = succeeded,
                            failed = failed,
                            isRunning = true,
                            errorMessage = t.message,
                        )
                    )
                } finally {
                    tmpOutput.delete()
                    activeTransformer = null
                }
            }

            trySend(
                BatchProgress(
                    current = total,
                    total = total,
                    savedBytes = savedBytes,
                    originalTotalBytes = originalTotal,
                    outputTotalBytes = outputTotal,
                    currentItemPercent = 100,
                    succeeded = succeeded,
                    failed = failed,
                    isRunning = false,
                    isFinished = true,
                )
            )
            close()
        } catch (_: CancellationException) {
            mainHandler.post { activeTransformer?.cancel() }
            trySend(
                BatchProgress(
                    current = succeeded + failed,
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
            close()
        }

        awaitClose {
            val t = activeTransformer
            activeTransformer = null
            if (t != null) {
                mainHandler.post { t.cancel() }
            }
        }
    }.flowOn(Dispatchers.Default)

    private suspend fun transformSingle(
        context: Context,
        mainHandler: Handler,
        inputUri: Uri,
        outputFile: File,
        meta: VideoMetadata?,
        preset: VideoPreset,
        codec: VideoCodecOption,
        onTransformerCreated: (Transformer) -> Unit,
        onProgress: (Int) -> Unit,
    ) = suspendCancellableCoroutine<Unit> { cont ->
        val progressHolder = ProgressHolder()
        var transformerRef: Transformer? = null
        var progressRunnable: Runnable? = null

        fun stopPolling() {
            progressRunnable?.let { mainHandler.removeCallbacks(it) }
            progressRunnable = null
        }

        mainHandler.post {
            if (!cont.isActive) return@post

            val videoBitrate = PhotoCompressionMath.effectiveVideoBitrate(preset, meta?.bitrateBps)
            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder()
                        .setBitrate(videoBitrate)
                        .build()
                )
                .build()

            val videoEffects = buildList<Effect> {
                val targetHeight = computeTargetPresentationHeight(meta, preset)
                if (targetHeight != null) {
                    add(Presentation.createForHeight(targetHeight))
                }
            }

            val mediaItem = MediaItem.fromUri(inputUri)
            val editedMediaItem = EditedMediaItem.Builder(mediaItem)
                .setEffects(Effects(emptyList(), videoEffects))
                .build()

            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    stopPolling()
                    onProgress(100)
                    if (cont.isActive) cont.resume(Unit)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    stopPolling()
                    if (cont.isActive) cont.resumeWithException(exportException)
                }
            }

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(codec.mimeType)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(listener)
                .build()

            transformerRef = transformer
            onTransformerCreated(transformer)

            try {
                transformer.start(editedMediaItem, outputFile.absolutePath)
            } catch (t: Throwable) {
                stopPolling()
                if (cont.isActive) cont.resumeWithException(t)
                return@post
            }

            val poller = object : Runnable {
                override fun run() {
                    val active = transformerRef ?: return
                    if (!cont.isActive) return
                    val state = active.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(progressHolder.progress.coerceIn(0, 99))
                    }
                    mainHandler.postDelayed(this, 250L)
                }
            }
            progressRunnable = poller
            mainHandler.postDelayed(poller, 250L)
        }

        cont.invokeOnCancellation {
            mainHandler.post {
                stopPolling()
                transformerRef?.cancel()
                transformerRef = null
            }
        }
    }

    private fun computeTargetPresentationHeight(meta: VideoMetadata?, preset: VideoPreset): Int? {
        if (meta == null || meta.width <= 0 || meta.height <= 0) {
            return preset.targetShortEdge
        }
        val rotated = meta.rotation == 90 || meta.rotation == 270
        val displayW = if (rotated) meta.height else meta.width
        val displayH = if (rotated) meta.width else meta.height
        val shortEdge = minOf(displayW, displayH)
        if (shortEdge <= preset.targetShortEdge) {
            return null // Never upscale; still re-encode with lower target bitrate
        }
        val scale = preset.targetShortEdge.toDouble() / shortEdge.toDouble()
        val rawH = (displayH * scale).toInt()
        return if (rawH % 2 == 0) rawH else (rawH - 1).coerceAtLeast(240)
    }

    private fun readVideoMetadata(context: Context, uri: Uri): VideoMetadata? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
            VideoMetadata(width, height, rotation, bitrate)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
