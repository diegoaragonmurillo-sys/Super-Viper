package com.diego.superviper.ui.download

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.diego.superviper.EngineInitState
import com.diego.superviper.SuperViperApp
import com.diego.superviper.data.downloader.AuthRequiredException
import com.diego.superviper.data.downloader.DownloadCoordinator
import com.diego.superviper.data.downloader.MediaDownloaderRepository
import com.diego.superviper.data.settings.AppSettingsRepository
import com.diego.superviper.data.settings.CookieManagerHelper
import com.diego.superviper.data.settings.CookiePlatform
import com.diego.superviper.data.tools.LocalConversionTool
import com.diego.superviper.data.tools.LocalMediaConverter
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.domain.model.MediaAsset
import com.diego.superviper.domain.model.VideoQuality
import com.diego.superviper.domain.model.YoutubeSearchResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel de la pantalla principal y de la hoja flotante para buscar en YouTube,
 * analizar enlaces individuales o en lote, recortar clips, convertir videos locales
 * y encolar descargas.
 */
class DownloadViewModel(
    private val appContext: Context,
    private val engineState: StateFlow<EngineInitState>,
    private val downloaderRepository: MediaDownloaderRepository,
    private val downloadCoordinator: DownloadCoordinator,
    private val settingsRepository: AppSettingsRepository,
    private val localMediaConverter: LocalMediaConverter
) : ViewModel() {

    private val _uiState = MutableStateFlow(DownloadUiState())
    val uiState: StateFlow<DownloadUiState> = _uiState.asStateFlow()

    private var analyzeJob: Job? = null
    private var conversionJob: Job? = null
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
                            selectedQuality = settings.defaultQuality,
                            audioBitrate = settings.audioBitrate,
                            recentSearches = settings.recentSearches
                        )
                    } else {
                        state.copy(
                            audioBitrate = settings.audioBitrate,
                            recentSearches = settings.recentSearches
                        )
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
        val batchUrls = MediaDownloaderRepository.extractAllUrls(newValue)
        _uiState.update { state ->
            state.copy(
                urlInput = newValue,
                detectedBatchUrls = if (batchUrls.size >= 2) batchUrls else emptyList(),
                searchResults = if (newValue.isBlank()) emptyList() else state.searchResults,
                authRequiredPlatform = null,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun onPasteText(rawClipboardText: String) {
        val batchUrls = MediaDownloaderRepository.extractAllUrls(rawClipboardText)
        val formattedInput = when {
            batchUrls.size >= 2 -> batchUrls.joinToString("\n")
            batchUrls.size == 1 -> batchUrls.first()
            else -> rawClipboardText.trim()
        }
        downloadCoordinator.clearFeedback()
        _uiState.update { state ->
            state.copy(
                urlInput = formattedInput,
                detectedBatchUrls = if (batchUrls.size >= 2) batchUrls else emptyList(),
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun pasteAndAnalyze(rawText: String) {
        val batchUrls = MediaDownloaderRepository.extractAllUrls(rawText)
        if (batchUrls.size >= 2) {
            downloadCoordinator.clearFeedback()
            _uiState.update { state ->
                state.copy(
                    urlInput = batchUrls.joinToString("\n"),
                    detectedBatchUrls = batchUrls,
                    mediaInfo = null,
                    searchResults = emptyList(),
                    errorMessage = null,
                    successMessage = null
                )
            }
            return
        }

        val extracted = batchUrls.firstOrNull() ?: rawText.trim()
        if (extracted.isBlank()) return
        downloadCoordinator.clearFeedback()
        _uiState.update { state ->
            state.copy(
                urlInput = extracted,
                detectedBatchUrls = emptyList(),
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
                detectedBatchUrls = emptyList(),
                selectedMode = defaultMode,
                selectedQuality = defaultQuality,
                isAnalyzing = false,
                isSearchingYouTube = false,
                searchResults = emptyList(),
                mediaInfo = null,
                customFileNameInput = "",
                selectedAssetIds = emptySet(),
                trimEnabled = false,
                trimStartInput = "00:00",
                trimEndInput = "",
                authRequiredPlatform = null,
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

    fun onCustomFileNameChanged(value: String) {
        _uiState.update { it.copy(customFileNameInput = value, errorMessage = null) }
    }

    fun onSelectRecentSearch(query: String) {
        _uiState.update { it.copy(urlInput = query, detectedBatchUrls = emptyList()) }
        analyzeUrl(explicitUrl = query)
    }

    fun onClearRecentSearches() {
        viewModelScope.launch { settingsRepository.clearRecentSearches() }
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
                detectedBatchUrls = emptyList(),
                searchResults = emptyList(),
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

    /**
     * Analiza una URL multimedia o busca directamente en YouTube si el usuario escribió texto libre.
     */
    fun analyzeUrl(explicitUrl: String? = null, forcePlaylist: Boolean = false) {
        val currentState = _uiState.value
        val targetInput = (explicitUrl ?: currentState.urlInput).trim()
        if (targetInput.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Pega un enlace o escribe algo para buscar en YouTube.")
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

        // Si el texto no contiene URL, ejecutamos el buscador integrado de YouTube
        val extractedUrl = downloaderRepository.extractUrl(targetInput)
        if (extractedUrl == null) {
            searchYouTube(targetInput)
            return
        }

        downloadCoordinator.clearFeedback()
        analyzeJob?.cancel()
        analyzeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    urlInput = extractedUrl,
                    detectedBatchUrls = emptyList(),
                    isAnalyzing = true,
                    isSearchingYouTube = false,
                    searchResults = emptyList(),
                    mediaInfo = null,
                    selectedAssetIds = emptySet(),
                    trimEnabled = false,
                    trimStartInput = "00:00",
                    trimEndInput = "",
                    authRequiredPlatform = null,
                    errorMessage = null,
                    successMessage = null
                )
            }

            val result = downloaderRepository.fetchMediaInfo(
                rawUrl = extractedUrl,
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
                            customFileNameInput = info.title,
                            selectedMode = defaultMode,
                            selectedQuality = defaultQuality,
                            selectedAssetIds = info.assets.map { asset -> asset.id }.toSet(),
                            trimEnabled = false,
                            trimStartInput = "00:00",
                            trimEndInput = defaultEndText,
                            authRequiredPlatform = null,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    val authPlatform = (error as? AuthRequiredException)?.platform
                    _uiState.update {
                        it.copy(
                            isAnalyzing = false,
                            mediaInfo = null,
                            selectedAssetIds = emptySet(),
                            authRequiredPlatform = authPlatform,
                            errorMessage = error.message ?: "No se pudo analizar el enlace."
                        )
                    }
                }
            )
        }
    }

    /**
     * Busca videos en YouTube directamente desde el motor local sin salir de Super_Viper.
     */
    private fun searchYouTube(query: String) {
        downloadCoordinator.clearFeedback()
        analyzeJob?.cancel()
        analyzeJob = viewModelScope.launch {
            settingsRepository.addRecentSearch(query)
            _uiState.update {
                it.copy(
                    urlInput = query,
                    detectedBatchUrls = emptyList(),
                    isAnalyzing = false,
                    isSearchingYouTube = true,
                    searchResults = emptyList(),
                    mediaInfo = null,
                    selectedAssetIds = emptySet(),
                    errorMessage = null,
                    successMessage = null
                )
            }

            val result = downloaderRepository.searchYouTube(query = query, limit = 8)
            result.fold(
                onSuccess = { results ->
                    _uiState.update {
                        it.copy(
                            isSearchingYouTube = false,
                            searchResults = results,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSearchingYouTube = false,
                            searchResults = emptyList(),
                            errorMessage = error.message ?: "No se pudo buscar en YouTube."
                        )
                    }
                }
            )
        }
    }

    fun onSelectSearchResult(result: YoutubeSearchResult) {
        _uiState.update { it.copy(searchResults = emptyList()) }
        analyzeUrl(explicitUrl = result.url)
    }

    fun clearSearchResults() {
        _uiState.update { it.copy(searchResults = emptyList()) }
    }

    /**
     * Encola múltiples enlaces detectados en modo Lote (1 por línea).
     */
    fun enqueueBatchDownloads() {
        val currentState = _uiState.value
        val urls = currentState.detectedBatchUrls
        if (urls.size < 2) return

        if (engineState.value !is EngineInitState.Ready) {
            _uiState.update {
                it.copy(errorMessage = "El motor multimedia aún no está listo.")
            }
            return
        }

        downloadCoordinator.enqueueBatchUrls(
            urls = urls,
            mode = currentState.selectedMode,
            quality = currentState.selectedQuality
        )
        _uiState.update {
            it.copy(
                urlInput = "",
                detectedBatchUrls = emptyList(),
                errorMessage = null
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

        val rawTargets = if (mediaInfo.isCarousel) {
            mediaInfo.assets.filter { it.id in currentState.selectedAssetIds }
        } else {
            mediaInfo.assets
        }
        val customName = currentState.customFileNameInput.trim()
        val targets = if (!mediaInfo.isCarousel && customName.isNotBlank() && rawTargets.size == 1) {
            listOf(rawTargets.first().copy(title = customName))
        } else {
            rawTargets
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

    /**
     * Convierte o comprime un video local del dispositivo usando el FFmpeg integrado.
     */
    fun convertLocalVideo(uri: Uri, tool: LocalConversionTool) {
        if (engineState.value !is EngineInitState.Ready) {
            _uiState.update {
                it.copy(errorMessage = "Espera a que el motor FFmpeg termine de iniciar.")
            }
            return
        }
        if (_uiState.value.isConvertingLocal) return

        conversionJob?.cancel()
        conversionJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isConvertingLocal = true,
                    activeConversionTool = tool,
                    conversionProgress = 0.04f,
                    conversionStatusText = "Preparando ${tool.title}...",
                    lastConvertedItem = null,
                    errorMessage = null
                )
            }

            try {
                val result = localMediaConverter.convertVideo(
                    sourceUri = uri,
                    tool = tool,
                    audioBitrate = _uiState.value.audioBitrate
                ) { progress, status ->
                    _uiState.update {
                        it.copy(
                            conversionProgress = progress,
                            conversionStatusText = status
                        )
                    }
                }
                result.fold(
                    onSuccess = { item ->
                        _uiState.update {
                            it.copy(
                                isConvertingLocal = false,
                                activeConversionTool = null,
                                conversionProgress = 1f,
                                conversionStatusText = "",
                                lastConvertedItem = item,
                                lastDownloadedItem = item,
                                successMessage = "${tool.title} listo: ${item.fileName}"
                            )
                        }
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isConvertingLocal = false,
                                activeConversionTool = null,
                                conversionProgress = 0f,
                                conversionStatusText = "",
                                errorMessage = error.message ?: "No se pudo convertir el video."
                            )
                        }
                    }
                )
            } catch (ce: CancellationException) {
                _uiState.update {
                    it.copy(
                        isConvertingLocal = false,
                        activeConversionTool = null,
                        conversionProgress = 0f,
                        conversionStatusText = ""
                    )
                }
                throw ce
            }
        }
    }

    fun cancelLocalConversion() {
        conversionJob?.cancel()
        conversionJob = null
        _uiState.update {
            it.copy(
                isConvertingLocal = false,
                activeConversionTool = null,
                conversionProgress = 0f,
                conversionStatusText = ""
            )
        }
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

    /**
     * Guarda las cookies recién autenticadas en WebView y reintenta el análisis automáticamente.
     */
    fun onAuthSessionSaved(platform: CookiePlatform) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                CookieManagerHelper.saveCookiesForPlatform(appContext, platform)
            }
            if (saved) {
                _uiState.update { it.copy(authRequiredPlatform = null, errorMessage = null) }
                analyzeUrl()
            } else {
                _uiState.update {
                    it.copy(
                        errorMessage = "No se detectó sesión activa de ${platform.label}. Inicia sesión primero y luego pulsa Guardar."
                    )
                }
            }
        }
    }

    fun dismissMessages() {
        downloadCoordinator.clearFeedback()
        _uiState.update {
            it.copy(
                authRequiredPlatform = null,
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
                        appContext = app,
                        engineState = app.initState,
                        downloaderRepository = app.downloaderRepository,
                        downloadCoordinator = app.downloadCoordinator,
                        settingsRepository = app.settingsRepository,
                        localMediaConverter = app.localMediaConverter
                    ) as T
                }
            }
        }
    }
}
