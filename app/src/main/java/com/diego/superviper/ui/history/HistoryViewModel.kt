package com.diego.superviper.ui.history

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.diego.superviper.EngineInitState
import com.diego.superviper.SuperViperApp
import com.diego.superviper.data.downloader.MediaDownloaderRepository
import com.diego.superviper.data.history.DownloadHistoryRepository
import com.diego.superviper.data.settings.AppSettingsRepository
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.EngineUpdateResult
import com.diego.superviper.domain.model.YtDlpChannel
import com.diego.superviper.ui.components.downloadedFileExists
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Estado inmutable de la pantalla de historial, verificación de archivos y mantenimiento yt-dlp.
 */
data class HistoryUiState(
    val items: List<DownloadItem> = emptyList(),
    val missingItemIds: Set<String> = emptySet(),
    val ytDlpVersion: String? = null,
    val ytDlpChannel: YtDlpChannel = YtDlpChannel.STABLE,
    val isUpdatingEngine: Boolean = false,
    val engineUpdateMessage: String? = null,
    val engineUpdateIsError: Boolean = false
)

/**
 * ViewModel para gestionar el historial local, detectar archivos eliminados y actualizar yt-dlp.
 */
class HistoryViewModel(
    private val appContext: Context,
    private val engineState: StateFlow<EngineInitState>,
    private val downloaderRepository: MediaDownloaderRepository,
    private val historyRepository: DownloadHistoryRepository,
    private val settingsRepository: AppSettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    private var missingScanJob: Job? = null

    init {
        viewModelScope.launch {
            historyRepository.historyFlow.collect { items ->
                _uiState.update { it.copy(items = items) }
                refreshMissingFiles(items)
            }
        }
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(ytDlpChannel = settings.ytDlpChannel) }
            }
        }
        viewModelScope.launch {
            engineState.collect { state ->
                if (state is EngineInitState.Ready) {
                    _uiState.update {
                        it.copy(ytDlpVersion = downloaderRepository.getCurrentVersion())
                    }
                }
            }
        }
    }

    fun refreshMissingFiles(items: List<DownloadItem> = _uiState.value.items) {
        missingScanJob?.cancel()
        if (items.isEmpty()) {
            _uiState.update { it.copy(missingItemIds = emptySet()) }
            return
        }
        missingScanJob = viewModelScope.launch {
            val missing = withContext(Dispatchers.IO) {
                items.filterNot { item -> downloadedFileExists(appContext, item.fileUri) }
                    .map { it.id }
                    .toSet()
            }
            _uiState.update { it.copy(missingItemIds = missing) }
        }
    }

    fun removeMissingItems() {
        val missingIds = _uiState.value.missingItemIds
        if (missingIds.isEmpty()) return
        viewModelScope.launch {
            historyRepository.removeItems(missingIds)
        }
    }

    fun removeItem(id: String) {
        viewModelScope.launch {
            historyRepository.removeItem(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyRepository.clearAll()
        }
    }

    fun updateYtDlp() {
        if (_uiState.value.isUpdatingEngine) return
        if (engineState.value !is EngineInitState.Ready) {
            _uiState.update {
                it.copy(
                    engineUpdateMessage = "El motor multimedia aún no está listo para actualizarse.",
                    engineUpdateIsError = true
                )
            }
            return
        }

        val channel = _uiState.value.ytDlpChannel
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUpdatingEngine = true,
                    engineUpdateMessage = null,
                    engineUpdateIsError = false
                )
            }

            when (val result = downloaderRepository.updateYtDlp(channel)) {
                is EngineUpdateResult.Updated -> {
                    val ver = result.version?.let { " (v$it)" }.orEmpty()
                    _uiState.update {
                        it.copy(
                            isUpdatingEngine = false,
                            ytDlpVersion = result.version ?: it.ytDlpVersion,
                            engineUpdateMessage = "yt-dlp [${channel.label}] actualizado$ver.",
                            engineUpdateIsError = false
                        )
                    }
                }
                is EngineUpdateResult.AlreadyUpToDate -> {
                    val ver = result.version?.let { " (v$it)" }.orEmpty()
                    _uiState.update {
                        it.copy(
                            isUpdatingEngine = false,
                            ytDlpVersion = result.version ?: it.ytDlpVersion,
                            engineUpdateMessage = "yt-dlp [${channel.label}] ya está al día$ver.",
                            engineUpdateIsError = false
                        )
                    }
                }
                is EngineUpdateResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            isUpdatingEngine = false,
                            engineUpdateMessage = result.message,
                            engineUpdateIsError = true
                        )
                    }
                }
            }
        }
    }

    fun dismissUpdateMessage() {
        _uiState.update {
            it.copy(
                engineUpdateMessage = null,
                engineUpdateIsError = false
            )
        }
    }

    companion object {
        fun factory(app: SuperViperApp): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HistoryViewModel(
                        appContext = app,
                        engineState = app.initState,
                        downloaderRepository = app.downloaderRepository,
                        historyRepository = app.historyRepository,
                        settingsRepository = app.settingsRepository
                    ) as T
                }
            }
        }
    }
}
