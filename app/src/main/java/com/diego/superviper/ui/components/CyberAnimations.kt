package com.diego.superviper.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Contador numérico animado suavemente al cambiar el valor.
 */
@Composable
fun AnimatedCounterText(
    count: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    suffix: String = ""
) {
    val animatedCount by animateIntAsState(
        targetValue = count,
        animationSpec = tween(durationMillis = 420),
        label = "animated_counter"
    )
    Text(
        text = if (suffix.isEmpty()) animatedCount.toString() else "$animatedCount$suffix",
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Ecualizador neón de 4 barras dibujado completamente en fase Draw (0 recomposiciones por fotograma).
 */
@Composable
fun AnimatedNeonEqualizer(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val phaseState = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "neon_equalizer_transition")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "neon_equalizer_phase"
        )
    } else {
        null
    }

    Spacer(
        modifier = modifier
            .size(width = 22.dp, height = 18.dp)
            .drawWithCache {
                val barCount = 4
                val gap = size.width * 0.11f
                val barWidth = (size.width - gap * (barCount - 1)) / barCount
                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
                val staticRatios = floatArrayOf(0.32f, 0.56f, 0.42f, 0.28f)
                val phaseOffsets = floatArrayOf(0f, 1.35f, 2.55f, 3.9f)
                val speedMultipliers = floatArrayOf(1f, 2f, 1f, 2f)

                onDrawBehind {
                    val phase = phaseState?.value
                    for (index in 0 until barCount) {
                        val heightFraction = if (phase != null) {
                            val wave = (sin((phase * speedMultipliers[index] + phaseOffsets[index]).toDouble()) + 1.0) / 2.0
                            (0.24f + wave.toFloat() * 0.74f).coerceIn(0.2f, 1f)
                        } else {
                            staticRatios[index]
                        }
                        val barHeight = size.height * heightFraction
                        val left = index * (barWidth + gap)
                        val top = size.height - barHeight
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight),
                            cornerRadius = corner
                        )
                    }
                }
            }
    )
}
