package com.diego.superviper.data.tools

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.diego.superviper.data.downloader.MediaDownloaderRepository
import com.diego.superviper.data.history.DownloadHistoryRepository
import com.diego.superviper.domain.model.AudioBitrate
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Herramientas locales basadas en el FFmpeg embebido para procesar archivos ya guardados en el celular.
 */
enum class LocalConversionTool(
    val title: String,
    val subtitle: String,
    val outputExtension: String,
    val outputMimeType: String,
    val resultMode: DownloadMode,
    val fileSuffix: String
) {
    EXTRACT_MP3(
        title = "Video a MP3",
        subtitle = "Extrae audio de alta calidad",
        outputExtension = "mp3",
        outputMimeType = "audio/mpeg",
        resultMode = DownloadMode.AUDIO,
        fileSuffix = "_audio"
    ),
    VIDEO_TO_GIF(
        title = "Video a GIF",
        subtitle = "GIF animado (12 fps • 15 s)",
        outputExtension = "gif",
        outputMimeType = "image/gif",
        resultMode = DownloadMode.IMAGE,
        fileSuffix = "_gif"
    ),
    COMPRESS_WHATSAPP(
        title = "Comprimir MP4",
        subtitle = "Ligero 720p ideal para WhatsApp",
        outputExtension = "mp4",
        outputMimeType = "video/mp4",
        resultMode = DownloadMode.VIDEO,
        fileSuffix = "_wa"
    )
}

/**
 * Ejecuta conversiones y compresiones multimedia 100 % locales usando el binario `libffmpeg.so`
 * extraído por `youtubedl-android:ffmpeg`.
 */
class LocalMediaConverter(
    private val appContext: Context,
    private val downloaderRepository: MediaDownloaderRepository,
    private val historyRepository: DownloadHistoryRepository
) {

    suspend fun convertVideo(
        sourceUri: Uri,
        tool: LocalConversionTool,
        audioBitrate: AudioBitrate = AudioBitrate.KBPS_320,
        onProgress: (progress: Float, statusText: String) -> Unit
    ): Result<DownloadItem> = withContext(Dispatchers.IO) {
        val ffmpegBinary = File(appContext.applicationInfo.nativeLibraryDir, "libffmpeg.so")
        val ffmpegLibDir = File(appContext.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/lib")
        if (!ffmpegBinary.exists()) {
            return@withContext Result.failure(
                IllegalStateException("El binario FFmpeg aún no está disponible. Espera a que el motor termine de iniciar.")
            )
        }

        val workDir = File(appContext.cacheDir, "conv_${UUID.randomUUID()}").apply { mkdirs() }
        var process: Process? = null
        try {
            onProgress(0.05f, "Preparando archivo local...")
            val originalName = queryDisplayName(sourceUri)
                ?.substringBeforeLast('.')
                ?.takeIf { it.isNotBlank() }
                ?: "superviper_clip"
            val inputFile = File(workDir, "input_media")
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                inputFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(IOException("No se pudo leer el video seleccionado."))

            if (!inputFile.exists() || inputFile.length() == 0L) {
                return@withContext Result.failure(IOException("El video seleccionado está vacío."))
            }

            val outputFile = File(workDir, "output.${tool.outputExtension}")
            val args = buildFfmpegArgs(
                ffmpegPath = ffmpegBinary.absolutePath,
                inputPath = inputFile.absolutePath,
                outputPath = outputFile.absolutePath,
                tool = tool,
                audioBitrate = audioBitrate
            )

            onProgress(0.12f, "Procesando con FFmpeg (${tool.title})...")
            val pb = ProcessBuilder(args).apply {
                redirectErrorStream(true)
                val ldPaths = listOf(
                    ffmpegLibDir.absolutePath,
                    appContext.applicationInfo.nativeLibraryDir
                ).joinToString(":")
                environment()["LD_LIBRARY_PATH"] = ldPaths
            }

            process = pb.start()
            var totalDurationSec = 0.0
            val tailLog = ArrayDeque<String>(12)

            process.inputStream.bufferedReader().use { reader ->
                var line: String? = reader.readLine()
                while (line != null) {
                    currentCoroutineContext().ensureActive()
                    val trimmed = line.trim()
                    if (trimmed.isNotBlank()) {
                        if (tailLog.size >= 12) tailLog.removeFirst()
                        tailLog.addLast(trimmed)
                    }
                    if (totalDurationSec <= 0.0) {
                        DURATION_REGEX.find(trimmed)?.let { match ->
                            val rawSec = parseHmsToSeconds(match.groupValues[1])
                            totalDurationSec = if (tool == LocalConversionTool.VIDEO_TO_GIF) {
                                rawSec.coerceAtMost(15.0)
                            } else {
                                rawSec
                            }
                        }
                    }
                    TIME_REGEX.find(trimmed)?.let { match ->
                        val currentSec = parseHmsToSeconds(match.groupValues[1])
                        if (totalDurationSec > 0.0) {
                            val ratio = (currentSec / totalDurationSec).toFloat().coerceIn(0.12f, 0.96f)
                            onProgress(ratio, "Convirtiendo (${(ratio * 100).toInt()} %)...")
                        }
                    }
                    line = reader.readLine()
                }
            }

            val exitCode = process.waitFor()
            if (exitCode != 0 || !outputFile.exists() || outputFile.length() == 0L) {
                val detail = tailLog.lastOrNull()?.take(160) ?: "Código de salida $exitCode"
                Log.e(TAG, "FFmpeg falló ($exitCode): ${tailLog.joinToString(" | ")}")
                return@withContext Result.failure(
                    IOException("FFmpeg no pudo completar la conversión ($detail).")
                )
            }

            onProgress(0.98f, "Guardando archivo convertido...")
            val finalTitle = "$originalName${tool.fileSuffix}"
            val item = downloaderRepository.exportLocalFileToPublicStorage(
                sourceFile = outputFile,
                title = finalTitle,
                mode = tool.resultMode,
                mimeType = tool.outputMimeType,
                extension = tool.outputExtension,
                subfolder = "Convertidos"
            )
            historyRepository.addItem(item)
            onProgress(1f, "Conversión completada")
            Result.success(item)
        } catch (ce: CancellationException) {
            process?.destroyForcibly()
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Error en LocalMediaConverter", e)
            Result.failure(e)
        } finally {
            process?.destroy()
            workDir.deleteRecursively()
        }
    }

    private fun buildFfmpegArgs(
        ffmpegPath: String,
        inputPath: String,
        outputPath: String,
        tool: LocalConversionTool,
        audioBitrate: AudioBitrate
    ): List<String> {
        return when (tool) {
            LocalConversionTool.EXTRACT_MP3 -> listOf(
                ffmpegPath, "-y", "-i", inputPath,
                "-vn", "-c:a", "libmp3lame", "-b:a", "${audioBitrate.kbps}k",
                outputPath
            )
            LocalConversionTool.VIDEO_TO_GIF -> listOf(
                ffmpegPath, "-y", "-i", inputPath,
                "-t", "15",
                "-vf", "fps=12,scale=480:-1:flags=lanczos",
                outputPath
            )
            LocalConversionTool.COMPRESS_WHATSAPP -> listOf(
                ffmpegPath, "-y", "-i", inputPath,
                "-vf", "scale=-2:'min(720,ih)'",
                "-c:v", "libx264", "-preset", "veryfast", "-crf", "28",
                "-movflags", "+faststart",
                "-c:a", "aac", "-b:a", "128k",
                outputPath
            )
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    private fun parseHmsToSeconds(hms: String): Double {
        val parts = hms.split(":")
        if (parts.size != 3) return 0.0
        val h = parts[0].toDoubleOrNull() ?: 0.0
        val m = parts[1].toDoubleOrNull() ?: 0.0
        val s = parts[2].toDoubleOrNull() ?: 0.0
        return h * 3600.0 + m * 60.0 + s
    }

    companion object {
        private const val TAG = "SuperViperFFmpeg"
        private val DURATION_REGEX = Regex("Duration:\\s*(\\d+:\\d+:\\d+(?:\\.\\d+)?)")
        private val TIME_REGEX = Regex("time=(\\d+:\\d+:\\d+(?:\\.\\d+)?)")
    }
}
