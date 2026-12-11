package com.diego.superviper.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.diego.superviper.data.downloader.MediaDownloaderRepository
import com.diego.superviper.domain.model.AppBackgroundPreset
import com.diego.superviper.ui.theme.NeonMagenta
import com.diego.superviper.ui.theme.TextPrimary
import com.diego.superviper.ui.theme.TextSecondary
import com.diego.superviper.ui.theme.TrackDark
import java.io.File

/**
 * Fondo espacial futurista personalizable con paletas neón o imagen de fondo del usuario.
 * Pre-calcula gradientes y grilla de puntos con `drawWithCache` para renderizado eficiente en GPU.
 */
@Composable
fun CyberSpaceBackdrop(
    backgroundPreset: AppBackgroundPreset = AppBackgroundPreset.CYBER_SPACE,
    customBackgroundPath: String? = null,
    customBackgroundVersion: Long = 0L,
    backgroundDimAlpha: Float = 0.62f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val bgColor = remember(backgroundPreset) { Color(backgroundPreset.backgroundColor) }
    val primaryColor = remember(backgroundPreset) { Color(backgroundPreset.primaryColor) }
    val secondaryColor = remember(backgroundPreset) { Color(backgroundPreset.secondaryColor) }
    val accentColor = remember(backgroundPreset) { Color(backgroundPreset.accentColor) }

    val customFile = remember(customBackgroundPath, customBackgroundVersion) {
        customBackgroundPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        if (customFile != null) {
            val imageRequest = remember(customFile.absolutePath, customBackgroundVersion) {
                ImageRequest.Builder(context)
                    .data(customFile)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .crossfade(true)
                    .memoryCacheKey("custom_bg_$customBackgroundVersion")
                    .diskCacheKey("custom_bg_$customBackgroundVersion")
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Velo oscuro ajustable para garantizar contraste de lectura sobre cualquier foto
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = backgroundDimAlpha.coerceIn(0.30f, 0.88f)))
            )
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val haloCenter = Offset(size.width * 0.15f, size.height * 0.10f)
                        val haloRadius = (size.width * 0.70f).coerceAtLeast(1f)
                        val haloBrush = Brush.radialGradient(
                            colors = listOf(primaryColor.copy(alpha = 0.14f), Color.Transparent),
                            center = haloCenter,
                            radius = haloRadius
                        )
                        onDrawBehind {
                            drawCircle(
                                brush = haloBrush,
                                radius = haloRadius,
                                center = haloCenter
                            )
                        }
                    }
            )
        } else {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val w = size.width
                        val h = size.height

                        val secCenter = Offset(w * 0.14f, h * 0.10f)
                        val secRadius = (w * 0.85f).coerceAtLeast(1f)
                        val secBrush = Brush.radialGradient(
                            colors = listOf(secondaryColor.copy(alpha = 0.22f), Color.Transparent),
                            center = secCenter,
                            radius = secRadius
                        )

                        val priCenter = Offset(w * 0.90f, h * 0.82f)
                        val priRadius = (w * 0.80f).coerceAtLeast(1f)
                        val priBrush = Brush.radialGradient(
                            colors = listOf(primaryColor.copy(alpha = 0.14f), Color.Transparent),
                            center = priCenter,
                            radius = priRadius
                        )

                        val accCenter = Offset(w * 0.95f, h * 0.36f)
                        val accRadius = (w * 0.60f).coerceAtLeast(1f)
                        val accBrush = Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = 0.08f), Color.Transparent),
                            center = accCenter,
                            radius = accRadius
                        )

                        val spacingPx = 28.dp.toPx()
                        val dotDiameter = 2.dp.toPx()
                        val dotColor = primaryColor.copy(alpha = 0.06f)
                        val dotOffsets = buildList {
                            if (spacingPx > 0f) {
                                var y = spacingPx * 0.5f
                                while (y < h) {
                                    var x = spacingPx * 0.5f
                                    while (x < w) {
                                        add(Offset(x, y))
                                        x += spacingPx
                                    }
                                    y += spacingPx
                                }
                            }
                        }

                        onDrawBehind {
                            drawCircle(brush = secBrush, radius = secRadius, center = secCenter)
                            drawCircle(brush = priBrush, radius = priRadius, center = priCenter)
                            drawCircle(brush = accBrush, radius = accRadius, center = accCenter)
                            if (dotOffsets.isNotEmpty()) {
                                drawPoints(
                                    points = dotOffsets,
                                    pointMode = PointMode.Points,
                                    color = dotColor,
                                    strokeWidth = dotDiameter,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
            )
        }

        content()
    }
}

/**
 * Punto indicador con pulso luminoso continuo ejecutado íntegramente en la capa gráfica (0 recomposiciones).
 */
@Composable
fun NeonPulseDot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp
) {
    val transition = rememberInfiniteTransition(label = "neon_pulse_dot")
    val haloScaleState = transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )
    val haloAlphaState = transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    Box(
        modifier = modifier.size(size * 2),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    val scale = haloScaleState.value
                    scaleX = scale
                    scaleY = scale
                    alpha = haloAlphaState.value
                }
                .clip(CircleShape)
                .background(color)
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * Tarjeta animada mostrada mientras yt-dlp extrae metadatos; el barrido corre en fase Draw sin re-layout.
 * Oculta URLs crudas para mantener una apariencia limpia y muestra el nombre de la plataforma detectada.
 */
@Composable
fun CyberAnalyzingCard(
    url: String,
    customTitle: String? = null,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val platformLabel = remember(url) {
        val trimmed = url.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            val resolved = MediaDownloaderRepository.resolvePlatformFolder(trimmed)
            if (resolved == "Otros") null else resolved
        } else {
            null
        }
    }
    val headlineText = customTitle ?: if (platformLabel != null) {
        "Conectando con $platformLabel..."
    } else {
        "Analizando contenido..."
    }
    val subtitleText = if (customTitle != null) {
        "Obteniendo resultados desde YouTube"
    } else {
        "Preparando calidades, formatos y vista previa"
    }

    val transition = rememberInfiniteTransition(label = "cyber_scanner")
    val sweepFractionState = transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanner_sweep"
    )

    GlassCard(
        modifier = modifier,
        glowColor = primaryColor,
        secondaryGlowColor = secondaryColor,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = primaryColor,
                strokeWidth = 2.4.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = headlineText,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = primaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val trackShape = remember { RoundedCornerShape(999.dp) }
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(trackShape)
                .background(TrackDark)
                .border(1.dp, primaryColor.copy(alpha = 0.28f), trackShape)
                .drawWithCache {
                    val capsuleWidth = size.width * 0.35f
                    val capsuleCorner = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                    val sweepBrush = Brush.horizontalGradient(
                        colors = listOf(secondaryColor, primaryColor, NeonMagenta)
                    )
                    onDrawBehind {
                        val startX = size.width * sweepFractionState.value
                        clipRect {
                            drawRoundRect(
                                brush = sweepBrush,
                                topLeft = Offset(startX, 0f),
                                size = Size(capsuleWidth, size.height),
                                cornerRadius = capsuleCorner
                            )
                        }
                    }
                }
        )
    }
}
