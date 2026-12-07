package com.diego.superviper.domain.model

/**
 * Calidades de video disponibles para elegir al descargar en MP4.
 */
enum class VideoQuality(
    val label: String,
    val maxHeight: Int?
) {
    MAX(label = "Máxima", maxHeight = null),
    P1080(label = "1080p", maxHeight = 1080),
    P720(label = "720p", maxHeight = 720),
    P480(label = "480p", maxHeight = 480),
    P360(label = "360p", maxHeight = 360)
}
