package com.diego.superviper

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diego.superviper.ui.components.GlassCard
import com.diego.superviper.ui.components.NeonButton
import com.diego.superviper.ui.components.openDownloadedFile
import com.diego.superviper.ui.download.DownloadViewModel
import com.diego.superviper.ui.download.EngineBannerCard
import com.diego.superviper.ui.download.MediaPreviewCard
import com.diego.superviper.ui.download.StatusFeedbackCard
import com.diego.superviper.ui.theme.DeepSpaceBackground
import com.diego.superviper.ui.theme.ElectricViolet
import com.diego.superviper.ui.theme.NeonCyan
import com.diego.superviper.ui.theme.NeonError
import com.diego.superviper.ui.theme.NeonSuccess
import com.diego.superviper.ui.theme.SuperViperTheme
import com.diego.superviper.ui.theme.SurfaceDark
import com.diego.superviper.ui.theme.TextPrimary
import com.diego.superviper.ui.theme.TextSecondary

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
            val downloadViewModel: DownloadViewModel = viewModel(
                factory = DownloadViewModel.factory(app)
            )
            val uiState by downloadViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(pendingSharedLink?.id) {
                val event = pendingSharedLink ?: return@LaunchedEffect
                downloadViewModel.onSharedTextReceived(event.text)
                pendingSharedLink = null
            }

            SuperViperTheme {
                ShareOverlaySheet(
                    uiState = uiState,
                    engineState = engineState,
                    onRetryEngineInit = { app.initializeEngine() },
                    onModeSelected = downloadViewModel::onModeSelected,
                    onQualitySelected = downloadViewModel::onQualitySelected,
                    onToggleAssetSelection = downloadViewModel::onToggleAssetSelection,
                    onSelectAllAssets = downloadViewModel::onSelectAllAssets,
                    onClearAssetSelection = downloadViewModel::onClearAssetSelection,
                    onDownloadClick = downloadViewModel::startDownload,
                    onDownloadSingleAsset = downloadViewModel::downloadSingleAsset,
                    onCancelDownloadClick = downloadViewModel::cancelDownload,
                    onRetryAnalyze = { downloadViewModel.analyzeUrl() },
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
    onRetryEngineInit: () -> Unit,
    onModeSelected: (com.diego.superviper.domain.model.DownloadMode) -> Unit,
    onQualitySelected: (com.diego.superviper.domain.model.VideoQuality) -> Unit,
    onToggleAssetSelection: (String) -> Unit,
    onSelectAllAssets: () -> Unit,
    onClearAssetSelection: () -> Unit,
    onDownloadClick: () -> Unit,
    onDownloadSingleAsset: (com.diego.superviper.domain.model.MediaAsset) -> Unit,
    onCancelDownloadClick: () -> Unit,
    onRetryAnalyze: () -> Unit,
    onDismissMessages: () -> Unit,
    onOpenMainApp: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var sheetVisible by remember { mutableStateOf(false) }
    var pendingStorageAction by remember { mutableStateOf<(() -> Unit)?>(null) }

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
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                NeonCyan.copy(alpha = 0.65f),
                                ElectricViolet.copy(alpha = 0.55f),
                                NeonCyan.copy(alpha = 0.65f)
                            )
                        ),
                        shape = sheetShape
                    ),
                shape = sheetShape,
                color = SurfaceDark
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Indicador superior estilo Bottom Sheet
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(42.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(NeonCyan.copy(alpha = 0.55f))
                    )

                    // Cabecera de la hoja flotante
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SUPER VIPER",
                                style = MaterialTheme.typography.headlineSmall,
                                color = NeonCyan
                            )
                            Text(
                                text = "Descarga rápida",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onOpenMainApp) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Abrir aplicación completa",
                                    tint = NeonCyan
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

                    if (engineState !is EngineInitState.Ready) {
                        EngineBannerCard(
                            engineState = engineState,
                            onRetry = onRetryEngineInit
                        )
                    }

                    if (uiState.isAnalyzing) {
                        GlassCard(
                            glowColor = NeonCyan,
                            secondaryGlowColor = ElectricViolet,
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = NeonCyan,
                                    strokeWidth = 2.4.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Analizando enlace compartido...",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                    if (uiState.urlInput.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = uiState.urlInput,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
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
                            if (uiState.mediaInfo == null && engineState is EngineInitState.Ready) {
                                NeonButton(
                                    text = "Reintentar análisis",
                                    onClick = onRetryAnalyze,
                                    isOutlined = true,
                                    leadingIcon = Icons.Rounded.Refresh,
                                    primaryColor = NeonCyan
                                )
                            }
                        }
                    }

                    uiState.successMessage?.let { message ->
                        GlassCard(
                            glowColor = NeonSuccess,
                            secondaryGlowColor = NeonCyan,
                            contentPadding = PaddingValues(16.dp)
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
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            uiState.lastDownloadedItem?.let { item ->
                                NeonButton(
                                    text = "Abrir archivo",
                                    onClick = { openDownloadedFile(context, item) },
                                    isOutlined = true,
                                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    primaryColor = NeonSuccess,
                                    secondaryColor = NeonCyan
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            NeonButton(
                                text = "Listo",
                                onClick = onClose,
                                primaryColor = NeonCyan,
                                secondaryColor = ElectricViolet
                            )
                        }
                    }

                    uiState.mediaInfo?.let { info ->
                        MediaPreviewCard(
                            mediaInfo = info,
                            selectedMode = uiState.selectedMode,
                            selectedQuality = uiState.selectedQuality,
                            selectedAssetIds = uiState.selectedAssetIds,
                            isDownloading = uiState.isDownloading,
                            downloadProgress = uiState.downloadProgress,
                            downloadStatusText = uiState.downloadStatusText,
                            etaSeconds = uiState.etaSeconds,
                            onModeSelected = onModeSelected,
                            onQualitySelected = onQualitySelected,
                            onToggleAssetSelection = onToggleAssetSelection,
                            onSelectAllAssets = onSelectAllAssets,
                            onClearAssetSelection = onClearAssetSelection,
                            onDownloadClick = { runDownloadWithPermissions(onDownloadClick) },
                            onDownloadSingleAsset = { asset ->
                                runDownloadWithPermissions { onDownloadSingleAsset(asset) }
                            },
                            onCancelClick = onCancelDownloadClick,
                            onMinimizeToBackground = onClose
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}
