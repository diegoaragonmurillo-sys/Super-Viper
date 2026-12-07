package com.diego.superviper.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.diego.superviper.ui.theme.DeepSpaceBackground
import com.diego.superviper.ui.theme.ElectricViolet
import com.diego.superviper.ui.theme.NeonCyan
import com.diego.superviper.ui.theme.NeonMagenta
import com.diego.superviper.ui.theme.TextPrimary
import com.diego.superviper.ui.theme.TextSecondary
import com.diego.superviper.ui.theme.TrackDark

/**
 * Fondo espacial futurista con halos neón suaves y una rejilla sutil de puntos.
 */
@Composable
fun CyberSpaceBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DeepSpaceBackground)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Halo violeta superior izquierdo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ElectricViolet.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.14f, h * 0.10f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.14f, h * 0.10f)
            )

            // Halo cian inferior derecho
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonCyan.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.90f, h * 0.82f),
                    radius = w * 0.80f
                ),
                radius = w * 0.80f,
                center = Offset(w * 0.90f, h * 0.82f)
            )

            // Destello magenta lateral muy tenue
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonMagenta.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.95f, h * 0.36f),
                    radius = w * 0.60f
                ),
                radius = w * 0.60f,
                center = Offset(w * 0.95f, h * 0.36f)
            )

            // Rejilla sutil de puntos cada 28.dp
            val spacingPx = 28.dp.toPx()
            val dotRadius = 1.dp.toPx()
            val dotColor = NeonCyan.copy(alpha = 0.06f)
            var y = spacingPx * 0.5f
            while (y < h) {
                var x = spacingPx * 0.5f
                while (x < w) {
                    drawCircle(
                        color = dotColor,
                        radius = dotRadius,
                        center = Offset(x, y)
                    )
                    x += spacingPx
                }
                y += spacingPx
            }
        }

        content()
    }
}

/**
 * Punto indicador con pulso luminoso continuo para estados activos.
 */
@Composable
fun NeonPulseDot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp
) {
    val transition = rememberInfiniteTransition(label = "neon_pulse_dot")
    val haloScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )
    val haloAlpha by transition.animateFloat(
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
                .scale(haloScale)
                .alpha(haloAlpha)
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
 * Tarjeta animada mostrada mientras yt-dlp extrae metadatos y formatos del enlace.
 */
@Composable
fun CyberAnalyzingCard(
    url: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "cyber_scanner")
    val sweepFraction by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanner_sweep"
    )

    GlassCard(
        modifier = modifier,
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
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Analizando enlace...",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Extrayendo formatos, calidades e imágenes",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonCyan
                )
                if (url.isNotBlank()) {
                    Text(
                        text = url,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val trackShape = RoundedCornerShape(999.dp)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(trackShape)
                .background(TrackDark)
                .border(1.dp, NeonCyan.copy(alpha = 0.28f), trackShape)
        ) {
            val barWidth = maxWidth * 0.35f
            val offsetX = maxWidth * sweepFraction
            Box(
                modifier = Modifier
                    .offset(x = offsetX)
                    .width(barWidth)
                    .fillMaxHeight()
                    .clip(trackShape)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                ElectricViolet,
                                NeonCyan,
                                NeonMagenta
                            )
                        )
                    )
            )
        }
    }
}
