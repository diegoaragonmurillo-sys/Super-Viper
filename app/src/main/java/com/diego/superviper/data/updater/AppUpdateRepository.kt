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
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Repositorio encargado de consultar GitHub Releases, comparar versiones semánticas
 * y seleccionar el enlace de descarga del APK ideal para la arquitectura del dispositivo.
 */
class AppUpdateRepository(
    @Suppress("UNUSED_PARAMETER") private val appContext: Context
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
        private const val TIMEOUT_MS = 12_000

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
