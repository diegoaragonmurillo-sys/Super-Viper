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

private data class PlatformShortcut(
    val name: String,
    val subtitle: String,
    val url: String,
    val accentColor: Color,
    val icon: ImageVector
)

private val SUPPORTED_PLATFORMS = listOf(
    PlatformShortcut("YouTube", "MP4 • MP3", "https://www.youtube.com", Color(0xFFFF4D6D), Icons.Rounded.PlayArrow),
    PlatformShortcut("Instagram", "Reels • Fotos", "https://www.instagram.com", NeonMagenta, Icons.Rounded.CameraAlt),
    PlatformShortcut("TikTok", "Video • Fotos", "https://www.tiktok.com", NeonCyan, Icons.Rounded.MusicNote),
    PlatformShortcut("X / Twitter", "Video • Img", "https://x.com", TextPrimary, Icons.Rounded.Tag),
    PlatformShortcut("Facebook", "Reels • Video", "https://www.facebook.com", Color(0xFF4C8DFF), Icons.Rounded.Public),
    PlatformShortcut("Reddit", "Video • Galería", "https://www.reddit.com", Color(0xFFFF7A45), Icons.Rounded.Forum)
)

private val CLIPBOARD_URL_REGEX = Regex("https?://[^\\s]+", RegexOption.IGNORE_CASE)

/**
 * Pantalla principal futurista para analizar enlaces, recortar clips, encolar descargas,
 * explorar plataformas rápidas y gestionar descargas recientes.
 */
@Composable
fun DownloadScreen(
    uiState: DownloadUiState,
    engineState: EngineInitState,
    recentHistory: List<DownloadItem>,
    ytDlpVersion: String?,
    onRetryEngineInit: () -> Unit,
    onUrlChanged: (String) -> Unit,
    onPasteText: (String) -> Unit,
    onPasteAndAnalyze: (String) -> Unit,
    onClear: () -> Unit,
    onAnalyzeClick: () -> Unit,
    onEnqueueBatch: () -> Unit,
    onSelectSearchResult: (YoutubeSearchResult) -> Unit,
    onClearSearchResults: () -> Unit,
    onStartLocalConversion: (Uri, LocalConversionTool) -> Unit,
    onCancelLocalConversion: () -> Unit,
    onPlayAudio: (DownloadItem) -> Unit,
    onLoadFullPlaylist: () -> Unit,
    onModeSelected: (DownloadMode) -> Unit,
    onQualitySelected: (VideoQuality) -> Unit,
    onToggleTrim: (Boolean) -> Unit,
    onTrimStartChanged: (String) -> Unit,
    onTrimEndChanged: (String) -> Unit,
    onToggleAssetSelection: (String) -> Unit,
    onSelectAllAssets: () -> Unit,
    onClearAssetSelection: () -> Unit,
    onDownloadClick: () -> Unit,
    onDownloadSingleAsset: (MediaAsset) -> Unit,
    onRemoveQueuedItem: (String) -> Unit,
    onCancelDownloadClick: () -> Unit,
    onAuthSessionSaved: (CookiePlatform) -> Unit,
    onDismissMessages: () -> Unit,
    onOpenHistoryTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingConversionTool by remember { mutableStateOf<LocalConversionTool?>(null) }
    var previewVideoItem by remember { mutableStateOf<DownloadItem?>(null) }
    var loginPlatformDialog by remember { mutableStateOf<CookiePlatform?>(null) }

    loginPlatformDialog?.let { platform ->
        CookieWebViewDialog(
            platform = platform,
            onSaveSession = {
                loginPlatformDialog = null
                onAuthSessionSaved(platform)
            },
            onDismiss = { loginPlatformDialog = null }
        )
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val tool = pendingConversionTool
        pendingConversionTool = null
        if (uri != null && tool != null) {
            onStartLocalConversion(uri, tool)
        }
    }

    val openDownloadedItemSmart: (DownloadItem) -> Unit = { item ->
        when {
            item.mode.isAudio -> onPlayAudio(item)
            item.mode == DownloadMode.VIDEO -> previewVideoItem = item
            else -> openDownloadedFile(context, item)
        }
    }

    // Detector de enlaces en el portapapeles al volver a la app
    var clipboardCheckTrigger by remember { mutableIntStateOf(0) }
    var detectedClipboardUrl by remember { mutableStateOf<String?>(null) }
    var dismissedClipboardUrl by remember { mutableStateOf<String?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        clipboardCheckTrigger++
    }

    LaunchedEffect(clipboardCheckTrigger, uiState.urlInput) {
        delay(250L)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val rawClip = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        val match = CLIPBOARD_URL_REGEX.find(rawClip)?.value
            ?.trimEnd('.', ',', ';', ')', ']', '"', '\'')
        detectedClipboardUrl = if (
            !match.isNullOrBlank() &&
            !match.equals(uiState.urlInput.trim(), ignoreCase = true) &&
            !match.equals(dismissedClipboardUrl, ignoreCase = true)
        ) {
            match
        } else {
            null
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingPermissionAction
        pendingPermissionAction = null
        if (granted) {
            action?.invoke()
        }
    }

    val runWithStoragePermission: (() -> Unit) -> Unit = { action ->
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val permissionStatus = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
            if (permissionStatus == PackageManager.PERMISSION_GRANTED) {
                action()
            } else {
                pendingPermissionAction = action
                storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        } else {
            action()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        HeroHeader(
            engineState = engineState,
            ytDlpVersion = ytDlpVersion,
            primaryColor = primaryColor
        )

        if (engineState !is EngineInitState.Ready) {
            EngineBannerCard(
                engineState = engineState,
                onRetry = onRetryEngineInit
            )
        }

        // Tarjeta activa de descarga en curso + cola FIFO
        AnimatedVisibility(
            visible = uiState.isDownloading,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            ActiveDownloadQueueCard(
                currentTitle = uiState.currentTaskTitle,
                progress = uiState.downloadProgress,
                statusText = uiState.downloadStatusText,
                etaSeconds = uiState.etaSeconds,
                queuedItems = uiState.queuedItems,
                onRemoveQueuedItem = onRemoveQueuedItem,
                onCancelAllClick = onCancelDownloadClick
            )
        }

        AnimatedVisibility(
            visible = detectedClipboardUrl != null &&
                !uiState.isAnalyzing &&
                engineState is EngineInitState.Ready,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            detectedClipboardUrl?.let { clipUrl ->
                ClipboardDetectedCard(
                    detectedUrl = clipUrl,
                    primaryColor = primaryColor,
                    onAnalyze = {
                        dismissedClipboardUrl = clipUrl
                        detectedClipboardUrl = null
                        keyboardController?.hide()
                        onPasteAndAnalyze(clipUrl)
                    },
                    onDismiss = {
                        dismissedClipboardUrl = clipUrl
                        detectedClipboardUrl = null
                    }
                )
            }
        }

        // Tarjeta principal de ingreso de enlace
        GlassCard(
            glowColor = primaryColor,
            secondaryGlowColor = secondaryColor
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ENLACE MULTIMEDIA",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )

                PasteChip(
                    enabled = !uiState.isAnalyzing,
                    accentColor = primaryColor,
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                            as? ClipboardManager
                        val clipText = clipboard?.primaryClip?.getItemAt(0)
                            ?.coerceToText(context)?.toString().orEmpty()
                        if (clipText.isNotBlank()) {
                            onPasteText(clipText)
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = uiState.urlInput,
                onValueChange = onUrlChanged,
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
                maxLines = 4,
                placeholder = {
                    Text(
                        text = "Pega 1 o varios enlaces, o busca en YouTube...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                },
                trailingIcon = {
                    if (uiState.urlInput.isNotEmpty()) {
                        IconButton(onClick = onClear) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpiar enlace",
                                tint = TextSecondary
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboardController?.hide()
                        if (uiState.detectedBatchUrls.size >= 2) {
                            runWithStoragePermission(onEnqueueBatch)
                        } else {
                            onAnalyzeClick()
                        }
                    }
                ),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = DeepSpaceBackground.copy(alpha = 0.72f),
                    unfocusedContainerColor = DeepSpaceBackground.copy(alpha = 0.56f),
                    focusedBorderColor = primaryColor,
                    unfocusedBorderColor = primaryColor.copy(alpha = 0.35f),
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = primaryColor
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            val isBatchMode = uiState.detectedBatchUrls.size >= 2
            val isSearchQuery = uiState.urlInput.isNotBlank() &&
                !isBatchMode &&
                !CLIPBOARD_URL_REGEX.containsMatchIn(uiState.urlInput)

            val primaryButtonText = when {
                uiState.isAnalyzing -> "Analizando..."
                uiState.isSearchingYouTube -> "Buscando en YouTube..."
                isBatchMode -> "Encolar ${uiState.detectedBatchUrls.size} enlaces"
                isSearchQuery -> "Buscar en YouTube"
                else -> "Analizar enlace"
            }

            NeonButton(
                text = primaryButtonText,
                onClick = {
                    keyboardController?.hide()
                    if (isBatchMode) {
                        runWithStoragePermission(onEnqueueBatch)
                    } else {
                        onAnalyzeClick()
                    }
                },
                isLoading = uiState.isAnalyzing || uiState.isSearchingYouTube,
                enabled = engineState is EngineInitState.Ready && uiState.urlInput.isNotBlank(),
                leadingIcon = if (isBatchMode) Icons.AutoMirrored.Rounded.QueueMusic else Icons.Rounded.Search,
                primaryColor = if (isBatchMode) NeonSuccess else primaryColor,
                secondaryColor = secondaryColor
            )
        }

        AnimatedVisibility(
            visible = uiState.detectedBatchUrls.size >= 2,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            BatchQueueCard(
                urls = uiState.detectedBatchUrls,
                selectedMode = uiState.selectedMode,
                selectedQuality = uiState.selectedQuality,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                onModeSelected = onModeSelected,
                onQualitySelected = onQualitySelected,
                onEnqueueClick = { runWithStoragePermission(onEnqueueBatch) }
            )
        }

        AnimatedVisibility(
            visible = uiState.isAnalyzing || uiState.isSearchingYouTube,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            CyberAnalyzingCard(
                url = uiState.urlInput,
                customTitle = if (uiState.isSearchingYouTube) {
                    "Buscando «${uiState.urlInput.trim()}»..."
                } else {
                    null
                }
            )
        }

        AnimatedVisibility(
            visible = uiState.searchResults.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            YoutubeSearchResultsCard(
                query = uiState.urlInput,
                results = uiState.searchResults,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                onSelectResult = { result ->
                    keyboardController?.hide()
                    onSelectSearchResult(result)
                },
                onClear = onClearSearchResults
            )
        }

        AnimatedVisibility(
            visible = uiState.errorMessage != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            uiState.errorMessage?.let { message ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusFeedbackCard(
                        title = "No se pudo completar",
                        message = message,
                        accentColor = NeonError,
                        icon = Icons.Rounded.ErrorOutline,
                        onDismiss = onDismissMessages
                    )
                    uiState.authRequiredPlatform?.let { platform ->
                        NeonButton(
                            text = "Iniciar sesión en ${platform.label}",
                            onClick = { loginPlatformDialog = platform },
                            leadingIcon = Icons.Rounded.Cookie,
                            primaryColor = NeonSuccess,
                            secondaryColor = primaryColor
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = uiState.successMessage != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            uiState.successMessage?.let { message ->
                SuccessDownloadCard(
                    message = message,
                    downloadedItem = uiState.lastDownloadedItem,
                    onOpen = openDownloadedItemSmart,
                    onShare = { item -> shareDownloadedFile(context, item) },
                    onDismiss = onDismissMessages
                )
            }
        }

        AnimatedVisibility(
            visible = uiState.mediaInfo != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            uiState.mediaInfo?.let { info ->
                MediaPreviewCard(
                    mediaInfo = info,
                    selectedMode = uiState.selectedMode,
                    selectedQuality = uiState.selectedQuality,
                    audioBitrate = uiState.audioBitrate,
                    selectedAssetIds = uiState.selectedAssetIds,
                    trimEnabled = uiState.trimEnabled,
                    trimStartInput = uiState.trimStartInput,
                    trimEndInput = uiState.trimEndInput,
                    isDownloading = uiState.isDownloading,
                    onModeSelected = onModeSelected,
                    onQualitySelected = onQualitySelected,
                    onToggleTrim = onToggleTrim,
                    onTrimStartChanged = onTrimStartChanged,
                    onTrimEndChanged = onTrimEndChanged,
                    onLoadFullPlaylist = onLoadFullPlaylist,
                    onToggleAssetSelection = onToggleAssetSelection,
                    onSelectAllAssets = onSelectAllAssets,
                    onClearAssetSelection = onClearAssetSelection,
                    onDownloadClick = { runWithStoragePermission(onDownloadClick) },
                    onDownloadSingleAsset = { asset ->
                        runWithStoragePermission { onDownloadSingleAsset(asset) }
                    }
                )
            }
        }

        if (uiState.mediaInfo == null && !uiState.isAnalyzing && !uiState.isSearchingYouTube && uiState.searchResults.isEmpty()) {
            StatsSummaryRow(
                recentHistory = recentHistory,
                primaryColor = primaryColor
            )

            PlatformsGridCard(
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                onOpenPlatform = { platformUrl ->
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(platformUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                }
            )

            LocalFfmpegToolsCard(
                engineReady = engineState is EngineInitState.Ready,
                isConverting = uiState.isConvertingLocal,
                activeTool = uiState.activeConversionTool,
                progress = uiState.conversionProgress,
                statusText = uiState.conversionStatusText,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                onSelectTool = { tool ->
                    runWithStoragePermission {
                        pendingConversionTool = tool
                        videoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    }
                },
                onCancelConversion = onCancelLocalConversion
            )

            if (recentHistory.isNotEmpty()) {
                RecentDownloadsSection(
                    items = recentHistory.take(5),
                    primaryColor = primaryColor,
                    onOpenItem = openDownloadedItemSmart,
                    onSeeAll = onOpenHistoryTab
                )
            } else {
                QuickFlowGuideCard(primaryColor = primaryColor)
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
    }

    previewVideoItem?.let { videoItem ->
        VideoPreviewDialog(
            item = videoItem,
            onShare = { shareDownloadedFile(context, videoItem) },
            onOpenExternal = {
                previewVideoItem = null
                openDownloadedFile(context, videoItem)
            },
            onDismiss = { previewVideoItem = null }
        )
    }
}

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
private fun HeroHeader(
    engineState: EngineInitState,
    ytDlpVersion: String?,
    primaryColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        width = 1.6.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(primaryColor, NeonSuccess)
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "Logo Super_Viper",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "SUPER VIPER",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        brush = Brush.horizontalGradient(
                            colors = listOf(primaryColor, NeonSuccess)
                        )
                    )
                )
                Text(
                    text = "Video, audio, imágenes y carruseles",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (engineState is EngineInitState.Ready) {
            EngineReadyBadge(ytDlpVersion = ytDlpVersion)
        }
    }
}

@Composable
private fun EngineReadyBadge(ytDlpVersion: String?) {
    Column(horizontalAlignment = Alignment.End) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                .border(1.dp, NeonSuccess.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            NeonPulseDot(color = NeonSuccess, size = 7.dp)
            Text(
                text = "Listo",
                style = MaterialTheme.typography.labelSmall,
                color = NeonSuccess
            )
        }
        if (!ytDlpVersion.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = ytDlpVersion.substringBefore(" "),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun ClipboardDetectedCard(
    detectedUrl: String,
    primaryColor: Color,
    onAnalyze: () -> Unit,
    onDismiss: () -> Unit
) {
    GlassCard(
        glowColor = NeonSuccess,
        secondaryGlowColor = primaryColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(NeonSuccess.copy(alpha = 0.14f))
                    .border(1.dp, NeonSuccess.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = NeonSuccess,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enlace detectado en portapapeles",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonSuccess
                )
                Text(
                    text = detectedUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(primaryColor, NeonSuccess)
                        )
                    )
                    .clickable(onClick = onAnalyze)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "Analizar",
                    style = MaterialTheme.typography.labelMedium,
                    color = DeepSpaceBackground
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Ignorar enlace",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun StatsSummaryRow(
    recentHistory: List<DownloadItem>,
    primaryColor: Color
) {
    val totalCount = recentHistory.size
    val mediaCount = recentHistory.count {
        it.mode == DownloadMode.VIDEO || it.mode.isAudio
    }
    val imageCount = recentHistory.count { it.mode == DownloadMode.IMAGE }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatMiniCard(
            count = totalCount,
            label = "Descargas",
            accentColor = primaryColor,
            modifier = Modifier.weight(1f)
        )
        StatMiniCard(
            count = mediaCount,
            label = "Video / Audio",
            accentColor = NeonMagenta,
            modifier = Modifier.weight(1f)
        )
        StatMiniCard(
            count = imageCount,
            label = "Imágenes",
            accentColor = NeonSuccess,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatMiniCard(
    count: Int,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        glowColor = accentColor,
        secondaryGlowColor = MaterialTheme.colorScheme.secondary,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            AnimatedCounterText(
                count = count,
                style = MaterialTheme.typography.headlineSmall,
                color = accentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlatformsGridCard(
    primaryColor: Color,
    secondaryColor: Color,
    onOpenPlatform: (String) -> Unit
) {
    GlassCard(
        glowColor = secondaryColor,
        secondaryGlowColor = primaryColor,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "PLATAFORMAS COMPATIBLES",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Toca para abrir",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SUPPORTED_PLATFORMS.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { platform ->
                        PlatformTile(
                            platform = platform,
                            onClick = { onOpenPlatform(platform.url) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformTile(
    platform: PlatformShortcut,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(DeepSpaceBackground.copy(alpha = 0.72f))
            .border(1.dp, platform.accentColor.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(platform.accentColor.copy(alpha = 0.14f))
                .border(1.dp, platform.accentColor.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = platform.icon,
                contentDescription = platform.name,
                tint = platform.accentColor,
                modifier = Modifier.size(18.dp)
            )
        }

        Text(
            text = platform.name,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = platform.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RecentDownloadsSection(
    items: List<DownloadItem>,
    primaryColor: Color,
    onOpenItem: (DownloadItem) -> Unit,
    onSeeAll: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DESCARGAS RECIENTES",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
            Text(
                text = "Ver todo",
                style = MaterialTheme.typography.labelMedium,
                color = primaryColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                items = items,
                key = { it.id }
            ) { item ->
                RecentDownloadMiniCard(
                    item = item,
                    onClick = { onOpenItem(item) }
                )
            }
        }
    }
}

@Composable
private fun RecentDownloadMiniCard(
    item: DownloadItem,
    onClick: () -> Unit
) {
    val badgeColor = when {
        item.mode == DownloadMode.VIDEO -> NeonCyan
        item.mode.isAudio -> NeonMagenta
        else -> NeonSuccess
    }
    val typeIcon = when {
        item.mode == DownloadMode.VIDEO -> Icons.Rounded.Movie
        item.mode.isAudio -> Icons.Rounded.AudioFile
        else -> Icons.Rounded.Image
    }
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .width(164.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            .border(1.dp, badgeColor.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(DeepSpaceBackground),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = typeIcon,
                contentDescription = null,
                tint = badgeColor.copy(alpha = 0.55f),
                modifier = Modifier.size(28.dp)
            )
            if (!item.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = item.title,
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
                    .border(1.dp, badgeColor.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = item.mode.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor
                )
            }
        }

        Text(
            text = item.title,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickFlowGuideCard(primaryColor: Color) {
    GlassCard(
        glowColor = primaryColor,
        secondaryGlowColor = NeonSuccess,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = primaryColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "FLUJO RÁPIDO",
                style = MaterialTheme.typography.labelLarge,
                color = primaryColor
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GuideStepRow(
                stepNumber = "1",
                text = "Comparte desde cualquier app → Super_Viper",
                icon = Icons.Rounded.Share,
                accentColor = primaryColor
            )
            GuideStepRow(
                stepNumber = "2",
                text = "Elige calidad MP4, recorte, MP3/M4A o fotos",
                icon = Icons.Rounded.HighQuality,
                accentColor = NeonMagenta
            )
            GuideStepRow(
                stepNumber = "3",
                text = "Cola continua en segundo plano y guardado local",
                icon = Icons.Rounded.Download,
                accentColor = NeonSuccess
            )
        }
    }
}

@Composable
private fun GuideStepRow(
    stepNumber: String,
    text: String,
    icon: ImageVector,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.14f))
                .border(1.dp, accentColor.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }

        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor.copy(alpha = 0.8f),
            modifier = Modifier.size(16.dp)
        )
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
private fun PasteChip(
    enabled: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(SurfaceElevated.copy(alpha = 0.85f))
            .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.ContentPaste,
            contentDescription = null,
            tint = if (enabled) accentColor else TextSecondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = "Pegar",
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) accentColor else TextSecondary
        )
    }
}

@Composable
internal fun MediaPreviewCard(
    mediaInfo: MediaInfo,
    selectedMode: DownloadMode,
    selectedQuality: VideoQuality,
    audioBitrate: AudioBitrate = AudioBitrate.KBPS_320,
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

        Text(
            text = mediaInfo.title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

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
private fun ModeSelectorChip(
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
private fun QualitySelectorChip(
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

@Composable
private fun YoutubeSearchResultsCard(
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
private fun BatchQueueCard(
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
private fun LocalFfmpegToolsCard(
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
