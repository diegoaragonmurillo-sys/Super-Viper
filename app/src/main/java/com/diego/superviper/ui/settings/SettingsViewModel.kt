package com.diego.superviper.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.diego.superviper.EngineInitState
import com.diego.superviper.SuperViperApp
import com.diego.superviper.data.downloader.MediaDownloaderRepository
import com.diego.superviper.data.settings.AppSettingsRepository
import com.diego.superviper.data.settings.CookieManagerHelper
import com.diego.superviper.data.settings.CookiePlatform
import com.diego.superviper.domain.model.AppBackgroundPreset
import com.diego.superviper.domain.model.AppSettings
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.domain.model.EngineUpdateResult
import com.diego.superviper.domain.model.VideoQuality
import com.diego.superviper.domain.model.YtDlpChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Estado inmutable de la pantalla de Ajustes.
 */
data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val ytDlpVersion: String? = null,
    val isUpdatingEngine: Boolean = false,
    val engineMessage: String? = null,
    val engineIsError: Boolean = false,
    val cacheSizeBytes: Long = 0L,
    val savedCookiePlatforms: Set<CookiePlatform> = emptySet(),
    val infoBanner: String? = null
)

/**
 * ViewModel para gestionar apariencia, preferencias por defecto, cookies locales,
 * canal de yt-dlp y caché.
 */
class SettingsViewModel(
    private val appContext: Context,
    private val engineState: StateFlow<EngineInitState>,
    private val settingsRepository: AppSettingsRepository,
    private val downloaderRepository: MediaDownloaderRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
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
        refreshLocalDiagnostics()
    }

    fun refreshLocalDiagnostics() {
        viewModelScope.launch(Dispatchers.IO) {
            val cacheBytes = downloaderRepository.calculateCacheSizeBytes()
            val platforms = CookieManagerHelper.getSavedPlatforms(appContext)
            _uiState.update {
                it.copy(
                    cacheSizeBytes = cacheBytes,
                    savedCookiePlatforms = platforms
                )
            }
        }
    }

    fun setDefaultMode(mode: DownloadMode) {
        viewModelScope.launch { settingsRepository.setDefaultMode(mode) }
    }

    fun setDefaultQuality(quality: VideoQuality) {
        viewModelScope.launch { settingsRepository.setDefaultQuality(quality) }
    }

    fun setWifiOnly(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setWifiOnly(enabled) }
    }

    fun setEmbedAudioMetadata(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setEmbedAudioMetadata(enabled) }
    }

    fun setEmbedSubtitles(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setEmbedSubtitles(enabled) }
    }

    fun setYtDlpChannel(channel: YtDlpChannel) {
        viewModelScope.launch { settingsRepository.setYtDlpChannel(channel) }
    }

    fun setBackgroundPreset(preset: AppBackgroundPreset) {
        viewModelScope.launch { settingsRepository.setBackgroundPreset(preset) }
    }

    fun setBackgroundDimAlpha(alpha: Float) {
        viewModelScope.launch { settingsRepository.setBackgroundDimAlpha(alpha) }
    }

    fun saveCustomBackground(uri: Uri) {
        viewModelScope.launch {
            val result = settingsRepository.saveCustomBackground(uri)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(infoBanner = "Imagen de fondo aplicada correctamente.")
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            infoBanner = err.message ?: "No se pudo guardar la imagen de fondo."
                        )
                    }
                }
            )
        }
    }

    fun clearCustomBackground() {
        viewModelScope.launch {
            settingsRepository.clearCustomBackground()
            _uiState.update {
                it.copy(infoBanner = "Se restauró el fondo del tema seleccionado.")
            }
        }
    }

    fun saveCookiesForPlatform(platform: CookiePlatform) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                CookieManagerHelper.saveCookiesForPlatform(appContext, platform)
            }
            val updatedPlatforms = withContext(Dispatchers.IO) {
                CookieManagerHelper.getSavedPlatforms(appContext)
            }
            _uiState.update {
                it.copy(
                    savedCookiePlatforms = updatedPlatforms,
                    infoBanner = if (saved) {
                        "Sesión de ${platform.label} guardada localmente en el dispositivo."
                    } else {
                        "No se detectaron cookies activas para ${platform.label}. Asegúrate de iniciar sesión primero."
                    }
                )
            }
        }
    }

    fun clearAllCookies() {
        viewModelScope.launch(Dispatchers.IO) {
            CookieManagerHelper.clearAllCookies(appContext)
            _uiState.update {
                it.copy(
                    savedCookiePlatforms = emptySet(),
                    infoBanner = "Se borraron todas las sesiones locales guardadas."
                )
            }
        }
    }

    fun updateYtDlp() {
        if (_uiState.value.isUpdatingEngine) return
        if (engineState.value !is EngineInitState.Ready) {
            _uiState.update {
                it.copy(
                    engineMessage = "El motor multimedia aún no está listo para actualizarse.",
                    engineIsError = true
                )
            }
            return
        }

        val channel = _uiState.value.settings.ytDlpChannel
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUpdatingEngine = true,
                    engineMessage = null,
                    engineIsError = false
                )
            }
            when (val result = downloaderRepository.updateYtDlp(channel)) {
                is EngineUpdateResult.Updated -> {
                    val ver = result.version?.let { " (v$it)" }.orEmpty()
                    _uiState.update {
                        it.copy(
                            isUpdatingEngine = false,
                            ytDlpVersion = result.version ?: it.ytDlpVersion,
                            engineMessage = "yt-dlp [${channel.label}] actualizado$ver.",
                            engineIsError = false
                        )
                    }
                }
                is EngineUpdateResult.AlreadyUpToDate -> {
                    val ver = result.version?.let { " (v$it)" }.orEmpty()
                    _uiState.update {
                        it.copy(
                            isUpdatingEngine = false,
                            ytDlpVersion = result.version ?: it.ytDlpVersion,
                            engineMessage = "yt-dlp [${channel.label}] ya está al día$ver.",
                            engineIsError = false
                        )
                    }
                }
                is EngineUpdateResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            isUpdatingEngine = false,
                            engineMessage = result.message,
                            engineIsError = true
                        )
                    }
                }
            }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val freed = downloaderRepository.clearCache()
            val newCacheBytes = withContext(Dispatchers.IO) {
                downloaderRepository.calculateCacheSizeBytes()
            }
            val freedMb = String.format(java.util.Locale.getDefault(), "%.1f MB", freed / (1024.0 * 1024.0))
            _uiState.update {
                it.copy(
                    cacheSizeBytes = newCacheBytes,
                    infoBanner = "Caché limpiada ($freedMb liberados)."
                )
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(infoBanner = null, engineMessage = null) }
    }

    companion object {
        fun factory(app: SuperViperApp): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(
                        appContext = app,
                        engineState = app.initState,
                        settingsRepository = app.settingsRepository,
                        downloaderRepository = app.downloaderRepository
                    ) as T
                }
            }
        }
    }
}
