package com.diego.superviper.data.tools

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.diego.superviper.data.downloader.MediaDownloaderRepository
import com.diego.superviper.data.history.DownloadHistoryRepository
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Representa un estado (foto o video) disponible en la carpeta `.Statuses` de WhatsApp.
 */
data class WhatsAppStatusItem(
    val uri: Uri,
    val name: String,
    val isVideo: Boolean,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long
)

/**
 * Lee y guarda estados de WhatsApp / WhatsApp Business de forma 100 % segura usando
 * Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE`), sin permisos invasivos.
 */
class WhatsAppStatusRepository(
    private val appContext: Context,
    private val downloaderRepository: MediaDownloaderRepository,
    private val historyRepository: DownloadHistoryRepository
) {

    /**
     * Lista fotos y videos recientes del árbol concedido por el usuario, ordenados del más nuevo al más antiguo.
     */
    suspend fun loadStatuses(treeUri: Uri): Result<List<WhatsAppStatusItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val root = DocumentFile.fromTreeUri(appContext, treeUri)
                ?: throw IOException("No se pudo abrir la carpeta de Estados. Vuelve a conceder acceso.")
            if (!root.canRead()) {
                throw IOException("El permiso sobre la carpeta de Estados expiró. Selecciónala nuevamente.")
            }

            root.listFiles()
                .asSequence()
                .filter { it.isFile }
                .mapNotNull { doc ->
                    val name = doc.name?.takeIf { it.isNotBlank() && !it.startsWith(".") } ?: return@mapNotNull null
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val isVideo = ext in VIDEO_EXTENSIONS
                    val isImage = ext in IMAGE_EXTENSIONS
                    if (!isVideo && !isImage) return@mapNotNull null
                    val mime = doc.type?.takeIf { it.isNotBlank() } ?: when (ext) {
                        "mp4" -> "video/mp4"
                        "png" -> "image/png"
                        "webp" -> "image/webp"
                        "gif" -> "image/gif"
                        else -> "image/jpeg"
                    }
                    WhatsAppStatusItem(
                        uri = doc.uri,
                        name = name,
                        isVideo = isVideo,
                        mimeType = mime,
                        sizeBytes = doc.length(),
                        lastModified = doc.lastModified()
                    )
                }
                .sortedByDescending { it.lastModified }
                .toList()
        }
    }

    /**
     * Guarda permanentemente un estado de WhatsApp en Galería (`Pictures/SuperViper/WhatsApp`)
     * o Descargas (`Downloads/SuperViper/WhatsApp`) y lo añade al Historial.
     */
    suspend fun saveStatus(status: WhatsAppStatusItem): Result<DownloadItem> = withContext(Dispatchers.IO) {
        val tempFile = File(appContext.cacheDir, "wa_status_${UUID.randomUUID()}")
        try {
            appContext.contentResolver.openInputStream(status.uri)?.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(IOException("No se pudo leer el archivo del estado."))

            if (!tempFile.exists() || tempFile.length() == 0L) {
                return@withContext Result.failure(IOException("El archivo del estado está vacío."))
            }

            val ext = status.name.substringAfterLast('.', if (status.isVideo) "mp4" else "jpg").lowercase()
            val cleanBase = status.name.substringBeforeLast('.').ifBlank { "Estado_WhatsApp" }
            val savedItem = downloaderRepository.exportLocalFileToPublicStorage(
                sourceFile = tempFile,
                title = "WhatsApp_$cleanBase",
                mode = if (status.isVideo) DownloadMode.VIDEO else DownloadMode.IMAGE,
                mimeType = status.mimeType,
                extension = ext,
                subfolder = "WhatsApp"
            )
            historyRepository.addItem(savedItem)
            Result.success(savedItem)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempFile.delete()
        }
    }

    companion object {
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif")
        private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "3gp")

        /**
         * URI sugerida para abrir el selector de carpetas directamente en los Estados de WhatsApp.
         */
        fun buildInitialStatusesHintUri(business: Boolean = false): Uri {
            val docId = if (business) {
                "primary:Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses"
            } else {
                "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses"
            }
            return DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", docId)
        }
    }
}
