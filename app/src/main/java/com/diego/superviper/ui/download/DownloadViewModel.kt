package com.diego.superviper.ui.download

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.diego.superviper.EngineInitState
import com.diego.superviper.SuperViperApp
import com.diego.superviper.data.downloader.DownloadCoordinator
import com.diego.superviper.data.downloader.MediaDownloaderRepository
import com.diego.superviper.data.settings.AppSettingsRepository
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.domain.model.MediaAsset
import com.diego.superviper.domain.model.VideoQuality
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel de la pantalla principal y de la hoja flotante para analizar, recortar y encolar descargas.
 */
class DownloadViewModel(
    private val engineState: StateFlow<EngineInitState>,
    private val downloaderRepository: MediaDownloaderRepository,
    private val downloadCoordinator: DownloadCoordinator,
    private val settingsRepository: AppSettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DownloadUiState())
    val uiState: StateFlow<DownloadUiState> = _uiState.asStateFlow()

    private var analyzeJob: Job? = null
    private var pendingSharedUrl: String? = null
    private var defaultMode: DownloadMode = DownloadMode.VIDEO
    private var defaultQuality: VideoQuality = VideoQuality.MAX

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                defaultMode = settings.defaultMode
                defaultQuality = settings.defaultQuality
                _uiState.update { state ->
                    if (!state.isDownloading && state.mediaInfo == null) {
                        state.copy(
                            selectedMode = settings.defaultMode,
                            selectedQuality = settings.defaultQuality
                        )
                    } else {
                        state
                    }
                }
            }
        }

        viewModelScope.launch {
            engineState.collect { state ->
                if (state is EngineInitState.Ready && pendingSharedUrl != null) {
                    val sharedUrl = pendingSharedUrl
                    pendingSharedUrl = null
                    if (!sharedUrl.isNullOrBlank()) {
                        analyzeUrl(sharedUrl)
                    }
                }
            }
        }

        viewModelScope.launch {
            downloadCoordinator.state.collect { active ->
                _uiState.update { state ->
                    state.copy(
                        isDownloading = active.isDownloading,
                        currentTaskTitle = active.currentTaskTitle,
                        downloadProgress = active.progress,
                        downloadStatusText = active.statusText,
                        etaSeconds = active.etaSeconds,
                        currentBatchIndex = active.currentBatchIndex,
                        totalBatchCount = active.totalBatchCount,
                        queuedItems = active.queuedItems,
                        errorMessage = active.errorMessage
                            ?: if (active.isDownloading) null else state.errorMessage,
                        successMessage = active.successMessage
                            ?: if (active.isDownloading) null else state.successMessage,
                        lastDownloadedItem = active.lastDownloadedItem ?: state.lastDownloadedItem
                    )
                }
            }
        }
    }

    fun onUrlChanged(newValue: String) {
        downloadCoordinator.clearFeedback()
        _uiState.update { state ->
            state.copy(
                urlInput = newValue,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun onPasteText(rawClipboardText: String) {
        val extracted = downloaderRepository.extractUrl(rawClipboardText)
            ?: rawClipboardText.trim()
        downloadCoordinator.clearFeedback()
        _uiState.update { state ->
            state.copy(
                urlInput = extracted,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun pasteAndAnalyze(rawText: String) {
        val extracted = downloaderRepository.extractUrl(rawText) ?: rawText.trim()
        if (extracted.isBlank()) return
        downloadCoordinator.clearFeedback()
        _uiState.update { state ->
            state.copy(
                urlInput = extracted,
                errorMessage = null,
                successMessage = null
            )
        }
        analyzeUrl(extracted)
    }

    fun onClear() {
        analyzeJob?.cancel()
        downloadCoordinator.clearFeedback()
        _uiState.update {
            it.copy(
                urlInput = "",
                selectedMode = defaultMode,
                selectedQuality = defaultQuality,
                isAnalyzing = false,
                mediaInfo = null,
                selectedAssetIds = emptySet(),
                trimEnabled = false,
                trimStartInput = "00:00",
                trimEndInput = "",
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun onModeSelected(mode: DownloadMode) {
        if (mode == DownloadMode.IMAGE) return
        _uiState.update {
            it.copy(
                selectedMode = mode,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun onQualitySelected(quality: VideoQuality) {
        _uiState.update {
            it.copy(
                selectedQuality = quality,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun onToggleTrim(enabled: Boolean) {
        _uiState.update {
            it.copy(
                trimEnabled = enabled,
                errorMessage = null
            )
        }
    }

    fun onTrimStartChanged(value: String) {
        _uiState.update { it.copy(trimStartInput = value, errorMessage = null) }
    }

    fun onTrimEndChanged(value: String) {
        _uiState.update { it.copy(trimEndInput = value, errorMessage = null) }
    }

    fun onToggleAssetSelection(assetId: String) {
        _uiState.update { state ->
            val next = if (assetId in state.selectedAssetIds) {
                state.selectedAssetIds - assetId
            } else {
                state.selectedAssetIds + assetId
            }
            state.copy(
                selectedAssetIds = next,
                errorMessage = null
            )
        }
    }

    fun onSelectAllAssets() {
        val allIds = _uiState.value.mediaInfo?.assets?.map { it.id }?.toSet().orEmpty()
        _uiState.update {
            it.copy(
                selectedAssetIds = allIds,
                errorMessage = null
            )
        }
    }

    fun onClearAssetSelection() {
        _uiState.update {
            it.copy(
                selectedAssetIds = emptySet(),
                errorMessage = null
            )
        }
    }

    /**
     * Recibe un texto compartido desde otra aplicación, extrae la URL y la analiza.
     */
    fun onSharedTextReceived(rawSharedText: String) {
        val extracted = downloaderRepository.extractUrl(rawSharedText)
            ?: rawSharedText.trim()
        if (extracted.isBlank()) return

        if (!_uiState.value.isDownloading) {
            downloadCoordinator.clearFeedback()
        }

        _uiState.update {
            it.copy(
                urlInput = extracted,
                errorMessage = null,
                successMessage = null,
                mediaInfo = null,
                selectedAssetIds = emptySet(),
                trimEnabled = false
            )
        }

        if (engineState.value is EngineInitState.Ready) {
            pendingSharedUrl = null
            analyzeUrl(extracted)
        } else {
            pendingSharedUrl = extracted
        }
    }

    fun analyzeUrl(explicitUrl: String? = null, forcePlaylist: Boolean = false) {
        val currentState = _uiState.value
        val targetUrl = (explicitUrl ?: currentState.urlInput).trim()
        if (targetUrl.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Pega o escribe un enlace antes de analizar.")
            }
            return
        }

        when (engineState.value) {
            is EngineInitState.Initializing -> {
                _uiState.update {
                    it.copy(errorMessage = "El motor yt-dlp aún se está iniciando. Intenta en unos segundos.")
                }
                return
            }
            is EngineInitState.Error -> {
                _uiState.update {
                    it.copy(errorMessage = "El motor multimedia no pudo iniciarse. Reintenta arriba.")
                }
                return
            }
            is EngineInitState.Ready -> Unit
        }

        downloadCoordinator.clearFeedback()
        analyzeJob?.cancel()
        analyzeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    urlInput = targetUrl,
                    isAnalyzing = true,
                    mediaInfo = null,
                    selectedAssetIds = emptySet(),
                    trimEnabled = false,
                    trimStartInput = "00:00",
                    trimEndInput = "",
                    errorMessage = null,
                    successMessage = null
                )
            }

            val result = downloaderRepository.fetchMediaInfo(
                rawUrl = targetUrl,
                forcePlaylist = forcePlaylist
            )
            result.fold(
                onSuccess = { info ->
                    val defaultEndText = if (info.durationSeconds > 0 && !info.isCarousel) {
                        info.formattedDuration()
                    } else {
                        ""
                    }
                    _uiState.update {
                        it.copy(
                            urlInput = info.sourceUrl,
                            isAnalyzing = false,
                            mediaInfo = info,
                            selectedMode = defaultMode,
                            selectedQuality = defaultQuality,
                            selectedAssetIds = info.assets.map { asset -> asset.id }.toSet(),
                            trimEnabled = false,
                            trimStartInput = "00:00",
                            trimEndInput = defaultEndText,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isAnalyzing = false,
                            mediaInfo = null,
                            selectedAssetIds = emptySet(),
                            errorMessage = error.message ?: "No se pudo analizar el enlace."
                        )
                    }
                }
            )
        }
    }

    /**
     * Expande toda la lista de reproducción cuando el enlace contiene parámetro list=.
     */
    fun loadFullPlaylist() {
        val currentUrl = _uiState.value.mediaInfo?.sourceUrl ?: _uiState.value.urlInput
        if (currentUrl.isNotBlank()) {
            analyzeUrl(explicitUrl = currentUrl, forcePlaylist = true)
        }
    }

    /**
     * Encola los elementos seleccionados (o el elemento único) en la cola FIFO.
     */
    fun startDownload() {
        val currentState = _uiState.value
        val mediaInfo = currentState.mediaInfo ?: return
        if (currentState.isAnalyzing) return

        val targets = if (mediaInfo.isCarousel) {
            mediaInfo.assets.filter { it.id in currentState.selectedAssetIds }
        } else {
            mediaInfo.assets
        }

        if (targets.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "Selecciona al menos un elemento para descargar.")
            }
            return
        }

        var trimStartSec: Int? = null
        var trimEndSec: Int? = null
        if (!mediaInfo.isCarousel && mediaInfo.hasVideo && currentState.trimEnabled) {
            val startParsed = parseTimeToSeconds(currentState.trimStartInput)
            val endParsed = if (currentState.trimEndInput.isBlank()) {
                null
            } else {
                parseTimeToSeconds(currentState.trimEndInput)
            }

            if (currentState.trimStartInput.isNotBlank() && startParsed == null) {
                _uiState.update {
                    it.copy(errorMessage = "Formato de inicio inválido. Usa mm:ss (ej. 00:15).")
                }
                return
            }
            if (currentState.trimEndInput.isNotBlank() && endParsed == null) {
                _uiState.update {
                    it.copy(errorMessage = "Formato de fin inválido. Usa mm:ss (ej. 01:30).")
                }
                return
            }
            val startVal = startParsed ?: 0
            if (endParsed != null && endParsed <= startVal) {
                _uiState.update {
                    it.copy(errorMessage = "El tiempo final del recorte debe ser mayor al inicial.")
                }
                return
            }
            trimStartSec = startVal
            trimEndSec = endParsed
        }

        enqueueTargets(targets, trimStartSec, trimEndSec)
    }

    /**
     * Encola un elemento individual desde un carrusel o playlist.
     */
    fun downloadSingleAsset(asset: MediaAsset) {
        if (_uiState.value.isAnalyzing) return
        enqueueTargets(listOf(asset), null, null)
    }

    private fun enqueueTargets(
        targets: List<MediaAsset>,
        trimStartSeconds: Int?,
        trimEndSeconds: Int?
    ) {
        if (engineState.value !is EngineInitState.Ready) {
            _uiState.update {
                it.copy(errorMessage = "El motor multimedia aún no está listo.")
            }
            return
        }

        val currentState = _uiState.value
        downloadCoordinator.enqueueDownloads(
            targets = targets,
            mode = currentState.selectedMode,
            quality = currentState.selectedQuality,
            trimStartSeconds = trimStartSeconds,
            trimEndSeconds = trimEndSeconds
        )
    }

    fun removeQueuedItem(taskId: String) {
        downloadCoordinator.removeQueuedItem(taskId)
    }

    fun cancelDownload() {
        downloadCoordinator.cancelDownload()
    }

    fun dismissMessages() {
        downloadCoordinator.clearFeedback()
        _uiState.update {
            it.copy(
                errorMessage = null,
                successMessage = null
            )
        }
    }

    private fun parseTimeToSeconds(raw: String): Int? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split(":")
        return when (parts.size) {
            1 -> parts[0].toIntOrNull()?.takeIf { it >= 0 }
            2 -> {
                val mins = parts[0].toIntOrNull() ?: return null
                val secs = parts[1].toIntOrNull() ?: return null
                if (mins < 0 || secs !in 0..59) null else mins * 60 + secs
            }
            3 -> {
                val hrs = parts[0].toIntOrNull() ?: return null
                val mins = parts[1].toIntOrNull() ?: return null
                val secs = parts[2].toIntOrNull() ?: return null
                if (hrs < 0 || mins !in 0..59 || secs !in 0..59) null else hrs * 3600 + mins * 60 + secs
            }
            else -> null
        }
    }

    companion object {
        fun factory(app: SuperViperApp): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return DownloadViewModel(
                        engineState = app.initState,
                        downloaderRepository = app.downloaderRepository,
                        downloadCoordinator = app.downloadCoordinator,
                        settingsRepository = app.settingsRepository
                    ) as T
                }
            }
        }
    }
}
