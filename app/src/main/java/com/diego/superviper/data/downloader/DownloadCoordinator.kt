package com.diego.superviper.data.downloader

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.diego.superviper.data.history.DownloadHistoryRepository
import com.diego.superviper.data.settings.AppSettingsRepository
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Resumen visible de una tarea pendiente en la cola de descargas.
 */
data class QueuedDownloadSummary(
    val id: String,
    val title: String,
    val mode: DownloadMode
)

/**
 * Estado global de la descarga activa y su cola FIFO.
 */
data class ActiveDownloadState(
    val isDownloading: Boolean = false,
    val currentTaskTitle: String = "",
    val progress: Float = 0f,
    val statusText: String = "",
    val etaSeconds: Long = -1L,
    val currentBatchIndex: Int = 0,
    val totalBatchCount: Int = 0,
    val queuedItems: List<QueuedDownloadSummary> = emptyList(),
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val lastDownloadedItem: DownloadItem? = null
)

private data class QueuedDownloadTask(
    val id: String = UUID.randomUUID().toString(),
    val asset: MediaAsset,
    val mode: DownloadMode,
    val quality: VideoQuality,
    val trimStartSeconds: Int? = null,
    val trimEndSeconds: Int? = null
)

/**
 * Coordinador único de descargas con cola FIFO real sincronizada entre MainActivity,
 * ShareSheetActivity y DownloadForegroundService.
 */
class DownloadCoordinator(
    private val appContext: Context,
    private val downloaderRepository: MediaDownloaderRepository,
    private val historyRepository: DownloadHistoryRepository,
    private val settingsRepository: AppSettingsRepository
) {
    private val coordinatorScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ActiveDownloadState())
    val state: StateFlow<ActiveDownloadState> = _state.asStateFlow()

    private val queueLock = Any()
    private val taskQueue = ArrayDeque<QueuedDownloadTask>()
    private var cachedQueueSnapshot: List<QueuedDownloadSummary> = emptyList()

    @Volatile
    private var activeProcessId: String? = null

    @Volatile
    private var isProcessingQueue = false

    private var downloadJob: Job? = null
    private var totalQueuedInSession = 0
    private var processedInSession = 0

    /**
     * Encola elementos para descargar. Si ya hay una descarga en curso, se agregan al final sin interrumpirla.
     */
    fun enqueueDownloads(
        targets: List<MediaAsset>,
        mode: DownloadMode,
        quality: VideoQuality,
        trimStartSeconds: Int? = null,
        trimEndSeconds: Int? = null
    ) {
        if (targets.isEmpty()) return

        coordinatorScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            if (settings.wifiOnly && !downloaderRepository.isOnWifi()) {
                _state.update {
                    it.copy(
                        errorMessage = "Modo solo Wi-Fi activado. Conéctate a una red Wi-Fi o desactívalo en Ajustes."
                    )
                }
                return@launch
            }

            val newTasks = targets.map { asset ->
                val effectiveMode = if (asset.type == MediaAssetType.IMAGE) {
                    DownloadMode.IMAGE
                } else {
                    mode
                }
                QueuedDownloadTask(
                    asset = asset,
                    mode = effectiveMode,
                    quality = quality,
                    trimStartSeconds = if (targets.size == 1 && asset.type == MediaAssetType.VIDEO) {
                        trimStartSeconds
                    } else {
                        null
                    },
                    trimEndSeconds = if (targets.size == 1 && asset.type == MediaAssetType.VIDEO) {
                        trimEndSeconds
                    } else {
                        null
                    }
                )
            }

            var shouldStartService = false
            synchronized(queueLock) {
                taskQueue.addAll(newTasks)
                refreshQueueSnapshotLocked()
                if (!isProcessingQueue) {
                    processedInSession = 0
                    totalQueuedInSession = taskQueue.size
                    shouldStartService = true
                } else {
                    totalQueuedInSession += newTasks.size
                }

                _state.update { current ->
                    current.copy(
                        isDownloading = true,
                        currentTaskTitle = if (shouldStartService) {
                            newTasks.first().asset.title
                        } else {
                            current.currentTaskTitle
                        },
                        statusText = if (shouldStartService) {
                            "Preparando descarga..."
                        } else {
                            current.statusText
                        },
                        currentBatchIndex = if (shouldStartService) 1 else current.currentBatchIndex,
                        totalBatchCount = totalQueuedInSession,
                        queuedItems = cachedQueueSnapshot,
                        errorMessage = null,
                        successMessage = null
                    )
                }
            }

            if (shouldStartService) {
                val serviceIntent = Intent(appContext, DownloadForegroundService::class.java)
                try {
                    ContextCompat.startForegroundService(appContext, serviceIntent)
                } catch (_: Exception) {
                    executeBatch(
                        onProgressNotification = { _, _, _, _ -> },
                        onFinished = { _, _, _ -> }
                    )
                }
            }
        }
    }

    /**
     * Encola múltiples URLs pegadas en lote (1 por línea) para descargarlas en orden FIFO.
     */
    fun enqueueBatchUrls(
        urls: List<String>,
        mode: DownloadMode,
        quality: VideoQuality
    ) {
        val cleanUrls = urls.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanUrls.isEmpty()) return
        val targets = cleanUrls.mapIndexed { idx, url ->
            val platform = MediaDownloaderRepository.resolvePlatformFolder(url)
            val looksLikeImg = url.substringBefore('?').lowercase().let { lower ->
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                    lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".gif")
            }
            MediaAsset(
                id = "batch_${System.currentTimeMillis()}_$idx",
                index = idx,
                type = if (looksLikeImg) MediaAssetType.IMAGE else MediaAssetType.VIDEO,
                title = "$platform #${idx + 1}",
                sourceUrl = url,
                directMediaUrl = if (looksLikeImg) url else null,
                thumbnailUrl = if (looksLikeImg) url else null
            )
        }
        enqueueDownloads(targets = targets, mode = mode, quality = quality)
    }

    /**
     * Alias compatible para iniciar una descarga directa.
     */
    fun startDownload(
        targets: List<MediaAsset>,
        mode: DownloadMode,
        quality: VideoQuality
    ) {
        enqueueDownloads(targets = targets, mode = mode, quality = quality)
    }

    /**
     * Elimina una tarea pendiente de la cola antes de que comience.
     */
    fun removeQueuedItem(taskId: String) {
        synchronized(queueLock) {
            val removed = taskQueue.removeAll { it.id == taskId }
            if (removed) {
                refreshQueueSnapshotLocked()
                totalQueuedInSession = (totalQueuedInSession - 1).coerceAtLeast(processedInSession + 1)
                _state.update {
                    it.copy(
                        totalBatchCount = totalQueuedInSession,
                        queuedItems = cachedQueueSnapshot
                    )
                }
            }
        }
    }

    /**
     * Procesa secuencialmente todas las tareas de la cola FIFO hasta vaciarla.
     */
    fun executeBatch(
        onProgressNotification: (title: String, text: String, progressPercent: Int, indeterminate: Boolean) -> Unit,
        onFinished: (successText: String?, errorText: String?, lastItem: DownloadItem?) -> Unit
    ) {
        synchronized(queueLock) {
            if (isProcessingQueue) return
            if (taskQueue.isEmpty()) {
                onFinished(null, null, null)
                return
            }
            isProcessingQueue = true
        }

        downloadJob?.cancel()
        downloadJob = coordinatorScope.launch {
            val completedItems = mutableListOf<DownloadItem>()
            var lastError: String? = null

            try {
                while (true) {
                    val nextTask: QueuedDownloadTask?
                    val currentIndex: Int
                    val currentTotal: Int
                    val remainingSnapshot: List<QueuedDownloadSummary>

                    synchronized(queueLock) {
                        nextTask = taskQueue.removeFirstOrNull()
                        if (nextTask == null) {
                            currentIndex = processedInSession
                            currentTotal = totalQueuedInSession
                            cachedQueueSnapshot = emptyList()
                            remainingSnapshot = emptyList()
                        } else {
                            refreshQueueSnapshotLocked()
                            processedInSession++
                            currentIndex = processedInSession
                            currentTotal = totalQueuedInSession
                            remainingSnapshot = cachedQueueSnapshot
                        }
                    }

                    if (nextTask == null) break

                    val settings = settingsRepository.settingsFlow.first()
                    val processId = UUID.randomUUID().toString()
                    activeProcessId = processId
                    var lastStateEmitMillis = 0L
                    var lastEmittedLabel = ""

                    _state.update {
                        it.copy(
                            isDownloading = true,
                            currentTaskTitle = nextTask.asset.title,
                            currentBatchIndex = currentIndex,
                            totalBatchCount = currentTotal,
                            queuedItems = remainingSnapshot
                        )
                    }

                    val result = downloaderRepository.downloadAsset(
                        asset = nextTask.asset,
                        videoOrAudioMode = nextTask.mode,
                        videoQuality = nextTask.quality,
                        processId = processId,
                        trimStartSeconds = nextTask.trimStartSeconds,
                        trimEndSeconds = nextTask.trimEndSeconds,
                        embedAudioMetadata = settings.embedAudioMetadata,
                        embedSubtitles = settings.embedSubtitles,
                        audioBitrate = settings.audioBitrate,
                        organizeByPlatform = settings.organizeByPlatform,
                        sponsorBlockEnabled = settings.sponsorBlockEnabled,
                        turboDownloadEnabled = settings.turboDownloadEnabled
                    ) { itemProgress, eta, statusText ->
                        val totalNowSnapshot: Int
                        val queuedNow: List<QueuedDownloadSummary>
                        synchronized(queueLock) {
                            totalNowSnapshot = totalQueuedInSession.coerceAtLeast(currentIndex)
                            queuedNow = cachedQueueSnapshot
                        }

                        val normalizedItem = if (itemProgress >= 0f) {
                            itemProgress.coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val overallProgress = if (totalNowSnapshot > 1) {
                            (((currentIndex - 1) + normalizedItem) / totalNowSnapshot.toFloat()).coerceIn(0f, 1f)
                        } else if (itemProgress >= 0f) {
                            normalizedItem
                        } else {
                            _state.value.progress
                        }
                        val label = if (totalNowSnapshot > 1) {
                            "$statusText ($currentIndex de $totalNowSnapshot)"
                        } else {
                            statusText
                        }

                        val now = System.currentTimeMillis()
                        val shouldEmit = (now - lastStateEmitMillis >= PROGRESS_THROTTLE_MS) ||
                            label != lastEmittedLabel ||
                            overallProgress >= 0.999f

                        if (shouldEmit) {
                            lastStateEmitMillis = now
                            lastEmittedLabel = label
                            _state.update { state ->
                                state.copy(
                                    isDownloading = true,
                                    currentTaskTitle = nextTask.asset.title,
                                    progress = overallProgress,
                                    statusText = label,
                                    etaSeconds = if (totalNowSnapshot == 1) eta else -1L,
                                    currentBatchIndex = currentIndex,
                                    totalBatchCount = totalNowSnapshot,
                                    queuedItems = queuedNow
                                )
                            }

                            val percent = (overallProgress * 100f).toInt().coerceIn(0, 100)
                            val indeterminate = itemProgress < 0f && overallProgress <= 0f
                            onProgressNotification(nextTask.asset.title, label, percent, indeterminate)
                        }
                    }

                    activeProcessId = null

                    val downloaded = result.getOrElse { error ->
                        lastError = error.message ?: "No se pudo completar la descarga."
                        synchronized(queueLock) {
                            taskQueue.clear()
                            cachedQueueSnapshot = emptyList()
                        }
                        break
                    }

                    historyRepository.addItem(downloaded)
                    completedItems.add(downloaded)
                }

                synchronized(queueLock) {
                    isProcessingQueue = false
                    processedInSession = 0
                    totalQueuedInSession = 0
                }

                if (lastError != null) {
                    _state.update {
                        it.copy(
                            isDownloading = false,
                            currentTaskTitle = "",
                            progress = 0f,
                            statusText = "",
                            etaSeconds = -1L,
                            currentBatchIndex = 0,
                            totalBatchCount = 0,
                            queuedItems = emptyList(),
                            errorMessage = lastError,
                            successMessage = null
                        )
                    }
                    onFinished(null, lastError, completedItems.lastOrNull())
                } else if (completedItems.isNotEmpty()) {
                    val lastItem = completedItems.last()
                    val summary = buildSuccessSummary(completedItems)
                    _state.update {
                        it.copy(
                            isDownloading = false,
                            currentTaskTitle = "",
                            progress = 1f,
                            statusText = "Completado",
                            etaSeconds = -1L,
                            currentBatchIndex = 0,
                            totalBatchCount = 0,
                            queuedItems = emptyList(),
                            successMessage = summary,
                            lastDownloadedItem = lastItem,
                            errorMessage = null
                        )
                    }
                    onFinished(summary, null, lastItem)
                } else {
                    _state.update {
                        it.copy(
                            isDownloading = false,
                            currentTaskTitle = "",
                            queuedItems = emptyList()
                        )
                    }
                    onFinished(null, null, null)
                }
            } catch (e: CancellationException) {
                synchronized(queueLock) {
                    isProcessingQueue = false
                    taskQueue.clear()
                    cachedQueueSnapshot = emptyList()
                    processedInSession = 0
                    totalQueuedInSession = 0
                }
                onFinished(null, null, null)
                throw e
            } finally {
                activeProcessId = null
                synchronized(queueLock) {
                    isProcessingQueue = false
                }
            }
        }
    }

    /**
     * Cancela el proceso activo y vacía la cola pendiente.
     */
    fun cancelDownload() {
        synchronized(queueLock) {
            taskQueue.clear()
            cachedQueueSnapshot = emptyList()
            isProcessingQueue = false
            processedInSession = 0
            totalQueuedInSession = 0
        }
        val processId = activeProcessId
        if (processId != null) {
            downloaderRepository.cancelDownload(processId)
        }
        downloadJob?.cancel()
        activeProcessId = null
        _state.update {
            it.copy(
                isDownloading = false,
                currentTaskTitle = "",
                progress = 0f,
                statusText = "",
                etaSeconds = -1L,
                currentBatchIndex = 0,
                totalBatchCount = 0,
                queuedItems = emptyList(),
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

    private fun refreshQueueSnapshotLocked() {
        cachedQueueSnapshot = taskQueue.map { task ->
            QueuedDownloadSummary(
                id = task.id,
                title = task.asset.title,
                mode = task.mode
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

    companion object {
        private const val PROGRESS_THROTTLE_MS = 80L
    }
}
