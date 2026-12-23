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
import androidx.compose.material.icons.rounded.Edit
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
internal fun MediaPreviewCard(
    mediaInfo: MediaInfo,
    selectedMode: DownloadMode,
    selectedQuality: VideoQuality,
    audioBitrate: AudioBitrate = AudioBitrate.KBPS_320,
    customFileNameInput: String = "",
    onCustomFileNameChanged: ((String) -> Unit)? = null,
    selectedAssetIds: Set<String>,
    trimEnabled: Boolean,
    trimStartInput: String,
    trimEndInput: String,
    isDownloading: Boolean,
    onModeSelected: (DownloadMode) -> Unit,
    onQualitySelected: (VideoQuality) -> Unit,
    onToggleTrim: (Boolean) -> Unit,
    onTrimStartChanged: (String) -> Unit,
    onTrimEndChanged: (String) -> Unit,
    onLoadFullPlaylist: (() -> Unit)?,
    onToggleAssetSelection: (String) -> Unit,
    onSelectAllAssets: () -> Unit,
    onClearAssetSelection: () -> Unit,
    onDownloadClick: () -> Unit,
    onDownloadSingleAsset: (MediaAsset) -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val selectedAssets = mediaInfo.assets.filter { it.id in selectedAssetIds }
    val showVideoSelectors = if (mediaInfo.isCarousel) {
        selectedAssets.any { it.type == MediaAssetType.VIDEO }
    } else {
        mediaInfo.hasVideo
    }

    GlassCard(
        glowColor = if (mediaInfo.hasOnlyImages) NeonSuccess else secondaryColor,
        secondaryGlowColor = primaryColor
    ) {
        if (mediaInfo.isCarousel) {
            CarouselSection(
                mediaInfo = mediaInfo,
                selectedAssetIds = selectedAssetIds,
                primaryColor = primaryColor,
                onToggleAssetSelection = onToggleAssetSelection,
                onSelectAllAssets = onSelectAllAssets,
                onClearAssetSelection = onClearAssetSelection,
                onDownloadSingleAsset = onDownloadSingleAsset
            )
        } else {
            SingleMediaThumbnail(mediaInfo = mediaInfo, primaryColor = primaryColor)
        }

        Spacer(modifier = Modifier.height(14.dp))

        var isEditingFileName by remember(mediaInfo.sourceUrl) { mutableStateOf(false) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = customFileNameInput.ifBlank { mediaInfo.title },
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!mediaInfo.isCarousel && onCustomFileNameChanged != null) {
                IconButton(
                    onClick = { isEditingFileName = !isEditingFileName },
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isEditingFileName) primaryColor.copy(alpha = 0.2f)
                            else SurfaceElevated.copy(alpha = 0.7f)
                        )
                        .border(
                            1.dp,
                            if (isEditingFileName) primaryColor else TextSecondary.copy(alpha = 0.25f),
                            RoundedCornerShape(10.dp)
                        )
                ) {
                    Icon(
                        imageVector = if (isEditingFileName) Icons.Rounded.Check else Icons.Rounded.Edit,
                        contentDescription = "Renombrar archivo",
                        tint = if (isEditingFileName) primaryColor else TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isEditingFileName && !mediaInfo.isCarousel && onCustomFileNameChanged != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            OutlinedTextField(
                value = customFileNameInput,
                onValueChange = { onCustomFileNameChanged?.invoke(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                singleLine = true,
                label = {
                    Text(
                        text = "Nombre del archivo",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                trailingIcon = {
                    if (customFileNameInput != mediaInfo.title) {
                        IconButton(onClick = { onCustomFileNameChanged?.invoke(mediaInfo.title) }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Restaurar nombre original",
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = primaryColor,
                    unfocusedBorderColor = primaryColor.copy(alpha = 0.35f),
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = primaryColor,
                    unfocusedLabelColor = TextSecondary
                )
            )
        }

        val metaText = listOfNotNull(
            mediaInfo.siteName,
            mediaInfo.uploader
        ).joinToString(" • ")
        if (metaText.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = metaText,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Botón para expandir una playlist de YouTube cuando el enlace trae ?list=
        if (mediaInfo.hasPlaylistParam && !mediaInfo.isCarousel && onLoadFullPlaylist != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(secondaryColor.copy(alpha = 0.16f))
                    .border(1.dp, secondaryColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onLoadFullPlaylist)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Cargar playlist completa",
                    style = MaterialTheme.typography.labelMedium,
                    color = primaryColor
                )
            }
        }

        if (showVideoSelectors) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "FORMATO DE SALIDA",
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
                    val modeAccent = when (mode) {
                        DownloadMode.VIDEO -> primaryColor
                        DownloadMode.AUDIO -> NeonMagenta
                        DownloadMode.AUDIO_M4A -> secondaryColor
                        DownloadMode.AUDIO_FLAC -> NeonSuccess
                        DownloadMode.AUDIO_WAV -> Color(0xFFFFB74D)
                        DownloadMode.IMAGE -> NeonSuccess
                    }
                    ModeSelectorChip(
                        mode = mode,
                        selected = selectedMode == mode,
                        accentColor = modeAccent,
                        icon = if (mode == DownloadMode.VIDEO) Icons.Rounded.Movie else Icons.Rounded.AudioFile,
                        onClick = { onModeSelected(mode) },
                        modifier = Modifier.width(88.dp)
                    )
                }
            }

            if (selectedMode == DownloadMode.VIDEO) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HighQuality,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "CALIDAD DE VIDEO",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    mediaInfo.availableVideoQualities().forEach { quality ->
                        QualitySelectorChip(
                            quality = quality,
                            estimatedSize = mediaInfo.formattedEstimatedSize(quality),
                            selected = selectedQuality == quality,
                            primaryColor = primaryColor,
                            onClick = { onQualitySelected(quality) }
                        )
                    }
                }
            } else if (selectedMode.isAudio) {
                val estimatedAudioSize = mediaInfo.formattedEstimatedAudioSize(selectedMode, audioBitrate)
                val audioSpecLabel = when (selectedMode) {
                    DownloadMode.AUDIO_FLAC -> "FLAC • Sin pérdida"
                    DownloadMode.AUDIO_WAV -> "WAV • PCM sin compresión"
                    else -> "${selectedMode.shortLabel} • ${audioBitrate.label}"
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DeepSpaceBackground.copy(alpha = 0.55f))
                        .border(1.dp, NeonMagenta.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = audioSpecLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (estimatedAudioSize != null) {
                        Text(
                            text = estimatedAudioSize,
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonMagenta,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Recorte (Trim) opcional para videos individuales
            if (!mediaInfo.isCarousel && mediaInfo.hasVideo) {
                Spacer(modifier = Modifier.height(14.dp))
                TrimSection(
                    trimEnabled = trimEnabled,
                    trimStartInput = trimStartInput,
                    trimEndInput = trimEndInput,
                    primaryColor = primaryColor,
                    onToggleTrim = onToggleTrim,
                    onTrimStartChanged = onTrimStartChanged,
                    onTrimEndChanged = onTrimEndChanged
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        val baseActionLabel = when {
            mediaInfo.isCarousel && selectedAssets.size == mediaInfo.assets.size ->
                "todo (${selectedAssets.size})"
            mediaInfo.isCarousel ->
                "selección (${selectedAssets.size})"
            mediaInfo.hasOnlyImages ->
                "imagen"
            selectedMode == DownloadMode.VIDEO && trimEnabled ->
                "clip (${selectedQuality.label})"
            selectedMode == DownloadMode.VIDEO ->
                "video (${selectedQuality.label})"
            selectedMode == DownloadMode.AUDIO ->
                "audio MP3"
            selectedMode == DownloadMode.AUDIO_M4A ->
                "audio M4A"
            selectedMode == DownloadMode.AUDIO_FLAC ->
                "audio FLAC"
            selectedMode == DownloadMode.AUDIO_WAV ->
                "audio WAV"
            else -> ""
        }

        val buttonLabel = if (isDownloading) {
            "Agregar a cola ($baseActionLabel)"
        } else {
            "Descargar $baseActionLabel".trim()
        }

        val buttonPrimary = when {
            mediaInfo.hasOnlyImages -> NeonSuccess
            selectedMode == DownloadMode.VIDEO -> primaryColor
            else -> NeonMagenta
        }

        NeonButton(
            text = buttonLabel,
            onClick = onDownloadClick,
            enabled = !mediaInfo.isCarousel || selectedAssets.isNotEmpty(),
            leadingIcon = if (isDownloading) Icons.AutoMirrored.Rounded.QueueMusic else Icons.Rounded.Download,
            primaryColor = buttonPrimary,
            secondaryColor = secondaryColor
        )
    }
}

@Composable
private fun TrimSection(
    trimEnabled: Boolean,
    trimStartInput: String,
    trimEndInput: String,
    primaryColor: Color,
    onToggleTrim: (Boolean) -> Unit,
    onTrimStartChanged: (String) -> Unit,
    onTrimEndChanged: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DeepSpaceBackground.copy(alpha = 0.55f))
            .border(1.dp, primaryColor.copy(alpha = if (trimEnabled) 0.5f else 0.2f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleTrim(!trimEnabled) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCut,
                    contentDescription = null,
                    tint = if (trimEnabled) primaryColor else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Recortar fragmento (Trim)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (trimEnabled) TextPrimary else TextSecondary
                )
            }
            Switch(
                checked = trimEnabled,
                onCheckedChange = onToggleTrim,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = DeepSpaceBackground,
                    checkedTrackColor = primaryColor,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SurfaceDark
                )
            )
        }

        AnimatedVisibility(visible = trimEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = trimStartInput,
                    onValueChange = onTrimStartChanged,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Inicio (mm:ss)", style = MaterialTheme.typography.labelSmall) },
                    placeholder = { Text("00:00", style = MaterialTheme.typography.bodySmall) },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primaryColor,
                        unfocusedBorderColor = TextSecondary.copy(alpha = 0.35f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedLabelColor = primaryColor,
                        unfocusedLabelColor = TextSecondary
                    )
                )
                OutlinedTextField(
                    value = trimEndInput,
                    onValueChange = onTrimEndChanged,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Fin (mm:ss)", style = MaterialTheme.typography.labelSmall) },
                    placeholder = { Text("00:30", style = MaterialTheme.typography.bodySmall) },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primaryColor,
                        unfocusedBorderColor = TextSecondary.copy(alpha = 0.35f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedLabelColor = primaryColor,
                        unfocusedLabelColor = TextSecondary
                    )
                )
            }
        }
    }
}

@Composable
private fun SingleMediaThumbnail(
    mediaInfo: MediaInfo,
    primaryColor: Color
) {
    val isImageOnly = mediaInfo.hasOnlyImages
    val accent = if (isImageOnly) NeonSuccess else primaryColor

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(14.dp))
            .background(DeepSpaceBackground)
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isImageOnly) Icons.Rounded.Image else Icons.Rounded.Movie,
            contentDescription = null,
            tint = TextSecondary.copy(alpha = 0.45f),
            modifier = Modifier.size(44.dp)
        )
        if (!mediaInfo.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = mediaInfo.thumbnailUrl,
                contentDescription = mediaInfo.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isImageOnly) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(DeepSpaceBackground.copy(alpha = 0.85f))
                    .border(1.dp, NeonSuccess.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "IMAGEN",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonSuccess
                )
            }
        } else {
            val durationLabel = mediaInfo.formattedDuration()
            if (durationLabel.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DeepSpaceBackground.copy(alpha = 0.82f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun CarouselSection(
    mediaInfo: MediaInfo,
    selectedAssetIds: Set<String>,
    primaryColor: Color,
    onToggleAssetSelection: (String) -> Unit,
    onSelectAllAssets: () -> Unit,
    onClearAssetSelection: () -> Unit,
    onDownloadSingleAsset: (MediaAsset) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (mediaInfo.hasVideo && !mediaInfo.hasOnlyImages) {
                "LISTA / CARRUSEL (${mediaInfo.assets.size})"
            } else {
                "CARRUSEL (${mediaInfo.assets.size} elementos)"
            },
            style = MaterialTheme.typography.labelLarge,
            color = primaryColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Spacer(modifier = Modifier.width(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallActionPill(
                text = "Todas",
                accentColor = primaryColor,
                onClick = onSelectAllAssets
            )
            SmallActionPill(
                text = "Ninguna",
                accentColor = TextSecondary,
                onClick = onClearAssetSelection
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            items = mediaInfo.assets,
            key = { it.id }
        ) { asset ->
            val selected = asset.id in selectedAssetIds
            CarouselAssetCard(
                asset = asset,
                totalCount = mediaInfo.assets.size,
                selected = selected,
                primaryColor = primaryColor,
                onToggleSelect = { onToggleAssetSelection(asset.id) },
                onDownloadSingle = { onDownloadSingleAsset(asset) }
            )
        }
    }
}

@Composable
private fun CarouselAssetCard(
    asset: MediaAsset,
    totalCount: Int,
    selected: Boolean,
    primaryColor: Color,
    onToggleSelect: () -> Unit,
    onDownloadSingle: () -> Unit
) {
    val isImage = asset.type == MediaAssetType.IMAGE
    val badgeColor = if (isImage) NeonSuccess else primaryColor
    val borderColor by animateColorAsState(
        targetValue = if (selected) badgeColor else TextSecondary.copy(alpha = 0.25f),
        animationSpec = tween(durationMillis = 180),
        label = "carousel_card_border"
    )
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .width(148.dp)
            .clip(shape)
            .background(DeepSpaceBackground.copy(alpha = 0.85f))
            .border(BorderStroke(if (selected) 1.6.dp else 1.dp, borderColor), shape)
            .clickable(onClick = onToggleSelect)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceDark),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isImage) Icons.Rounded.Image else Icons.Rounded.Movie,
                contentDescription = null,
                tint = badgeColor.copy(alpha = 0.45f),
                modifier = Modifier.size(30.dp)
            )
            if (!asset.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = asset.thumbnailUrl,
                    contentDescription = asset.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(DeepSpaceBackground.copy(alpha = 0.82f))
                    .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${asset.index + 1}/$totalCount • ${if (isImage) "FOTO" else "VIDEO"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) badgeColor else DeepSpaceBackground.copy(alpha = 0.78f)
                    )
                    .border(
                        1.2.dp,
                        if (selected) badgeColor else TextSecondary.copy(alpha = 0.7f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Seleccionado",
                        tint = DeepSpaceBackground,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceElevated.copy(alpha = 0.9f))
                .border(1.dp, badgeColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                .clickable(onClick = onDownloadSingle)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (isImage) "Guardar foto" else "Guardar video",
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SmallActionPill(
    text: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(SurfaceElevated.copy(alpha = 0.8f))
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun ModeSelectorChip(
    mode: DownloadMode,
    selected: Boolean,
    accentColor: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor else TextSecondary.copy(alpha = 0.25f),
        animationSpec = tween(durationMillis = 200),
        label = "mode_border_color"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.14f) else DeepSpaceBackground.copy(alpha = 0.6f),
        animationSpec = tween(durationMillis = 200),
        label = "mode_bg_color"
    )
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(BorderStroke(1.2.dp, borderColor), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) accentColor else TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = mode.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) TextPrimary else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun QualitySelectorChip(
    quality: VideoQuality,
    estimatedSize: String?,
    selected: Boolean,
    primaryColor: Color,
    onClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) primaryColor else TextSecondary.copy(alpha = 0.25f),
        animationSpec = tween(durationMillis = 180),
        label = "quality_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) primaryColor.copy(alpha = 0.16f) else DeepSpaceBackground.copy(alpha = 0.55f),
        animationSpec = tween(durationMillis = 180),
        label = "quality_bg"
    )
    val shape = RoundedCornerShape(10.dp)

    Column(
        modifier = Modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = quality.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) primaryColor else TextSecondary,
            maxLines = 1,
            softWrap = false
        )
        if (!estimatedSize.isNullOrBlank()) {
            Text(
                text = estimatedSize,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) primaryColor.copy(alpha = 0.85f) else TextSecondary.copy(alpha = 0.72f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

