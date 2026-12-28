package com.purecompressor.app

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.purecompressor.app.data.BatchProgress
import com.purecompressor.app.data.MediaKind
import com.purecompressor.app.data.OutputImageFormat
import com.purecompressor.app.data.PhotoCompressMode
import com.purecompressor.app.data.SafFolderScanner
import com.purecompressor.app.data.SelectedMediaItem
import com.purecompressor.app.data.TargetSizeScale
import com.purecompressor.app.data.VideoCodecOption
import com.purecompressor.app.data.VideoPreset
import com.purecompressor.app.engine.FormatConverter
import com.purecompressor.app.engine.PhotoCompressor
import com.purecompressor.app.engine.VideoCompressor
import com.purecompressor.app.ui.MainTab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PhotoUiState(
    val selectedItems: List<SelectedMediaItem> = emptyList(),
    val isScanningFolder: Boolean = false,
    @StringRes val emptyFolderMessageRes: Int? = null,
    val mode: PhotoCompressMode = PhotoCompressMode.QUALITY,
    val quality: Float = 80f,
    val targetSizeIndex: Int = TargetSizeScale.defaultIndex,
    val progress: BatchProgress = BatchProgress(),
)

data class VideoUiState(
    val selectedItems: List<SelectedMediaItem> = emptyList(),
    val isScanningFolder: Boolean = false,
    @StringRes val emptyFolderMessageRes: Int? = null,
    val preset: VideoPreset = VideoPreset.BALANCED,
    val codec: VideoCodecOption = VideoCodecOption.H264,
    val progress: BatchProgress = BatchProgress(),
)

data class ConvertUiState(
    val selectedItems: List<SelectedMediaItem> = emptyList(),
    val isScanningFolder: Boolean = false,
    @StringRes val emptyFolderMessageRes: Int? = null,
    val targetFormat: OutputImageFormat = OutputImageFormat.WEBP,
    val quality: Float = 85f,
    val progress: BatchProgress = BatchProgress(),
)

/**
 * Holds UI state and active compression/conversion jobs across tab switches
 * and configuration changes (screen rotation).
 */
class PureCompressorViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext

    private val _selectedTab = MutableStateFlow(MainTab.PHOTO)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _photoState = MutableStateFlow(PhotoUiState())
    val photoState: StateFlow<PhotoUiState> = _photoState.asStateFlow()

    private val _videoState = MutableStateFlow(VideoUiState())
    val videoState: StateFlow<VideoUiState> = _videoState.asStateFlow()

    private val _convertState = MutableStateFlow(ConvertUiState())
    val convertState: StateFlow<ConvertUiState> = _convertState.asStateFlow()

    private var photoJob: Job? = null
    private var videoJob: Job? = null
    private var convertJob: Job? = null

    private var photoRunId = 0L
    private var videoRunId = 0L
    private var convertRunId = 0L

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    // ---- Photo tab ----

    fun setPhotoMode(mode: PhotoCompressMode) {
        _photoState.update { it.copy(mode = mode) }
    }

    fun setPhotoQuality(quality: Float) {
        _photoState.update { it.copy(quality = quality) }
    }

    fun setPhotoTargetSizeIndex(index: Int) {
        val clamped = index.coerceIn(0, TargetSizeScale.maxIndex)
        _photoState.update { it.copy(targetSizeIndex = clamped) }
    }

    fun onPhotosPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val items = SafFolderScanner.resolvePickedUris(appContext, uris, MediaKind.IMAGE)
            _photoState.update {
                it.copy(
                    selectedItems = items,
                    emptyFolderMessageRes = null,
                    progress = BatchProgress(),
                )
            }
        }
    }

    fun onPhotoFolderPicked(treeUri: Uri?) {
        if (treeUri == null) return
        _photoState.update { it.copy(isScanningFolder = true, emptyFolderMessageRes = null) }
        viewModelScope.launch {
            val items = SafFolderScanner.scanFolder(appContext, treeUri, MediaKind.IMAGE)
            _photoState.update {
                it.copy(
                    selectedItems = items,
                    isScanningFolder = false,
                    emptyFolderMessageRes = if (items.isEmpty()) R.string.empty_folder_photos else null,
                    progress = BatchProgress(),
                )
            }
        }
    }

    fun clearPhotos() {
        _photoState.update {
            it.copy(
                selectedItems = emptyList(),
                emptyFolderMessageRes = null,
                progress = BatchProgress(),
            )
        }
    }

    fun dismissPhotoProgress() {
        _photoState.update { it.copy(progress = BatchProgress()) }
    }

    fun startPhotoCompression(
        preserveExif: Boolean,
        customOutputTreeUri: Uri? = null,
    ) {
        val state = _photoState.value
        val targetBytes = TargetSizeScale.bytesAt(state.targetSizeIndex)
        if (state.selectedItems.isEmpty() || state.progress.isRunning) return

        photoJob?.cancel()
        val runId = ++photoRunId
        _photoState.update {
            it.copy(progress = BatchProgress(total = state.selectedItems.size, isRunning = true))
        }

        photoJob = viewModelScope.launch {
            try {
                PhotoCompressor.compressBatch(
                    context = appContext,
                    items = state.selectedItems,
                    mode = state.mode,
                    quality = state.quality.toInt(),
                    targetSizeBytes = if (state.mode == PhotoCompressMode.TARGET_SIZE) targetBytes else null,
                    preserveExif = preserveExif,
                    customOutputTreeUri = customOutputTreeUri,
                ).collect { batch ->
                    if (photoRunId == runId) {
                        _photoState.update { it.copy(progress = batch) }
                    }
                }
            } catch (_: CancellationException) {
                if (photoRunId == runId) {
                    _photoState.update {
                        it.copy(progress = it.progress.asCancelled())
                    }
                }
            } finally {
                if (photoRunId == runId && _photoState.value.progress.isRunning) {
                    _photoState.update {
                        it.copy(progress = it.progress.copy(isRunning = false, isFinished = true))
                    }
                }
            }
        }
    }

    fun cancelPhotoCompression() {
        photoRunId++
        photoJob?.cancel()
        photoJob = null
        _photoState.update {
            it.copy(progress = it.progress.asCancelled())
        }
    }

    // ---- Video tab ----

    fun setVideoPreset(preset: VideoPreset) {
        _videoState.update { it.copy(preset = preset) }
    }

    fun setVideoCodec(codec: VideoCodecOption) {
        _videoState.update { it.copy(codec = codec) }
    }

    fun onVideosPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val items = SafFolderScanner.resolvePickedUris(appContext, uris, MediaKind.VIDEO)
            _videoState.update {
                it.copy(
                    selectedItems = items,
                    emptyFolderMessageRes = null,
                    progress = BatchProgress(),
                )
            }
        }
    }

    fun onVideoFolderPicked(treeUri: Uri?) {
        if (treeUri == null) return
        _videoState.update { it.copy(isScanningFolder = true, emptyFolderMessageRes = null) }
        viewModelScope.launch {
            val items = SafFolderScanner.scanFolder(appContext, treeUri, MediaKind.VIDEO)
            _videoState.update {
                it.copy(
                    selectedItems = items,
                    isScanningFolder = false,
                    emptyFolderMessageRes = if (items.isEmpty()) R.string.empty_folder_videos else null,
                    progress = BatchProgress(),
                )
            }
        }
    }

    fun clearVideos() {
        _videoState.update {
            it.copy(
                selectedItems = emptyList(),
                emptyFolderMessageRes = null,
                progress = BatchProgress(),
            )
        }
    }

    fun dismissVideoProgress() {
        _videoState.update { it.copy(progress = BatchProgress()) }
    }

    fun startVideoCompression(customOutputTreeUri: Uri? = null) {
        val state = _videoState.value
        if (state.selectedItems.isEmpty() || state.progress.isRunning) return

        videoJob?.cancel()
        val runId = ++videoRunId
        _videoState.update {
            it.copy(progress = BatchProgress(total = state.selectedItems.size, isRunning = true))
        }

        videoJob = viewModelScope.launch {
            try {
                VideoCompressor.compressBatch(
                    context = appContext,
                    items = state.selectedItems,
                    preset = state.preset,
                    codec = state.codec,
                    customOutputTreeUri = customOutputTreeUri,
                ).collect { batch ->
                    if (videoRunId == runId) {
                        _videoState.update { it.copy(progress = batch) }
                    }
                }
            } catch (_: CancellationException) {
                if (videoRunId == runId) {
                    _videoState.update {
                        it.copy(progress = it.progress.asCancelled())
                    }
                }
            } finally {
                if (videoRunId == runId && _videoState.value.progress.isRunning) {
                    _videoState.update {
                        it.copy(progress = it.progress.copy(isRunning = false, isFinished = true))
                    }
                }
            }
        }
    }

    fun cancelVideoCompression() {
        videoRunId++
        videoJob?.cancel()
        videoJob = null
        _videoState.update {
            it.copy(progress = it.progress.asCancelled())
        }
    }

    // ---- Format converter tab ----

    fun setConvertFormat(format: OutputImageFormat) {
        _convertState.update { it.copy(targetFormat = format) }
    }

    fun setConvertQuality(quality: Float) {
        _convertState.update { it.copy(quality = quality) }
    }

    fun onConvertPhotosPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val items = SafFolderScanner.resolvePickedUris(appContext, uris, MediaKind.IMAGE)
            _convertState.update {
                it.copy(
                    selectedItems = items,
                    emptyFolderMessageRes = null,
                    progress = BatchProgress(),
                )
            }
        }
    }

    fun onConvertFolderPicked(treeUri: Uri?) {
        if (treeUri == null) return
        _convertState.update { it.copy(isScanningFolder = true, emptyFolderMessageRes = null) }
        viewModelScope.launch {
            val items = SafFolderScanner.scanFolder(appContext, treeUri, MediaKind.IMAGE)
            _convertState.update {
                it.copy(
                    selectedItems = items,
                    isScanningFolder = false,
                    emptyFolderMessageRes = if (items.isEmpty()) R.string.empty_folder_photos else null,
                    progress = BatchProgress(),
                )
            }
        }
    }

    fun clearConvertPhotos() {
        _convertState.update {
            it.copy(
                selectedItems = emptyList(),
                emptyFolderMessageRes = null,
                progress = BatchProgress(),
            )
        }
    }

    fun dismissConvertProgress() {
        _convertState.update { it.copy(progress = BatchProgress()) }
    }

    fun startFormatConversion(
        preserveExif: Boolean,
        customOutputTreeUri: Uri? = null,
    ) {
        val state = _convertState.value
        if (state.selectedItems.isEmpty() || state.progress.isRunning) return

        convertJob?.cancel()
        val runId = ++convertRunId
        _convertState.update {
            it.copy(progress = BatchProgress(total = state.selectedItems.size, isRunning = true))
        }

        convertJob = viewModelScope.launch {
            try {
                FormatConverter.convertBatch(
                    context = appContext,
                    items = state.selectedItems,
                    targetFormat = state.targetFormat,
                    quality = state.quality.toInt(),
                    preserveExif = preserveExif,
                    customOutputTreeUri = customOutputTreeUri,
                ).collect { batch ->
                    if (convertRunId == runId) {
                        _convertState.update { it.copy(progress = batch) }
                    }
                }
            } catch (_: CancellationException) {
                if (convertRunId == runId) {
                    _convertState.update {
                        it.copy(progress = it.progress.asCancelled())
                    }
                }
            } finally {
                if (convertRunId == runId && _convertState.value.progress.isRunning) {
                    _convertState.update {
                        it.copy(progress = it.progress.copy(isRunning = false, isFinished = true))
                    }
                }
            }
        }
    }

    fun cancelFormatConversion() {
        convertRunId++
        convertJob?.cancel()
        convertJob = null
        _convertState.update {
            it.copy(progress = it.progress.asCancelled())
        }
    }

    private fun BatchProgress.asCancelled(): BatchProgress = copy(
        cancelled = true,
        isRunning = false,
        isFinished = true,
    )
}
