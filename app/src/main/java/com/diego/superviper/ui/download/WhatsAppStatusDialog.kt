package com.diego.superviper.ui.download

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.diego.superviper.data.tools.WhatsAppStatusItem
import com.diego.superviper.data.tools.WhatsAppStatusRepository
import com.diego.superviper.ui.components.GlassCard
import com.diego.superviper.ui.components.NeonButton
import com.diego.superviper.ui.theme.DeepSpaceBackground
import com.diego.superviper.ui.theme.NeonError
import com.diego.superviper.ui.theme.NeonSuccess
import com.diego.superviper.ui.theme.SurfaceDark
import com.diego.superviper.ui.theme.TextPrimary
import com.diego.superviper.ui.theme.TextSecondary
import kotlinx.coroutines.launch

private enum class StatusFilterTab(val label: String) {
    ALL("Todos"),
    PHOTOS("Fotos"),
    VIDEOS("Videos")
}

/**
 * Diálogo a pantalla completa estilo Snaptube para explorar y guardar Estados de WhatsApp
 * y WhatsApp Business en 1 toque usando Storage Access Framework (SAF).
 */
@Composable
fun WhatsAppStatusDialog(
    repository: WhatsAppStatusRepository,
    savedTreeUriString: String?,
    onTreeUriGranted: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    var statuses by remember { mutableStateOf<List<WhatsAppStatusItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableStateOf(StatusFilterTab.ALL) }
    var savedStatusUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var savingUri by remember { mutableStateOf<String?>(null) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    fun reloadFromUri(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        scope.launch {
            isLoading = true
            errorMessage = null
            val result = repository.loadStatuses(Uri.parse(uriString))
            result.fold(
                onSuccess = { list ->
                    statuses = list
                    isLoading = false
                },
                onFailure = { err ->
                    statuses = emptyList()
                    isLoading = false
                    errorMessage = err.message ?: "No se pudieron leer los estados."
                }
            )
        }
    }

    LaunchedEffect(savedTreeUriString) {
        if (!savedTreeUriString.isNullOrBlank()) {
            reloadFromUri(savedTreeUriString)
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val treeUri = result.data?.data ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val uriStr = treeUri.toString()
        onTreeUriGranted(uriStr)
        reloadFromUri(uriStr)
    }

    fun launchFolderPicker(business: Boolean = false) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    WhatsAppStatusRepository.buildInitialStatusesHintUri(business)
                )
            }
        }
        runCatching { folderPickerLauncher.launch(intent) }
    }

    val filteredStatuses = remember(statuses, selectedTab) {
        when (selectedTab) {
            StatusFilterTab.ALL -> statuses
            StatusFilterTab.PHOTOS -> statuses.filter { !it.isVideo }
            StatusFilterTab.VIDEOS -> statuses.filter { it.isVideo }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar",
                            tint = TextSecondary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ESTADOS DE WHATSAPP",
                            style = MaterialTheme.typography.titleMedium,
                            color = NeonSuccess,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (statuses.isNotEmpty()) {
                                "${statuses.size} estado(s) reciente(s)"
                            } else {
                                "Guarda fotos y videos antes de que expiren"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!savedTreeUriString.isNullOrBlank()) {
                        IconButton(onClick = { reloadFromUri(savedTreeUriString) }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Actualizar estados",
                                tint = primaryColor
                            )
                        }
                        IconButton(onClick = { launchFolderPicker(business = false) }) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = "Cambiar carpeta",
                                tint = TextSecondary
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    feedbackBanner?.let { msg ->
                        GlassCard(
                            glowColor = NeonSuccess,
                            secondaryGlowColor = primaryColor,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NeonSuccess,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { feedbackBanner = null },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Cerrar",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (savedTreeUriString.isNullOrBlank() || errorMessage != null) {
                        GlassCard(
                            glowColor = NeonSuccess,
                            secondaryGlowColor = primaryColor,
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = NeonSuccess,
                                    modifier = Modifier.size(42.dp)
                                )
                                Text(
                                    text = "Conecta tu carpeta de Estados",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = errorMessage
                                        ?: "1. Abre primero los estados que quieras en WhatsApp.\n2. Toca el botón y pulsa «Usar esta carpeta» en .Statuses (solo se pide una vez).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (errorMessage != null) NeonError else TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                NeonButton(
                                    text = "Conectar WhatsApp",
                                    onClick = { launchFolderPicker(business = false) },
                                    leadingIcon = Icons.Rounded.FolderOpen,
                                    primaryColor = NeonSuccess,
                                    secondaryColor = primaryColor
                                )
                                NeonButton(
                                    text = "WhatsApp Business",
                                    onClick = { launchFolderPicker(business = true) },
                                    isOutlined = true,
                                    leadingIcon = Icons.Rounded.FolderOpen,
                                    primaryColor = primaryColor,
                                    secondaryColor = secondaryColor
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusFilterTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                val shape = RoundedCornerShape(999.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(shape)
                                        .background(
                                            if (selected) NeonSuccess.copy(alpha = 0.18f)
                                            else SurfaceDark.copy(alpha = 0.7f)
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) NeonSuccess else TextSecondary.copy(alpha = 0.25f),
                                            shape
                                        )
                                        .clickable { selectedTab = tab }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) NeonSuccess else TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        if (isLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = NeonSuccess)
                            }
                        } else if (filteredStatuses.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No se encontraron estados en esta categoría.\nAbre los estados en WhatsApp y toca Actualizar.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(
                                    items = filteredStatuses,
                                    key = { it.uri.toString() }
                                ) { status ->
                                    val uriKey = status.uri.toString()
                                    val isSaved = uriKey in savedStatusUris
                                    val isSaving = savingUri == uriKey
                                    WhatsAppStatusTile(
                                        status = status,
                                        isSaved = isSaved,
                                        isSaving = isSaving,
                                        primaryColor = primaryColor,
                                        onSaveClick = {
                                            if (isSaving) return@WhatsAppStatusTile
                                            scope.launch {
                                                savingUri = uriKey
                                                val res = repository.saveStatus(status)
                                                savingUri = null
                                                res.fold(
                                                    onSuccess = {
                                                        savedStatusUris = savedStatusUris + uriKey
                                                        feedbackBanner = if (status.isVideo) {
                                                            "Video guardado en Descargas/SuperViper/WhatsApp"
                                                        } else {
                                                            "Foto guardada en Galería/SuperViper/WhatsApp"
                                                        }
                                                    },
                                                    onFailure = { err ->
                                                        feedbackBanner = err.message ?: "No se pudo guardar el estado."
                                                    }
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WhatsAppStatusTile(
    status: WhatsAppStatusItem,
    isSaved: Boolean,
    isSaving: Boolean,
    primaryColor: Color,
    onSaveClick: () -> Unit
) {
    val accent = if (status.isVideo) primaryColor else NeonSuccess
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SurfaceDark.copy(alpha = 0.85f))
            .border(1.dp, accent.copy(alpha = 0.35f), shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.85f)
                .clip(RoundedCornerShape(10.dp))
                .background(DeepSpaceBackground),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (status.isVideo) Icons.Rounded.PlayArrow else Icons.Rounded.Image,
                contentDescription = null,
                tint = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(34.dp)
            )
            AsyncImage(
                model = status.uri,
                contentDescription = status.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (status.isVideo) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(DeepSpaceBackground.copy(alpha = 0.78f))
                        .border(1.dp, primaryColor.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Video",
                        tint = primaryColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(DeepSpaceBackground.copy(alpha = 0.82f))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (status.isVideo) "VIDEO" else "FOTO",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isSaved) NeonSuccess.copy(alpha = 0.2f) else accent.copy(alpha = 0.16f)
                )
                .border(
                    1.dp,
                    if (isSaved) NeonSuccess else accent.copy(alpha = 0.6f),
                    RoundedCornerShape(10.dp)
                )
                .clickable(enabled = !isSaving, onClick = onSaveClick)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = accent,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Download,
                    contentDescription = null,
                    tint = if (isSaved) NeonSuccess else accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (isSaved) "Guardado" else "Guardar",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSaved) NeonSuccess else TextPrimary,
                    maxLines = 1
                )
            }
        }
    }
}
