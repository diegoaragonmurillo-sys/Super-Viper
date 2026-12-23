package com.diego.superviper.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diego.superviper.EngineInitState
import com.diego.superviper.data.settings.CookiePlatform
import com.diego.superviper.data.updater.AppUpdateRepository
import com.diego.superviper.domain.model.AppBackgroundPreset
import com.diego.superviper.domain.model.AudioBitrate
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.domain.model.VideoQuality
import com.diego.superviper.domain.model.YtDlpChannel
import com.diego.superviper.ui.components.GlassCard
import com.diego.superviper.ui.components.NeonButton
import com.diego.superviper.ui.components.openExternalUrl
import com.diego.superviper.ui.theme.DeepSpaceBackground
import com.diego.superviper.ui.theme.NeonError
import com.diego.superviper.ui.theme.NeonMagenta
import com.diego.superviper.ui.theme.NeonSuccess
import com.diego.superviper.ui.theme.TextPrimary
import com.diego.superviper.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pantalla de Ajustes con personalización visual (colores e imagen de fondo),
 * preferencias por defecto de descarga, sesiones locales (cookies), canal yt-dlp y caché.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    engineState: EngineInitState,
    onSelectPreset: (AppBackgroundPreset) -> Unit,
    onPickCustomBackground: (android.net.Uri) -> Unit,
    onClearCustomBackground: () -> Unit,
    onChangeBackgroundDim: (Float) -> Unit,
    onSelectDefaultMode: (DownloadMode) -> Unit,
    onSelectDefaultQuality: (VideoQuality) -> Unit,
    onSelectAudioBitrate: (AudioBitrate) -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onToggleEmbedAudioMetadata: (Boolean) -> Unit,
    onToggleEmbedSubtitles: (Boolean) -> Unit,
    onToggleOrganizeByPlatform: (Boolean) -> Unit,
    onToggleShareSheetAutoDownload: (Boolean) -> Unit,
    onToggleSponsorBlock: (Boolean) -> Unit,
    onToggleTurboDownload: (Boolean) -> Unit,
    onSavePlatformCookies: (CookiePlatform) -> Unit,
    onClearAllCookies: () -> Unit,
    onSelectYtDlpChannel: (YtDlpChannel) -> Unit,
    onUpdateYtDlp: () -> Unit,
    onClearCache: () -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val settings = uiState.settings

    var activeCookiePlatform by remember { mutableStateOf<CookiePlatform?>(null) }

    LaunchedEffect(Unit) {
        onRefreshDiagnostics()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickCustomBackground(uri)
        }
    }

    activeCookiePlatform?.let { platform ->
        CookieWebViewDialog(
            platform = platform,
            onSaveSession = {
                onSavePlatformCookies(platform)
                activeCookiePlatform = null
            },
            onDismiss = { activeCookiePlatform = null }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "AJUSTES",
                style = MaterialTheme.typography.headlineMedium,
                color = primaryColor
            )
            Text(
                text = "Personaliza el aspecto, descargas, sesiones y motor",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        AnimatedVisibility(
            visible = uiState.infoBanner != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            uiState.infoBanner?.let { banner ->
                GlassCard(
                    glowColor = NeonSuccess,
                    secondaryGlowColor = primaryColor,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissBanner,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar aviso",
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // 1. Apariencia, Paletas de Color e Imagen de Fondo
        GlassCard(
            glowColor = primaryColor,
            secondaryGlowColor = secondaryColor
        ) {
            SectionTitle(icon = Icons.Rounded.Palette, title = "APARIENCIA Y FONDO", accent = primaryColor)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Elige el tema de color o coloca tu propia imagen de fondo",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = AppBackgroundPreset.entries,
                    key = { it.name }
                ) { preset ->
                    ThemePresetCard(
                        preset = preset,
                        selected = settings.backgroundPreset == preset,
                        onClick = { onSelectPreset(preset) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NeonButton(
                    text = if (settings.customBackgroundPath != null) {
                        "Cambiar imagen"
                    } else {
                        "Imagen de fondo"
                    },
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    isOutlined = true,
                    leadingIcon = Icons.Rounded.Wallpaper,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    modifier = Modifier.weight(1f)
                )

                if (settings.customBackgroundPath != null) {
                    IconButton(
                        onClick = onClearCustomBackground,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(DeepSpaceBackground.copy(alpha = 0.7f))
                            .border(1.dp, NeonError.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Quitar imagen de fondo",
                            tint = NeonError
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = settings.customBackgroundPath != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 14.dp)) {
                    val dimPercent = (settings.backgroundDimAlpha * 100f).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Oscurecimiento del fondo",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "$dimPercent %",
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryColor
                        )
                    }
                    Slider(
                        value = settings.backgroundDimAlpha,
                        onValueChange = onChangeBackgroundDim,
                        valueRange = 0.30f..0.88f,
                        colors = SliderDefaults.colors(
                            thumbColor = primaryColor,
                            activeTrackColor = primaryColor,
                            inactiveTrackColor = TextSecondary.copy(alpha = 0.3f)
                        )
                    )
                }
            }
        }

        // 2. Preferencias por defecto de descarga
        GlassCard(
            glowColor = secondaryColor,
            secondaryGlowColor = primaryColor
        ) {
            SectionTitle(icon = Icons.Rounded.Tune, title = "DESCARGAS POR DEFECTO", accent = secondaryColor)
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Formato inicial",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DownloadMode.selectableMediaModes.forEach { mode ->
                    SettingOptionChip(
                        label = mode.label,
                        selected = settings.defaultMode == mode,
                        accentColor = if (mode.isAudio) NeonMagenta else primaryColor,
                        onClick = { onSelectDefaultMode(mode) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Calidad de audio (MP3 / M4A)",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AudioBitrate.entries.forEach { bitrate ->
                    SettingOptionChip(
                        label = bitrate.label,
                        selected = settings.audioBitrate == bitrate,
                        accentColor = NeonMagenta,
                        onClick = { onSelectAudioBitrate(bitrate) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Calidad de video inicial",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoQuality.entries.forEach { quality ->
                    SettingOptionChip(
                        label = quality.label,
                        selected = settings.defaultQuality == quality,
                        accentColor = primaryColor,
                        onClick = { onSelectDefaultQuality(quality) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            SettingSwitchRow(
                title = "Solo descargar con Wi-Fi",
                subtitle = "Evita consumir datos móviles al iniciar o encolar descargas",
                checked = settings.wifiOnly,
                accentColor = primaryColor,
                onCheckedChange = onToggleWifiOnly
            )

            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Portada y metadatos en MP3/M4A/FLAC",
                subtitle = "Incrusta carátula, título y artista usando FFmpeg",
                checked = settings.embedAudioMetadata,
                accentColor = NeonMagenta,
                onCheckedChange = onToggleEmbedAudioMetadata
            )

            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Incrustar subtítulos (ES / EN)",
                subtitle = "Añade subtítulos disponibles dentro de videos MP4",
                checked = settings.embedSubtitles,
                accentColor = NeonSuccess,
                onCheckedChange = onToggleEmbedSubtitles
            )

            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Organizar por plataforma",
                subtitle = "Guarda en subcarpetas YouTube, Instagram, TikTok, etc.",
                checked = settings.organizeByPlatform,
                accentColor = primaryColor,
                onCheckedChange = onToggleOrganizeByPlatform
            )

            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Descarga en 1 toque al compartir",
                subtitle = "Inicia la descarga automáticamente desde la hoja flotante",
                checked = settings.shareSheetAutoDownload,
                accentColor = NeonSuccess,
                onCheckedChange = onToggleShareSheetAutoDownload
            )

            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Saltar patrocinadores e intros",
                subtitle = "Recorta sponsors, intros y outros en YouTube (SponsorBlock)",
                checked = settings.sponsorBlockEnabled,
                accentColor = NeonMagenta,
                onCheckedChange = onToggleSponsorBlock
            )

            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Acelerador Turbo (aria2c)",
                subtitle = "Descargas multi-conexión hasta 8 hilos para videos grandes",
                checked = settings.turboDownloadEnabled,
                accentColor = primaryColor,
                onCheckedChange = onToggleTurboDownload
            )
        }

        // 3. Sesiones locales (Cookies)
        GlassCard(
            glowColor = NeonSuccess,
            secondaryGlowColor = primaryColor
        ) {
            SectionTitle(icon = Icons.Rounded.Cookie, title = "SESIONES LOCALES (COOKIES)", accent = NeonSuccess)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Útil para contenido privado que sigues o videos con restricción de edad. Todo se guarda solo en tu celular.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CookiePlatform.entries.forEach { platform ->
                    val isSaved = platform in uiState.savedCookiePlatforms
                    CookiePlatformChip(
                        label = platform.label,
                        isSaved = isSaved,
                        onClick = { activeCookiePlatform = platform }
                    )
                }
            }

            if (uiState.savedCookiePlatforms.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                NeonButton(
                    text = "Borrar todas las cookies",
                    onClick = onClearAllCookies,
                    isOutlined = true,
                    leadingIcon = Icons.Rounded.DeleteOutline,
                    primaryColor = NeonError,
                    secondaryColor = NeonError
                )
            }
        }

        // 4. Motor yt-dlp y Caché
        GlassCard(
            glowColor = primaryColor,
            secondaryGlowColor = secondaryColor
        ) {
            SectionTitle(icon = Icons.Rounded.SystemUpdateAlt, title = "MOTOR YT-DLP Y CACHÉ", accent = primaryColor)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Versión actual: ${uiState.ytDlpVersion ?: "Inicializando..."}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                YtDlpChannel.entries.forEach { channel ->
                    SettingOptionChip(
                        label = channel.label,
                        selected = settings.ytDlpChannel == channel,
                        accentColor = primaryColor,
                        onClick = { onSelectYtDlpChannel(channel) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            NeonButton(
                text = if (uiState.isUpdatingEngine) {
                    "Actualizando (${settings.ytDlpChannel.label})..."
                } else {
                    "Actualizar yt-dlp"
                },
                onClick = onUpdateYtDlp,
                isOutlined = true,
                isLoading = uiState.isUpdatingEngine,
                enabled = engineState is EngineInitState.Ready,
                leadingIcon = Icons.Rounded.SystemUpdateAlt,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor
            )

            AnimatedVisibility(visible = uiState.engineMessage != null) {
                uiState.engineMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.engineIsError) NeonError else NeonSuccess,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val cacheText = formatCacheSize(uiState.cacheSizeBytes)
            NeonButton(
                text = "Limpiar caché ($cacheText)",
                onClick = onClearCache,
                isOutlined = true,
                leadingIcon = Icons.Rounded.CleaningServices,
                primaryColor = secondaryColor,
                secondaryColor = primaryColor
            )
        }

        // 5. Actualizaciones de Super_Viper (GitHub Releases)
        GlassCard(
            glowColor = if (uiState.availableAppUpdate != null) NeonSuccess else secondaryColor,
            secondaryGlowColor = primaryColor
        ) {
            SectionTitle(
                icon = Icons.Rounded.SystemUpdate,
                title = "ACTUALIZACIONES DE LA APP",
                accent = if (uiState.availableAppUpdate != null) NeonSuccess else secondaryColor
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Versión instalada: v${uiState.appVersionName} (build ${uiState.appVersionCode})",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            uiState.availableAppUpdate?.let { update ->
                Spacer(modifier = Modifier.height(12.dp))
                NeonButton(
                    text = "Instalar v${update.latestVersion}",
                    onClick = onOpenUpdateDialog,
                    leadingIcon = Icons.Rounded.NewReleases,
                    primaryColor = NeonSuccess,
                    secondaryColor = primaryColor
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            NeonButton(
                text = if (uiState.isCheckingAppUpdate) {
                    "Buscando actualización..."
                } else {
                    "Buscar actualizaciones"
                },
                onClick = onCheckAppUpdate,
                isOutlined = true,
                isLoading = uiState.isCheckingAppUpdate,
                leadingIcon = Icons.Rounded.SystemUpdate,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor
            )

            AnimatedVisibility(visible = uiState.appUpdateMessage != null) {
                uiState.appUpdateMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.appUpdateIsError) NeonError else NeonSuccess,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            androidx.compose.material3.TextButton(
                onClick = { openExternalUrl(context, AppUpdateRepository.RELEASES_PAGE_URL) },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(
                    text = "Ver Releases en GitHub",
                    style = MaterialTheme.typography.labelMedium,
                    color = primaryColor
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun SectionTitle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary
        )
    }
}

@Composable
private fun ThemePresetCard(
    preset: AppBackgroundPreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor = Color(preset.backgroundColor)
    val surfaceColor = Color(preset.surfaceColor)
    val primary = Color(preset.primaryColor)
    val secondary = Color(preset.secondaryColor)
    val accent = Color(preset.accentColor)
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .width(126.dp)
            .clip(shape)
            .background(surfaceColor)
            .border(
                BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) primary else TextSecondary.copy(alpha = 0.25f)
                ),
                shape
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(bgColor)
                    .border(1.dp, TextSecondary.copy(alpha = 0.4f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(primary)
            )
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(secondary)
            )
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }

        Text(
            text = preset.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) primary else TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingOptionChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) accentColor.copy(alpha = 0.16f) else DeepSpaceBackground.copy(alpha = 0.6f)
            )
            .border(
                width = 1.dp,
                color = if (selected) accentColor else TextSecondary.copy(alpha = 0.28f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) accentColor else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DeepSpaceBackground.copy(alpha = 0.55f))
            .border(1.dp, TextSecondary.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DeepSpaceBackground,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = DeepSpaceBackground
            )
        )
    }
}

@Composable
private fun CookiePlatformChip(
    label: String,
    isSaved: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isSaved) NeonSuccess else TextSecondary.copy(alpha = 0.35f)
    val bgColor = if (isSaved) NeonSuccess.copy(alpha = 0.14f) else DeepSpaceBackground.copy(alpha = 0.6f)
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isSaved) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = NeonSuccess,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isSaved) NeonSuccess else TextPrimary
        )
    }
}

private fun formatCacheSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.getDefault(), "%.1f MB", mb.coerceAtLeast(0.1))
}
