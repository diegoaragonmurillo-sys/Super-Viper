package com.diego.superviper.ui.download
import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil.compose.AsyncImage
import com.diego.superviper.EngineInitState
import com.diego.superviper.R
import com.diego.superviper.data.downloader.QueuedDownloadSummary
import com.diego.superviper.data.settings.CookiePlatform
import com.diego.superviper.data.tools.LocalConversionTool
import com.diego.superviper.domain.model.AudioBitrate
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.domain.model.MediaAsset
import com.diego.superviper.domain.model.MediaAssetType
import com.diego.superviper.domain.model.MediaInfo
import com.diego.superviper.domain.model.VideoQuality
import com.diego.superviper.domain.model.YoutubeSearchResult
import com.diego.superviper.ui.components.AnimatedCounterText
import com.diego.superviper.ui.components.CyberAnalyzingCard
import com.diego.superviper.ui.components.GlassCard
import com.diego.superviper.ui.components.NeonButton
import com.diego.superviper.ui.components.NeonProgressBar
import com.diego.superviper.ui.components.NeonPulseDot
import com.diego.superviper.ui.components.VideoPreviewDialog
import com.diego.superviper.ui.components.openDownloadedFile
import com.diego.superviper.ui.components.shareDownloadedFile
import com.diego.superviper.ui.settings.CookieWebViewDialog
import com.diego.superviper.ui.theme.DeepSpaceBackground
import com.diego.superviper.ui.theme.ElectricViolet
import com.diego.superviper.ui.theme.NeonCyan
import com.diego.superviper.ui.theme.NeonError
import com.diego.superviper.ui.theme.NeonMagenta
import com.diego.superviper.ui.theme.NeonSuccess
import com.diego.superviper.ui.theme.SurfaceDark
import com.diego.superviper.ui.theme.SurfaceElevated
import com.diego.superviper.ui.theme.TextPrimary
import com.diego.superviper.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
internal fun ActiveDownloadQueueCard(
    currentTitle: String,
    progress: Float,
    statusText: String,
    etaSeconds: Long,
    queuedItems: List<QueuedDownloadSummary>,
    onRemoveQueuedItem: (String) -> Unit,
    onCancelAllClick: () -> Unit,
    onMinimizeToBackground: (() -> Unit)? = null
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    GlassCard(
        glowColor = primaryColor,
        secondaryGlowColor = secondaryColor,
        contentPadding = PaddingValues(16.dp)
    ) {
        if (currentTitle.isNotBlank()) {
            Text(
                text = currentTitle,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        val statusWithEta = if (etaSeconds > 0L) {
            "$statusText (${etaSeconds}s restantes)"
        } else {
            statusText.ifBlank { "Descargando..." }
        }
        NeonProgressBar(
            progress = progress,
            statusLabel = statusWithEta
        )

        if (queuedItems.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "EN COLA (${queuedItems.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = primaryColor
                )
            }
            Spacer(modifier = Modifier.height(6.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                queuedItems.take(4).forEach { queued ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(DeepSpaceBackground.copy(alpha = 0.65f))
                            .border(1.dp, primaryColor.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = queued.mode.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryColor
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = queued.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onRemoveQueuedItem(queued.id) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Quitar de la cola",
                                tint = TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                if (queuedItems.size > 4) {
                    Text(
                        text = "+${queuedItems.size - 4} elemento(s) más en espera",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        if (onMinimizeToBackground != null) {
            Spacer(modifier = Modifier.height(14.dp))
            NeonButton(
                text = "Segundo plano",
                onClick = onMinimizeToBackground,
                isOutlined = true,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        NeonButton(
            text = if (queuedItems.isNotEmpty()) "Cancelar todo" else "Cancelar",
            onClick = onCancelAllClick,
            isOutlined = true,
            leadingIcon = Icons.Rounded.Close,
            primaryColor = NeonError,
            secondaryColor = NeonError
        )
    }
}

@Composable
internal fun SuccessDownloadCard(
    message: String,
    downloadedItem: DownloadItem?,
    onOpen: (DownloadItem) -> Unit,
    onShare: (DownloadItem) -> Unit,
    onDismiss: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    GlassCard(
        glowColor = NeonSuccess,
        secondaryGlowColor = primaryColor
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = NeonSuccess,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Descarga completada",
                    style = MaterialTheme.typography.titleSmall,
                    color = NeonSuccess
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cerrar aviso",
                    tint = TextSecondary
                )
            }
        }

        downloadedItem?.let { item ->
            Spacer(modifier = Modifier.height(12.dp))
            val actionLabel = when {
                item.mode.isAudio -> "Escuchar"
                item.mode == DownloadMode.VIDEO -> "Reproducir"
                else -> "Abrir"
            }
            val actionIcon = when {
                item.mode.isAudio || item.mode == DownloadMode.VIDEO -> Icons.Rounded.PlayArrow
                else -> Icons.AutoMirrored.Rounded.OpenInNew
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NeonButton(
                    text = actionLabel,
                    onClick = { onOpen(item) },
                    isOutlined = true,
                    leadingIcon = actionIcon,
                    primaryColor = NeonSuccess,
                    secondaryColor = primaryColor,
                    modifier = Modifier.weight(1f)
                )
                NeonButton(
                    text = "Compartir",
                    onClick = { onShare(item) },
                    isOutlined = true,
                    leadingIcon = Icons.Rounded.Share,
                    primaryColor = primaryColor,
                    secondaryColor = NeonSuccess,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}


@Composable
internal fun EngineBannerCard(
    engineState: EngineInitState,
    onRetry: () -> Unit
) {
    val isError = engineState is EngineInitState.Error
    val primaryColor = MaterialTheme.colorScheme.primary
    val accent = if (isError) NeonError else primaryColor

    GlassCard(
        glowColor = accent,
        secondaryGlowColor = MaterialTheme.colorScheme.secondary
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isError) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = NeonError,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = primaryColor,
                    strokeWidth = 2.2.dp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isError) {
                        "Error al iniciar motor"
                    } else {
                        "Inicializando motor yt-dlp + FFmpeg..."
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when (engineState) {
                        is EngineInitState.Error -> engineState.message
                        is EngineInitState.Initializing -> engineState.statusMessage
                        is EngineInitState.Ready -> ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) NeonError else TextSecondary
                )
            }
        }

        if (isError) {
            Spacer(modifier = Modifier.height(12.dp))
            NeonButton(
                text = "Reintentar",
                onClick = onRetry,
                isOutlined = true,
                leadingIcon = Icons.Rounded.Refresh,
                primaryColor = NeonError
            )
        }
    }
}


@Composable
internal fun YoutubeSearchResultsCard(
    query: String,
    results: List<YoutubeSearchResult>,
    primaryColor: Color,
    secondaryColor: Color,
    onSelectResult: (YoutubeSearchResult) -> Unit,
    onClear: () -> Unit
) {
    GlassCard(
        glowColor = primaryColor,
        secondaryGlowColor = secondaryColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RESULTADOS EN YOUTUBE",
                    style = MaterialTheme.typography.labelLarge,
                    color = primaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "«${query.trim()}» • ${results.size} videos",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cerrar resultados",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            results.forEach { result ->
                val itemShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(itemShape)
                        .background(DeepSpaceBackground.copy(alpha = 0.72f))
                        .border(1.dp, primaryColor.copy(alpha = 0.25f), itemShape)
                        .clickable { onSelectResult(result) }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(88.dp)
                            .height(54.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = primaryColor.copy(alpha = 0.6f),
                            modifier = Modifier.size(22.dp)
                        )
                        if (!result.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = result.thumbnailUrl,
                                contentDescription = result.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        val dur = result.formattedDuration()
                        if (dur.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(DeepSpaceBackground.copy(alpha = 0.85f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = dur,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = result.title,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!result.channel.isNullOrBlank()) {
                            Text(
                                text = result.channel,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Analizar video",
                        tint = primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun BatchQueueCard(
    urls: List<String>,
    selectedMode: DownloadMode,
    selectedQuality: VideoQuality,
    primaryColor: Color,
    secondaryColor: Color,
    onModeSelected: (DownloadMode) -> Unit,
    onQualitySelected: (VideoQuality) -> Unit,
    onEnqueueClick: () -> Unit
) {
    GlassCard(
        glowColor = NeonSuccess,
        secondaryGlowColor = primaryColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = null,
                tint = NeonSuccess,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "MODO LOTE (${urls.size} ENLACES)",
                style = MaterialTheme.typography.labelLarge,
                color = NeonSuccess,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Se encolarán en orden automático usando el formato elegido:",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            urls.take(3).forEachIndexed { idx, link ->
                Text(
                    text = "${idx + 1}. $link",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (urls.size > 3) {
                Text(
                    text = "+${urls.size - 3} enlace(s) adicional(es)",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonSuccess
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DownloadMode.selectableMediaModes.forEach { mode ->
                ModeSelectorChip(
                    mode = mode,
                    selected = selectedMode == mode,
                    accentColor = if (mode.isAudio) NeonMagenta else primaryColor,
                    icon = if (mode == DownloadMode.VIDEO) Icons.Rounded.Movie else Icons.Rounded.AudioFile,
                    onClick = { onModeSelected(mode) },
                    modifier = Modifier.width(86.dp)
                )
            }
        }

        if (selectedMode == DownloadMode.VIDEO) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoQuality.entries.forEach { quality ->
                    QualitySelectorChip(
                        quality = quality,
                        estimatedSize = null,
                        selected = selectedQuality == quality,
                        primaryColor = primaryColor,
                        onClick = { onQualitySelected(quality) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        NeonButton(
            text = "Iniciar lote (${urls.size})",
            onClick = onEnqueueClick,
            leadingIcon = Icons.Rounded.Download,
            primaryColor = NeonSuccess,
            secondaryColor = secondaryColor
        )
    }
}

@Composable
internal fun LocalFfmpegToolsCard(
    engineReady: Boolean,
    isConverting: Boolean,
    activeTool: LocalConversionTool?,
    progress: Float,
    statusText: String,
    primaryColor: Color,
    secondaryColor: Color,
    onSelectTool: (LocalConversionTool) -> Unit,
    onCancelConversion: () -> Unit
) {
    GlassCard(
        glowColor = NeonMagenta,
        secondaryGlowColor = primaryColor,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                tint = NeonMagenta,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ESTUDIO FFMPEG LOCAL",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Convierte o comprime videos de tu galería sin internet",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LocalConversionTool.entries.forEach { tool ->
                val accent = when (tool) {
                    LocalConversionTool.EXTRACT_MP3 -> NeonMagenta
                    LocalConversionTool.VIDEO_TO_GIF -> primaryColor
                    LocalConversionTool.COMPRESS_WHATSAPP -> NeonSuccess
                }
                val icon = when (tool) {
                    LocalConversionTool.EXTRACT_MP3 -> Icons.Rounded.AudioFile
                    LocalConversionTool.VIDEO_TO_GIF -> Icons.Rounded.GifBox
                    LocalConversionTool.COMPRESS_WHATSAPP -> Icons.Rounded.Compress
                }
                val shape = RoundedCornerShape(14.dp)
                val enabled = engineReady && !isConverting

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(DeepSpaceBackground.copy(alpha = 0.72f))
                        .border(
                            1.dp,
                            accent.copy(alpha = if (activeTool == tool) 0.85f else 0.35f),
                            shape
                        )
                        .clickable(enabled = enabled) { onSelectTool(tool) }
                        .padding(horizontal = 8.dp, vertical = 11.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f))
                            .border(1.dp, accent.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tool.title,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = tool.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when (tool) {
                            LocalConversionTool.EXTRACT_MP3 -> "MP3 alta"
                            LocalConversionTool.VIDEO_TO_GIF -> "12 fps GIF"
                            LocalConversionTool.COMPRESS_WHATSAPP -> "WhatsApp"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isConverting,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                NeonProgressBar(
                    progress = progress,
                    statusLabel = statusText.ifBlank { "Procesando con FFmpeg..." }
                )
                Spacer(modifier = Modifier.height(10.dp))
                NeonButton(
                    text = "Cancelar conversión",
                    onClick = onCancelConversion,
                    isOutlined = true,
                    leadingIcon = Icons.Rounded.Close,
                    primaryColor = NeonError,
                    secondaryColor = secondaryColor
                )
            }
        }
    }
}

@Composable
internal fun StatusFeedbackCard(
    title: String,
    message: String,
    accentColor: Color,
    icon: ImageVector,
    onDismiss: () -> Unit
) {
    GlassCard(
        glowColor = accentColor,
        secondaryGlowColor = accentColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = accentColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cerrar",
                    tint = TextSecondary
                )
            }
        }
    }
}
