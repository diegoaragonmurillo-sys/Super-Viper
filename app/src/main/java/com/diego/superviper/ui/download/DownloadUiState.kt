package com.diego.superviper.ui.download

import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.domain.model.MediaInfo
import com.diego.superviper.domain.model.VideoQuality

/**
 * Estado inmutable de la pantalla principal de descargas.
 */
data class DownloadUiState(
    val urlInput: String = "",
    val selectedMode: DownloadMode = DownloadMode.VIDEO,
    val selectedQuality: VideoQuality = VideoQuality.MAX,
    val isAnalyzing: Boolean = false,
    val mediaInfo: MediaInfo? = null,
    val selectedAssetIds: Set<String> = emptySet(),
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadStatusText: String = "",
    val etaSeconds: Long = -1L,
    val currentBatchIndex: Int = 0,
    val totalBatchCount: Int = 0,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val lastDownloadedItem: DownloadItem? = null
)
