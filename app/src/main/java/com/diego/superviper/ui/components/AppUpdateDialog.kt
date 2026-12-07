package com.diego.superviper.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.diego.superviper.domain.model.AppUpdateDownloadState
import com.diego.superviper.domain.model.AppUpdateInfo
import com.diego.superviper.ui.theme.DeepSpaceBackground
import com.diego.superviper.ui.theme.NeonError
import com.diego.superviper.ui.theme.NeonSuccess
import com.diego.superviper.ui.theme.TextPrimary
import com.diego.superviper.ui.theme.TextSecondary
import java.io.File
import java.util.Locale

/**
 * Diálogo futurista para mostrar una nueva versión publicada en GitHub Releases,
 * descargar el APK adecuado al dispositivo y lanzar el instalador nativo.
 */
@Composable
fun AppUpdateDialog(
    updateInfo: AppUpdateInfo,
    downloadState: AppUpdateDownloadState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    var canInstall by remember { mutableStateOf(canInstallUnknownPackages(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canInstall = canInstallUnknownPackages(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = downloadState !is AppUpdateDownloadState.Downloading,
            dismissOnClickOutside = downloadState !is AppUpdateDownloadState.Downloading,
            usePlatformDefaultWidth = false
        )
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            glowColor = primaryColor,
            secondaryGlowColor = secondaryColor,
            contentPadding = PaddingValues(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NewReleases,
                        contentDescription = null,
                        tint = NeonSuccess,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "ACTUALIZACIÓN DISPONIBLE",
                        style = MaterialTheme.typography.titleMedium,
                        color = primaryColor
                    )
                }

                if (downloadState !is AppUpdateDownloadState.Downloading) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InfoBadge(
                    text = "v${updateInfo.currentVersion} -> v${updateInfo.latestVersion}",
                    accentColor = NeonSuccess
                )
                val sizeLabel = formatBytesAsMb(updateInfo.apkSizeBytes)
                val abiLabel = updateInfo.matchedAbi ?: "APK"
                if (updateInfo.apkDownloadUrl != null) {
                    InfoBadge(
                        text = if (sizeLabel != null) "$abiLabel • $sizeLabel" else abiLabel,
                        accentColor = primaryColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = updateInfo.releaseTitle,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DeepSpaceBackground.copy(alpha = 0.65f))
                    .border(1.dp, TextSecondary.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = updateInfo.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (downloadState) {
                is AppUpdateDownloadState.Idle -> {
                    if (updateInfo.apkDownloadUrl != null) {
                        NeonButton(
                            text = "Descargar actualización",
                            onClick = onStartDownload,
                            leadingIcon = Icons.Rounded.Download,
                            primaryColor = primaryColor,
                            secondaryColor = secondaryColor
                        )
                    } else {
                        NeonButton(
                            text = "Abrir en GitHub",
                            onClick = { openExternalUrl(context, updateInfo.htmlUrl) },
                            leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                            primaryColor = primaryColor,
                            secondaryColor = secondaryColor
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            text = "Más tarde",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                    }
                }

                is AppUpdateDownloadState.Downloading -> {
                    val downloadedMb = formatBytesAsMb(downloadState.downloadedBytes) ?: "0.0 MB"
                    val totalMb = formatBytesAsMb(downloadState.totalBytes)
                    val label = if (totalMb != null) {
                        "Descargando APK ($downloadedMb / $totalMb)"
                    } else {
                        "Descargando APK ($downloadedMb)"
                    }
                    NeonProgressBar(
                        progress = downloadState.progress,
                        statusLabel = label
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    NeonButton(
                        text = "Cancelar descarga",
                        onClick = onCancelDownload,
                        isOutlined = true,
                        primaryColor = NeonError,
                        secondaryColor = NeonError
                    )
                }

                is AppUpdateDownloadState.ReadyToInstall -> {
                    val apkFile = File(downloadState.apkFilePath)
                    if (!canInstall) {
                        Text(
                            text = "Android requiere permitir la instalación desde Super_Viper para completar la actualización sin perder tus datos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        NeonButton(
                            text = "Permitir e instalar",
                            onClick = {
                                if (canInstallUnknownPackages(context)) {
                                    canInstall = true
                                    installApkFile(context, apkFile)
                                } else {
                                    openInstallPermissionSettings(context)
                                }
                            },
                            leadingIcon = Icons.Rounded.InstallMobile,
                            primaryColor = NeonSuccess,
                            secondaryColor = primaryColor
                        )
                    } else {
                        NeonButton(
                            text = "Instalar ahora",
                            onClick = { installApkFile(context, apkFile) },
                            leadingIcon = Icons.Rounded.InstallMobile,
                            primaryColor = NeonSuccess,
                            secondaryColor = primaryColor
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            text = "Cerrar",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                    }
                }

                is AppUpdateDownloadState.Error -> {
                    Text(
                        text = downloadState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonError
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    NeonButton(
                        text = "Reintentar descarga",
                        onClick = onStartDownload,
                        leadingIcon = Icons.Rounded.Download,
                        primaryColor = primaryColor,
                        secondaryColor = secondaryColor
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    NeonButton(
                        text = "Abrir en GitHub",
                        onClick = { openExternalUrl(context, updateInfo.htmlUrl) },
                        isOutlined = true,
                        leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                        primaryColor = secondaryColor,
                        secondaryColor = primaryColor
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoBadge(
    text: String,
    accentColor: androidx.compose.ui.graphics.Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accentColor.copy(alpha = 0.14f))
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor
        )
    }
}

private fun formatBytesAsMb(bytes: Long): String? {
    if (bytes <= 0L) return null
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.getDefault(), "%.1f MB", mb.coerceAtLeast(0.1))
}
