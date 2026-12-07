package com.diego.superviper.data.updater

import android.content.Context
import android.os.Build
import android.util.Log
import com.diego.superviper.BuildConfig
import com.diego.superviper.domain.model.AppUpdateCheckResult
import com.diego.superviper.domain.model.AppUpdateInfo
import com.diego.superviper.domain.model.ReleaseApkAsset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Repositorio encargado de consultar GitHub Releases, comparar versiones semánticas
 * y descargar el APK correspondiente a la arquitectura del dispositivo.
 */
class AppUpdateRepository(
    private val appContext: Context
) {

    /**
     * Consulta el último Release publicado en GitHub y lo compara con [currentVersion].
     */
    suspend fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SuperViper-Android/$currentVersion")
            }

            val code = connection.responseCode
            when (code) {
                HttpURLConnection.HTTP_OK -> Unit
                HttpURLConnection.HTTP_NOT_FOUND -> {
                    return@withContext AppUpdateCheckResult.NoReleasesYet(currentVersion)
                }
                HttpURLConnection.HTTP_FORBIDDEN -> {
                    return@withContext AppUpdateCheckResult.Error(
                        "Límite temporal de consultas en GitHub alcanzado. Intenta más tarde."
                    )
                }
                else -> {
                    return@withContext AppUpdateCheckResult.Error(
                        "No se pudo consultar actualizaciones (HTTP $code)."
                    )
                }
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optNonNullString("tag_name")
            if (tagName.isBlank()) {
                return@withContext AppUpdateCheckResult.Error(
                    "La respuesta de GitHub no contiene etiqueta de versión."
                )
            }

            val normalizedLatest = tagName.trim().removePrefix("v").removePrefix("V")
            if (!isNewerVersion(latest = normalizedLatest, current = currentVersion)) {
                return@withContext AppUpdateCheckResult.UpToDate(currentVersion)
            }

            val releaseTitle = json.optNonNullString("name").ifBlank { "Super_Viper $tagName" }
            val releaseNotes = json.optNonNullString("body").ifBlank {
                "Incluye mejoras de rendimiento, estabilidad y correcciones."
            }
            val htmlUrl = json.optNonNullString("html_url").ifBlank { RELEASES_PAGE_URL }
            val assets = parseAssets(json.optJSONArray("assets"))
            val selected = selectBestApkAsset(
                assets = assets,
                supportedAbis = Build.SUPPORTED_ABIS.toList()
            )

            AppUpdateCheckResult.UpdateAvailable(
                info = AppUpdateInfo(
                    latestVersion = normalizedLatest,
                    currentVersion = currentVersion,
                    tagName = tagName,
                    releaseTitle = releaseTitle,
                    releaseNotes = releaseNotes,
                    htmlUrl = htmlUrl,
                    apkDownloadUrl = selected?.first?.downloadUrl,
                    apkFileName = selected?.first?.name,
                    apkSizeBytes = selected?.first?.sizeBytes ?: 0L,
                    matchedAbi = selected?.second
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Error buscando actualizaciones en GitHub Releases", e)
            AppUpdateCheckResult.Error(
                e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "No se pudo conectar con GitHub para verificar actualizaciones."
            )
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Descarga el APK de [info] en `cacheDir/updates`, siguiendo redirecciones de GitHub.
     */
    suspend fun downloadUpdateApk(
        info: AppUpdateInfo,
        onProgress: (Float, Long, Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val downloadUrl = info.apkDownloadUrl
            ?: return@withContext Result.failure(
                IllegalStateException("Este Release no contiene ningún archivo APK descargable.")
            )

        val updatesDir = File(appContext.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
        // Limpiar descargas previas antes de bajar una versión nueva
        updatesDir.listFiles()?.forEach { oldFile ->
            if (oldFile.name.endsWith(".apk", ignoreCase = true) ||
                oldFile.name.endsWith(".part", ignoreCase = true)
            ) {
                oldFile.delete()
            }
        }

        val safeName = (info.apkFileName ?: "SuperViper-${info.latestVersion}.apk")
            .substringAfterLast('/')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val partFile = File(updatesDir, "$safeName.part")
        val finalFile = File(updatesDir, safeName)

        var connection: HttpURLConnection? = null
        try {
            connection = openFollowingRedirects(downloadUrl, info.currentVersion)
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("Error al descargar el APK (HTTP $code).")
                )
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: info.apkSizeBytes
            var downloadedBytes = 0L

            connection.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        val progress = if (totalBytes > 0L) {
                            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        onProgress(progress, downloadedBytes, totalBytes)
                    }
                    output.flush()
                }
            }

            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            Result.success(finalFile)
        } catch (ce: CancellationException) {
            partFile.delete()
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Error descargando APK de actualización", e)
            partFile.delete()
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    private fun openFollowingRedirects(
        initialUrl: String,
        currentVersion: String
    ): HttpURLConnection {
        var url = initialUrl
        repeat(MAX_REDIRECTS) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "SuperViper-Android/$currentVersion")
                setRequestProperty("Accept", "application/octet-stream")
            }
            val status = conn.responseCode
            if (status in REDIRECT_CODES) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirección sin destino válido (HTTP $status).")
                }
                url = URL(URL(url), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Demasiadas redirecciones al descargar el APK.")
    }

    private fun parseAssets(assetsArray: JSONArray?): List<ReleaseApkAsset> {
        if (assetsArray == null) return emptyList()
        val list = ArrayList<ReleaseApkAsset>(assetsArray.length())
        for (i in 0 until assetsArray.length()) {
            val item = assetsArray.optJSONObject(i) ?: continue
            val name = item.optNonNullString("name")
            val url = item.optNonNullString("browser_download_url")
            val size = item.optLong("size", 0L)
            if (name.isNotBlank() && url.isNotBlank()) {
                list += ReleaseApkAsset(name = name, downloadUrl = url, sizeBytes = size)
            }
        }
        return list
    }

    private fun JSONObject.optNonNullString(key: String): String {
        return if (isNull(key)) "" else optString(key, "").trim()
    }

    companion object {
        private const val TAG = "SuperViperUpdater"
        private const val UPDATES_DIR_NAME = "updates"
        private const val TIMEOUT_MS = 12_000
        private const val DOWNLOAD_READ_TIMEOUT_MS = 30_000
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

        const val GITHUB_OWNER = "diegoaragonmurillo-sys"
        const val GITHUB_REPO = "Super-Viper"
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        const val RELEASES_PAGE_URL =
            "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"

        /**
         * Compara dos versiones semánticas (`1.2.0` vs `1.10.0`, con o sin prefijo `v`).
         * Devuelve `true` únicamente cuando [latest] es estrictamente mayor que [current].
         */
        fun isNewerVersion(latest: String, current: String): Boolean {
            val latestParts = parseVersionParts(latest)
            val currentParts = parseVersionParts(current)
            if (latestParts.isEmpty() || currentParts.isEmpty()) return false

            val maxLen = maxOf(latestParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val l = latestParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (l != c) return l > c
            }
            return false
        }

        private fun parseVersionParts(raw: String): List<Int> {
            val cleaned = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .trim()
            if (cleaned.isBlank()) return emptyList()
            return cleaned.split('.').mapNotNull { segment ->
                segment.filter { it.isDigit() }.toIntOrNull()
            }
        }

        /**
         * Elige el APK más adecuado según las arquitecturas soportadas por el dispositivo.
         * Prioriza coincidencia exacta de ABI (`arm64-v8a`, etc.), luego `universal` y finalmente
         * cualquier APK disponible.
         */
        fun selectBestApkAsset(
            assets: List<ReleaseApkAsset>,
            supportedAbis: List<String>
        ): Pair<ReleaseApkAsset, String?>? {
            val apkAssets = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
            if (apkAssets.isEmpty()) return null

            for (abi in supportedAbis) {
                val match = apkAssets.firstOrNull {
                    it.name.contains(abi, ignoreCase = true)
                }
                if (match != null) return match to abi
            }

            val universal = apkAssets.firstOrNull {
                it.name.contains("universal", ignoreCase = true)
            }
            if (universal != null) return universal to "universal"

            return apkAssets.first() to null
        }
    }
}
