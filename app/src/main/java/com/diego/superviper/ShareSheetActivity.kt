package com.diego.superviper

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diego.superviper.data.settings.CookiePlatform
import com.diego.superviper.domain.model.AppSettings
import com.diego.superviper.ui.components.CyberAnalyzingCard
import com.diego.superviper.ui.components.GlassCard
import com.diego.superviper.ui.components.NeonButton
import com.diego.superviper.ui.components.openDownloadedFile
import com.diego.superviper.ui.components.shareDownloadedFile
import com.diego.superviper.ui.download.ActiveDownloadQueueCard
import com.diego.superviper.ui.download.DownloadViewModel
import com.diego.superviper.ui.download.EngineBannerCard
import com.diego.superviper.ui.download.MediaPreviewCard
import com.diego.superviper.ui.download.StatusFeedbackCard
import com.diego.superviper.ui.download.SuccessDownloadCard
import com.diego.superviper.ui.settings.CookieWebViewDialog
import com.diego.superviper.ui.theme.NeonError
import com.diego.superviper.ui.theme.NeonSuccess
import com.diego.superviper.ui.theme.SuperViperTheme
import com.diego.superviper.ui.theme.TextPrimary
import com.diego.superviper.ui.theme.TextSecondary
import kotlinx.coroutines.launch

/**
 * Activity transparente tipo Bottom Sheet estilo Snaptube.
 * Se muestra directamente encima de otras aplicaciones cuando el usuario comparte un enlace.
 */
class ShareSheetActivity : ComponentActivity() {

    private var pendingSharedLink by mutableStateOf<SharedLinkEvent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        val app = application as SuperViperApp

        setContent {
            val engineState by app.initState.collectAsStateWithLifecycle()
            val settings by app.settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            val downloadViewModel: DownloadViewModel = viewModel(
                factory = DownloadViewModel.factory(app)
            )
            val uiState by downloadViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(pendingSharedLink?.id) {
                val event = pendingSharedLink ?: return@LaunchedEffect
                downloadViewModel.onSharedTextReceived(event.text)
                pendingSharedLink = null
            }

            SuperViperTheme(preset = settings.backgroundPreset) {
                ShareOverlaySheet(
                    uiState = uiState,
                    engineState = engineState,
                    autoDownloadEnabled = settings.shareSheetAutoDownload,
                    onRetryEngineInit = { app.initializeEngine() },
                    onModeSelected = downloadViewModel::onModeSelected,
                    onQualitySelected = downloadViewModel::onQualitySelected,
                    onCustomFileNameChanged = downloadViewModel::onCustomFileNameChanged,
                    onToggleTrim = downloadViewModel::onToggleTrim,
                    onTrimStartChanged = downloadViewModel::onTrimStartChanged,
                    onTrimEndChanged = downloadViewModel::onTrimEndChanged,
                    onLoadFullPlaylist = downloadViewModel::loadFullPlaylist,
                    onToggleAssetSelection = downloadViewModel::onToggleAssetSelection,
                    onSelectAllAssets = downloadViewModel::onSelectAllAssets,
                    onClearAssetSelection = downloadViewModel::onClearAssetSelection,
                    onDownloadClick = downloadViewModel::startDownload,
                    onDownloadSingleAsset = downloadViewModel::downloadSingleAsset,
                    onRemoveQueuedItem = downloadViewModel::removeQueuedItem,
                    onCancelDownloadClick = downloadViewModel::cancelDownload,
                    onRetryAnalyze = { downloadViewModel.analyzeUrl() },
                    onAuthSessionSaved = downloadViewModel::onAuthSessionSaved,
                    onDismissMessages = downloadViewModel::dismissMessages,
                    onOpenMainApp = {
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            if (uiState.urlInput.isNotBlank()) {
                                putExtra(MainActivity.EXTRA_PREFILL_URL, uiState.urlInput)
                            }
                        }
                        startActivity(openIntent)
                        finish()
                    },
                    onClose = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        if (intent.type?.startsWith("text/") != true) return

        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
            ?: return

        if (sharedText.isNotBlank()) {
            pendingSharedLink = SharedLinkEvent(text = sharedText)
        }
    }
}

@Composable
private fun ShareOverlaySheet(
    uiState: com.diego.superviper.ui.download.DownloadUiState,
    engineState: EngineInitState,
    autoDownloadEnabled: Boolean,
    onRetryEngineInit: () -> Unit,
    onModeSelected: (com.diego.superviper.domain.model.DownloadMode) -> Unit,
    onQualitySelected: (com.diego.superviper.domain.model.VideoQuality) -> Unit,
    onCustomFileNameChanged: (String) -> Unit,
    onToggleTrim: (Boolean) -> Unit,
    onTrimStartChanged: (String) -> Unit,
    onTrimEndChanged: (String) -> Unit,
    onLoadFullPlaylist: () -> Unit,
    onToggleAssetSelection: (String) -> Unit,
    onSelectAllAssets: () -> Unit,
    onClearAssetSelection: () -> Unit,
    onDownloadClick: () -> Unit,
    onDownloadSingleAsset: (com.diego.superviper.domain.model.MediaAsset) -> Unit,
    onRemoveQueuedItem: (String) -> Unit,
    onCancelDownloadClick: () -> Unit,
    onRetryAnalyze: () -> Unit,
    onAuthSessionSaved: (CookiePlatform) -> Unit,
    onDismissMessages: () -> Unit,
    onOpenMainApp: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    var sheetVisible by remember { mutableStateOf(false) }
    var pendingStorageAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var autoDownloadedUrl by remember { mutableStateOf<String?>(null) }
    var loginPlatformDialog by remember { mutableStateOf<CookiePlatform?>(null) }
    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = with(density) { 110.dp.toPx() }

    BackHandler(enabled = loginPlatformDialog == null) {
        onClose()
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

    LaunchedEffect(Unit) {
        sheetVisible = true
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingStorageAction
        pendingStorageAction = null
        if (granted) {
            action?.invoke()
        }
    }

    val runDownloadWithPermissions: (() -> Unit) -> Unit = { action ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!notifGranted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val storageGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (storageGranted) {
                action()
            } else {
                pendingStorageAction = action
                storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        } else {
            action()
        }
    }

    LaunchedEffect(autoDownloadEnabled, uiState.mediaInfo?.sourceUrl) {
        val info = uiState.mediaInfo ?: return@LaunchedEffect
        if (autoDownloadEnabled && !uiState.isDownloading && autoDownloadedUrl != info.sourceUrl) {
            autoDownloadedUrl = info.sourceUrl
            runDownloadWithPermissions(onDownloadClick)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        val sheetMaxHeight = maxHeight * 0.88f

        AnimatedVisibility(
            visible = sheetVisible,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = fadeOut()
        ) {
            val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = sheetMaxHeight)
                    .graphicsLayer {
                        translationY = dragOffsetY.value.coerceAtLeast(0f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.65f),
                                secondaryColor.copy(alpha = 0.55f),
                                primaryColor.copy(alpha = 0.65f)
                            )
                        ),
                        shape = sheetShape
                    ),
                shape = sheetShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    // Cabecera + pestaña superior arrastrable hacia abajo para cerrar/minimizar la hoja
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(dismissThresholdPx) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        coroutineScope.launch {
                                            if (dragOffsetY.value >= dismissThresholdPx) {
                                                onClose()
                                            } else {
                                                dragOffsetY.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        coroutineScope.launch {
                                            dragOffsetY.animateTo(0f)
                                        }
                                    },
                                    onVerticalDrag = { _, dragAmount ->
                                        coroutineScope.launch {
                                            val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                            dragOffsetY.snapTo(next)
                                        }
                                    }
                                )
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onClose
                                )
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(46.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(primaryColor.copy(alpha = 0.65f))
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SUPER VIPER",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = primaryColor
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Descarga rápida",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (autoDownloadEnabled) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(NeonSuccess.copy(alpha = 0.16f))
                                                .border(
                                                    1.dp,
                                                    NeonSuccess.copy(alpha = 0.5f),
                                                    RoundedCornerShape(999.dp)
                                                )
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "1-TOQUE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeonSuccess,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = onOpenMainApp) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Abrir aplicación completa",
                                        tint = primaryColor
                                    )
                                }
                                IconButton(onClick = onClose) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Cerrar hoja de descarga",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {

                    if (engineState !is EngineInitState.Ready) {
                        EngineBannerCard(
                            engineState = engineState,
                            onRetry = onRetryEngineInit
                        )
                    }

                    if (uiState.isDownloading) {
                        ActiveDownloadQueueCard(
                            currentTitle = uiState.currentTaskTitle,
                            progress = uiState.downloadProgress,
                            statusText = uiState.downloadStatusText,
                            etaSeconds = uiState.etaSeconds,
                            queuedItems = uiState.queuedItems,
                            onRemoveQueuedItem = onRemoveQueuedItem,
                            onCancelAllClick = onCancelDownloadClick,
                            onMinimizeToBackground = onClose
                        )
                    }

                    if (uiState.isAnalyzing) {
                        CyberAnalyzingCard(url = uiState.urlInput)
                    }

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
                            if (uiState.mediaInfo == null && engineState is EngineInitState.Ready) {
                                NeonButton(
                                    text = "Reintentar análisis",
                                    onClick = onRetryAnalyze,
                                    isOutlined = true,
                                    leadingIcon = Icons.Rounded.Refresh,
                                    primaryColor = primaryColor
                                )
                            }
                        }
                    }

                    uiState.successMessage?.let { message ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SuccessDownloadCard(
                                message = message,
                                downloadedItem = uiState.lastDownloadedItem,
                                onOpen = { item -> openDownloadedFile(context, item) },
                                onShare = { item -> shareDownloadedFile(context, item) },
                                onDismiss = onDismissMessages
                            )
                            NeonButton(
                                text = "Listo",
                                onClick = onClose,
                                primaryColor = primaryColor,
                                secondaryColor = secondaryColor
                            )
                        }
                    }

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
                            onDownloadClick = { runDownloadWithPermissions(onDownloadClick) },
                            onDownloadSingleAsset = { asset ->
                                runDownloadWithPermissions { onDownloadSingleAsset(asset) }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            }
        }
    }
}
