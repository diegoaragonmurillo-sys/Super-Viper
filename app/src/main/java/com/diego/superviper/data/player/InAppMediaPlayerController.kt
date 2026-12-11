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
 * Estado reactivo del reproductor de audio integrado dentro de la app.
 */
data class AudioPlayerState(
    val currentItem: DownloadItem? = null,
    val isPlaying: Boolean = false,
    val isPreparing: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val errorMessage: String? = null
)

/**
 * Controlador liviano basado en android.media.MediaPlayer para reproducir
 * audios descargados (MP3, M4A, FLAC, WAV) desde la barra flotante de la app.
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
     * Inicia la reproducción de un archivo de audio descargado.
     * Si ya es el mismo elemento activo, alterna entre pausa y reproducción.
     */
    fun playAudio(item: DownloadItem) {
        val current = _state.value
        if (current.currentItem?.id == item.id && mediaPlayer != null && current.errorMessage == null) {
            togglePlayPause()
            return
        }

        releasePlayerInternal()

        _state.value = AudioPlayerState(
            currentItem = item,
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
                    val endPos = mp.duration.coerceAtLeast(0)
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            positionMs = endPos
                        )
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

    /**
     * Alterna entre reproducir y pausar el audio activo.
     */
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

    /**
     * Salta a una posición específica en milisegundos.
     */
    fun seekTo(positionMs: Int) {
        val player = mediaPlayer ?: return
        if (_state.value.isPreparing) return
        val clamped = positionMs.coerceIn(0, _state.value.durationMs.coerceAtLeast(0))
        runCatching {
            player.seekTo(clamped)
            _state.update { it.copy(positionMs = clamped) }
        }
    }

    /**
     * Detiene la reproducción, libera MediaPlayer y oculta la barra flotante.
     */
    fun stop() {
        releasePlayerInternal()
        _state.value = AudioPlayerState()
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
