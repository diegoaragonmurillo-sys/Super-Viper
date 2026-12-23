package com.diego.superviper.data.downloader

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Encapsula la exportación segura de videos, audios, imágenes y archivos auxiliares (`.lrc`)
 * hacia `Music/SuperViper`, `Pictures/SuperViper` y `Downloads/SuperViper` mediante
 * `MediaStore` (Android 10+) o carpetas públicas + `FileProvider` (Android 8–9).
 */
class MediaStoreExporter(
    private val appContext: Context
) {

    fun exportAudioToMusic(
        sourceFile: File,
        targetFileName: String,
        mimeType: String,
        title: String,
        platformSubfolder: String? = null
    ): String {
        val folderPath = buildSubfolderPath(platformSubfolder)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val (artist, songTitle) = AudioMetadataProcessor.splitArtistAndTitle(title)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, targetFileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$folderPath")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                put(MediaStore.Audio.Media.TITLE, songTitle)
                if (!artist.isNullOrBlank()) {
                    put(MediaStore.Audio.Media.ARTIST, artist)
                }
            }
            val itemUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: return exportToDownloads(sourceFile, targetFileName, mimeType, platformSubfolder)
            try {
                resolver.openOutputStream(itemUri)?.use { output ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(output)
                    }
                } ?: throw IOException("No se pudo abrir el flujo de escritura en Music.")
                val finalizeValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(itemUri, finalizeValues, null, null)
                return itemUri.toString()
            } catch (e: Exception) {
                resolver.delete(itemUri, null, null)
                throw e
            }
        }
        return exportToLegacyPublicFolder(
            baseDir = Environment.DIRECTORY_MUSIC,
            folderPath = folderPath,
            sourceFile = sourceFile,
            targetFileName = targetFileName,
            mimeType = mimeType
        )
    }

    fun exportToDownloads(
        sourceFile: File,
        targetFileName: String,
        mimeType: String,
        platformSubfolder: String? = null
    ): String {
        val folderPath = buildSubfolderPath(platformSubfolder)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportWithMediaStore(
                collectionUri = MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$folderPath",
                sourceFile = sourceFile,
                targetFileName = targetFileName,
                mimeType = mimeType
            )
        } else {
            exportToLegacyPublicFolder(
                baseDir = Environment.DIRECTORY_DOWNLOADS,
                folderPath = folderPath,
                sourceFile = sourceFile,
                targetFileName = targetFileName,
                mimeType = mimeType
            )
        }
    }

    fun exportImageToPictures(
        sourceFile: File,
        targetFileName: String,
        mimeType: String,
        platformSubfolder: String? = null
    ): String {
        val folderPath = buildSubfolderPath(platformSubfolder)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportWithMediaStore(
                collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                relativePath = "${Environment.DIRECTORY_PICTURES}/$folderPath",
                sourceFile = sourceFile,
                targetFileName = targetFileName,
                mimeType = mimeType
            )
        } else {
            exportToLegacyPublicFolder(
                baseDir = Environment.DIRECTORY_PICTURES,
                folderPath = folderPath,
                sourceFile = sourceFile,
                targetFileName = targetFileName,
                mimeType = mimeType
            )
        }
    }

    fun exportLocalFileToPublicStorage(
        sourceFile: File,
        title: String,
        mode: DownloadMode,
        mimeType: String,
        extension: String,
        subfolder: String? = "Convertidos"
    ): DownloadItem {
        val safeBaseName = sanitizeFileName(title)
        val targetFileName = "$safeBaseName.$extension"
        val exportedUri = when {
            mode == DownloadMode.IMAGE -> exportImageToPictures(
                sourceFile = sourceFile,
                targetFileName = targetFileName,
                mimeType = mimeType,
                platformSubfolder = subfolder
            )
            mode.isAudio -> exportAudioToMusic(
                sourceFile = sourceFile,
                targetFileName = targetFileName,
                mimeType = mimeType,
                title = title,
                platformSubfolder = subfolder
            )
            else -> exportToDownloads(
                sourceFile = sourceFile,
                targetFileName = targetFileName,
                mimeType = mimeType,
                platformSubfolder = subfolder
            )
        }
        return DownloadItem(
            id = UUID.randomUUID().toString(),
            title = title,
            sourceUrl = "",
            thumbnailUrl = null,
            mode = mode,
            fileName = targetFileName,
            fileUri = exportedUri,
            fileSizeBytes = sourceFile.length(),
            downloadedAtMillis = System.currentTimeMillis()
        )
    }

    fun sanitizeFileName(rawTitle: String): String {
        val cleaned = rawTitle
            .replace(Regex("[/\\\\:*?\"<>|\\r\\n]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
        val limited = cleaned.take(80).trim()
        return limited.ifBlank { "superviper_${System.currentTimeMillis()}" }
    }

    private fun buildSubfolderPath(platformSubfolder: String?): String {
        val clean = platformSubfolder?.trim()?.takeIf { it.isNotBlank() }
        return if (clean != null) "$SUBFOLDER_NAME/$clean" else SUBFOLDER_NAME
    }

    private fun exportWithMediaStore(
        collectionUri: Uri,
        relativePath: String,
        sourceFile: File,
        targetFileName: String,
        mimeType: String
    ): String {
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, targetFileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val itemUri = resolver.insert(collectionUri, values)
            ?: throw IOException("No se pudo crear el archivo en la carpeta pública.")

        try {
            resolver.openOutputStream(itemUri)?.use { output ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(output)
                }
            } ?: throw IOException("No se pudo abrir el flujo de escritura.")

            val publishValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(itemUri, publishValues, null, null)
            return itemUri.toString()
        } catch (e: Exception) {
            resolver.delete(itemUri, null, null)
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private fun exportToLegacyPublicFolder(
        baseDir: String,
        folderPath: String,
        sourceFile: File,
        targetFileName: String,
        mimeType: String
    ): String {
        val publicRoot = Environment.getExternalStoragePublicDirectory(baseDir)
        val appFolder = File(publicRoot, folderPath).apply { mkdirs() }
        val destFile = resolveUniqueFile(appFolder, targetFileName)

        sourceFile.inputStream().use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        MediaScannerConnection.scanFile(
            appContext,
            arrayOf(destFile.absolutePath),
            arrayOf(mimeType),
            null
        )

        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            destFile
        ).toString()
    }

    private fun resolveUniqueFile(directory: File, fileName: String): File {
        var candidate = File(directory, fileName)
        if (!candidate.exists()) return candidate

        val dotIndex = fileName.lastIndexOf('.')
        val base = if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
        val ext = if (dotIndex > 0) fileName.substring(dotIndex) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(directory, "${base}_$counter$ext")
            counter++
        }
        return candidate
    }

    companion object {
        private const val SUBFOLDER_NAME = "SuperViper"
    }
}
