package com.diego.superviper

import android.app.Application
import android.util.Log
import com.diego.superviper.data.downloader.DownloadCoordinator
import com.diego.superviper.data.downloader.MediaDownloaderRepository
import com.diego.superviper.data.history.DownloadHistoryRepository
import com.diego.superviper.data.settings.AppSettingsRepository
import com.diego.superviper.data.updater.AppUpdateRepository
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Estado de inicialización del motor multimedia (yt-dlp + FFmpeg).
 */
sealed interface EngineInitState {
    data class Initializing(
        val statusMessage: String = "Preparando los binarios locales..."
    ) : EngineInitState

    data object Ready : EngineInitState
    data class Error(val message: String) : EngineInitState
}

/**
 * Clase Application principal encargada de inicializar el motor de descargas
 * en segundo plano sin bloquear el arranque de la interfaz.
 */
class SuperViperApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _initState = MutableStateFlow<EngineInitState>(EngineInitState.Initializing())
    val initState: StateFlow<EngineInitState> = _initState.asStateFlow()

    val downloaderRepository: MediaDownloaderRepository by lazy {
        MediaDownloaderRepository(this)
    }

    val historyRepository: DownloadHistoryRepository by lazy {
        DownloadHistoryRepository(this)
    }

    val settingsRepository: AppSettingsRepository by lazy {
        AppSettingsRepository(this)
    }

    val updateRepository: AppUpdateRepository by lazy {
        AppUpdateRepository(this)
    }

    val downloadCoordinator: DownloadCoordinator by lazy {
        DownloadCoordinator(
            appContext = this,
            downloaderRepository = downloaderRepository,
            historyRepository = historyRepository,
            settingsRepository = settingsRepository
        )
    }

    override fun onCreate() {
        super.onCreate()
        initializeEngine()
    }

    /**
     * Inicializa yt-dlp y FFmpeg en Dispatchers.IO y actualiza yt-dlp si aún usa la versión integrada.
     */
    fun initializeEngine() {
        _initState.value = EngineInitState.Initializing()
        appScope.launch {
            try {
                YoutubeDL.getInstance().init(this@SuperViperApp)
                FFmpeg.getInstance().init(this@SuperViperApp)

                // Si aún no se ha actualizado el binario yt-dlp integrado, intentar actualizarlo al arrancar
                if (YoutubeDL.getInstance().version(this@SuperViperApp) == null &&
                    downloaderRepository.hasNetworkConnection()
                ) {
                    _initState.value = EngineInitState.Initializing(
                        "Actualizando yt-dlp a la última versión..."
                    )
                    runCatching {
                        YoutubeDL.getInstance().updateYoutubeDL(
                            this@SuperViperApp,
                            YoutubeDL.UpdateChannel.STABLE
                        )
                    }.onSuccess { status ->
                        Log.i(
                            TAG,
                            "Actualización inicial de yt-dlp: $status (${YoutubeDL.getInstance().version(this@SuperViperApp)})"
                        )
                    }.onFailure { err ->
                        Log.w(TAG, "No se pudo actualizar yt-dlp al iniciar (se usará la versión actual)", err)
                    }
                }

                _initState.value = EngineInitState.Ready
            } catch (e: Exception) {
                Log.e(TAG, "Error al inicializar el motor yt-dlp + FFmpeg", e)
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Error desconocido al iniciar los binarios."
                _initState.value = EngineInitState.Error(
                    "No se pudo inicializar el motor yt-dlp + FFmpeg: $detail"
                )
            }
        }
    }

    companion object {
        private const val TAG = "SuperViper"
    }
}
