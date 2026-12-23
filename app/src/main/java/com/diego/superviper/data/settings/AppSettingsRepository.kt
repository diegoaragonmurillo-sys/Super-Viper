package com.diego.superviper.data.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.diego.superviper.domain.model.AppBackgroundPreset
import com.diego.superviper.domain.model.AppSettings
import com.diego.superviper.domain.model.AudioBitrate
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.domain.model.VideoQuality
import com.diego.superviper.domain.model.YtDlpChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "super_viper_settings"
)

/**
 * Repositorio local para preferencias de descarga, canal yt-dlp, tema y fondo personalizado.
 */
class AppSettingsRepository(
    private val appContext: Context
) {

    val settingsFlow: Flow<AppSettings> = appContext.settingsDataStore.data.map { prefs ->
        val modeName = prefs[KEY_DEFAULT_MODE] ?: DownloadMode.VIDEO.name
        val mode = runCatching { DownloadMode.valueOf(modeName) }
            .getOrDefault(DownloadMode.VIDEO)
            .let { if (it == DownloadMode.IMAGE) DownloadMode.VIDEO else it }

        val qualityName = prefs[KEY_DEFAULT_QUALITY] ?: VideoQuality.MAX.name
        val quality = runCatching { VideoQuality.valueOf(qualityName) }
            .getOrDefault(VideoQuality.MAX)

        val channelName = prefs[KEY_YTDLP_CHANNEL] ?: YtDlpChannel.STABLE.name
        val channel = runCatching { YtDlpChannel.valueOf(channelName) }
            .getOrDefault(YtDlpChannel.STABLE)

        val presetName = prefs[KEY_BG_PRESET] ?: AppBackgroundPreset.CYBER_SPACE.name
        val preset = runCatching { AppBackgroundPreset.valueOf(presetName) }
            .getOrDefault(AppBackgroundPreset.CYBER_SPACE)

        val bitrateName = prefs[KEY_AUDIO_BITRATE] ?: AudioBitrate.KBPS_320.name
        val bitrate = runCatching { AudioBitrate.valueOf(bitrateName) }
            .getOrDefault(AudioBitrate.KBPS_320)

        val recentSearchesList = prefs[KEY_RECENT_SEARCHES]
            ?.split("\n")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?.take(8)
            .orEmpty()

        AppSettings(
            defaultMode = mode,
            defaultQuality = quality,
            audioBitrate = bitrate,
            wifiOnly = prefs[KEY_WIFI_ONLY] ?: false,
            embedAudioMetadata = prefs[KEY_EMBED_AUDIO_META] ?: true,
            embedSubtitles = prefs[KEY_EMBED_SUBTITLES] ?: false,
            organizeByPlatform = prefs[KEY_ORGANIZE_BY_PLATFORM] ?: false,
            shareSheetAutoDownload = prefs[KEY_SHARE_AUTO_DOWNLOAD] ?: false,
            sponsorBlockEnabled = prefs[KEY_SPONSOR_BLOCK] ?: false,
            turboDownloadEnabled = prefs[KEY_TURBO_DOWNLOAD] ?: false,
            recentSearches = recentSearchesList,
            whatsappStatusesTreeUri = prefs[KEY_WHATSAPP_TREE_URI]?.takeIf { it.isNotBlank() },
            ytDlpChannel = channel,
            backgroundPreset = preset,
            customBackgroundPath = prefs[KEY_CUSTOM_BG_PATH]?.takeIf { it.isNotBlank() },
            customBackgroundVersion = prefs[KEY_CUSTOM_BG_VERSION] ?: 0L,
            backgroundDimAlpha = (prefs[KEY_BG_DIM_ALPHA] ?: 0.62f).coerceIn(0.30f, 0.88f)
        )
    }

    suspend fun setDefaultMode(mode: DownloadMode) {
        if (mode == DownloadMode.IMAGE) return
        appContext.settingsDataStore.edit { it[KEY_DEFAULT_MODE] = mode.name }
    }

    suspend fun setDefaultQuality(quality: VideoQuality) {
        appContext.settingsDataStore.edit { it[KEY_DEFAULT_QUALITY] = quality.name }
    }

    suspend fun setAudioBitrate(bitrate: AudioBitrate) {
        appContext.settingsDataStore.edit { it[KEY_AUDIO_BITRATE] = bitrate.name }
    }

    suspend fun setWifiOnly(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[KEY_WIFI_ONLY] = enabled }
    }

    suspend fun setEmbedAudioMetadata(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[KEY_EMBED_AUDIO_META] = enabled }
    }

    suspend fun setEmbedSubtitles(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[KEY_EMBED_SUBTITLES] = enabled }
    }

    suspend fun setOrganizeByPlatform(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[KEY_ORGANIZE_BY_PLATFORM] = enabled }
    }

    suspend fun setShareSheetAutoDownload(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[KEY_SHARE_AUTO_DOWNLOAD] = enabled }
    }

    suspend fun setSponsorBlockEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[KEY_SPONSOR_BLOCK] = enabled }
    }

    suspend fun setTurboDownloadEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[KEY_TURBO_DOWNLOAD] = enabled }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.replace("\n", " ").trim()
        if (clean.length < 2) return
        appContext.settingsDataStore.edit { prefs ->
            val current = prefs[KEY_RECENT_SEARCHES]
                ?.split("\n")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
                .orEmpty()
            val updated = (listOf(clean) + current).take(8)
            prefs[KEY_RECENT_SEARCHES] = updated.joinToString("\n")
        }
    }

    suspend fun clearRecentSearches() {
        appContext.settingsDataStore.edit { it.remove(KEY_RECENT_SEARCHES) }
    }

    suspend fun setWhatsappStatusesTreeUri(treeUri: String?) {
        appContext.settingsDataStore.edit { prefs ->
            if (treeUri.isNullOrBlank()) {
                prefs.remove(KEY_WHATSAPP_TREE_URI)
            } else {
                prefs[KEY_WHATSAPP_TREE_URI] = treeUri
            }
        }
    }

    suspend fun setYtDlpChannel(channel: YtDlpChannel) {
        appContext.settingsDataStore.edit { it[KEY_YTDLP_CHANNEL] = channel.name }
    }

    suspend fun setBackgroundPreset(preset: AppBackgroundPreset) {
        appContext.settingsDataStore.edit { it[KEY_BG_PRESET] = preset.name }
    }

    suspend fun setBackgroundDimAlpha(alpha: Float) {
        appContext.settingsDataStore.edit {
            it[KEY_BG_DIM_ALPHA] = alpha.coerceIn(0.30f, 0.88f)
        }
    }

    /**
     * Optimiza (escala máx. 1600 px) y guarda la imagen elegida por el usuario en almacenamiento interno.
     */
    suspend fun saveCustomBackground(sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val destFile = File(appContext.filesDir, CUSTOM_BG_FILENAME)
            val tempFile = File(appContext.filesDir, "${CUSTOM_BG_FILENAME}.tmp")

            val decodedBitmap = decodeDownsampledBitmap(sourceUri, MAX_CUSTOM_BG_DIMENSION_PX)
            if (decodedBitmap != null) {
                try {
                    tempFile.outputStream().use { output ->
                        if (!decodedBitmap.compress(Bitmap.CompressFormat.JPEG, CUSTOM_BG_JPEG_QUALITY, output)) {
                            throw IOException("No se pudo comprimir la imagen seleccionada.")
                        }
                    }
                } finally {
                    decodedBitmap.recycle()
                }
            } else {
                appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: throw IOException("No se pudo leer la imagen seleccionada.")
            }

            if (!tempFile.exists() || tempFile.length() == 0L) {
                tempFile.delete()
                throw IOException("La imagen seleccionada está vacía.")
            }
            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            val version = System.currentTimeMillis()
            appContext.settingsDataStore.edit {
                it[KEY_CUSTOM_BG_PATH] = destFile.absolutePath
                it[KEY_CUSTOM_BG_VERSION] = version
            }
            destFile.absolutePath
        }
    }

    private fun decodeDownsampledBitmap(sourceUri: Uri, maxDimensionPx: Int): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(appContext.contentResolver, sourceUri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val width = info.size.width
                    val height = info.size.height
                    val longest = maxOf(width, height)
                    if (longest > maxDimensionPx && longest > 0) {
                        val scale = maxDimensionPx.toFloat() / longest.toFloat()
                        val targetW = (width * scale).toInt().coerceAtLeast(1)
                        val targetH = (height * scale).toInt().coerceAtLeast(1)
                        decoder.setTargetSize(targetW, targetH)
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, bounds)
                }
                val longest = maxOf(bounds.outWidth, bounds.outHeight)
                if (longest <= 0) return null

                var inSampleSize = 1
                while (longest / inSampleSize > maxDimensionPx) {
                    inSampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    this.inSampleSize = inSampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, decodeOpts)
                }
            }
        }.getOrNull()
    }

    /**
     * Elimina la imagen de fondo personalizada y vuelve al fondo del tema activo.
     */
    suspend fun clearCustomBackground() {
        withContext(Dispatchers.IO) {
            File(appContext.filesDir, CUSTOM_BG_FILENAME).delete()
        }
        appContext.settingsDataStore.edit {
            it.remove(KEY_CUSTOM_BG_PATH)
            it.remove(KEY_CUSTOM_BG_VERSION)
        }
    }

    companion object {
        private const val CUSTOM_BG_FILENAME = "custom_background.jpg"
        private const val MAX_CUSTOM_BG_DIMENSION_PX = 1600
        private const val CUSTOM_BG_JPEG_QUALITY = 86
        private val KEY_DEFAULT_MODE = stringPreferencesKey("default_mode")
        private val KEY_DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        private val KEY_AUDIO_BITRATE = stringPreferencesKey("audio_bitrate")
        private val KEY_WIFI_ONLY = booleanPreferencesKey("wifi_only")
        private val KEY_EMBED_AUDIO_META = booleanPreferencesKey("embed_audio_metadata")
        private val KEY_EMBED_SUBTITLES = booleanPreferencesKey("embed_subtitles")
        private val KEY_ORGANIZE_BY_PLATFORM = booleanPreferencesKey("organize_by_platform")
        private val KEY_SHARE_AUTO_DOWNLOAD = booleanPreferencesKey("share_sheet_auto_download")
        private val KEY_SPONSOR_BLOCK = booleanPreferencesKey("sponsor_block_enabled")
        private val KEY_TURBO_DOWNLOAD = booleanPreferencesKey("turbo_download_enabled")
        private val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        private val KEY_WHATSAPP_TREE_URI = stringPreferencesKey("whatsapp_statuses_tree_uri")
        private val KEY_YTDLP_CHANNEL = stringPreferencesKey("ytdlp_channel")
        private val KEY_BG_PRESET = stringPreferencesKey("background_preset")
        private val KEY_CUSTOM_BG_PATH = stringPreferencesKey("custom_background_path")
        private val KEY_CUSTOM_BG_VERSION = longPreferencesKey("custom_background_version")
        private val KEY_BG_DIM_ALPHA = floatPreferencesKey("background_dim_alpha")
    }
}
