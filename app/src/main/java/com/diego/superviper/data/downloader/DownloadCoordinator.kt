package com.diego.superviper.data.downloader

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.diego.superviper.data.history.DownloadHistoryRepository
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.domain.model.MediaAsset
import com.diego.superviper.domain.model.MediaAssetType
import com.diego.superviper.domain.model.VideoQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Estado global de la descarga activa (compartido entre MainActivity, ShareSheetActivity y el Servicio).
 */
data class ActiveDownloadState(
    val isDownloading: Boolean = false,
    val progress: Float = 0f,
    val statusText: String = "",
    val etaSeconds: Long = -1L,
    val currentBatchIndex: Int = 0,
    val totalBatchCount: Int = 0,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val lastDownloadedItem: DownloadItem? = null
)

/**
 * Lote de elementos en espera para ser ejecutado por DownloadForegroundService.
 */
data class PendingDownloadBatch(
    val targets: List<MediaAsset>,
    val mode: DownloadMode,
    val quality: VideoQuality
)

/**
 * Coordinador único de descargas que sincroniza el progreso entre la UI,
 * la hoja flotante al compartir y el servicio en primer plano.
 */
class DownloadCoordinator(
    private val appContext: Context,
    private val downloaderRepository: MediaDownloaderRepository,
    private val historyRepository: DownloadHistoryRepository
) {
    private val coordinatorScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ActiveDownloadState())
    val state: StateFlow<ActiveDownloadState> = _state.asStateFlow()

    @Volatile
    private var pendingBatch: PendingDownloadBatch? = null

    @Volatile
    private var activeProcessId: String? = null

    private var downloadJob: Job? = null

    /**
     * Inicia un lote de descarga mediante DownloadForegroundService (con fallback directo si falla).
     */
    fun startDownload(
        targets: List<MediaAsset>,
        mode: DownloadMode,
        quality: VideoQuality
    ) {
        if (targets.isEmpty() || _state.value.isDownloading) return

        val total = targets.size
        pendingBatch = PendingDownloadBatch(targets, mode, quality)

        _state.value = ActiveDownloadState(
            isDownloading = true,
            progress = 0f,
            statusText = when {
                total > 1 -> "Preparando descarga 1 de $total..."
                targets.first().type == MediaAssetType.IMAGE -> "Preparando imagen..."
                else -> "Preparando descarga..."
            },
            etaSeconds = -1L,
            currentBatchIndex = 1,
            totalBatchCount = total
        )

        val serviceIntent = Intent(appContext, DownloadForegroundService::class.java)
        try {
            ContextCompat.startForegroundService(appContext, serviceIntent)
        } catch (_: Exception) {
            // Fallback seguro si el sistema restringe iniciar el servicio en primer plano
            executeBatch(
                onProgressNotification = { _, _, _, _ -> },
                onFinished = { _, _, _ -> }
            )
        }
    }

    /**
     * Ejecuta el lote pendiente secuencialmente, reportando progreso al estado y a la notificación.
     */
    fun executeBatch(
        onProgressNotification: (title: String, text: String, progressPercent: Int, indeterminate: Boolean) -> Unit,
        onFinished: (successText: String?, errorText: String?, lastItem: DownloadItem?) -> Unit
    ) {
        val batch = pendingBatch
        if (batch == null) {
            onFinished(null, null, null)
            return
        }
        pendingBatch = null

        downloadJob?.cancel()
        downloadJob = coordinatorScope.launch {
            val targets = batch.targets
            val total = targets.size
            val completedItems = mutableListOf<DownloadItem>()

            try {
                for ((index, asset) in targets.withIndex()) {
                    val processId = UUID.randomUUID().toString()
                    activeProcessId = processId

                    val itemTitle = asset.title
                    val result = downloaderRepository.downloadAsset(
                        asset = asset,
                        videoOrAudioMode = batch.mode,
                        videoQuality = batch.quality,
                        processId = processId
                    ) { itemProgress, eta, statusText ->
                        val normalizedItem = if (itemProgress >= 0f) {
                            itemProgress.coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val overallProgress = if (total > 1) {
                            ((index + normalizedItem) / total.toFloat()).coerceIn(0f, 1f)
                        } else if (itemProgress >= 0f) {
                            normalizedItem
                        } else {
                            _state.value.progress
                        }
                        val label = if (total > 1) {
                            "$statusText (${index + 1} de $total)"
                        } else {
                            statusText
                        }

                        _state.update { state ->
                            state.copy(
                                isDownloading = true,
                                progress = overallProgress,
                                statusText = label,
                                etaSeconds = if (total == 1) eta else -1L,
                                currentBatchIndex = index + 1,
                                totalBatchCount = total
                            )
                        }

                        val percent = (overallProgress * 100f).toInt().coerceIn(0, 100)
                        val indeterminate = itemProgress < 0f && overallProgress <= 0f
                        onProgressNotification(itemTitle, label, percent, indeterminate)
                    }

                    activeProcessId = null

                    val downloaded = result.getOrElse { error ->
                        val errorMsg = error.message ?: "No se pudo completar la descarga."
                        _state.update {
                            it.copy(
                                isDownloading = false,
                                progress = 0f,
                                statusText = "",
                                etaSeconds = -1L,
                                currentBatchIndex = 0,
                                totalBatchCount = 0,
                                errorMessage = errorMsg,
                                successMessage = null
                            )
                        }
                        onFinished(null, errorMsg, null)
                        return@launch
                    }

                    historyRepository.addItem(downloaded)
                    completedItems.add(downloaded)
                }

                val lastItem = completedItems.lastOrNull()
                val summary = buildSuccessSummary(completedItems)
                _state.update {
                    it.copy(
                        isDownloading = false,
                        progress = 1f,
                        statusText = "Completado",
                        etaSeconds = -1L,
                        currentBatchIndex = 0,
                        totalBatchCount = 0,
                        successMessage = summary,
                        lastDownloadedItem = lastItem,
                        errorMessage = null
                    )
                }
                onFinished(summary, null, lastItem)
            } catch (e: CancellationException) {
                onFinished(null, null, null)
                throw e
            } finally {
                activeProcessId = null
            }
        }
    }

    /**
     * Cancela el proceso de descarga activo.
     */
    fun cancelDownload() {
        pendingBatch = null
        val processId = activeProcessId
        if (processId != null) {
            downloaderRepository.cancelDownload(processId)
        }
        downloadJob?.cancel()
        activeProcessId = null
        _state.update {
            it.copy(
                isDownloading = false,
                progress = 0f,
                statusText = "",
                etaSeconds = -1L,
                currentBatchIndex = 0,
                totalBatchCount = 0,
                errorMessage = "Descarga cancelada.",
                successMessage = null
            )
        }
    }

    /**
     * Limpia mensajes previos de éxito o error.
     */
    fun clearFeedback() {
        _state.update {
            it.copy(
                errorMessage = null,
                successMessage = null
            )
        }
    }

    private fun buildSuccessSummary(items: List<DownloadItem>): String {
        if (items.size == 1) {
            val single = items.first()
            return if (single.mode == DownloadMode.IMAGE) {
                "Imagen guardada en Galería (Pictures/SuperViper): ${single.fileName}"
            } else {
                "Guardado en Descargas/SuperViper: ${single.fileName}"
            }
        }
        val hasImages = items.any { it.mode == DownloadMode.IMAGE }
        val hasMedia = items.any { it.mode != DownloadMode.IMAGE }
        val destinationText = when {
            hasImages && hasMedia -> "Galería y Descargas/SuperViper"
            hasImages -> "Galería (Pictures/SuperViper)"
            else -> "Descargas/SuperViper"
        }
        return "Se descargaron ${items.size} elementos en $destinationText."
    }
}
