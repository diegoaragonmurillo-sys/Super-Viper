package com.diego.superviper.domain.model

/**
 * Resultado individual obtenido al buscar videos o música directamente en YouTube.
 */
data class YoutubeSearchResult(
    val id: String,
    val title: String,
    val url: String,
    val channel: String?,
    val durationSeconds: Int,
    val thumbnailUrl: String?
) {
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
}
