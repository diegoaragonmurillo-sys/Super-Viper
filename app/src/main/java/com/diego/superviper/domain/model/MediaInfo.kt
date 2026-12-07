package com.diego.superviper.domain.model

/**
 * Metadatos extraídos de un enlace analizado (video, imagen o carrusel).
 */
data class MediaInfo(
    val sourceUrl: String,
    val title: String,
    val thumbnailUrl: String?,
    val durationSeconds: Int,
    val uploader: String?,
    val siteName: String?,
    val assets: List<MediaAsset> = emptyList(),
    val hasPlaylistParam: Boolean = false
) {
    val isCarousel: Boolean
        get() = assets.size > 1

    val hasVideo: Boolean
        get() = assets.any { it.type == MediaAssetType.VIDEO }

    val hasOnlyImages: Boolean
        get() = assets.isNotEmpty() && assets.all { it.type == MediaAssetType.IMAGE }

    /**
     * Devuelve la duración en formato mm:ss o h:mm:ss, o cadena vacía si no aplica.
     */
    fun formattedDuration(): String {
        if (durationSeconds <= 0) return ""
        val hours = durationSeconds / 3600
        val minutes = (durationSeconds % 3600) / 60
        val seconds = durationSeconds % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    /**
     * Devuelve las calidades de video compatibles según la resolución máxima detectada.
     */
    fun availableVideoQualities(): List<VideoQuality> {
        val maxDetectedHeight = assets
            .filter { it.type == MediaAssetType.VIDEO }
            .flatMap { it.availableHeights }
            .maxOrNull()
            ?: return VideoQuality.entries

        val filtered = VideoQuality.entries.filter { quality ->
            quality.maxHeight == null || quality.maxHeight <= maxDetectedHeight
        }
        return if (filtered.size > 1) filtered else VideoQuality.entries
    }
}
