package com.diego.superviper.domain.model

/**
 * Representa un archivo APK adjunto en un Release de GitHub.
 */
data class ReleaseApkAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

/**
 * Información de una nueva versión disponible en GitHub Releases.
 */
data class AppUpdateInfo(
    val latestVersion: String,
    val currentVersion: String,
    val tagName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val matchedAbi: String?
)

/**
 * Resultado al consultar si existe una versión más nueva de Super_Viper en GitHub.
 */
sealed interface AppUpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateCheckResult
    data class UpToDate(val currentVersion: String) : AppUpdateCheckResult
    data class NoReleasesYet(val currentVersion: String) : AppUpdateCheckResult
    data class Error(val message: String) : AppUpdateCheckResult
}

/**
 * Estado de descarga e instalación del APK de actualización dentro de la app.
 */
sealed interface AppUpdateDownloadState {
    data object Idle : AppUpdateDownloadState

    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateDownloadState

    data class ReadyToInstall(val apkFilePath: String) : AppUpdateDownloadState

    data class Error(val message: String) : AppUpdateDownloadState
}
