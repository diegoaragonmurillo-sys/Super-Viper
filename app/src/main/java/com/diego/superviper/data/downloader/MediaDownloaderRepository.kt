package com.diego.superviper.data.downloader

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.diego.superviper.data.settings.CookieManagerHelper
import com.diego.superviper.data.settings.CookiePlatform
import com.diego.superviper.data.tools.Id3v23TagWriter
import com.diego.superviper.domain.model.AudioBitrate
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.domain.model.EngineUpdateResult
import com.diego.superviper.domain.model.MediaAsset
import com.diego.superviper.domain.model.MediaAssetType
import com.diego.superviper.domain.model.MediaInfo
import com.diego.superviper.domain.model.VideoQuality
import com.diego.superviper.domain.model.YoutubeSearchResult
import com.diego.superviper.domain.model.YtDlpChannel
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import java.util.UUID

/**
 * Error específico cuando una plataforma exige sesión local (cookies) por restricción
 * de edad, audiencia, privacidad o límite temporal.
 */
class AuthRequiredException(
    val platform: CookiePlatform,
    message: String,
    cause: Throwable? = null
) : IOException(message, cause)

/**
 * Repositorio unificado para analizar enlaces (video, audio, imágenes y carruseles),
 * descargar en múltiples calidades/formatos y guardar en Galería o Descargas.
 */
class MediaDownloaderRepository(
    private val appContext: Context
) {

    /**
     * Extrae la primera URL http/https dentro de un texto libre o compartido.
     */
    fun extractUrl(rawText: String): String? = extractAllUrls(rawText).firstOrNull()

    /**
     * Extrae todas las URLs http/https únicas dentro de un texto (soporte modo lote).
     */
    fun extractAllUrls(rawText: String): List<String> = Companion.extractAllUrls(rawText)

    /**
     * Busca videos o música directamente en YouTube usando `ytsearch` sin salir de la app.
     */
    suspend fun searchYouTube(
        query: String,
        limit: Int = 8
    ): Result<List<YoutubeSearchResult>> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Escribe el nombre de un video o canción para buscar.")
            )
        }
        if (!hasNetworkConnection()) {
            return@withContext Result.failure(
                IOException("No hay conexión a internet. Verifica tu red e intenta de nuevo.")
            )
        }

        try {
            val count = limit.coerceIn(1, 12)
            val request = buildBaseRequest("ytsearch$count:$cleanQuery", allowPlaylist = true).apply {
                addOption("--flat-playlist")
                addOption("--dump-single-json")
                addOption("--no-warnings")
            }
            val response = YoutubeDL.getInstance().execute(request)
            val results = parseSearchResultsJson(response.out)
            if (results.isEmpty()) {
                Result.failure(IllegalStateException("No se encontraron resultados en YouTube para «$cleanQuery»."))
            } else {
                Result.success(results)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error buscando en YouTube: $cleanQuery", e)
            Result.failure(Exception(mapErrorToSpanish(e), e))
        }
    }

    /**
     * Verifica que la URL tenga esquema http/https y un dominio válido.
     */
    fun isValidUrl(url: String): Boolean {
        val uri = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        val host = uri.host
        return (scheme == "http" || scheme == "https") && !host.isNullOrBlank()
    }

    /**
     * Comprueba si el dispositivo cuenta con conectividad de red activa.
     */
    fun hasNetworkConnection(): Boolean {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * Comprueba si el dispositivo está conectado actualmente mediante Wi-Fi.
     */
    fun isOnWifi(): Boolean {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    /**
     * Analiza un enlace en 3 niveles: imagen directa -> yt-dlp (video/carrusel/playlist) -> OpenGraph web.
     */
    suspend fun fetchMediaInfo(
        rawUrl: String,
        forcePlaylist: Boolean = false
    ): Result<MediaInfo> = withContext(Dispatchers.IO) {
        val cleanUrl = extractUrl(rawUrl)
        if (cleanUrl == null || !isValidUrl(cleanUrl)) {
            return@withContext Result.failure(
                IllegalArgumentException("Ingresa un enlace válido que comience con http:// o https://.")
            )
        }
        if (!hasNetworkConnection()) {
            return@withContext Result.failure(
                IOException("No hay conexión a internet. Verifica tu red e intenta de nuevo.")
            )
        }

        // Nivel 1: Enlace directo a una imagen (evitar HEAD lento en plataformas de video conocidas)
        val isKnownPlatform = resolvePlatformFolder(cleanUrl) != "Otros"
        if (looksLikeDirectImageUrl(cleanUrl) || (!isKnownPlatform && probeContentTypeIsImage(cleanUrl))) {
            val fileNameTitle = Uri.parse(cleanUrl).lastPathSegment
                ?.substringBeforeLast('.')
                ?.takeIf { it.isNotBlank() }
                ?: "Imagen"
            val hostName = Uri.parse(cleanUrl).host?.removePrefix("www.")
            val singleImageAsset = MediaAsset(
                id = UUID.randomUUID().toString(),
                index = 0,
                type = MediaAssetType.IMAGE,
                title = fileNameTitle,
                sourceUrl = cleanUrl,
                directMediaUrl = cleanUrl,
                thumbnailUrl = cleanUrl
            )
            return@withContext Result.success(
                MediaInfo(
                    sourceUrl = cleanUrl,
                    title = fileNameTitle,
                    thumbnailUrl = cleanUrl,
                    durationSeconds = 0,
                    uploader = null,
                    siteName = hostName,
                    assets = listOf(singleImageAsset)
                )
            )
        }

        // Nivel 2: Análisis con yt-dlp soportando carruseles, playlists y publicaciones sin video
        var ytdlpFailure: Exception? = null
        try {
            val isSingleYouTube = isSingleYouTubeVideoUrl(cleanUrl)
            val allowPlaylist = forcePlaylist || !isSingleYouTube
            val request = buildBaseRequest(cleanUrl, allowPlaylist = allowPlaylist).apply {
                addOption("--dump-single-json")
                addOption("--skip-download")
                addOption("--no-warnings")
                addOption("--ignore-no-formats-error")
                if (allowPlaylist) {
                    addOption("--playlist-end", if (forcePlaylist) "30" else MAX_CAROUSEL_ITEMS.toString())
                }
            }
            val response = YoutubeDL.getInstance().execute(request)
            val hasListParam = !forcePlaylist && isSingleYouTube && hasPlaylistQueryParam(cleanUrl)
            val parsedInfo = parseYtDlpDumpJson(cleanUrl, response.out, hasPlaylistParam = hasListParam)
            if (parsedInfo != null && parsedInfo.assets.isNotEmpty()) {
                return@withContext Result.success(parsedInfo)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ytdlpFailure = e
            Log.w(TAG, "Nivel 2 yt-dlp falló para $cleanUrl, intentando fallback web", e)
        }

        // Nivel 2.5: Fallback directo de Instagram Embed cuando yt-dlp falla en Reels/Posts públicos
        if (isInstagramUrl(cleanUrl)) {
            val igFallback = runCatching { fetchInstagramEmbedFallback(cleanUrl) }.getOrNull()
            if (igFallback != null && igFallback.assets.isNotEmpty()) {
                return@withContext Result.success(igFallback)
            }
        }

        // Nivel 3: Fallback web para extraer imágenes OpenGraph / Twitter Card
        val webFallback = runCatching { fetchOpenGraphImages(cleanUrl) }.getOrNull()
        if (webFallback != null && webFallback.assets.isNotEmpty()) {
            return@withContext Result.success(webFallback)
        }

        val finalError = ytdlpFailure
            ?: IllegalStateException("No se encontró video, audio ni imágenes descargables en este enlace.")
        Log.e(TAG, "Error al analizar enlace: $cleanUrl", finalError)
        val platform = CookiePlatform.fromUrl(cleanUrl)
        if (platform != null && isAuthRestrictedError(finalError)) {
            return@withContext Result.failure(
                AuthRequiredException(
                    platform = platform,
                    message = "Esta publicación de ${platform.label} tiene restricción de edad, audiencia o cuenta. Inicia sesión localmente en ${platform.label} para descargarla.",
                    cause = finalError
                )
            )
        }
        Result.failure(Exception(mapErrorToSpanish(finalError), finalError))
    }

    /**
     * Descarga un elemento individual (imagen o video/audio) con soporte de trim, portada,
     * subtítulos, bitrate, subcarpetas por plataforma y SponsorBlock.
     */
    suspend fun downloadAsset(
        asset: MediaAsset,
        videoOrAudioMode: DownloadMode,
        videoQuality: VideoQuality,
        processId: String,
        trimStartSeconds: Int? = null,
        trimEndSeconds: Int? = null,
        embedAudioMetadata: Boolean = true,
        embedSubtitles: Boolean = false,
        audioBitrate: AudioBitrate = AudioBitrate.KBPS_320,
        organizeByPlatform: Boolean = false,
        sponsorBlockEnabled: Boolean = false,
        onProgress: (progress: Float, etaSeconds: Long, statusText: String) -> Unit
    ): Result<DownloadItem> = withContext(Dispatchers.IO) {
        if (!hasNetworkConnection()) {
            return@withContext Result.failure(
                IOException("No hay conexión a internet. Verifica tu red e intenta de nuevo.")
            )
        }

        val platformSubfolder = if (organizeByPlatform) {
            resolvePlatformFolder(asset.sourceUrl)
        } else {
            null
        }
        val tempDir = File(appContext.cacheDir, "dl_$processId").apply { mkdirs() }
        try {
            if (asset.type == MediaAssetType.IMAGE) {
                downloadImageAsset(asset, tempDir, platformSubfolder, onProgress)
            } else {
                val effectiveMode = if (videoOrAudioMode == DownloadMode.IMAGE) {
                    DownloadMode.VIDEO
                } else {
                    videoOrAudioMode
                }
                downloadVideoOrAudioAsset(
                    asset = asset,
                    mode = effectiveMode,
                    videoQuality = videoQuality,
                    tempDir = tempDir,
                    processId = processId,
                    trimStartSeconds = trimStartSeconds,
                    trimEndSeconds = trimEndSeconds,
                    embedAudioMetadata = embedAudioMetadata,
                    embedSubtitles = embedSubtitles,
                    audioBitrate = audioBitrate,
                    platformSubfolder = platformSubfolder,
                    sponsorBlockEnabled = sponsorBlockEnabled,
                    onProgress = onProgress
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error al descargar elemento ${asset.sourceUrl} (${asset.type})", e)
            Result.failure(Exception(mapErrorToSpanish(e), e))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private suspend fun downloadImageAsset(
        asset: MediaAsset,
        tempDir: File,
        platformSubfolder: String?,
        onProgress: (progress: Float, etaSeconds: Long, statusText: String) -> Unit
    ): Result<DownloadItem> {
        val imageUrl = asset.directMediaUrl ?: asset.thumbnailUrl ?: asset.sourceUrl
        onProgress(0.05f, -1L, "Descargando imagen...")

        val headers = buildMap {
            put("User-Agent", asset.userAgent ?: MOBILE_USER_AGENT)
            asset.referer?.let { put("Referer", it) }
        }
        val connection = openConnectionFollowingRedirects(imageUrl, headers)
        val statusCode = connection.responseCode
        if (statusCode !in 200..299) {
            connection.disconnect()
            return Result.failure(IOException("HTTP error $statusCode al descargar la imagen."))
        }

        val contentType = connection.contentType?.lowercase().orEmpty()
        val (ext, mimeType) = resolveImageExtensionAndMime(imageUrl, contentType)
        val tempFile = File(tempDir, "image.$ext")
        val totalBytes = connection.contentLengthLong

        try {
            connection.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var downloaded = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            val ratio = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            onProgress(ratio, -1L, "Descargando imagen...")
                        }
                    }
                }
            }
        } finally {
            connection.disconnect()
        }

        if (!tempFile.exists() || tempFile.length() == 0L) {
            return Result.failure(IOException("La imagen descargada está vacía."))
        }

        onProgress(1f, -1L, "Guardando en Galería...")
        val safeBaseName = sanitizeFileName(asset.title)
        val targetFileName = "$safeBaseName.$ext"
        val exportedUri = exportImageToPictures(
            sourceFile = tempFile,
            targetFileName = targetFileName,
            mimeType = mimeType,
            platformSubfolder = platformSubfolder
        )

        return Result.success(
            DownloadItem(
                id = UUID.randomUUID().toString(),
                title = asset.title,
                sourceUrl = asset.sourceUrl,
                thumbnailUrl = asset.thumbnailUrl ?: imageUrl,
                mode = DownloadMode.IMAGE,
                fileName = targetFileName,
                fileUri = exportedUri,
                fileSizeBytes = tempFile.length(),
                downloadedAtMillis = System.currentTimeMillis()
            )
        )
    }

    private fun downloadVideoOrAudioAsset(
        asset: MediaAsset,
        mode: DownloadMode,
        videoQuality: VideoQuality,
        tempDir: File,
        processId: String,
        trimStartSeconds: Int?,
        trimEndSeconds: Int?,
        embedAudioMetadata: Boolean,
        embedSubtitles: Boolean,
        audioBitrate: AudioBitrate,
        platformSubfolder: String?,
        sponsorBlockEnabled: Boolean,
        onProgress: (progress: Float, etaSeconds: Long, statusText: String) -> Unit
    ): Result<DownloadItem> {
        val allowPlaylist = asset.playlistIndex != null
        val targetDownloadUrl = if (asset.playlistIndex == null && !asset.directMediaUrl.isNullOrBlank()) {
            asset.directMediaUrl
        } else {
            asset.sourceUrl
        }
        val request = buildBaseRequest(targetDownloadUrl, allowPlaylist = allowPlaylist).apply {
            if (asset.playlistIndex != null) {
                addOption("--playlist-items", asset.playlistIndex.toString())
            }
            // Nombre temporal seguro sin emojis ni caracteres especiales y descarga concurrente de fragmentos
            addOption("-o", "${tempDir.absolutePath}/media.%(ext)s")
            addOption("--concurrent-fragments", "4")
            addOption("--retries", "3")
            addOption("--fragment-retries", "3")
            addOption("--no-warnings")
            addOption("--no-mtime")

            if (sponsorBlockEnabled && isYouTubeUrl(asset.sourceUrl)) {
                addOption("--sponsorblock-remove", "sponsor,intro,outro,selfpromo")
            }

            if (trimStartSeconds != null || trimEndSeconds != null) {
                val startStr = trimStartSeconds?.let(::formatSectionTime) ?: "0"
                val endStr = trimEndSeconds?.let(::formatSectionTime) ?: "inf"
                addOption("--download-sections", "*$startStr-$endStr")
                addOption("--force-keyframes-at-cuts")
            }

            when (mode) {
                DownloadMode.VIDEO -> {
                    val formatSelector = videoQuality.maxHeight?.let { maxH ->
                        "bestvideo[height<=$maxH][ext=mp4]+bestaudio[ext=m4a]/best[height<=$maxH][ext=mp4]/best[height<=$maxH]/best"
                    } ?: "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best"
                    addOption("-f", formatSelector)
                    addOption("--merge-output-format", "mp4")
                    if (embedSubtitles) {
                        addOption("--write-subs")
                        addOption("--sub-langs", "es,en")
                        addOption("--embed-subs")
                        addOption("--ignore-errors")
                    }
                }
                DownloadMode.AUDIO -> {
                    addOption("-f", "bestaudio/best")
                    addOption("-x")
                    addOption("--audio-format", "mp3")
                    addOption("--audio-quality", "${audioBitrate.kbps}K")
                    if (embedAudioMetadata) {
                        addOption("--add-metadata")
                    }
                }
                DownloadMode.AUDIO_M4A -> {
                    addOption("-f", "bestaudio[ext=m4a]/bestaudio/best")
                    addOption("-x")
                    addOption("--audio-format", "m4a")
                    addOption("--audio-quality", "${audioBitrate.kbps}K")
                    if (embedAudioMetadata) {
                        addOption("--add-metadata")
                    }
                }
                DownloadMode.AUDIO_FLAC -> {
                    addOption("-f", "bestaudio/best")
                    addOption("-x")
                    addOption("--audio-format", "flac")
                    if (embedAudioMetadata) {
                        addOption("--add-metadata")
                    }
                }
                DownloadMode.AUDIO_WAV -> {
                    addOption("-f", "bestaudio/best")
                    addOption("-x")
                    addOption("--audio-format", "wav")
                    if (embedAudioMetadata) {
                        addOption("--add-metadata")
                    }
                }
                DownloadMode.IMAGE -> Unit
            }
        }

        YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
            val normalized = if (progress >= 0f) {
                (progress / 100f).coerceIn(0f, 1f)
            } else {
                -1f
            }
            val statusText = when {
                line.contains("[ExtractAudio]") ||
                    line.contains("[Merger]") ||
                    line.contains("[Fixup") -> "Procesando audio/video con FFmpeg..."
                progress >= 0f -> "Descargando..."
                else -> "Preparando descarga..."
            }
            onProgress(normalized, etaInSeconds, statusText)
        }

        val downloadedFile = findDownloadedFile(tempDir, mode.extension)
            ?: return Result.failure(
                IOException("No se encontró el archivo descargado tras finalizar el proceso.")
            )

        val actualExtension = downloadedFile.extension.lowercase()
            .ifBlank { mode.extension }
        val safeBaseName = sanitizeFileName(asset.title)

        // Post-proceso local garantizado para música: portada cuadrada JPEG (ID3v2.3) + letra sincronizada (.lrc) opcional
        var finalAudioOrVideoFile = downloadedFile
        var extractedLrcFile: File? = null
        if (mode.isAudio && embedAudioMetadata) {
            onProgress(0.98f, 0L, "Incrustando portada y letra...")
            if (isYouTubeUrl(asset.sourceUrl)) {
                tryDownloadOptionalLyricsToTempDir(asset.sourceUrl, tempDir)
            }
            val lyricsPair = extractLyricsFromTempDir(tempDir)
            if (lyricsPair != null && lyricsPair.first.isNotBlank()) {
                val lrcFile = File(tempDir, "$safeBaseName.lrc")
                runCatching { lrcFile.writeText(lyricsPair.first, Charsets.UTF_8) }
                if (lrcFile.exists() && lrcFile.length() > 0L) {
                    extractedLrcFile = lrcFile
                }
            }
            if (actualExtension in setOf("mp3", "m4a", "flac")) {
                val enriched = runCatching {
                    embedCoverArtAndLyricsWithFfmpeg(
                        audioFile = downloadedFile,
                        extension = actualExtension,
                        asset = asset,
                        plainLyrics = lyricsPair?.second,
                        tempDir = tempDir
                    )
                }.getOrNull()
                if (enriched != null && enriched.exists() && enriched.length() > 0L) {
                    finalAudioOrVideoFile = enriched
                }
            }
        }

        val targetFileName = "$safeBaseName.$actualExtension"
        val targetMimeType = when (actualExtension) {
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "mp4" -> "video/mp4"
            else -> mode.mimeType
        }

        val exportedUri = if (mode.isAudio) {
            exportAudioToMusic(
                sourceFile = finalAudioOrVideoFile,
                targetFileName = targetFileName,
                mimeType = targetMimeType,
                title = asset.title,
                platformSubfolder = platformSubfolder
            )
        } else {
            exportToDownloads(
                sourceFile = finalAudioOrVideoFile,
                targetFileName = targetFileName,
                mimeType = targetMimeType,
                platformSubfolder = platformSubfolder
            )
        }

        // Exportar el archivo .lrc sincronizado junto a la canción si el video tenía letra/subtítulos
        extractedLrcFile?.let { lrcFile ->
            runCatching {
                exportToDownloads(
                    sourceFile = lrcFile,
                    targetFileName = "$safeBaseName.lrc",
                    mimeType = "text/plain",
                    platformSubfolder = platformSubfolder
                )
            }
        }

        return Result.success(
            DownloadItem(
                id = UUID.randomUUID().toString(),
                title = asset.title,
                sourceUrl = asset.sourceUrl,
                thumbnailUrl = asset.thumbnailUrl,
                mode = mode,
                fileName = targetFileName,
                fileUri = exportedUri,
                fileSizeBytes = finalAudioOrVideoFile.length(),
                downloadedAtMillis = System.currentTimeMillis()
            )
        )
    }

    /**
     * Cancela el proceso activo de yt-dlp identificado por processId.
     */
    fun cancelDownload(processId: String) {
        runCatching {
            YoutubeDL.getInstance().destroyProcessById(processId)
        }
    }

    /**
     * Actualiza yt-dlp en el canal seleccionado (Estable o Nocturno).
     */
    suspend fun updateYtDlp(
        channel: YtDlpChannel = YtDlpChannel.STABLE
    ): EngineUpdateResult = withContext(Dispatchers.IO) {
        if (!hasNetworkConnection()) {
            return@withContext EngineUpdateResult.Failed(
                "No hay conexión a internet para buscar actualizaciones."
            )
        }
        try {
            val ytChannel = when (channel) {
                YtDlpChannel.STABLE -> YoutubeDL.UpdateChannel.STABLE
                YtDlpChannel.NIGHTLY -> YoutubeDL.UpdateChannel.NIGHTLY
            }
            val status = YoutubeDL.getInstance().updateYoutubeDL(appContext, ytChannel)
            val version = getCurrentVersion()
            when (status) {
                YoutubeDL.UpdateStatus.DONE -> EngineUpdateResult.Updated(version)
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE ->
                    EngineUpdateResult.AlreadyUpToDate(version)
                null -> EngineUpdateResult.Failed("No se pudo verificar el estado de yt-dlp.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error al actualizar yt-dlp", e)
            EngineUpdateResult.Failed(mapErrorToSpanish(e))
        }
    }

    /**
     * Calcula el tamaño total ocupado por la caché de yt-dlp, miniaturas y temporales.
     */
    fun calculateCacheSizeBytes(): Long = runCatching {
        appContext.cacheDir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
    }.getOrDefault(0L)

    /**
     * Limpia archivos temporales, caché de yt-dlp e image_cache devolviendo bytes liberados.
     */
    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        val before = calculateCacheSizeBytes()
        runCatching {
            appContext.cacheDir.listFiles()?.forEach { child ->
                child.deleteRecursively()
            }
        }
        val after = calculateCacheSizeBytes()
        (before - after).coerceAtLeast(0L)
    }

    /**
     * Devuelve la versión instalada actualmente de yt-dlp, o la versión integrada por defecto.
     */
    fun getCurrentVersion(): String = runCatching {
        YoutubeDL.getInstance().version(appContext)
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "2025.11.12 (integrada)"

    /**
     * Construye una petición base con caché persistente, soporte EJS y cookies locales si existen.
     */
    private fun buildBaseRequest(url: String, allowPlaylist: Boolean): YoutubeDLRequest {
        val ytdlpCacheDir = File(appContext.cacheDir, "ytdlp_cache").apply { mkdirs() }
        val cookiesFile = CookieManagerHelper.getCookiesFile(appContext)
        return YoutubeDLRequest(url).apply {
            if (!allowPlaylist) {
                addOption("--no-playlist")
            }
            addOption("--cache-dir", ytdlpCacheDir.absolutePath)
            if (isYouTubeUrl(url)) {
                addOption("--remote-components", "ejs:github")
            }
            addOption("--socket-timeout", "20")
            if (cookiesFile != null) {
                addOption("--cookies", cookiesFile.absolutePath)
            }
        }
    }

    private fun formatSectionTime(totalSeconds: Int): String {
        val clamped = totalSeconds.coerceAtLeast(0)
        val hours = clamped / 3600
        val minutes = (clamped % 3600) / 60
        val seconds = clamped % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    private fun hasPlaylistQueryParam(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        return !uri.getQueryParameter("list").isNullOrBlank()
    }

    private fun isSingleYouTubeVideoUrl(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path?.lowercase().orEmpty()
        if (host.contains("youtu.be")) return true
        if (host.contains("youtube.com")) {
            return path.startsWith("/watch") ||
                path.startsWith("/shorts/") ||
                path.startsWith("/live/")
        }
        return false
    }

    private fun isYouTubeUrl(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
        return host.contains("youtube.com") || host.contains("youtu.be")
    }

    private fun isInstagramUrl(url: String): Boolean {
        return CookiePlatform.fromUrl(url) == CookiePlatform.INSTAGRAM
    }

    /**
     * Intenta rescatar un Reel o publicación de Instagram mediante su página embed pública
     * cuando la API anónima de yt-dlp devuelve restricción de audiencia o rate-limit.
     */
    private fun fetchInstagramEmbedFallback(cleanUrl: String): MediaInfo? {
        val shortcode = extractInstagramShortcode(cleanUrl) ?: return null
        val embedUrl = "https://www.instagram.com/p/$shortcode/embed/captioned/"
        val headers = mapOf(
            "User-Agent" to MOBILE_USER_AGENT,
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Accept-Language" to "es-ES,es;q=0.9,en;q=0.8",
            "Referer" to "https://www.instagram.com/"
        )
        val connection = openConnectionFollowingRedirects(embedUrl, headers, timeoutMs = 15000)
        val html = try {
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
        if (html.isBlank()) return null

        val rawVideoUrl = IG_EMBED_VIDEO_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?.let(::unescapeJsonUrl)
            ?.takeIf { it.startsWith("http") }
        val rawThumbUrl = IG_EMBED_DISPLAY_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?.let(::unescapeJsonUrl)
            ?.takeIf { it.startsWith("http") }
        val uploader = IG_EMBED_USERNAME_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }

        if (rawVideoUrl == null) return null

        val title = uploader?.let { "Reel de @$it ($shortcode)" } ?: "Instagram ($shortcode)"
        val asset = MediaAsset(
            id = UUID.randomUUID().toString(),
            index = 0,
            type = MediaAssetType.VIDEO,
            title = title,
            sourceUrl = cleanUrl,
            directMediaUrl = rawVideoUrl,
            thumbnailUrl = rawThumbUrl,
            referer = "https://www.instagram.com/",
            userAgent = MOBILE_USER_AGENT
        )
        return MediaInfo(
            sourceUrl = cleanUrl,
            title = title,
            thumbnailUrl = rawThumbUrl,
            durationSeconds = 0,
            uploader = uploader,
            siteName = "Instagram",
            assets = listOf(asset)
        )
    }

    private fun extractInstagramShortcode(url: String): String? {
        return IG_SHORTCODE_REGEX.find(url)?.groupValues?.getOrNull(1)
    }

    private fun unescapeJsonUrl(raw: String): String {
        return raw
            .replace("\\/", "/")
            .replace("\\u0026", "&")
            .replace("&amp;", "&")
            .trim()
    }

    private fun isAuthRestrictedError(throwable: Throwable): Boolean {
        val lower = buildString {
            append(throwable.message.orEmpty())
            append(' ')
            append(throwable.cause?.message.orEmpty())
        }.lowercase()
        return lower.contains("isn't available to everyone") ||
            lower.contains("certain audiences") ||
            lower.contains("login required") ||
            lower.contains("please log in") ||
            lower.contains("sign in to confirm") ||
            lower.contains("confirm your age") ||
            lower.contains("age-restricted") ||
            lower.contains("inappropriate for some users") ||
            lower.contains("private account") ||
            lower.contains("private video") ||
            lower.contains("cookies") ||
            lower.contains("rate-limit") ||
            lower.contains("checkpoint")
    }

    private fun parseSearchResultsJson(rawOutput: String): List<YoutubeSearchResult> {
        val start = rawOutput.indexOf('{')
        val end = rawOutput.lastIndexOf('}')
        if (start == -1 || end <= start) return emptyList()
        val root = runCatching { JSONObject(rawOutput.substring(start, end + 1)) }.getOrNull()
            ?: return emptyList()
        val entries = root.optJSONArray("entries") ?: return emptyList()
        return buildList {
            for (i in 0 until entries.length()) {
                val item = entries.optJSONObject(i) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                val title = item.optString("title").takeIf { it.isNotBlank() } ?: continue
                val rawUrl = item.optString("webpage_url").takeIf { it.startsWith("http") }
                    ?: item.optString("url").takeIf { it.startsWith("http") }
                    ?: "https://www.youtube.com/watch?v=$id"
                val channel = item.optString("channel").takeIf { it.isNotBlank() && it != "null" }
                    ?: item.optString("uploader").takeIf { it.isNotBlank() && it != "null" }
                val duration = item.optDouble("duration", 0.0).toInt().coerceAtLeast(0)
                val thumb = pickBestThumbnailUrl(item)
                    ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
                add(
                    YoutubeSearchResult(
                        id = id,
                        title = title,
                        url = rawUrl,
                        channel = channel,
                        durationSeconds = duration,
                        thumbnailUrl = thumb
                    )
                )
            }
        }
    }

    private fun estimateFormatSizes(
        formats: JSONArray?,
        durationSeconds: Int
    ): Pair<Map<VideoQuality, Long>, Long?> {
        if (formats == null || formats.length() == 0) return emptyMap<VideoQuality, Long>() to null

        var bestAudioBytes = 0L
        data class VideoFmtInfo(val height: Int, val hasAudio: Boolean, val bytes: Long)
        val videoFormats = mutableListOf<VideoFmtInfo>()

        for (i in 0 until formats.length()) {
            val fmt = formats.optJSONObject(i) ?: continue
            val vcodec = fmt.optString("vcodec", "none").lowercase()
            val acodec = fmt.optString("acodec", "none").lowercase()
            val ext = fmt.optString("ext", "").lowercase()
            if (ext == "mhtml") continue

            val exact = fmt.optLong("filesize", 0L)
            val approx = fmt.optLong("filesize_approx", 0L)
            val tbrKbps = fmt.optDouble("tbr", 0.0)
            val estimated = when {
                exact > 0L -> exact
                approx > 0L -> approx
                tbrKbps > 0.0 && durationSeconds > 0 -> ((tbrKbps * 1000.0 / 8.0) * durationSeconds).toLong()
                else -> 0L
            }
            if (estimated <= 0L) continue

            val hasVideo = vcodec.isNotBlank() && vcodec != "none" && vcodec != "null"
            val hasAudio = acodec.isNotBlank() && acodec != "none" && acodec != "null"
            val height = fmt.optInt("height", 0)

            if (!hasVideo && hasAudio) {
                if (estimated > bestAudioBytes) bestAudioBytes = estimated
            } else if (hasVideo && height > 0) {
                videoFormats.add(VideoFmtInfo(height = height, hasAudio = hasAudio, bytes = estimated))
            }
        }

        val sizeByQuality = mutableMapOf<VideoQuality, Long>()
        if (videoFormats.isNotEmpty()) {
            VideoQuality.entries.forEach { quality ->
                val maxH = quality.maxHeight
                val candidates = if (maxH == null) {
                    videoFormats
                } else {
                    videoFormats.filter { it.height <= maxH }
                }
                val best = candidates.maxWithOrNull(compareBy<VideoFmtInfo> { it.height }.thenBy { it.bytes })
                if (best != null) {
                    val combined = if (best.hasAudio) best.bytes else best.bytes + bestAudioBytes
                    if (combined > 0L) {
                        sizeByQuality[quality] = combined
                    }
                }
            }
        }

        return sizeByQuality to bestAudioBytes.takeIf { it > 0L }
    }

    private fun parseYtDlpDumpJson(
        cleanUrl: String,
        rawOutput: String,
        hasPlaylistParam: Boolean = false
    ): MediaInfo? {
        val start = rawOutput.indexOf('{')
        val end = rawOutput.lastIndexOf('}')
        if (start == -1 || end <= start) return null

        val root = runCatching { JSONObject(rawOutput.substring(start, end + 1)) }.getOrNull()
            ?: return null

        val rootTitle = root.optString("title").takeIf { it.isNotBlank() }
            ?: root.optString("fulltitle").takeIf { it.isNotBlank() }
            ?: "Publicación"
        val rootUploader = root.optString("uploader").takeIf { it.isNotBlank() }
        val rootSite = (root.optString("extractor_key").takeIf { it.isNotBlank() }
            ?: root.optString("extractor").takeIf { it.isNotBlank() })
        val rootHeaders = root.optJSONObject("http_headers")

        val entriesArray = root.optJSONArray("entries")
        val assets = if (entriesArray != null && entriesArray.length() > 0) {
            buildList {
                for (index in 0 until entriesArray.length()) {
                    val entry = entriesArray.optJSONObject(index) ?: continue
                    val asset = parseEntryToAsset(
                        entry = entry,
                        index = index,
                        isPlaylistEntry = true,
                        fallbackTitle = "$rootTitle (${index + 1})",
                        fallbackUrl = cleanUrl,
                        rootHeaders = rootHeaders
                    )
                    if (asset != null) add(asset)
                }
            }
        } else {
            listOfNotNull(
                parseEntryToAsset(
                    entry = root,
                    index = 0,
                    isPlaylistEntry = false,
                    fallbackTitle = rootTitle,
                    fallbackUrl = cleanUrl,
                    rootHeaders = rootHeaders
                )
            )
        }

        if (assets.isEmpty()) return null

        val coverThumb = root.optString("thumbnail").takeIf { it.isNotBlank() }
            ?: assets.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
        val totalDuration = root.optInt("duration", 0).takeIf { it > 0 }
            ?: assets.firstOrNull()?.durationSeconds ?: 0
        val primaryFormats = if (entriesArray == null || entriesArray.length() == 0) {
            root.optJSONArray("formats")
        } else {
            null
        }
        val (estimatedByQuality, estimatedAudioBytes) = estimateFormatSizes(primaryFormats, totalDuration)

        return MediaInfo(
            sourceUrl = cleanUrl,
            title = rootTitle,
            thumbnailUrl = coverThumb,
            durationSeconds = totalDuration,
            uploader = rootUploader,
            siteName = rootSite,
            assets = assets,
            hasPlaylistParam = hasPlaylistParam,
            estimatedSizesByQuality = estimatedByQuality,
            estimatedAudioSizeBytes = estimatedAudioBytes
        )
    }

    private fun parseEntryToAsset(
        entry: JSONObject,
        index: Int,
        isPlaylistEntry: Boolean,
        fallbackTitle: String,
        fallbackUrl: String,
        rootHeaders: JSONObject?
    ): MediaAsset? {
        val formatsArray = entry.optJSONArray("formats")
        val hasPlayableMedia = hasPlayableMediaFormats(formatsArray)
        val entryTitle = entry.optString("title").takeIf { it.isNotBlank() }
            ?: entry.optString("fulltitle").takeIf { it.isNotBlank() }
            ?: fallbackTitle
        val bestThumb = pickBestThumbnailUrl(entry)
        val headers = entry.optJSONObject("http_headers") ?: rootHeaders
        val referer = headers?.optString("Referer")?.takeIf { it.isNotBlank() }
        val userAgent = headers?.optString("User-Agent")?.takeIf { it.isNotBlank() }

        return if (hasPlayableMedia) {
            val heights = extractAvailableHeights(formatsArray)
            val entryUrl = entry.optString("webpage_url").takeIf { it.isNotBlank() }
                ?: fallbackUrl
            MediaAsset(
                id = entry.optString("id").takeIf { it.isNotBlank() }
                    ?: "asset_$index",
                index = index,
                type = MediaAssetType.VIDEO,
                title = entryTitle,
                sourceUrl = if (isPlaylistEntry) fallbackUrl else entryUrl,
                directMediaUrl = null,
                thumbnailUrl = bestThumb,
                durationSeconds = entry.optInt("duration", 0),
                playlistIndex = if (isPlaylistEntry) index + 1 else null,
                availableHeights = heights,
                referer = referer,
                userAgent = userAgent
            )
        } else {
            val imageUrl = bestThumb
                ?: entry.optString("url").takeIf { it.startsWith("http") }
                ?: return null
            MediaAsset(
                id = entry.optString("id").takeIf { it.isNotBlank() }
                    ?: "img_$index",
                index = index,
                type = MediaAssetType.IMAGE,
                title = entryTitle,
                sourceUrl = fallbackUrl,
                directMediaUrl = imageUrl,
                thumbnailUrl = imageUrl,
                durationSeconds = 0,
                playlistIndex = null,
                referer = referer,
                userAgent = userAgent
            )
        }
    }

    private fun hasPlayableMediaFormats(formats: JSONArray?): Boolean {
        if (formats == null || formats.length() == 0) return false
        for (i in 0 until formats.length()) {
            val fmt = formats.optJSONObject(i) ?: continue
            val vcodec = fmt.optString("vcodec", "none").lowercase()
            val acodec = fmt.optString("acodec", "none").lowercase()
            val ext = fmt.optString("ext", "").lowercase()
            if (ext == "mhtml") continue
            val hasVideoCodec = vcodec.isNotBlank() && vcodec != "none" && vcodec != "null"
            val hasAudioCodec = acodec.isNotBlank() && acodec != "none" && acodec != "null"
            if (hasVideoCodec || hasAudioCodec || ext in PLAYABLE_EXTENSIONS) {
                return true
            }
        }
        return false
    }

    private fun extractAvailableHeights(formats: JSONArray?): List<Int> {
        if (formats == null || formats.length() == 0) return emptyList()
        val heights = linkedSetOf<Int>()
        for (i in 0 until formats.length()) {
            val fmt = formats.optJSONObject(i) ?: continue
            val vcodec = fmt.optString("vcodec", "none").lowercase()
            if (vcodec == "none") continue
            val height = fmt.optInt("height", 0)
            if (height > 0) heights.add(height)
        }
        return heights.sortedDescending()
    }

    private fun pickBestThumbnailUrl(entry: JSONObject): String? {
        val directThumb = entry.optString("thumbnail").takeIf { it.startsWith("http") }
        val thumbs = entry.optJSONArray("thumbnails")
        if (thumbs == null || thumbs.length() == 0) return directThumb

        var bestUrl: String? = null
        var bestArea = -1L
        for (i in 0 until thumbs.length()) {
            val item = thumbs.optJSONObject(i) ?: continue
            val url = item.optString("url").takeIf { it.startsWith("http") } ?: continue
            val w = item.optLong("width", 0L)
            val h = item.optLong("height", 0L)
            val area = w * h
            if (area > bestArea) {
                bestArea = area
                bestUrl = url
            } else if (bestArea <= 0L) {
                bestUrl = url
            }
        }
        return directThumb ?: bestUrl
    }

    private fun looksLikeDirectImageUrl(url: String): Boolean {
        val path = runCatching { Uri.parse(url).path?.lowercase().orEmpty() }.getOrDefault("")
        return DIRECT_IMAGE_EXTENSIONS.any { path.endsWith(it) }
    }

    private fun probeContentTypeIsImage(url: String): Boolean {
        return runCatching {
            val conn = openConnectionFollowingRedirects(
                url = url,
                headers = mapOf("User-Agent" to MOBILE_USER_AGENT),
                method = "HEAD",
                timeoutMs = 8000
            )
            try {
                val type = conn.contentType?.lowercase().orEmpty()
                conn.responseCode in 200..299 && type.startsWith("image/")
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(false)
    }

    private fun fetchOpenGraphImages(pageUrl: String): MediaInfo? {
        val conn = openConnectionFollowingRedirects(
            url = pageUrl,
            headers = mapOf("User-Agent" to MOBILE_USER_AGENT),
            method = "GET",
            timeoutMs = 12000
        )
        return try {
            if (conn.responseCode !in 200..299) return null
            val contentType = conn.contentType?.lowercase().orEmpty()
            val hostName = Uri.parse(pageUrl).host?.removePrefix("www.")

            if (contentType.startsWith("image/")) {
                val asset = MediaAsset(
                    id = UUID.randomUUID().toString(),
                    index = 0,
                    type = MediaAssetType.IMAGE,
                    title = "Imagen de ${hostName ?: "web"}",
                    sourceUrl = pageUrl,
                    directMediaUrl = pageUrl,
                    thumbnailUrl = pageUrl
                )
                return MediaInfo(
                    sourceUrl = pageUrl,
                    title = asset.title,
                    thumbnailUrl = pageUrl,
                    durationSeconds = 0,
                    uploader = null,
                    siteName = hostName,
                    assets = listOf(asset)
                )
            }

            if (!contentType.contains("html")) return null
            val htmlText = conn.inputStream.bufferedReader().use { reader ->
                val buffer = CharArray(256 * 1024)
                val read = reader.read(buffer)
                if (read > 0) String(buffer, 0, read) else ""
            }
            if (htmlText.isBlank()) return null

            val title = extractMetaContent(htmlText, "og:title")
                ?: extractHtmlTitle(htmlText)
                ?: "Imagen de ${hostName ?: "web"}"

            val candidateUrls = linkedSetOf<String>()
            extractAllMetaContents(htmlText, "og:image").forEach { candidateUrls.add(it) }
            extractAllMetaContents(htmlText, "twitter:image").forEach { candidateUrls.add(it) }

            val resolvedUrls = candidateUrls
                .mapNotNull { raw -> resolveRelativeUrl(pageUrl, decodeHtmlEntities(raw)) }
                .filter { isValidUrl(it) }
                .distinct()
                .take(MAX_CAROUSEL_ITEMS)

            if (resolvedUrls.isEmpty()) return null

            val assets = resolvedUrls.mapIndexed { idx, imgUrl ->
                MediaAsset(
                    id = "og_$idx",
                    index = idx,
                    type = MediaAssetType.IMAGE,
                    title = if (resolvedUrls.size > 1) "$title (${idx + 1})" else title,
                    sourceUrl = pageUrl,
                    directMediaUrl = imgUrl,
                    thumbnailUrl = imgUrl,
                    referer = pageUrl
                )
            }

            MediaInfo(
                sourceUrl = pageUrl,
                title = title,
                thumbnailUrl = resolvedUrls.first(),
                durationSeconds = 0,
                uploader = null,
                siteName = hostName,
                assets = assets
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun extractMetaContent(html: String, key: String): String? {
        return extractAllMetaContents(html, key).firstOrNull()
    }

    private fun extractAllMetaContents(html: String, key: String): List<String> {
        val escapedKey = Regex.escape(key)
        val patternForward = Regex(
            "<meta[^>]+(?:property|name)\\s*=\\s*[\"']$escapedKey[\"'][^>]+content\\s*=\\s*[\"']([^\"']+)[\"']",
            RegexOption.IGNORE_CASE
        )
        val patternReverse = Regex(
            "<meta[^>]+content\\s*=\\s*[\"']([^\"']+)[\"'][^>]+(?:property|name)\\s*=\\s*[\"']$escapedKey[\"']",
            RegexOption.IGNORE_CASE
        )
        val results = mutableListOf<String>()
        patternForward.findAll(html).forEach { results.add(it.groupValues[1]) }
        patternReverse.findAll(html).forEach { results.add(it.groupValues[1]) }
        return results
    }

    private fun extractHtmlTitle(html: String): String? {
        val match = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html) ?: return null
        return decodeHtmlEntities(match.groupValues[1]).trim().takeIf { it.isNotBlank() }
    }

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }

    private fun resolveRelativeUrl(baseUrl: String, candidate: String): String? {
        return runCatching {
            URI(baseUrl).resolve(candidate.trim()).toString()
        }.getOrNull()
    }

    private fun openConnectionFollowingRedirects(
        url: String,
        headers: Map<String, String>,
        method: String = "GET",
        timeoutMs: Int = 20000
    ): HttpURLConnection {
        var currentUrl = url
        repeat(5) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                instanceFollowRedirects = false
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirección sin destino válido ($code)")
                }
                currentUrl = resolveRelativeUrl(currentUrl, location) ?: location
            } else {
                return conn
            }
        }
        throw IOException("Demasiadas redirecciones al conectar con el enlace.")
    }

    private fun resolveImageExtensionAndMime(url: String, contentType: String): Pair<String, String> {
        return when {
            contentType.contains("png") -> "png" to "image/png"
            contentType.contains("webp") -> "webp" to "image/webp"
            contentType.contains("gif") -> "gif" to "image/gif"
            contentType.contains("jpeg") || contentType.contains("jpg") -> "jpg" to "image/jpeg"
            url.lowercase().contains(".png") -> "png" to "image/png"
            url.lowercase().contains(".webp") -> "webp" to "image/webp"
            url.lowercase().contains(".gif") -> "gif" to "image/gif"
            else -> "jpg" to "image/jpeg"
        }
    }

    private fun findDownloadedFile(tempDir: File, preferredExtension: String): File? {
        val ignoredExtensions = setOf("part", "ytdl", "temp", "vtt", "srt", "lrc", "jpg", "jpeg", "webp", "png", "json")
        val candidates = tempDir.listFiles()
            ?.filter { file ->
                file.isFile && file.extension.lowercase() !in ignoredExtensions
            }
            .orEmpty()
        if (candidates.isEmpty()) return null
        return candidates.firstOrNull { it.extension.equals(preferredExtension, ignoreCase = true) }
            ?: candidates.maxByOrNull { it.length() }
    }

    /**
     * Descarga la portada (JPEG nativo si es YouTube o miniatura de la publicación),
     * la recorta a un cuadrado 600×600 con Android BitmapFactory (soporta WebP/PNG/JPEG)
     * y la incrusta en MP3 (ID3v2.3 binario garantizado) o M4A/FLAC (FFmpeg stream-copy).
     */
    private fun embedCoverArtAndLyricsWithFfmpeg(
        audioFile: File,
        extension: String,
        asset: MediaAsset,
        plainLyrics: String?,
        tempDir: File
    ): File? {
        val candidateUrls = buildList {
            resolveBestCoverArtUrl(asset)?.let { add(it) }
            asset.thumbnailUrl?.takeIf { it.startsWith("http") && it !in this }?.let { add(it) }
        }
        var rawCoverFile: File? = null
        for (url in candidateUrls) {
            val downloaded = downloadSmallCoverToFile(url, File(tempDir, "cover_raw.img"))
            if (downloaded != null && downloaded.exists() && downloaded.length() > 0L) {
                rawCoverFile = downloaded
                break
            }
        }

        val squareCoverJpg = rawCoverFile?.let { raw ->
            cropAndSaveSquareJpeg(raw, File(tempDir, "cover_square.jpg"), targetSizePx = 600)
        }

        if (squareCoverJpg == null && plainLyrics.isNullOrBlank()) {
            Log.w(TAG, "No se pudo obtener portada ni letra para ${asset.title}")
            return null
        }

        val outputFile = File(tempDir, "tagged_output.$extension")

        // Para MP3 escribimos ID3v2.3 (TIT2, TPE1, TALB, APIC Front Cover JPEG y USLT) en Kotlin puro:
        // 100 % inmune a errores de FFmpeg y leído por todos los reproductores de Android.
        if (extension == "mp3") {
            val (parsedArtist, parsedTitle) = splitArtistAndTitle(asset.title)
            val coverBytes = squareCoverJpg?.let { runCatching { it.readBytes() }.getOrNull() }
            val ok = Id3v23TagWriter.writeTags(
                inputMp3 = audioFile,
                outputMp3 = outputFile,
                title = parsedTitle,
                artist = parsedArtist,
                album = parsedArtist ?: "Super_Viper",
                coverJpegBytes = coverBytes,
                lyrics = plainLyrics
            )
            if (ok) {
                Log.i(TAG, "Portada ID3v2.3 incrustada correctamente en MP3 (${coverBytes?.size ?: 0} bytes)")
                return outputFile
            }
            Log.w(TAG, "Id3v23TagWriter falló, intentando fallback FFmpeg")
        }

        // Para M4A / FLAC (o fallback de MP3) usamos FFmpeg con -c:v copy (sin codificador de video)
        val ffmpegBinary = File(appContext.applicationInfo.nativeLibraryDir, "libffmpeg.so")
        if (!ffmpegBinary.exists()) return null
        val ffmpegLibDir = File(appContext.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/lib")

        val cmd = mutableListOf(ffmpegBinary.absolutePath, "-y", "-i", audioFile.absolutePath)
        if (squareCoverJpg != null) {
            cmd.addAll(listOf("-i", squareCoverJpg.absolutePath))
            cmd.addAll(listOf("-map", "0:a", "-map", "1:v"))
        } else {
            cmd.addAll(listOf("-map", "0"))
        }
        cmd.addAll(listOf("-c:a", "copy"))
        if (squareCoverJpg != null) {
            cmd.addAll(listOf("-c:v", "copy"))
            if (extension != "mp3") {
                cmd.addAll(listOf("-disposition:v:0", "attached_pic"))
            }
            cmd.addAll(listOf("-metadata:s:v", "title=Album cover", "-metadata:s:v", "comment=Cover (front)"))
        }
        if (extension == "mp3") {
            cmd.addAll(listOf("-id3v2_version", "3"))
        }
        if (!plainLyrics.isNullOrBlank()) {
            cmd.addAll(listOf("-metadata", "lyrics=${plainLyrics.take(12_000)}"))
        }
        cmd.add(outputFile.absolutePath)

        return if (runFfmpegCommand(cmd, ffmpegLibDir) && outputFile.exists() && outputFile.length() > 0L) {
            outputFile
        } else {
            null
        }
    }

    /**
     * Decodifica cualquier imagen (WebP, PNG, JPEG), recorta el centro en 1:1 y guarda
     * un JPEG estándar optimizado para carátulas de música.
     */
    private fun cropAndSaveSquareJpeg(source: File, dest: File, targetSizePx: Int): File? {
        return runCatching {
            val decoded = BitmapFactory.decodeFile(source.absolutePath) ?: return null
            val side = minOf(decoded.width, decoded.height)
            if (side <= 0) {
                decoded.recycle()
                return null
            }
            val startX = (decoded.width - side) / 2
            val startY = (decoded.height - side) / 2
            val cropped = Bitmap.createBitmap(decoded, startX, startY, side, side)
            if (cropped !== decoded) decoded.recycle()

            val finalBitmap = if (side > targetSizePx) {
                val scaled = Bitmap.createScaledBitmap(cropped, targetSizePx, targetSizePx, true)
                if (scaled !== cropped) cropped.recycle()
                scaled
            } else {
                cropped
            }

            try {
                dest.outputStream().buffered().use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
            } finally {
                finalBitmap.recycle()
            }
            dest.takeIf { it.exists() && it.length() > 0L }
        }.onFailure { err ->
            Log.w(TAG, "Error recortando portada a JPEG cuadrado", err)
        }.getOrNull()
    }

    private fun splitArtistAndTitle(rawTitle: String): Pair<String?, String> {
        val cleaned = rawTitle.trim()
        val separatorIdx = cleaned.indexOf(" - ")
        if (separatorIdx in 1 until (cleaned.length - 3)) {
            val artist = cleaned.substring(0, separatorIdx).trim()
            val title = cleaned.substring(separatorIdx + 3).trim()
            if (artist.isNotBlank() && title.isNotBlank()) {
                return artist to title
            }
        }
        return null to cleaned
    }

    private fun runFfmpegCommand(args: List<String>, ffmpegLibDir: File): Boolean {
        return runCatching {
            val pb = ProcessBuilder(args).apply {
                redirectErrorStream(true)
                environment()["LD_LIBRARY_PATH"] = listOf(
                    ffmpegLibDir.absolutePath,
                    appContext.applicationInfo.nativeLibraryDir
                ).joinToString(":")
            }
            val process = pb.start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                Log.w(TAG, "FFmpeg falló (code=$exitCode): ${output.takeLast(400)}")
            }
            exitCode == 0
        }.getOrDefault(false)
    }

    private fun resolveBestCoverArtUrl(asset: MediaAsset): String? {
        val ytId = extractYouTubeVideoId(asset.sourceUrl)
        if (ytId != null) {
            return "https://i.ytimg.com/vi/$ytId/hqdefault.jpg"
        }
        return asset.thumbnailUrl?.takeIf { it.startsWith("http") }
    }

    private fun extractYouTubeVideoId(url: String): String? {
        return YOUTUBE_ID_REGEX.find(url)?.groupValues?.getOrNull(1)
    }

    private fun downloadSmallCoverToFile(url: String, destFile: File): File? {
        return runCatching {
            val conn = openConnectionFollowingRedirects(
                url = url,
                headers = mapOf("User-Agent" to MOBILE_USER_AGENT),
                timeoutMs = 10_000
            )
            try {
                if (conn.responseCode !in 200..299) return null
                conn.inputStream.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                destFile.takeIf { it.exists() && it.length() > 0L }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    /**
     * Intenta descargar únicamente subtítulos manuales (sin auto-subs ni comodines que provocan
     * HTTP 429 en YouTube). Si el video no tiene letra o falla, se ignora sin afectar el audio.
     */
    private fun tryDownloadOptionalLyricsToTempDir(sourceUrl: String, tempDir: File) {
        runCatching {
            val subRequest = buildBaseRequest(sourceUrl, allowPlaylist = false).apply {
                addOption("--skip-download")
                addOption("--write-subs")
                addOption("--sub-langs", "es,en")
                addOption("--sub-format", "vtt/srt/lrc")
                addOption("--ignore-errors")
                addOption("--no-warnings")
                addOption("--socket-timeout", "10")
                addOption("-o", "${tempDir.absolutePath}/lyrics.%(ext)s")
            }
            YoutubeDL.getInstance().execute(subRequest)
        }.onFailure { err ->
            Log.d(TAG, "Subtítulos/letra opcionales omitidos: ${err.message}")
        }
    }

    /**
     * Busca archivos de subtítulos descargados por yt-dlp en [tempDir] y devuelve
     * `Pair(lrcSincronizado, textoPlano)` si existe contenido útil.
     */
    private fun extractLyricsFromTempDir(tempDir: File): Pair<String, String>? {
        val subFiles = tempDir.listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in setOf("lrc", "vtt", "srt") }
            .orEmpty()
        if (subFiles.isEmpty()) return null

        // Preferir español, luego inglés, luego cualquier otro; priorizar lrc > vtt > srt
        val bestFile = subFiles.sortedWith(
            compareBy<File>(
                { file ->
                    val name = file.name.lowercase()
                    when {
                        name.contains(".es") -> 0
                        name.contains(".en") -> 1
                        else -> 2
                    }
                },
                { file ->
                    when (file.extension.lowercase()) {
                        "lrc" -> 0
                        "vtt" -> 1
                        else -> 2
                    }
                }
            )
        ).firstOrNull() ?: return null

        val raw = runCatching { bestFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isBlank()) return null

        return if (bestFile.extension.equals("lrc", ignoreCase = true)) {
            val plain = raw.lines()
                .map { it.replace(LRC_TIMESTAMP_REGEX, "").trim() }
                .filter { it.isNotBlank() }
                .joinToString("\n")
            if (plain.isBlank()) null else (raw.trim() to plain)
        } else {
            convertSubtitleToLrcAndPlain(raw)
        }
    }

    private fun sanitizeFileName(rawTitle: String): String {
        val cleaned = rawTitle
            .replace(Regex("[/\\\\:*?\"<>|\\r\\n]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
        val limited = cleaned.take(80).trim()
        return limited.ifBlank { "superviper_${System.currentTimeMillis()}" }
    }

    /**
     * Exporta un archivo procesado localmente (conversor FFmpeg) a Descargas o Galería
     * devolviendo su registro listo para el historial.
     */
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
        val exportedUri = if (mode == DownloadMode.IMAGE) {
            exportImageToPictures(
                sourceFile = sourceFile,
                targetFileName = targetFileName,
                mimeType = mimeType,
                platformSubfolder = subfolder
            )
        } else {
            exportToDownloads(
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

    private fun exportAudioToMusic(
        sourceFile: File,
        targetFileName: String,
        mimeType: String,
        title: String,
        platformSubfolder: String? = null
    ): String {
        val folderPath = buildSubfolderPath(platformSubfolder)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val (artist, songTitle) = splitArtistAndTitle(title)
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

    private fun exportToDownloads(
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

    private fun exportImageToPictures(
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

    private fun mapErrorToSpanish(throwable: Throwable): String {
        if (throwable is YoutubeDL.CanceledException) {
            return "Descarga cancelada por el usuario."
        }
        if (throwable is UnknownHostException ||
            throwable is ConnectException ||
            throwable is SocketTimeoutException
        ) {
            return "No hay conexión a internet o el servidor tardó demasiado en responder."
        }

        val raw = buildString {
            append(throwable.message.orEmpty())
            append(' ')
            append(throwable.cause?.message.orEmpty())
        }
        val lower = raw.lowercase()

        return when {
            lower.contains("unsupported url") ->
                "Este sitio o enlace no es compatible para descarga directa."
            lower.contains("isn't available to everyone") ||
                lower.contains("certain audiences") ||
                lower.contains("confirm your age") ||
                lower.contains("age-restricted") ||
                lower.contains("private") ||
                lower.contains("sign in") ||
                lower.contains("login") ||
                lower.contains("cookies") ||
                lower.contains("members-only") ||
                lower.contains("unavailable") ->
                "El contenido tiene restricción de edad/audiencia, es privado o requiere iniciar sesión."
            lower.contains("unable to resolve") ||
                lower.contains("failed to resolve") ||
                lower.contains("network is unreachable") ||
                lower.contains("timed out") ||
                lower.contains("connection reset") ||
                lower.contains("connection refused") ->
                "No hay conexión a internet o el servidor tardó demasiado en responder."
            lower.contains("ffmpeg") || lower.contains("postprocessing") ->
                "No se pudo procesar el archivo multimedia con FFmpeg. Intenta actualizar yt-dlp."
            lower.contains("http error 403") || lower.contains("http error 429") ->
                "El sitio bloqueó temporalmente la solicitud. Intenta actualizar yt-dlp o prueba más tarde."
            lower.contains("http error 404") ->
                "No se encontró el contenido en el enlace proporcionado."
            throwable is YoutubeDLException -> {
                val detail = extractShortErrorDetail(raw)
                if (detail != null) {
                    "No se pudo procesar el enlace. Verifica la URL o actualiza yt-dlp en Historial.\nDetalle: $detail"
                } else {
                    "No se pudo procesar el enlace. Verifica la URL o actualiza yt-dlp en Historial."
                }
            }
            else -> {
                val detail = extractShortErrorDetail(raw)
                if (detail != null) {
                    "Ocurrió un error inesperado al procesar el enlace.\nDetalle: $detail"
                } else {
                    "Ocurrió un error inesperado al procesar el enlace. Intenta de nuevo."
                }
            }
        }
    }

    private fun extractShortErrorDetail(raw: String): String? {
        val lines = raw.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val errorLine = lines.lastOrNull { it.startsWith("ERROR:", ignoreCase = true) }
            ?: lines.lastOrNull()
            ?: return null
        val cleaned = errorLine.removePrefix("ERROR:").trim()
        if (cleaned.isBlank()) return null
        return if (cleaned.length > 180) {
            cleaned.take(177) + "..."
        } else {
            cleaned
        }
    }

    companion object {
        private const val TAG = "SuperViper"
        private const val SUBFOLDER_NAME = "SuperViper"
        private const val MAX_CAROUSEL_ITEMS = 25
        private const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private val URL_REGEX = Regex("https?://[^\\s]+", RegexOption.IGNORE_CASE)
        private val IG_SHORTCODE_REGEX = Regex(
            "instagram\\.com/(?:[^/]+/)?(?:reel|reels|p|tv)/([A-Za-z0-9_-]{5,})",
            RegexOption.IGNORE_CASE
        )
        private val IG_EMBED_VIDEO_REGEX = Regex(
            "\"video_url\"\\s*:\\s*\"(https?:\\\\?/\\\\?/[^\"]+)\"",
            RegexOption.IGNORE_CASE
        )
        private val IG_EMBED_DISPLAY_REGEX = Regex(
            "\"display_url\"\\s*:\\s*\"(https?:\\\\?/\\\\?/[^\"]+)\"",
            RegexOption.IGNORE_CASE
        )
        private val IG_EMBED_USERNAME_REGEX = Regex(
            "\"username\"\\s*:\\s*\"([A-Za-z0-9._]{2,})\"",
            RegexOption.IGNORE_CASE
        )
        private val YOUTUBE_ID_REGEX = Regex(
            "(?:youtube\\.com/(?:watch\\?v=|shorts/|embed/|live/)|youtu\\.be/)([A-Za-z0-9_-]{11})",
            RegexOption.IGNORE_CASE
        )
        private val SUB_CUE_REGEX = Regex(
            "(?:(\\d{1,2}):)?(\\d{2}):(\\d{2})[.,](\\d{2,3})\\s*-->\\s*(?:\\d{1,2}:)?\\d{2}:\\d{2}[.,]\\d{2,3}"
        )
        private val HTML_OR_VTT_TAG_REGEX = Regex("<[^>]+>")
        private val LRC_TIMESTAMP_REGEX = Regex("\\[\\d{2}:\\d{2}(?:\\.\\d{2,3})?\\]")
        private val DIRECT_IMAGE_EXTENSIONS = setOf(".jpg", ".jpeg", ".png", ".webp", ".gif")

        /**
         * Convierte subtítulos WebVTT o SRT en letras sincronizadas `.lrc` y texto plano limpio.
         */
        fun convertSubtitleToLrcAndPlain(rawSubtitle: String): Pair<String, String>? {
            val lrcLines = mutableListOf<String>()
            val plainLines = mutableListOf<String>()
            var lastText = ""

            val blocks = rawSubtitle.replace("\r\n", "\n").split(Regex("\n{2,}"))
            for (block in blocks) {
                val lines = block.lines().map { it.trim() }.filter { it.isNotBlank() }
                if (lines.isEmpty()) continue
                val cueIndex = lines.indexOfFirst { SUB_CUE_REGEX.containsMatchIn(it) }
                if (cueIndex == -1) continue

                val match = SUB_CUE_REGEX.find(lines[cueIndex]) ?: continue
                val hours = match.groupValues[1].toIntOrNull() ?: 0
                val minutes = match.groupValues[2].toIntOrNull() ?: 0
                val seconds = match.groupValues[3].toIntOrNull() ?: 0
                val fracRaw = match.groupValues[4]
                val centis = if (fracRaw.length >= 2) fracRaw.substring(0, 2).toIntOrNull() ?: 0 else 0
                val totalMinutes = hours * 60 + minutes
                val timestamp = String.format(java.util.Locale.US, "[%02d:%02d.%02d]", totalMinutes, seconds, centis)

                val text = lines.drop(cueIndex + 1)
                    .joinToString(" ") { line ->
                        line.replace(HTML_OR_VTT_TAG_REGEX, "")
                            .replace("&amp;", "&")
                            .replace("&quot;", "\"")
                            .replace("&#39;", "'")
                            .replace("&lt;", "<")
                            .replace("&gt;", ">")
                            .trim()
                    }
                    .replace(Regex("\\s+"), " ")
                    .trim()

                if (text.isBlank() || text.equals(lastText, ignoreCase = true)) continue
                lastText = text
                lrcLines.add("$timestamp $text")
                plainLines.add(text)
            }

            if (lrcLines.isEmpty()) return null
            return lrcLines.joinToString("\n") to plainLines.joinToString("\n")
        }
        private val PLAYABLE_EXTENSIONS = setOf("mp4", "webm", "mov", "mkv", "flv", "m4a", "mp3", "opus")

        /**
         * Extrae todas las URLs http/https únicas dentro de un texto multilínea o pegado.
         */
        fun extractAllUrls(rawText: String): List<String> {
            val trimmed = rawText.trim()
            if (trimmed.isEmpty()) return emptyList()
            return URL_REGEX.findAll(trimmed)
                .map { it.value.trimEnd('.', ',', ';', ')', ']', '"', '\'') }
                .filter { it.length > 10 }
                .distinct()
                .toList()
        }

        /**
         * Resuelve el nombre limpio de subcarpeta según el dominio de origen.
         */
        fun resolvePlatformFolder(sourceUrl: String): String {
            val host = runCatching { URI(sourceUrl.trim()).host?.lowercase().orEmpty() }
                .getOrDefault("")
            fun matchesDomain(domain: String): Boolean =
                host == domain || host.endsWith(".$domain")
            return when {
                matchesDomain("youtube.com") || matchesDomain("youtu.be") -> "YouTube"
                matchesDomain("instagram.com") || matchesDomain("instagr.am") -> "Instagram"
                matchesDomain("tiktok.com") -> "TikTok"
                matchesDomain("twitter.com") || matchesDomain("x.com") || matchesDomain("t.co") -> "X"
                matchesDomain("facebook.com") || matchesDomain("fb.watch") || matchesDomain("fb.com") -> "Facebook"
                matchesDomain("reddit.com") || matchesDomain("redd.it") -> "Reddit"
                else -> "Otros"
            }
        }
    }
}
