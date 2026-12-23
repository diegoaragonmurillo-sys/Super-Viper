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
import androidx.compose.material.icons.rounded.ChatBubbleOutline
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
import androidx.compose.material.icons.rounded.History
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
    onSelectRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onCustomFileNameChanged: (String) -> Unit,
    onStartLocalConversion: (Uri, LocalConversionTool) -> Unit,
    onCancelLocalConversion: () -> Unit,
    onPlayAudio: (DownloadItem) -> Unit,
    onOpenWhatsAppStatuses: () -> Unit,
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
    var browserPlatform by remember { mutableStateOf<PlatformShortcut?>(null) }

    browserPlatform?.let { targetPlatform ->
        CyberBrowserDialog(
            initialUrl = targetPlatform.url,
            platformName = targetPlatform.name,
            onDownloadPageUrl = { pageUrl ->
                browserPlatform = null
                onPasteAndAnalyze(pageUrl)
            },
            onDismiss = { browserPlatform = null }
        )
    }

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

            if (uiState.recentSearches.isNotEmpty() && uiState.mediaInfo == null && uiState.searchResults.isEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uiState.recentSearches.forEach { term ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(DeepSpaceBackground.copy(alpha = 0.7f))
                                    .border(
                                        1.dp,
                                        primaryColor.copy(alpha = 0.28f),
                                        RoundedCornerShape(999.dp)
                                    )
                                    .clickable(enabled = engineState is EngineInitState.Ready) {
                                        keyboardController?.hide()
                                        onSelectRecentSearch(term)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = term,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Text(
                        text = "Borrar",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onClearRecentSearches)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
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
                    customFileNameInput = uiState.customFileNameInput,
                    onCustomFileNameChanged = onCustomFileNameChanged,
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
                onOpenPlatform = { platform -> browserPlatform = platform }
            )

            WhatsAppStatusesBannerCard(
                primaryColor = primaryColor,
                onClick = onOpenWhatsAppStatuses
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
    onOpenPlatform: (PlatformShortcut) -> Unit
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
                text = "PLATAFORMAS Y NAVEGADOR",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Abre el navegador integrado con descarga flotante",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
                            onClick = { onOpenPlatform(platform) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhatsAppStatusesBannerCard(
    primaryColor: Color,
    onClick: () -> Unit
) {
    GlassCard(
        glowColor = NeonSuccess,
        secondaryGlowColor = primaryColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NeonSuccess.copy(alpha = 0.16f))
                    .border(1.dp, NeonSuccess.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChatBubbleOutline,
                    contentDescription = "Estados de WhatsApp",
                    tint = NeonSuccess,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ESTADOS DE WHATSAPP",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonSuccess,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Guarda fotos y videos de tus estados en 1 toque",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(NeonSuccess.copy(alpha = 0.18f))
                    .border(1.dp, NeonSuccess.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Abrir",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonSuccess,
                    maxLines = 1,
                    softWrap = false
                )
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

