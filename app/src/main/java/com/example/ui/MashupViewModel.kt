package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.MashupExporter
import com.example.audio.MashupPreviewPlayer
import com.example.audio.MediaInspector
import com.example.model.CombineState
import com.example.model.ExportFormat
import com.example.model.ExportState
import com.example.model.MashupConfig
import com.example.model.MashupMode
import com.example.model.MashupTimelineCalculator
import com.example.model.StudioTab
import com.example.model.TimelineState
import com.example.model.TrackSlot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.math.max
import kotlin.math.min

data class MashupUiState(
    val activeTab: StudioTab = StudioTab.UPLOAD,
    val track1: TrackSlot = TrackSlot(slotIndex = 1),
    val track2: TrackSlot = TrackSlot(slotIndex = 2),
    val config: MashupConfig = MashupConfig(),
    val combineState: CombineState = CombineState.Idle,
    val exportState: ExportState = ExportState.Idle,
    val timeline: TimelineState = TimelineState(),
    val bannerError: String? = null,
    val bannerNotice: String? = null,
) {
    val bothLoaded: Boolean
        get() = track1.isLoaded && track2.isLoaded

    val estimatedMashupDurationMs: Long
        get() = MashupTimelineCalculator.computeTotalDurationMs(track1, track2, config)

    val currentConfigSignature: String
        get() = MashupExporter.buildConfigSignature(track1, track2, config)

    val isCombinedUpToDate: Boolean
        get() = (combineState as? CombineState.Ready)?.configSignature == currentConfigSignature
}

class MashupViewModel(application: Application) : AndroidViewModel(application) {
    private val previewPlayer = MashupPreviewPlayer(application, viewModelScope)
    private val exporter = MashupExporter(application)

    private val _uiState = MutableStateFlow(MashupUiState())
    val uiState: StateFlow<MashupUiState> = _uiState.asStateFlow()

    private var combineJob: Job? = null
    private var exportJob: Job? = null

    init {
        viewModelScope.launch {
            previewPlayer.timeline.collect { tl ->
                _uiState.update { it.copy(timeline = tl) }
            }
        }
    }

    fun onFilePicked(slotIndex: Int, uri: Uri) {
        val app = getApplication<Application>()
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }

        updateSlot(slotIndex) { it.copy(isLoading = true) }
        _uiState.update { it.copy(bannerError = null, bannerNotice = null) }

        viewModelScope.launch {
            try {
                val info = MediaInspector.inspect(app, uri)
                val newSlot = TrackSlot(
                    slotIndex = slotIndex,
                    uri = uri,
                    displayName = info.displayName,
                    mediaKind = info.mediaKind,
                    mimeType = info.mimeType,
                    durationMs = info.durationMs,
                    sampleRate = info.sampleRate,
                    channelCount = info.channelCount,
                    trimStartMs = 0L,
                    trimEndMs = info.durationMs,
                    volume = 1.0f,
                    speed = 1.0f,
                    waveform = info.waveform,
                    isLoading = false,
                )
                updateSlot(slotIndex) { newSlot }
                syncPreviewPlayer()
            } catch (e: Exception) {
                updateSlot(slotIndex) { TrackSlot(slotIndex = slotIndex, isLoading = false) }
                val msg = if (e.message == "NO_AUDIO_TRACK") {
                    app.getString(R.string.error_no_audio_track)
                } else {
                    app.getString(R.string.error_load_failed)
                }
                _uiState.update { it.copy(bannerError = msg) }
            }
        }
    }

    fun clearTrack(slotIndex: Int) {
        updateSlot(slotIndex) { TrackSlot(slotIndex = slotIndex) }
        syncPreviewPlayer()
    }

    fun updateVolume(slotIndex: Int, volume: Float) {
        updateSlot(slotIndex) { it.copy(volume = volume.coerceIn(0f, 1.5f)) }
        syncPreviewPlayer()
    }

    fun updateSpeed(slotIndex: Int, speed: Float) {
        updateSlot(slotIndex) { it.copy(speed = speed.coerceIn(0.75f, 1.25f)) }
        syncPreviewPlayer()
    }

    fun updateTrimRange(slotIndex: Int, startMs: Long, endMs: Long) {
        updateSlot(slotIndex) { slot ->
            val minWindow = min(1000L, slot.durationMs)
            val safeStart = startMs.coerceIn(0L, max(0L, slot.durationMs - minWindow))
            val safeEnd = endMs.coerceIn(safeStart + minWindow, slot.durationMs)
            slot.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
        }
        syncPreviewPlayer()
    }

    fun updateMode(mode: MashupMode) {
        _uiState.update { it.copy(config = it.config.copy(mode = mode)) }
        syncPreviewPlayer()
    }

    fun updateCrossfadeDuration(durationMs: Long) {
        _uiState.update {
            it.copy(config = it.config.copy(crossfadeDurationMs = durationMs.coerceIn(1000L, 12000L)))
        }
        syncPreviewPlayer()
    }

    fun updateTrack2Delay(delayMs: Long) {
        _uiState.update {
            it.copy(config = it.config.copy(track2DelayMs = delayMs.coerceIn(0L, 30_000L)))
        }
        syncPreviewPlayer()
    }

    fun updateLoopShorter(loop: Boolean) {
        _uiState.update { it.copy(config = it.config.copy(loopShorterTrack = loop)) }
        syncPreviewPlayer()
    }

    fun updateOutputTitle(title: String) {
        _uiState.update { it.copy(config = it.config.copy(outputTitle = title)) }
    }

    fun updateExportFormat(format: ExportFormat) {
        _uiState.update { it.copy(config = it.config.copy(exportFormat = format)) }
    }

    fun toggleSoloTrack(slotIndex: Int) {
        syncPreviewPlayer()
        previewPlayer.toggleSoloTrack(slotIndex)
    }

    fun toggleMashupPreview() {
        syncPreviewPlayer()
        previewPlayer.toggleMashupPreview()
    }

    fun seekMashup(positionMs: Long) {
        previewPlayer.seekMashup(positionMs)
    }

    fun togglePlayExported(filePath: String, durationMs: Long) {
        previewPlayer.togglePlayExported(filePath, durationMs)
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun combineSongs() {
        val state = _uiState.value
        if (!state.bothLoaded ||
            state.combineState is CombineState.Combining ||
            state.exportState is ExportState.Exporting
        ) return

        previewPlayer.stopAll()
        _uiState.update {
            it.copy(
                combineState = CombineState.Combining("Preparing tracks…", 0.02f),
                exportState = ExportState.Idle,
                bannerError = null,
                bannerNotice = null,
            )
        }

        combineJob = viewModelScope.launch {
            try {
                val combined = exporter.combineTracks(
                    track1 = state.track1,
                    track2 = state.track2,
                    config = state.config,
                    onProgress = { stage, progress ->
                        _uiState.update {
                            it.copy(combineState = CombineState.Combining(stage, progress))
                        }
                    },
                )
                _uiState.update { it.copy(combineState = combined) }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(combineState = CombineState.Idle) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        combineState = CombineState.Error(
                            e.localizedMessage ?: "Failed to combine songs. Please try another media file.",
                        ),
                    )
                }
            }
        }
    }

    fun cancelCombine() {
        combineJob?.cancel()
        combineJob = null
        _uiState.update { it.copy(combineState = CombineState.Idle) }
    }

    fun startExport() {
        val state = _uiState.value
        if (!state.bothLoaded ||
            state.exportState is ExportState.Exporting ||
            state.combineState is CombineState.Combining
        ) return

        previewPlayer.stopAll()
        _uiState.update {
            it.copy(
                exportState = ExportState.Exporting("Preparing export…", 0.05f),
                bannerError = null,
                bannerNotice = null,
            )
        }

        exportJob = viewModelScope.launch {
            try {
                val existingCombined = state.combineState as? CombineState.Ready
                val readyCombined = if (existingCombined != null &&
                    existingCombined.configSignature == state.currentConfigSignature &&
                    File(existingCombined.filePath).exists()
                ) {
                    _uiState.update {
                        it.copy(exportState = ExportState.Exporting("Saving to device storage…", 0.85f))
                    }
                    existingCombined
                } else {
                    val freshlyCombined = exporter.combineTracks(
                        track1 = state.track1,
                        track2 = state.track2,
                        config = state.config,
                        onProgress = { stage, progress ->
                            _uiState.update {
                                it.copy(exportState = ExportState.Exporting(stage, progress * 0.92f))
                            }
                        },
                    )
                    _uiState.update { it.copy(combineState = freshlyCombined) }
                    freshlyCombined
                }

                _uiState.update {
                    it.copy(exportState = ExportState.Exporting("Saving to device storage…", 0.96f))
                }
                val result = exporter.saveCombinedToDevice(readyCombined)
                _uiState.update { it.copy(exportState = result) }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(exportState = ExportState.Idle) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        exportState = ExportState.Error(
                            e.localizedMessage ?: "Export failed. Please try another media file.",
                        ),
                    )
                }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }

    fun dismissExportResult() {
        previewPlayer.stopAll()
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }

    fun saveCopyToUri(destUri: Uri) {
        val state = _uiState.value
        val filePath = (state.exportState as? ExportState.Success)?.cacheFilePath
            ?: (state.combineState as? CombineState.Ready)?.filePath
            ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val copied = withContext(Dispatchers.IO) {
                runCatching {
                    val src = File(filePath)
                    app.contentResolver.openOutputStream(destUri)?.use { out ->
                        FileInputStream(src).use { input ->
                            input.copyTo(out)
                        }
                    } ?: error("Output stream unavailable")
                }.isSuccess
            }
            _uiState.update {
                if (copied) {
                    it.copy(bannerNotice = "Saved a copy to selected storage location.")
                } else {
                    it.copy(bannerError = "Could not save copy to that location.")
                }
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerError = null, bannerNotice = null) }
    }

    fun resetStudio() {
        combineJob?.cancel()
        exportJob?.cancel()
        previewPlayer.stopAll()
        _uiState.value = MashupUiState()
    }

    private fun updateSlot(slotIndex: Int, transform: (TrackSlot) -> TrackSlot) {
        _uiState.update { state ->
            if (slotIndex == 1) {
                state.copy(track1 = transform(state.track1))
            } else {
                state.copy(track2 = transform(state.track2))
            }
        }
    }

    private fun syncPreviewPlayer() {
        val state = _uiState.value
        previewPlayer.updateSources(state.track1, state.track2, state.config)
    }

    override fun onCleared() {
        super.onCleared()
        combineJob?.cancel()
        exportJob?.cancel()
        previewPlayer.release()
    }
}
