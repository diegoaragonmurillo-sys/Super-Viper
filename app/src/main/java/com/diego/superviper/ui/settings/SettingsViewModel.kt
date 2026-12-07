package com.diego.superviper.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.diego.superviper.BuildConfig
import com.diego.superviper.EngineInitState
import com.diego.superviper.SuperViperApp
import com.diego.superviper.data.downloader.MediaDownloaderRepository
import com.diego.superviper.data.settings.AppSettingsRepository
import com.diego.superviper.data.settings.CookieManagerHelper
import com.diego.superviper.data.settings.CookiePlatform
import com.diego.superviper.data.updater.AppUpdateRepository
import com.diego.superviper.domain.model.AppBackgroundPreset
import com.diego.superviper.domain.model.AppSettings
import com.diego.superviper.domain.model.AppUpdateCheckResult
import com.diego.superviper.domain.model.AppUpdateDownloadState
import com.diego.superviper.domain.model.AppUpdateInfo
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.domain.model.EngineUpdateResult
import com.diego.superviper.domain.model.VideoQuality
import com.diego.superviper.domain.model.YtDlpChannel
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
    val infoBanner: String? = null,
    val appVersionName: String = BuildConfig.VERSION_NAME,
    val appVersionCode: Int = BuildConfig.VERSION_CODE,
    val isCheckingAppUpdate: Boolean = false,
    val availableAppUpdate: AppUpdateInfo? = null,
    val appUpdateMessage: String? = null,
    val appUpdateIsError: Boolean = false,
    val appUpdateDownloadState: AppUpdateDownloadState = AppUpdateDownloadState.Idle,
    val showUpdateDialog: Boolean = false
)

/**
 * ViewModel para gestionar apariencia, preferencias por defecto, cookies locales,
 * canal de yt-dlp y caché.
 */
class SettingsViewModel(
    private val appContext: Context,
    private val engineState: StateFlow<EngineInitState>,
    private val settingsRepository: AppSettingsRepository,
    private val downloaderRepository: MediaDownloaderRepository,
    private val updateRepository: AppUpdateRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private var appUpdateDownloadJob: Job? = null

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
        checkForAppUpdate(silent = true)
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
        _uiState.update {
            it.copy(
                infoBanner = null,
                engineMessage = null,
                appUpdateMessage = null
            )
        }
    }

    /**
     * Consulta GitHub Releases en busca de una versión más reciente de Super_Viper.
     * Cuando [silent] es true solo abre el diálogo si existe una actualización real.
     */
    fun checkForAppUpdate(silent: Boolean = false) {
        if (_uiState.value.isCheckingAppUpdate) return
        if (silent && !downloaderRepository.hasNetworkConnection()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCheckingAppUpdate = true,
                    appUpdateMessage = if (silent) it.appUpdateMessage else null,
                    appUpdateIsError = if (silent) it.appUpdateIsError else false
                )
            }
            when (val result = updateRepository.checkForUpdate()) {
                is AppUpdateCheckResult.UpdateAvailable -> {
                    _uiState.update {
                        it.copy(
                            isCheckingAppUpdate = false,
                            availableAppUpdate = result.info,
                            appUpdateMessage = "Nueva versión disponible: v${result.info.latestVersion}",
                            appUpdateIsError = false,
                            appUpdateDownloadState = AppUpdateDownloadState.Idle,
                            showUpdateDialog = true
                        )
                    }
                }

                is AppUpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(
                            isCheckingAppUpdate = false,
                            availableAppUpdate = null,
                            appUpdateMessage = if (silent) {
                                null
                            } else {
                                "Ya tienes la última versión (v${result.currentVersion})."
                            },
                            appUpdateIsError = false
                        )
                    }
                }

                is AppUpdateCheckResult.NoReleasesYet -> {
                    _uiState.update {
                        it.copy(
                            isCheckingAppUpdate = false,
                            availableAppUpdate = null,
                            appUpdateMessage = if (silent) {
                                null
                            } else {
                                "Aún no hay versiones publicadas en GitHub Releases."
                            },
                            appUpdateIsError = false
                        )
                    }
                }

                is AppUpdateCheckResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCheckingAppUpdate = false,
                            appUpdateMessage = if (silent) null else result.message,
                            appUpdateIsError = !silent
                        )
                    }
                }
            }
        }
    }

    fun openUpdateDialog() {
        if (_uiState.value.availableAppUpdate != null) {
            _uiState.update { it.copy(showUpdateDialog = true) }
        }
    }

    fun dismissUpdateDialog() {
        appUpdateDownloadJob?.cancel()
        appUpdateDownloadJob = null
        _uiState.update { state ->
            state.copy(
                showUpdateDialog = false,
                appUpdateDownloadState = if (state.appUpdateDownloadState is AppUpdateDownloadState.Downloading) {
                    AppUpdateDownloadState.Idle
                } else {
                    state.appUpdateDownloadState
                }
            )
        }
    }

    fun startAppUpdateDownload() {
        val info = _uiState.value.availableAppUpdate ?: return
        if (_uiState.value.appUpdateDownloadState is AppUpdateDownloadState.Downloading) return

        appUpdateDownloadJob?.cancel()
        appUpdateDownloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    appUpdateDownloadState = AppUpdateDownloadState.Downloading(
                        progress = 0f,
                        downloadedBytes = 0L,
                        totalBytes = info.apkSizeBytes
                    )
                )
            }
            try {
                val result = updateRepository.downloadUpdateApk(info) { progress, downloaded, total ->
                    _uiState.update {
                        it.copy(
                            appUpdateDownloadState = AppUpdateDownloadState.Downloading(
                                progress = progress,
                                downloadedBytes = downloaded,
                                totalBytes = total
                            )
                        )
                    }
                }
                result.fold(
                    onSuccess = { apkFile ->
                        _uiState.update {
                            it.copy(
                                appUpdateDownloadState = AppUpdateDownloadState.ReadyToInstall(
                                    apkFile.absolutePath
                                )
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                appUpdateDownloadState = AppUpdateDownloadState.Error(
                                    err.localizedMessage?.takeIf { msg -> msg.isNotBlank() }
                                        ?: "No se pudo descargar el archivo APK."
                                )
                            )
                        }
                    }
                )
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(appUpdateDownloadState = AppUpdateDownloadState.Idle)
                }
            }
        }
    }

    fun cancelAppUpdateDownload() {
        appUpdateDownloadJob?.cancel()
        appUpdateDownloadJob = null
        _uiState.update {
            it.copy(appUpdateDownloadState = AppUpdateDownloadState.Idle)
        }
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
                        downloaderRepository = app.downloaderRepository,
                        updateRepository = app.updateRepository
                    ) as T
                }
            }
        }
    }
}
