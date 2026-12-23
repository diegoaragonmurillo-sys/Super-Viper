package com.diego.superviper.data.downloader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.diego.superviper.data.tools.Id3v23TagWriter
import com.diego.superviper.domain.model.MediaAsset
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * Procesa carátulas cuadradas JPEG (`600×600`), etiquetas ID3v2.3 (`APIC` + `USLT`),
 * incrustación FFmpeg stream-copy para M4A/FLAC y conversión de subtítulos VTT/SRT a `.lrc`.
 */
class AudioMetadataProcessor(
    private val appContext: Context
) {

    fun embedCoverArtAndLyrics(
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

    fun extractLyricsFromTempDir(tempDir: File): Pair<String, String>? {
        val subFiles = tempDir.listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in setOf("lrc", "vtt", "srt") }
            .orEmpty()
        if (subFiles.isEmpty()) return null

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
        val ytId = YOUTUBE_ID_REGEX.find(asset.sourceUrl)?.groupValues?.getOrNull(1)
        if (ytId != null) {
            return "https://i.ytimg.com/vi/$ytId/hqdefault.jpg"
        }
        return asset.thumbnailUrl?.takeIf { it.startsWith("http") }
    }

    private fun downloadSmallCoverToFile(url: String, destFile: File): File? {
        return runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", MOBILE_USER_AGENT)
            }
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

    companion object {
        private const val TAG = "SuperViperAudioMeta"
        private const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private val YOUTUBE_ID_REGEX = Regex(
            "(?:youtube\\.com/(?:watch\\?v=|shorts/|embed/|live/)|youtu\\.be/)([A-Za-z0-9_-]{11})",
            RegexOption.IGNORE_CASE
        )
        private val SUB_CUE_REGEX = Regex(
            "(?:(\\d{1,2}):)?(\\d{2}):(\\d{2})[.,](\\d{2,3})\\s*-->\\s*(?:\\d{1,2}:)?\\d{2}:\\d{2}[.,]\\d{2,3}"
        )
        private val HTML_OR_VTT_TAG_REGEX = Regex("<[^>]+>")
        private val LRC_TIMESTAMP_REGEX = Regex("\\[\\d{2}:\\d{2}(?:\\.\\d{2,3})?\\]")

        fun splitArtistAndTitle(rawTitle: String): Pair<String?, String> {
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
                val timestamp = String.format(Locale.US, "[%02d:%02d.%02d]", totalMinutes, seconds, centis)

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
    }
}
