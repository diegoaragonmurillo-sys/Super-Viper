package com.diego.superviper.ui.history

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.diego.superviper.EngineInitState
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.ui.components.GlassCard
import com.diego.superviper.ui.components.NeonButton
import com.diego.superviper.ui.components.openDownloadedFile
import com.diego.superviper.ui.components.shareDownloadedFile
import com.diego.superviper.ui.theme.DeepSpaceBackground
import com.diego.superviper.ui.theme.ElectricViolet
import com.diego.superviper.ui.theme.NeonCyan
import com.diego.superviper.ui.theme.NeonError
import com.diego.superviper.ui.theme.NeonMagenta
import com.diego.superviper.ui.theme.NeonSuccess
import com.diego.superviper.ui.theme.SurfaceDark
import com.diego.superviper.ui.theme.TextPrimary
import com.diego.superviper.ui.theme.TextSecondary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val HISTORY_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM, HH:mm", Locale.forLanguageTag("es"))

private enum class HistoryFilter(val label: String) {
    ALL("Todos"),
    VIDEO("Videos"),
    AUDIO("Audio"),
    IMAGE("Imágenes")
}

/**
 * Pantalla de historial local de descargas con resumen, buscador, filtros,
 * detección de archivos eliminados, compartir y re-análisis en 1 toque.
 */
@Composable
fun HistoryScreen(
    uiState: HistoryUiState,
    engineState: EngineInitState,
    onUpdateYtDlp: () -> Unit,
    onDismissUpdateMessage: () -> Unit,
    onRemoveItem: (String) -> Unit,
    onRemoveMissingItems: () -> Unit,
    onRefreshMissing: () -> Unit,
    onClearHistory: () -> Unit,
    onReanalyzeUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    var showClearDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }

    LaunchedEffect(Unit) {
        onRefreshMissing()
    }

    val filteredItems = remember(uiState.items, searchQuery, selectedFilter) {
        val trimmedQuery = searchQuery.trim()
        uiState.items.filter { item ->
            val matchesFilter = when (selectedFilter) {
                HistoryFilter.ALL -> true
                HistoryFilter.VIDEO -> item.mode == DownloadMode.VIDEO
                HistoryFilter.AUDIO ->
                    item.mode == DownloadMode.AUDIO || item.mode == DownloadMode.AUDIO_M4A
                HistoryFilter.IMAGE -> item.mode == DownloadMode.IMAGE
            }
            val matchesQuery = trimmedQuery.isEmpty() ||
                item.title.contains(trimmedQuery, ignoreCase = true) ||
                item.fileName.contains(trimmedQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val filterCounts = remember(uiState.items) {
        var videoCount = 0
        var audioCount = 0
        var imageCount = 0
        uiState.items.forEach { item ->
            when (item.mode) {
                DownloadMode.VIDEO -> videoCount++
                DownloadMode.AUDIO, DownloadMode.AUDIO_M4A -> audioCount++
                DownloadMode.IMAGE -> imageCount++
            }
        }
        mapOf(
            HistoryFilter.ALL to uiState.items.size,
            HistoryFilter.VIDEO to videoCount,
            HistoryFilter.AUDIO to audioCount,
            HistoryFilter.IMAGE to imageCount
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(
                    text = "Limpiar historial",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Text(
                    text = "¿Quieres eliminar todas las entradas del historial? Los archivos guardados en Descargas y Galería no se borrarán.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    }
                ) {
                    Text(
                        text = "Limpiar",
                        color = NeonError,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(
                        text = "Cancelar",
                        color = primaryColor,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "HISTORIAL",
                        style = MaterialTheme.typography.headlineMedium,
                        color = primaryColor
                    )
                    Text(
                        text = if (uiState.items.isEmpty()) {
                            "Tus descargas guardadas en el teléfono"
                        } else {
                            "${uiState.items.size} descarga(s) registrada(s)"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                if (uiState.items.isNotEmpty()) {
                    IconButton(onClick = { showClearDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Limpiar historial",
                            tint = NeonError
                        )
                    }
                }
            }
        }

        if (uiState.items.isNotEmpty()) {
            item(key = "summary", contentType = "summary") {
                StorageSummaryCard(
                    items = uiState.items,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor
                )
            }

            if (uiState.missingItemIds.isNotEmpty()) {
                item(key = "missing_banner", contentType = "banner") {
                    MissingFilesBanner(
                        missingCount = uiState.missingItemIds.size,
                        onCleanMissing = onRemoveMissingItems
                    )
                }
            }

            item(key = "search_filters", contentType = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "Buscar en historial...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = primaryColor
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Limpiar búsqueda",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = primaryColor.copy(alpha = 0.3f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = primaryColor
                        )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HistoryFilter.entries.forEach { filter ->
                            val count = filterCounts[filter] ?: 0
                            val accent = when (filter) {
                                HistoryFilter.ALL -> primaryColor
                                HistoryFilter.VIDEO -> primaryColor
                                HistoryFilter.AUDIO -> NeonMagenta
                                HistoryFilter.IMAGE -> NeonSuccess
                            }
                            HistoryFilterChip(
                                label = "${filter.label} ($count)",
                                selected = selectedFilter == filter,
                                accentColor = accent,
                                onClick = { selectedFilter = filter }
                            )
                        }
                    }
                }
            }
        }

        item(key = "engine_card", contentType = "engine_card") {
            EngineMaintenanceCard(
                ytDlpVersion = uiState.ytDlpVersion,
                channelLabel = uiState.ytDlpChannel.label,
                engineReady = engineState is EngineInitState.Ready,
                isUpdating = uiState.isUpdatingEngine,
                updateMessage = uiState.engineUpdateMessage,
                isError = uiState.engineUpdateIsError,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                onUpdateClick = onUpdateYtDlp,
                onDismissMessage = onDismissUpdateMessage
            )
        }

        if (uiState.items.isEmpty()) {
            item {
                GlassCard(
                    glowColor = secondaryColor,
                    secondaryGlowColor = primaryColor
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Aún no hay descargas",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Cuando descargues videos, audios o imágenes desde la pestaña Descargar o al compartir enlaces, aparecerán listados aquí.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else if (filteredItems.isEmpty()) {
            item {
                GlassCard(
                    glowColor = secondaryColor,
                    secondaryGlowColor = primaryColor
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Sin resultados para este filtro",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Prueba con otro término o selecciona «Todos».",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(
                items = filteredItems,
                key = { it.id },
                contentType = { "history_item" }
            ) { item ->
                val isMissing = item.id in uiState.missingItemIds
                HistoryItemCard(
                    item = item,
                    isMissing = isMissing,
                    onOpenClick = { openDownloadedFile(context, item) },
                    onShareClick = { shareDownloadedFile(context, item) },
                    onReanalyzeClick = {
                        if (item.sourceUrl.isNotBlank()) {
                            onReanalyzeUrl(item.sourceUrl)
                        }
                    },
                    onRemoveClick = { onRemoveItem(item.id) }
                )
            }
        }
    }
}

@Composable
private fun MissingFilesBanner(
    missingCount: Int,
    onCleanMissing: () -> Unit
) {
    GlassCard(
        glowColor = NeonError,
        secondaryGlowColor = NeonError,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = NeonError,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "$missingCount archivo(s) borrado(s) del dispositivo",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Limpiar",
                style = MaterialTheme.typography.labelMedium,
                color = NeonError,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(NeonError.copy(alpha = 0.14f))
                    .border(1.dp, NeonError.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onCleanMissing)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun StorageSummaryCard(
    items: List<DownloadItem>,
    primaryColor: Color,
    secondaryColor: Color
) {
    val totalBytes = items.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
    val videoCount = items.count { it.mode == DownloadMode.VIDEO }
    val audioCount = items.count { it.mode == DownloadMode.AUDIO || it.mode == DownloadMode.AUDIO_M4A }
    val imageCount = items.count { it.mode == DownloadMode.IMAGE }
    val totalSizeText = formatTotalStorage(totalBytes)

    GlassCard(
        glowColor = secondaryColor,
        secondaryGlowColor = primaryColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(secondaryColor.copy(alpha = 0.16f))
                    .border(1.dp, secondaryColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Storage,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${items.size} archivo(s) • $totalSizeText",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$videoCount video(s) • $audioCount audio(s) • $imageCount imagen(es)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HistoryFilterChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor else TextSecondary.copy(alpha = 0.28f),
        animationSpec = tween(durationMillis = 180),
        label = "history_filter_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.16f) else SurfaceDark.copy(alpha = 0.7f),
        animationSpec = tween(durationMillis = 180),
        label = "history_filter_bg"
    )
    val shape = RoundedCornerShape(999.dp)

    Box(
        modifier = Modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) accentColor else TextSecondary
        )
    }
}

@Composable
private fun EngineMaintenanceCard(
    ytDlpVersion: String?,
    channelLabel: String,
    engineReady: Boolean,
    isUpdating: Boolean,
    updateMessage: String?,
    isError: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    onUpdateClick: () -> Unit,
    onDismissMessage: () -> Unit
) {
    GlassCard(
        glowColor = primaryColor,
        secondaryGlowColor = secondaryColor,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MOTOR YT-DLP ($channelLabel)",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when {
                        !engineReady -> "Inicializando binarios..."
                        !ytDlpVersion.isNullOrBlank() -> "Versión instalada: $ytDlpVersion"
                        else -> "Motor listo para descargas"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        NeonButton(
            text = if (isUpdating) "Actualizando yt-dlp..." else "Actualizar yt-dlp",
            onClick = onUpdateClick,
            isOutlined = true,
            isLoading = isUpdating,
            enabled = engineReady,
            leadingIcon = Icons.Rounded.SystemUpdateAlt,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor
        )

        AnimatedVisibility(visible = updateMessage != null) {
            updateMessage?.let { message ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) NeonError else NeonSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissMessage,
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
}

@Composable
private fun HistoryItemCard(
    item: DownloadItem,
    isMissing: Boolean,
    onOpenClick: () -> Unit,
    onShareClick: () -> Unit,
    onReanalyzeClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    val badgeColor = when (item.mode) {
        DownloadMode.VIDEO -> NeonCyan
        DownloadMode.AUDIO, DownloadMode.AUDIO_M4A -> NeonMagenta
        DownloadMode.IMAGE -> NeonSuccess
    }
    val typeIcon = when (item.mode) {
        DownloadMode.VIDEO -> Icons.Rounded.Movie
        DownloadMode.AUDIO, DownloadMode.AUDIO_M4A -> Icons.Rounded.AudioFile
        DownloadMode.IMAGE -> Icons.Rounded.Image
    }

    GlassCard(
        glowColor = if (isMissing) NeonError else badgeColor,
        secondaryGlowColor = ElectricViolet,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DeepSpaceBackground)
                    .border(1.dp, badgeColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = typeIcon,
                    contentDescription = null,
                    tint = badgeColor.copy(alpha = 0.7f),
                    modifier = Modifier.size(26.dp)
                )
                if (!item.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeColor.copy(alpha = 0.16f))
                            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = item.mode.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor
                        )
                    }

                    if (isMissing) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(NeonError.copy(alpha = 0.16f))
                                .border(1.dp, NeonError.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "No encontrado",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonError
                            )
                        }
                    } else {
                        val metaLine = remember(item.fileSizeBytes, item.downloadedAtMillis) {
                            buildMetaLine(item)
                        }
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeonButton(
                text = "Abrir",
                onClick = onOpenClick,
                enabled = !isMissing,
                isOutlined = true,
                leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                primaryColor = badgeColor,
                modifier = Modifier.weight(1f)
            )

            IconButton(
                onClick = onShareClick,
                enabled = !isMissing,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DeepSpaceBackground.copy(alpha = 0.7f))
                    .border(
                        1.dp,
                        badgeColor.copy(alpha = if (isMissing) 0.18f else 0.45f),
                        RoundedCornerShape(14.dp)
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Compartir archivo",
                    tint = if (isMissing) TextSecondary.copy(alpha = 0.4f) else badgeColor
                )
            }

            if (item.sourceUrl.isNotBlank()) {
                IconButton(
                    onClick = onReanalyzeClick,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(DeepSpaceBackground.copy(alpha = 0.7f))
                        .border(1.dp, ElectricViolet.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Volver a descargar enlace",
                        tint = NeonCyan
                    )
                }
            }

            IconButton(
                onClick = onRemoveClick,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DeepSpaceBackground.copy(alpha = 0.7f))
                    .border(1.dp, NeonError.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Eliminar del historial",
                    tint = NeonError
                )
            }
        }
    }
}

private fun buildMetaLine(item: DownloadItem): String {
    val sizeText = formatBytes(item.fileSizeBytes)
    val dateText = formatTimestamp(item.downloadedAtMillis)
    return listOfNotNull(sizeText, dateText).joinToString(" • ")
}

private fun formatBytes(bytes: Long): String? {
    if (bytes <= 0L) return null
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) {
        String.format(Locale.getDefault(), "%.1f MB", mb)
    } else {
        String.format(Locale.getDefault(), "%.0f KB", kb.coerceAtLeast(1.0))
    }
}

private fun formatTotalStorage(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    val gb = mb / 1024.0
    return if (gb >= 1.0) {
        String.format(Locale.getDefault(), "%.2f GB", gb)
    } else {
        String.format(Locale.getDefault(), "%.1f MB", mb.coerceAtLeast(0.1))
    }
}

private fun formatTimestamp(millis: Long): String? {
    if (millis <= 0L) return null
    return Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(HISTORY_DATE_FORMATTER)
}
