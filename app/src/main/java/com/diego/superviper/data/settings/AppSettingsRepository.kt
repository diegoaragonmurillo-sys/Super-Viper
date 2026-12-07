package com.diego.superviper.data.settings

import android.content.Context
import android.net.Uri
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

        AppSettings(
            defaultMode = mode,
            defaultQuality = quality,
            wifiOnly = prefs[KEY_WIFI_ONLY] ?: false,
            embedAudioMetadata = prefs[KEY_EMBED_AUDIO_META] ?: true,
            embedSubtitles = prefs[KEY_EMBED_SUBTITLES] ?: false,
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

    suspend fun setWifiOnly(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[KEY_WIFI_ONLY] = enabled }
    }

    suspend fun setEmbedAudioMetadata(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[KEY_EMBED_AUDIO_META] = enabled }
    }

    suspend fun setEmbedSubtitles(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[KEY_EMBED_SUBTITLES] = enabled }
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
     * Copia la imagen elegida por el usuario al almacenamiento interno y la activa como fondo.
     */
    suspend fun saveCustomBackground(sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val destFile = File(appContext.filesDir, CUSTOM_BG_FILENAME)
            val tempFile = File(appContext.filesDir, "${CUSTOM_BG_FILENAME}.tmp")
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: throw IOException("No se pudo leer la imagen seleccionada.")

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
        private val KEY_DEFAULT_MODE = stringPreferencesKey("default_mode")
        private val KEY_DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        private val KEY_WIFI_ONLY = booleanPreferencesKey("wifi_only")
        private val KEY_EMBED_AUDIO_META = booleanPreferencesKey("embed_audio_metadata")
        private val KEY_EMBED_SUBTITLES = booleanPreferencesKey("embed_subtitles")
        private val KEY_YTDLP_CHANNEL = stringPreferencesKey("ytdlp_channel")
        private val KEY_BG_PRESET = stringPreferencesKey("background_preset")
        private val KEY_CUSTOM_BG_PATH = stringPreferencesKey("custom_background_path")
        private val KEY_CUSTOM_BG_VERSION = longPreferencesKey("custom_background_version")
        private val KEY_BG_DIM_ALPHA = floatPreferencesKey("background_dim_alpha")
    }
}
