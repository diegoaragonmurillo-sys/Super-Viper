package com.diego.superviper.domain.model

import java.util.Locale

/**
 * Metadatos extraídos de un enlace analizado (video, imagen o carrusel),
 * incluyendo pesos aproximados por resolución y pista de audio.
 */
data class MediaInfo(
    val sourceUrl: String,
    val title: String,
    val thumbnailUrl: String?,
    val durationSeconds: Int,
    val uploader: String?,
    val siteName: String?,
    val assets: List<MediaAsset> = emptyList(),
    val hasPlaylistParam: Boolean = false,
    val estimatedSizesByQuality: Map<VideoQuality, Long> = emptyMap(),
    val estimatedAudioSizeBytes: Long? = null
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

    /**
     * Devuelve el peso estimado legible para una calidad de video (ej. `~42 MB`).
     */
    fun formattedEstimatedSize(quality: VideoQuality): String? {
        val bytes = estimatedSizesByQuality[quality] ?: return null
        return formatApproximateSize(bytes)
    }

    /**
     * Devuelve el peso estimado legible para un modo de audio según el bitrate o formato.
     */
    fun formattedEstimatedAudioSize(mode: DownloadMode, audioBitrate: AudioBitrate = AudioBitrate.KBPS_320): String? {
        if (!mode.isAudio) return null
        val estimatedBytes = when {
            durationSeconds > 0 && mode == DownloadMode.AUDIO_WAV -> {
                // PCM 16-bit estéreo 44.1 kHz ≈ 176.4 KB/s
                durationSeconds.toLong() * 176_400L
            }
            durationSeconds > 0 && mode == DownloadMode.AUDIO_FLAC -> {
                // FLAC promedio ≈ 105 KB/s
                durationSeconds.toLong() * 105_000L
            }
            durationSeconds > 0 -> {
                (durationSeconds.toLong() * audioBitrate.kbps * 1000L) / 8L
            }
            else -> estimatedAudioSizeBytes
        } ?: return null
        return formatApproximateSize(estimatedBytes)
    }

    companion object {
        fun formatApproximateSize(bytes: Long): String? {
            if (bytes <= 0L) return null
            val mb = bytes / (1024.0 * 1024.0)
            return when {
                mb >= 1024.0 -> String.format(Locale.US, "~%.1f GB", mb / 1024.0)
                mb >= 10.0 -> String.format(Locale.US, "~%.0f MB", mb)
                mb >= 1.0 -> String.format(Locale.US, "~%.1f MB", mb)
                else -> String.format(Locale.US, "~%.0f KB", (bytes / 1024.0).coerceAtLeast(1.0))
            }
        }
    }
}
