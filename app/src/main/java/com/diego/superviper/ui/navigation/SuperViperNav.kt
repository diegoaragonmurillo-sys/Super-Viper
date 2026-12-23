package com.diego.superviper.ui.navigation

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.diego.superviper.EngineInitState
import com.diego.superviper.SharedLinkEvent
import com.diego.superviper.SuperViperApp
import com.diego.superviper.WidgetActionEvent
import com.diego.superviper.domain.model.AppSettings
import com.diego.superviper.ui.components.AppUpdateDialog
import com.diego.superviper.ui.components.CyberSpaceBackdrop
import com.diego.superviper.ui.components.FloatingAudioMiniPlayer
import com.diego.superviper.ui.download.DownloadScreen
import com.diego.superviper.ui.download.DownloadViewModel
import com.diego.superviper.ui.download.WhatsAppStatusDialog
import com.diego.superviper.ui.history.HistoryScreen
import com.diego.superviper.ui.history.HistoryViewModel
import com.diego.superviper.ui.settings.SettingsScreen
import com.diego.superviper.ui.settings.SettingsViewModel
import com.diego.superviper.ui.theme.TextPrimary
import com.diego.superviper.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Destinos principales del dock flotante de navegación.
 */
enum class SuperViperDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    Download(
        route = "download",
        label = "Descargar",
        icon = Icons.Rounded.Download
    ),
    History(
        route = "history",
        label = "Historial",
        icon = Icons.Rounded.History
    ),
    Settings(
        route = "settings",
        label = "Ajustes",
        icon = Icons.Rounded.Tune
    )
}

/**
 * Contenedor principal con fondo personalizable, dock flotante estilo cristal
 * y ViewModels compartidos entre Descargar, Historial y Ajustes.
 */
@Composable
fun SuperViperNav(
    app: SuperViperApp,
    engineState: EngineInitState,
    appSettings: AppSettings,
    onRetryEngineInit: () -> Unit,
    sharedLinkEvent: SharedLinkEvent?,
    onSharedLinkConsumed: (String) -> Unit,
    widgetActionEvent: WidgetActionEvent?,
    onWidgetActionConsumed: (String) -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val downloadViewModel: DownloadViewModel = viewModel(
        factory = DownloadViewModel.factory(app)
    )
    val historyViewModel: HistoryViewModel = viewModel(
        factory = HistoryViewModel.factory(app)
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(app)
    )

    val downloadUiState by downloadViewModel.uiState.collectAsStateWithLifecycle()
    val historyUiState by historyViewModel.uiState.collectAsStateWithLifecycle()
    val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val audioPlayerState by app.mediaPlayerController.state.collectAsStateWithLifecycle()
    val navScope = rememberCoroutineScope()
    var showWhatsAppStatuses by remember { mutableStateOf(false) }

    val audioPlaylist = remember(historyUiState.items) {
        historyUiState.items.filter { it.mode.isAudio }
    }

    val navigateToTab: (SuperViperDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(sharedLinkEvent?.id) {
        val event = sharedLinkEvent ?: return@LaunchedEffect
        if (currentRoute != SuperViperDestination.Download.route) {
            navigateToTab(SuperViperDestination.Download)
        }
        downloadViewModel.onSharedTextReceived(event.text)
        onSharedLinkConsumed(event.id)
    }

    LaunchedEffect(widgetActionEvent?.id) {
        val action = widgetActionEvent ?: return@LaunchedEffect
        when {
            action.targetTab == SuperViperDestination.History.route -> {
                if (currentRoute != SuperViperDestination.History.route) {
                    navigateToTab(SuperViperDestination.History)
                }
            }
            action.autoPasteAndAnalyze -> {
                if (currentRoute != SuperViperDestination.Download.route) {
                    navigateToTab(SuperViperDestination.Download)
                }
                delay(250L)
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val rawClip = clipboard?.primaryClip?.getItemAt(0)
                    ?.coerceToText(context)?.toString().orEmpty()
                val extractedUrl = app.downloaderRepository.extractUrl(rawClip)
                if (!extractedUrl.isNullOrBlank()) {
                    downloadViewModel.onSharedTextReceived(extractedUrl)
                } else {
                    Toast.makeText(
                        context,
                        "Copia primero un enlace para analizarlo",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        onWidgetActionConsumed(action.id)
    }

    CyberSpaceBackdrop(
        backgroundPreset = appSettings.backgroundPreset,
        customBackgroundPath = appSettings.customBackgroundPath,
        customBackgroundVersion = appSettings.customBackgroundVersion,
        backgroundDimAlpha = appSettings.backgroundDimAlpha
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    FloatingAudioMiniPlayer(
                        state = audioPlayerState,
                        onTogglePlayPause = app.mediaPlayerController::togglePlayPause,
                        onSkipPrevious = app.mediaPlayerController::skipPrevious,
                        onSkipNext = app.mediaPlayerController::skipNext,
                        onSeekTo = app.mediaPlayerController::seekTo,
                        onClose = app.mediaPlayerController::stop
                    )
                    FloatingCyberNavBar(
                        currentRoute = currentRoute,
                        historyCount = historyUiState.items.size,
                        hasAppUpdate = settingsUiState.availableAppUpdate != null,
                        onNavigate = navigateToTab
                    )
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = SuperViperDestination.Download.route,
                enterTransition = {
                    fadeIn(animationSpec = tween(220)) +
                        slideInHorizontally(animationSpec = tween(220)) { it / 16 }
                },
                exitTransition = {
                    fadeOut(animationSpec = tween(170)) +
                        slideOutHorizontally(animationSpec = tween(170)) { -it / 16 }
                },
                popEnterTransition = {
                    fadeIn(animationSpec = tween(220)) +
                        slideInHorizontally(animationSpec = tween(220)) { -it / 16 }
                },
                popExitTransition = {
                    fadeOut(animationSpec = tween(170)) +
                        slideOutHorizontally(animationSpec = tween(170)) { it / 16 }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                composable(SuperViperDestination.Download.route) {
                    DownloadScreen(
                        uiState = downloadUiState,
                        engineState = engineState,
                        recentHistory = historyUiState.items,
                        ytDlpVersion = historyUiState.ytDlpVersion,
                        onRetryEngineInit = onRetryEngineInit,
                        onUrlChanged = downloadViewModel::onUrlChanged,
                        onPasteText = downloadViewModel::onPasteText,
                        onPasteAndAnalyze = downloadViewModel::pasteAndAnalyze,
                        onClear = downloadViewModel::onClear,
                        onAnalyzeClick = { downloadViewModel.analyzeUrl() },
                        onEnqueueBatch = downloadViewModel::enqueueBatchDownloads,
                        onSelectSearchResult = downloadViewModel::onSelectSearchResult,
                        onClearSearchResults = downloadViewModel::clearSearchResults,
                        onSelectRecentSearch = downloadViewModel::onSelectRecentSearch,
                        onClearRecentSearches = downloadViewModel::onClearRecentSearches,
                        onCustomFileNameChanged = downloadViewModel::onCustomFileNameChanged,
                        onStartLocalConversion = downloadViewModel::convertLocalVideo,
                        onCancelLocalConversion = downloadViewModel::cancelLocalConversion,
                        onPlayAudio = { item -> app.mediaPlayerController.playAudio(item, audioPlaylist) },
                        onOpenWhatsAppStatuses = { showWhatsAppStatuses = true },
                        onLoadFullPlaylist = downloadViewModel::loadFullPlaylist,
                        onModeSelected = downloadViewModel::onModeSelected,
                        onQualitySelected = downloadViewModel::onQualitySelected,
                        onToggleTrim = downloadViewModel::onToggleTrim,
                        onTrimStartChanged = downloadViewModel::onTrimStartChanged,
                        onTrimEndChanged = downloadViewModel::onTrimEndChanged,
                        onToggleAssetSelection = downloadViewModel::onToggleAssetSelection,
                        onSelectAllAssets = downloadViewModel::onSelectAllAssets,
                        onClearAssetSelection = downloadViewModel::onClearAssetSelection,
                        onDownloadClick = downloadViewModel::startDownload,
                        onDownloadSingleAsset = downloadViewModel::downloadSingleAsset,
                        onRemoveQueuedItem = downloadViewModel::removeQueuedItem,
                        onCancelDownloadClick = downloadViewModel::cancelDownload,
                        onAuthSessionSaved = downloadViewModel::onAuthSessionSaved,
                        onDismissMessages = downloadViewModel::dismissMessages,
                        onOpenHistoryTab = { navigateToTab(SuperViperDestination.History) }
                    )
                }
                composable(SuperViperDestination.History.route) {
                    HistoryScreen(
                        uiState = historyUiState,
                        engineState = engineState,
                        onUpdateYtDlp = historyViewModel::updateYtDlp,
                        onDismissUpdateMessage = historyViewModel::dismissUpdateMessage,
                        onRemoveItem = historyViewModel::removeItem,
                        onRemoveMissingItems = historyViewModel::removeMissingItems,
                        onRefreshMissing = { historyViewModel.refreshMissingFiles() },
                        onClearHistory = historyViewModel::clearHistory,
                        onReanalyzeUrl = { url ->
                            navigateToTab(SuperViperDestination.Download)
                            downloadViewModel.pasteAndAnalyze(url)
                        },
                        onPlayAudio = { item -> app.mediaPlayerController.playAudio(item, audioPlaylist) }
                    )
                }
                composable(SuperViperDestination.Settings.route) {
                    SettingsScreen(
                        uiState = settingsUiState,
                        engineState = engineState,
                        onSelectPreset = settingsViewModel::setBackgroundPreset,
                        onPickCustomBackground = settingsViewModel::saveCustomBackground,
                        onClearCustomBackground = settingsViewModel::clearCustomBackground,
                        onChangeBackgroundDim = settingsViewModel::setBackgroundDimAlpha,
                        onSelectDefaultMode = settingsViewModel::setDefaultMode,
                        onSelectDefaultQuality = settingsViewModel::setDefaultQuality,
                        onSelectAudioBitrate = settingsViewModel::setAudioBitrate,
                        onToggleWifiOnly = settingsViewModel::setWifiOnly,
                        onToggleEmbedAudioMetadata = settingsViewModel::setEmbedAudioMetadata,
                        onToggleEmbedSubtitles = settingsViewModel::setEmbedSubtitles,
                        onToggleOrganizeByPlatform = settingsViewModel::setOrganizeByPlatform,
                        onToggleShareSheetAutoDownload = settingsViewModel::setShareSheetAutoDownload,
                        onToggleSponsorBlock = settingsViewModel::setSponsorBlockEnabled,
                        onToggleTurboDownload = settingsViewModel::setTurboDownloadEnabled,
                        onSavePlatformCookies = settingsViewModel::saveCookiesForPlatform,
                        onClearAllCookies = settingsViewModel::clearAllCookies,
                        onSelectYtDlpChannel = settingsViewModel::setYtDlpChannel,
                        onUpdateYtDlp = settingsViewModel::updateYtDlp,
                        onClearCache = settingsViewModel::clearCache,
                        onRefreshDiagnostics = settingsViewModel::refreshLocalDiagnostics,
                        onCheckAppUpdate = { settingsViewModel.checkForAppUpdate(silent = false) },
                        onOpenUpdateDialog = settingsViewModel::openUpdateDialog,
                        onDismissBanner = settingsViewModel::dismissBanner
                    )
                }
            }
        }

        if (showWhatsAppStatuses) {
            WhatsAppStatusDialog(
                repository = app.whatsAppStatusRepository,
                savedTreeUriString = appSettings.whatsappStatusesTreeUri,
                onTreeUriGranted = { uriStr ->
                    navScope.launch {
                        app.settingsRepository.setWhatsappStatusesTreeUri(uriStr)
                    }
                },
                onDismiss = { showWhatsAppStatuses = false }
            )
        }

        if (settingsUiState.showUpdateDialog) {
            settingsUiState.availableAppUpdate?.let { updateInfo ->
                AppUpdateDialog(
                    updateInfo = updateInfo,
                    onDismiss = settingsViewModel::dismissUpdateDialog
                )
            }
        }
    }
}

@Composable
private fun FloatingCyberNavBar(
    currentRoute: String?,
    historyCount: Int,
    hasAppUpdate: Boolean,
    onNavigate: (SuperViperDestination) -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val dockShape = RoundedCornerShape(26.dp)
    val borderBrush = Brush.horizontalGradient(
        colors = listOf(
            primaryColor.copy(alpha = 0.55f),
            secondaryColor.copy(alpha = 0.55f),
            primaryColor.copy(alpha = 0.45f)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(dockShape)
                .background(surfaceColor.copy(alpha = 0.92f))
                .border(BorderStroke(1.2.dp, borderBrush), dockShape)
                .padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SuperViperDestination.entries.forEach { destination ->
                val selected = currentRoute == destination.route
                val badgeCount = if (destination == SuperViperDestination.History) {
                    historyCount
                } else {
                    0
                }
                FloatingDockItem(
                    destination = destination,
                    selected = selected,
                    badgeCount = badgeCount,
                    showHighlightDot = destination == SuperViperDestination.Settings && hasAppUpdate,
                    onClick = { onNavigate(destination) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FloatingDockItem(
    destination: SuperViperDestination,
    selected: Boolean,
    badgeCount: Int,
    showHighlightDot: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val bgColor = MaterialTheme.colorScheme.background

    val pillBg by animateColorAsState(
        targetValue = if (selected) primaryColor.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = tween(durationMillis = 220),
        label = "dock_pill_bg"
    )
    val pillBorder by animateColorAsState(
        targetValue = if (selected) primaryColor.copy(alpha = 0.6f) else Color.Transparent,
        animationSpec = tween(durationMillis = 220),
        label = "dock_pill_border"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) primaryColor else TextSecondary,
        animationSpec = tween(durationMillis = 220),
        label = "dock_content_color"
    )

    val itemShape = RoundedCornerShape(20.dp)

    Row(
        modifier = modifier
            .clip(itemShape)
            .background(pillBg)
            .border(1.dp, pillBorder, itemShape)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 5.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = destination.icon,
            contentDescription = destination.label,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = destination.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) TextPrimary else TextSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (badgeCount > 0) {
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) primaryColor else secondaryColor.copy(alpha = 0.85f))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) bgColor else TextPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else if (showHighlightDot) {
            Spacer(modifier = Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(com.diego.superviper.ui.theme.NeonSuccess)
            )
        }
    }
}
