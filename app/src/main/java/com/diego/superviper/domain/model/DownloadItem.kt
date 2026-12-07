package com.diego.superviper.domain.model

/**
 * Registro de una descarga completada y guardada en el dispositivo.
 */
data class DownloadItem(
    val id: String,
    val title: String,
    val sourceUrl: String,
    val thumbnailUrl: String?,
    val mode: DownloadMode,
    val fileName: String,
    val fileUri: String,
    val fileSizeBytes: Long,
    val downloadedAtMillis: Long
)
