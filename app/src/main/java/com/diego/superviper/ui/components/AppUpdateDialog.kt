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
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.diego.superviper.domain.model.AppUpdateInfo
import com.diego.superviper.ui.theme.DeepSpaceBackground
import com.diego.superviper.ui.theme.NeonSuccess
import com.diego.superviper.ui.theme.TextPrimary
import com.diego.superviper.ui.theme.TextSecondary
import java.util.Locale

/**
 * Diálogo futurista para mostrar una nueva versión publicada en GitHub Releases y
 * abrir la descarga directa del APK exacto para la arquitectura del teléfono.
 */
@Composable
fun AppUpdateDialog(
    updateInfo: AppUpdateInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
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

            val targetDownloadUrl = updateInfo.apkDownloadUrl ?: updateInfo.htmlUrl
            val primaryLabel = if (updateInfo.apkDownloadUrl != null) {
                "Descargar APK (${updateInfo.matchedAbi ?: "GitHub"})"
            } else {
                "Abrir en GitHub"
            }

            NeonButton(
                text = primaryLabel,
                onClick = {
                    openExternalUrl(context, targetDownloadUrl)
                    onDismiss()
                },
                leadingIcon = if (updateInfo.apkDownloadUrl != null) {
                    Icons.Rounded.Download
                } else {
                    Icons.AutoMirrored.Rounded.OpenInNew
                },
                primaryColor = primaryColor,
                secondaryColor = secondaryColor
            )

            if (updateInfo.apkDownloadUrl != null) {
                Spacer(modifier = Modifier.height(8.dp))
                NeonButton(
                    text = "Ver notas en GitHub",
                    onClick = { openExternalUrl(context, updateInfo.htmlUrl) },
                    isOutlined = true,
                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    primaryColor = secondaryColor,
                    secondaryColor = primaryColor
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
    }
}

@Composable
private fun InfoBadge(
    text: String,
    accentColor: Color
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
