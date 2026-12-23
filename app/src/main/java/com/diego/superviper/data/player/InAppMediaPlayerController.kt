package com.diego.superviper.data.player

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import com.diego.superviper.domain.model.DownloadItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Estado reactivo del reproductor de audio integrado con soporte de playlist continua.
 */
data class AudioPlayerState(
    val currentItem: DownloadItem? = null,
    val playlist: List<DownloadItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isPreparing: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val errorMessage: String? = null
) {
    val hasNext: Boolean
        get() = playlist.size > 1 && currentIndex in 0 until playlist.lastIndex

    val hasPrevious: Boolean
        get() = playlist.size > 1 && currentIndex > 0
}

/**
 * Controlador liviano basado en `android.media.MediaPlayer` para reproducir audios
 * descargados (MP3, M4A, FLAC, WAV) con cola continua (Anterior / Siguiente y auto-avance).
 */
class InAppMediaPlayerController(
    context: Context
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null

    /**
     * Inicia la reproducción de [item] y opcionalmente carga [playlist] para habilitar
     * botones Anterior / Siguiente y salto automático al terminar cada pista.
     */
    fun playAudio(item: DownloadItem, playlist: List<DownloadItem> = emptyList()) {
        val current = _state.value
        val effectivePlaylist = playlist.filter { it.mode.isAudio }.ifEmpty { listOf(item) }
        val targetIndex = effectivePlaylist.indexOfFirst { it.id == item.id }.takeIf { it >= 0 } ?: 0

        if (current.currentItem?.id == item.id && mediaPlayer != null && current.errorMessage == null) {
            _state.update { it.copy(playlist = effectivePlaylist, currentIndex = targetIndex) }
            togglePlayPause()
            return
        }

        startTrackInternal(item = item, playlist = effectivePlaylist, index = targetIndex)
    }

    fun skipNext() {
        val s = _state.value
        if (!s.hasNext) return
        val nextIndex = s.currentIndex + 1
        startTrackInternal(
            item = s.playlist[nextIndex],
            playlist = s.playlist,
            index = nextIndex
        )
    }

    fun skipPrevious() {
        val s = _state.value
        // Si llevamos más de 3 segundos en la canción actual, reiniciarla primero
        if (s.positionMs > 3000 && mediaPlayer != null) {
            seekTo(0)
            return
        }
        if (!s.hasPrevious) return
        val prevIndex = s.currentIndex - 1
        startTrackInternal(
            item = s.playlist[prevIndex],
            playlist = s.playlist,
            index = prevIndex
        )
    }

    fun togglePlayPause() {
        val player = mediaPlayer ?: return
        if (_state.value.isPreparing) return

        runCatching {
            if (player.isPlaying) {
                player.pause()
                stopPositionTicker()
                _state.update { it.copy(isPlaying = false, positionMs = player.currentPosition) }
            } else {
                val dur = player.duration.coerceAtLeast(0)
                if (dur > 0 && player.currentPosition >= dur - 250) {
                    player.seekTo(0)
                }
                player.start()
                _state.update { it.copy(isPlaying = true) }
                startPositionTicker()
            }
        }
    }

    fun seekTo(positionMs: Int) {
        val player = mediaPlayer ?: return
        if (_state.value.isPreparing) return
        val clamped = positionMs.coerceIn(0, _state.value.durationMs.coerceAtLeast(0))
        runCatching {
            player.seekTo(clamped)
            _state.update { it.copy(positionMs = clamped) }
        }
    }

    fun stop() {
        releasePlayerInternal()
        _state.value = AudioPlayerState()
    }

    private fun startTrackInternal(
        item: DownloadItem,
        playlist: List<DownloadItem>,
        index: Int
    ) {
        releasePlayerInternal()

        _state.value = AudioPlayerState(
            currentItem = item,
            playlist = playlist,
            currentIndex = index,
            isPlaying = false,
            isPreparing = true,
            positionMs = 0,
            durationMs = 0,
            errorMessage = null
        )

        try {
            val uri = Uri.parse(item.fileUri)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(appContext, uri)
                setOnPreparedListener { mp ->
                    val dur = mp.duration.coerceAtLeast(0)
                    mp.start()
                    _state.update {
                        it.copy(
                            isPreparing = false,
                            isPlaying = true,
                            durationMs = dur,
                            positionMs = 0,
                            errorMessage = null
                        )
                    }
                    startPositionTicker()
                }
                setOnCompletionListener { mp ->
                    stopPositionTicker()
                    val currentState = _state.value
                    if (currentState.hasNext) {
                        skipNext()
                    } else {
                        val endPos = mp.duration.coerceAtLeast(0)
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                positionMs = endPos
                            )
                        }
                    }
                }
                setOnErrorListener { _, what, extra ->
                    Log.w(TAG, "Error de MediaPlayer (what=$what, extra=$extra)")
                    stopPositionTicker()
                    _state.update {
                        it.copy(
                            isPreparing = false,
                            isPlaying = false,
                            errorMessage = "No se pudo reproducir el archivo. Quizá fue movido o borrado."
                        )
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo abrir el audio ${item.fileUri}", e)
            releasePlayerInternal()
            _state.update {
                it.copy(
                    isPreparing = false,
                    isPlaying = false,
                    errorMessage = "No se encontró el audio en el dispositivo."
                )
            }
        }
    }

    private fun startPositionTicker() {
        stopPositionTicker()
        tickerJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null) {
                    val pos = runCatching { player.currentPosition }.getOrDefault(_state.value.positionMs)
                    val playing = runCatching { player.isPlaying }.getOrDefault(false)
                    _state.update {
                        it.copy(
                            positionMs = pos.coerceAtLeast(0),
                            isPlaying = playing
                        )
                    }
                    if (!playing) break
                } else {
                    break
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun releasePlayerInternal() {
        stopPositionTicker()
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
    }

    companion object {
        private const val TAG = "InAppMediaPlayer"
    }
}
