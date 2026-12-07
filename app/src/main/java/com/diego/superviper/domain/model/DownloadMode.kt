package com.diego.superviper.domain.model

/**
 * Formato de descarga disponible para el usuario.
 */
enum class DownloadMode(
    val label: String,
    val shortLabel: String,
    val extension: String,
    val mimeType: String
) {
    VIDEO(
        label = "Video MP4",
        shortLabel = "MP4",
        extension = "mp4",
        mimeType = "video/mp4"
    ),
    AUDIO(
        label = "Audio MP3",
        shortLabel = "MP3",
        extension = "mp3",
        mimeType = "audio/mpeg"
    ),
    AUDIO_M4A(
        label = "Audio M4A",
        shortLabel = "M4A",
        extension = "m4a",
        mimeType = "audio/mp4"
    ),
    IMAGE(
        label = "Imagen",
        shortLabel = "IMG",
        extension = "jpg",
        mimeType = "image/jpeg"
    )
}
