package com.diego.superviper.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.diego.superviper.EngineInitState
import com.diego.superviper.SuperViperApp
import com.diego.superviper.data.downloader.MediaDownloaderRepository
import com.diego.superviper.data.history.DownloadHistoryRepository
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.EngineUpdateResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Estado inmutable de la pantalla de historial y mantenimiento del motor yt-dlp.
 */
data class HistoryUiState(
    val items: List<DownloadItem> = emptyList(),
    val ytDlpVersion: String? = null,
    val isUpdatingEngine: Boolean = false,
    val engineUpdateMessage: String? = null,
    val engineUpdateIsError: Boolean = false
)

/**
 * ViewModel para gestionar el historial local de descargas y la actualización de yt-dlp.
 */
class HistoryViewModel(
    private val engineState: StateFlow<EngineInitState>,
    private val downloaderRepository: MediaDownloaderRepository,
    private val historyRepository: DownloadHistoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            historyRepository.historyFlow.collect { items ->
                _uiState.update { it.copy(items = items) }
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

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUpdatingEngine = true,
                    engineUpdateMessage = null,
                    engineUpdateIsError = false
                )
            }

            when (val result = downloaderRepository.updateYtDlp()) {
                is EngineUpdateResult.Updated -> {
                    val ver = result.version?.let { " (v$it)" }.orEmpty()
                    _uiState.update {
                        it.copy(
                            isUpdatingEngine = false,
                            ytDlpVersion = result.version ?: it.ytDlpVersion,
                            engineUpdateMessage = "yt-dlp actualizado correctamente$ver.",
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
                            engineUpdateMessage = "yt-dlp ya está en la última versión estable$ver.",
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
                        engineState = app.initState,
                        downloaderRepository = app.downloaderRepository,
                        historyRepository = app.historyRepository
                    ) as T
                }
            }
        }
    }
}
