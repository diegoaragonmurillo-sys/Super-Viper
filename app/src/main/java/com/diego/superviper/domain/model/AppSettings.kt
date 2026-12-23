package com.diego.superviper.domain.model

/**
 * Canal de actualización de yt-dlp seleccionable desde Ajustes.
 */
enum class YtDlpChannel(val label: String) {
    STABLE("Estable"),
    NIGHTLY("Nocturno (Nightly)")
}

/**
 * Bitrate objetivo para conversiones de audio comprimido (MP3 / M4A).
 */
enum class AudioBitrate(val kbps: Int, val label: String) {
    KBPS_128(128, "128 kbps"),
    KBPS_192(192, "192 kbps"),
    KBPS_320(320, "320 kbps")
}

/**
 * Paletas oscuras futuristas disponibles para personalizar toda la aplicación.
 */
enum class AppBackgroundPreset(
    val label: String,
    val backgroundColor: Long,
    val surfaceColor: Long,
    val primaryColor: Long,
    val secondaryColor: Long,
    val accentColor: Long
) {
    CYBER_SPACE(
        label = "Espacio Neón",
        backgroundColor = 0xFF0A0E1A,
        surfaceColor = 0xFF121829,
        primaryColor = 0xFF00E5FF,
        secondaryColor = 0xFF7C4DFF,
        accentColor = 0xFFFF2BD6
    ),
    AMOLED_OBSIDIAN(
        label = "Obsidiana AMOLED",
        backgroundColor = 0xFF000000,
        surfaceColor = 0xFF0D1117,
        primaryColor = 0xFF00FFA3,
        secondaryColor = 0xFF00E5FF,
        accentColor = 0xFF7C4DFF
    ),
    CRIMSON_VIPER(
        label = "Víbora Carmesí",
        backgroundColor = 0xFF12070E,
        surfaceColor = 0xFF1D0E18,
        primaryColor = 0xFFFF2E63,
        secondaryColor = 0xFFFF2BD6,
        accentColor = 0xFF00E5FF
    ),
    EMERALD_MATRIX(
        label = "Matrix Esmeralda",
        backgroundColor = 0xFF06140F,
        surfaceColor = 0xFF0D2119,
        primaryColor = 0xFF00FFA3,
        secondaryColor = 0xFF39FF14,
        accentColor = 0xFF00E5FF
    ),
    ROYAL_AMETHYST(
        label = "Amatista Real",
        backgroundColor = 0xFF0E081C,
        surfaceColor = 0xFF19102E,
        primaryColor = 0xFFB388FF,
        secondaryColor = 0xFFFF2BD6,
        accentColor = 0xFF00E5FF
    ),
    MIDNIGHT_GOLD(
        label = "Oro Nocturno",
        backgroundColor = 0xFF12100B,
        surfaceColor = 0xFF1E1A12,
        primaryColor = 0xFFFFB703,
        secondaryColor = 0xFFFB8500,
        accentColor = 0xFF00E5FF
    )
}

/**
 * Preferencias locales del usuario almacenadas en DataStore Preferences.
 */
data class AppSettings(
    val defaultMode: DownloadMode = DownloadMode.VIDEO,
    val defaultQuality: VideoQuality = VideoQuality.MAX,
    val audioBitrate: AudioBitrate = AudioBitrate.KBPS_320,
    val wifiOnly: Boolean = false,
    val embedAudioMetadata: Boolean = true,
    val embedSubtitles: Boolean = false,
    val organizeByPlatform: Boolean = false,
    val shareSheetAutoDownload: Boolean = false,
    val sponsorBlockEnabled: Boolean = false,
    val turboDownloadEnabled: Boolean = false,
    val recentSearches: List<String> = emptyList(),
    val whatsappStatusesTreeUri: String? = null,
    val ytDlpChannel: YtDlpChannel = YtDlpChannel.STABLE,
    val backgroundPreset: AppBackgroundPreset = AppBackgroundPreset.CYBER_SPACE,
    val customBackgroundPath: String? = null,
    val customBackgroundVersion: Long = 0L,
    val backgroundDimAlpha: Float = 0.62f
)
