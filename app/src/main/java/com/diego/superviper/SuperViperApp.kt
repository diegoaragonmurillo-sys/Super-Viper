package com.diego.superviper

import android.app.Application
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.diego.superviper.data.downloader.DownloadCoordinator
import com.diego.superviper.data.downloader.MediaDownloaderRepository
import com.diego.superviper.data.history.DownloadHistoryRepository
import com.diego.superviper.data.player.InAppMediaPlayerController
import com.diego.superviper.data.settings.AppSettingsRepository
import com.diego.superviper.data.tools.LocalMediaConverter
import com.diego.superviper.data.tools.WhatsAppStatusRepository
import com.diego.superviper.data.updater.AppUpdateRepository
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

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
class SuperViperApp : Application(), ImageLoaderFactory {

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

    val localMediaConverter: LocalMediaConverter by lazy {
        LocalMediaConverter(
            appContext = this,
            downloaderRepository = downloaderRepository,
            historyRepository = historyRepository
        )
    }

    val mediaPlayerController: InAppMediaPlayerController by lazy {
        InAppMediaPlayerController(this)
    }

    val whatsAppStatusRepository: WhatsAppStatusRepository by lazy {
        WhatsAppStatusRepository(
            appContext = this,
            downloaderRepository = downloaderRepository,
            historyRepository = historyRepository
        )
    }

    override fun onCreate() {
        super.onCreate()
        initializeEngine()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache"))
                    .maxSizeBytes(IMAGE_DISK_CACHE_BYTES)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(180)
            .build()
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
                runCatching {
                    Aria2c.getInstance().init(this@SuperViperApp)
                }.onFailure { err ->
                    Log.w(TAG, "aria2c opcional no pudo inicializarse", err)
                }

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
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.e(TAG, "Error al inicializar el motor yt-dlp + FFmpeg", t)
                val detail = t.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Error desconocido al iniciar los binarios."
                _initState.value = EngineInitState.Error(
                    "No se pudo inicializar el motor yt-dlp + FFmpeg: $detail"
                )
            }
        }
    }

    companion object {
        private const val TAG = "SuperViper"
        private const val IMAGE_DISK_CACHE_BYTES = 30L * 1024L * 1024L
    }
}
