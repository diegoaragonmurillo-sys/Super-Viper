package com.diego.superviper.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.diego.superviper.ui.components.CyberSpaceBackdrop
import com.diego.superviper.ui.download.DownloadScreen
import com.diego.superviper.ui.download.DownloadViewModel
import com.diego.superviper.ui.history.HistoryScreen
import com.diego.superviper.ui.history.HistoryViewModel
import com.diego.superviper.ui.theme.DeepSpaceBackground
import com.diego.superviper.ui.theme.ElectricViolet
import com.diego.superviper.ui.theme.NeonCyan
import com.diego.superviper.ui.theme.SurfaceDark
import com.diego.superviper.ui.theme.TextPrimary
import com.diego.superviper.ui.theme.TextSecondary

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
    )
}

/**
 * Contenedor principal con fondo espacial, dock flotante estilo cristal
 * y ViewModels compartidos entre pestañas.
 */
@Composable
fun SuperViperNav(
    app: SuperViperApp,
    engineState: EngineInitState,
    onRetryEngineInit: () -> Unit,
    sharedLinkEvent: SharedLinkEvent?,
    onSharedLinkConsumed: (String) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val downloadViewModel: DownloadViewModel = viewModel(
        factory = DownloadViewModel.factory(app)
    )
    val historyViewModel: HistoryViewModel = viewModel(
        factory = HistoryViewModel.factory(app)
    )

    val downloadUiState by downloadViewModel.uiState.collectAsStateWithLifecycle()
    val historyUiState by historyViewModel.uiState.collectAsStateWithLifecycle()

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

    CyberSpaceBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                FloatingCyberNavBar(
                    currentRoute = currentRoute,
                    historyCount = historyUiState.items.size,
                    onNavigate = navigateToTab
                )
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = SuperViperDestination.Download.route,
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
                        onModeSelected = downloadViewModel::onModeSelected,
                        onQualitySelected = downloadViewModel::onQualitySelected,
                        onToggleAssetSelection = downloadViewModel::onToggleAssetSelection,
                        onSelectAllAssets = downloadViewModel::onSelectAllAssets,
                        onClearAssetSelection = downloadViewModel::onClearAssetSelection,
                        onDownloadClick = downloadViewModel::startDownload,
                        onDownloadSingleAsset = downloadViewModel::downloadSingleAsset,
                        onCancelDownloadClick = downloadViewModel::cancelDownload,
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
                        onClearHistory = historyViewModel::clearHistory,
                        onReanalyzeUrl = { url ->
                            navigateToTab(SuperViperDestination.Download)
                            downloadViewModel.pasteAndAnalyze(url)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingCyberNavBar(
    currentRoute: String?,
    historyCount: Int,
    onNavigate: (SuperViperDestination) -> Unit
) {
    val dockShape = RoundedCornerShape(26.dp)
    val borderBrush = Brush.horizontalGradient(
        colors = listOf(
            NeonCyan.copy(alpha = 0.55f),
            ElectricViolet.copy(alpha = 0.55f),
            NeonCyan.copy(alpha = 0.45f)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(dockShape)
                .background(SurfaceDark.copy(alpha = 0.92f))
                .border(BorderStroke(1.2.dp, borderBrush), dockShape)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillBg by animateColorAsState(
        targetValue = if (selected) NeonCyan.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = tween(durationMillis = 220),
        label = "dock_pill_bg"
    )
    val pillBorder by animateColorAsState(
        targetValue = if (selected) NeonCyan.copy(alpha = 0.6f) else Color.Transparent,
        animationSpec = tween(durationMillis = 220),
        label = "dock_pill_border"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) NeonCyan else TextSecondary,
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
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = destination.icon,
            contentDescription = destination.label,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = destination.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) TextPrimary else TextSecondary
        )
        if (badgeCount > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) NeonCyan else ElectricViolet.copy(alpha = 0.85f))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) DeepSpaceBackground else TextPrimary
                )
            }
        }
    }
}
