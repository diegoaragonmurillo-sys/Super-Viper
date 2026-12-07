package com.diego.superviper.domain.model

/**
 * Tipo de elemento multimedia detectado dentro de un enlace o carrusel.
 */
enum class MediaAssetType {
    VIDEO,
    IMAGE
}

/**
 * Elemento individual descargable (video o imagen) dentro de una publicación.
 */
data class MediaAsset(
    val id: String,
    val index: Int,
    val type: MediaAssetType,
    val title: String,
    val sourceUrl: String,
    val directMediaUrl: String?,
    val thumbnailUrl: String?,
    val durationSeconds: Int = 0,
    val playlistIndex: Int? = null,
    val availableHeights: List<Int> = emptyList(),
    val referer: String? = null,
    val userAgent: String? = null
) {
    /**
     * Devuelve la duración formateada en mm:ss o h:mm:ss, o vacío si es imagen o no tiene duración.
     */
    fun formattedDuration(): String {
        if (type != MediaAssetType.VIDEO || durationSeconds <= 0) return ""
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
