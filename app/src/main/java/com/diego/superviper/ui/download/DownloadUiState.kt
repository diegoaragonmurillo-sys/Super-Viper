package com.diego.superviper.ui.download

import com.diego.superviper.data.downloader.QueuedDownloadSummary
import com.diego.superviper.data.settings.CookiePlatform
import com.diego.superviper.data.tools.LocalConversionTool
import com.diego.superviper.domain.model.AudioBitrate
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.domain.model.MediaInfo
import com.diego.superviper.domain.model.VideoQuality
import com.diego.superviper.domain.model.YoutubeSearchResult

/**
 * Estado inmutable de la pantalla principal de descargas y de la hoja flotante.
 */
data class DownloadUiState(
    val urlInput: String = "",
    val detectedBatchUrls: List<String> = emptyList(),
    val selectedMode: DownloadMode = DownloadMode.VIDEO,
    val selectedQuality: VideoQuality = VideoQuality.MAX,
    val audioBitrate: AudioBitrate = AudioBitrate.KBPS_320,
    val isAnalyzing: Boolean = false,
    val isSearchingYouTube: Boolean = false,
    val searchResults: List<YoutubeSearchResult> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val mediaInfo: MediaInfo? = null,
    val customFileNameInput: String = "",
    val selectedAssetIds: Set<String> = emptySet(),
    val trimEnabled: Boolean = false,
    val trimStartInput: String = "00:00",
    val trimEndInput: String = "",
    val isDownloading: Boolean = false,
    val currentTaskTitle: String = "",
    val downloadProgress: Float = 0f,
    val downloadStatusText: String = "",
    val etaSeconds: Long = -1L,
    val currentBatchIndex: Int = 0,
    val totalBatchCount: Int = 0,
    val queuedItems: List<QueuedDownloadSummary> = emptyList(),
    val isConvertingLocal: Boolean = false,
    val activeConversionTool: LocalConversionTool? = null,
    val conversionProgress: Float = 0f,
    val conversionStatusText: String = "",
    val lastConvertedItem: DownloadItem? = null,
    val authRequiredPlatform: CookiePlatform? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val lastDownloadedItem: DownloadItem? = null
)
